package com.lifeos.app.features.travel.data.repository

import com.lifeos.app.core.network.ApiException
import com.lifeos.app.core.network.AuthTokenProvider
import com.lifeos.app.core.network.HttpClientFactory
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.travel.data.remote.TravelRemoteDataSource
import com.lifeos.app.features.travel.data.remote.TripGenerationRemoteDataSource
import com.lifeos.app.features.travel.domain.model.DayPeriod
import com.lifeos.app.features.travel.domain.model.TripNotFoundException
import com.lifeos.app.features.travel.domain.model.TripPlanLimitReachedException
import com.lifeos.app.features.travel.domain.model.TripProgramOutsideDatesException
import com.lifeos.app.features.travel.domain.model.TripStatus
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.testDraft
import com.lifeos.app.features.travel.testRequest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.encodedPath
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The planner's two repositories against the backend's JSON contract. */
class TravelRepositoriesTest {

    private val recordedRequests = mutableListOf<HttpRequestData>()
    private var respondTo: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { respondJson(PREVIEW_RESPONSE) }

    private val httpClient = HttpClientFactory.create(
        engine = MockEngine { request ->
            recordedRequests += request
            respondTo(request)
        },
        tokenProvider = object : AuthTokenProvider {
            override suspend fun currentAccessToken(): String = "token"
            override suspend fun refreshAccessToken(): String? = null
        },
    )
    private val generation = TripGenerationRepositoryImpl(TripGenerationRemoteDataSource(httpClient))
    private var today = LocalDate(2026, 12, 20)
    private val travel = TravelRepositoryImpl(TravelRemoteDataSource(httpClient), today = { today })

    @Test
    fun generateTrip_sendsTheWholeForm_andMapsThePlan() = runTest {
        val draft = generation.generateTrip(testRequest).getOrThrow()

        assertEquals(testDraft, draft)
        val request = recordedRequests.single()
        assertTrue(request.url.encodedPath.endsWith("/travel/ai/trips/preview"))
        assertEquals("Bearer token", request.headers[HttpHeaders.Authorization])
        assertEquals(
            mapOf(
                "destination" to "Kyoto",
                "country" to "Japonya",
                "startDate" to "2027-02-28",
                "endDate" to "2027-03-01",
                "category" to "ADVENTURE",
                "budgetAmount" to "60000",
                "currency" to "EUR",
                "companions" to "COUPLE",
                "transportation" to "TRAIN",
                "accommodation" to "BOUTIQUE",
                "notes" to "Az yürüyelim.",
            ),
            request.jsonBody().mapValues { it.value.jsonPrimitive.content },
        )
    }

    @Test
    fun generateTrip_waitsLongerThanANormalRequest() = runTest {
        generation.generateTrip(testRequest)

        val timeout = recordedRequests.single().getCapabilityOrNull(HttpTimeoutCapability)
        assertEquals(130_000L, timeout?.requestTimeoutMillis)
        assertEquals(130_000L, timeout?.socketTimeoutMillis)
    }

    @Test
    fun generateTrip_tellsTheDailyLimitFromTheAiQuota() = runTest {
        respondTo = { respondError(HttpStatusCode.TooManyRequests, code = "TRIP_PLAN_DAILY_LIMIT_REACHED") }
        assertIs<TripPlanLimitReachedException>(generation.generateTrip(testRequest).exceptionOrNull())

        respondTo = { respondError(HttpStatusCode.TooManyRequests) }
        assertIs<AiQuotaExceededException>(generation.generateTrip(testRequest).exceptionOrNull())
    }

    @Test
    fun generateTrip_failsInsteadOfReturningOtherContent() = runTest {
        respondTo = { respondError(HttpStatusCode.ServiceUnavailable) }
        assertIs<ApiException>(generation.generateTrip(testRequest).exceptionOrNull())

        respondTo = { respondJson("""{"data":{"result":{"summary":"Yarım"},"remainingPlans":1}}""") }
        assertTrue(generation.generateTrip(testRequest).isFailure)
    }

    @Test
    fun saveTrip_sendsThePlanAndItsWholeProgram_withoutAnyWeather() = runTest {
        respondTo = { respondJson("""{"data":${tripJson()}}""", HttpStatusCode.Created) }

        assertEquals("trip-1", travel.saveTrip(testDraft).getOrThrow())

        val body = recordedRequests.single().jsonBody()
        assertEquals("Kyoto Seyahati", body.getValue("title").jsonPrimitive.content)
        assertEquals("2027-02-28", body.getValue("startDate").jsonPrimitive.content)
        assertEquals("2027-03-01", body.getValue("endDate").jsonPrimitive.content)
        assertEquals(Json.parseToJsonElement(AI_PLAN), body.getValue("aiPlan"))
        assertEquals(
            listOf(
                Triple("2027-02-28", "MORNING", "Sabah 1"),
                Triple("2027-02-28", "AFTERNOON", "Öğle 1"),
                Triple("2027-02-28", "EVENING", "Akşam 1"),
                Triple("2027-03-01", "MORNING", "Sabah 2"),
                Triple("2027-03-01", "AFTERNOON", "Öğle 2"),
                Triple("2027-03-01", "EVENING", "Akşam 2"),
            ),
            body.getValue("itinerary").jsonArray.map { entry ->
                val fields = entry.jsonObject.mapValues { it.value.jsonPrimitive.content }
                Triple(fields["date"], fields["period"], fields["text"])
            },
        )
        assertFalse("weatherTemperatureCelsius" in body)
        assertFalse("windSpeedKmh" in body)
    }

    @Test
    fun savedTrip_showsItsPlanAgain() = runTest {
        respondTo = { request ->
            if (request.url.encodedPath.endsWith("/itinerary")) {
                respondJson(
                    """{"data":[${item(0, "Sabah 1", "MORNING")},${item(1, "Akşam 1", "EVENING")}]}""",
                )
            } else {
                respondJson("""{"data":${tripJson(aiPlan = AI_PLAN)}}""")
            }
        }

        val detail = travel.getTripDetail("trip-1").getOrThrow()

        assertTrue(detail.trip.hasAiPlan)
        assertEquals(testDraft.summary, detail.aiSummary)
        assertEquals(testDraft.budget, detail.budget)
        assertEquals(testDraft.packingCategories, detail.packingCategories)
        assertEquals(
            listOf(DayPeriod.MORNING to "Sabah 1", DayPeriod.EVENING to "Akşam 1"),
            detail.itinerary.single().activities.map { it.period to it.description },
        )
    }

    @Test
    fun tripWithoutAPlan_hasNoInventedContent() = runTest {
        respondTo = { request ->
            if (request.url.encodedPath.endsWith("/itinerary")) {
                respondJson("""{"data":[]}""")
            } else {
                // A trip saved by an older app version, with its invented forecast.
                respondJson("""{"data":${tripJson(extra = """"weatherTemperatureCelsius":22,"windSpeedKmh":10,""")}}""")
            }
        }

        val detail = travel.getTripDetail("trip-1").getOrThrow()

        assertFalse(detail.trip.hasAiPlan)
        assertNull(detail.aiSummary)
        assertNull(detail.budget)
        assertNull(detail.accommodation)
        assertNull(detail.flight)
        assertTrue(detail.itinerary.isEmpty() && detail.packingCategories.isEmpty())
    }

    @Test
    fun aPlannedTrip_readsAsOngoingThenCompleted_asItsDatesPass() = runTest {
        respondTo = { request ->
            val isItinerary = request.url.encodedPath.endsWith("/itinerary")
            respondJson(if (isItinerary) """{"data":[]}""" else """{"data":${tripJson(start = "2026-12-21", end = "2026-12-23")}}""")
        }
        suspend fun tripOn(day: Int) = travel.run {
            today = LocalDate(2026, 12, day)
            getTripDetail("trip-1").getOrThrow().trip
        }

        assertEquals(TripStatus.PLANNED to 1, tripOn(20).let { it.status to it.daysUntilStart })
        assertEquals(TripStatus.ONGOING to 0, tripOn(21).let { it.status to it.daysUntilStart })
        assertEquals(TripStatus.ONGOING to null, tripOn(23).let { it.status to it.daysUntilStart })
        assertEquals(TripStatus.COMPLETED to null, tripOn(24).let { it.status to it.daysUntilStart })
    }

    @Test
    fun travelList_movesPassedTripsToThePast_andKeepsCancelledOnesCancelled() = runTest {
        respondTo = { request ->
            if (request.url.encodedPath.endsWith("/dashboard")) {
                respondJson(
                    """{"data":{"upcomingTrips":[
                    ${tripJson(id = "older", start = "2026-11-01", end = "2026-11-05")},
                    ${tripJson(id = "newer", start = "2026-12-10", end = "2026-12-19")},
                    ${tripJson(id = "now", start = "2026-12-18", end = "2026-12-20")},
                    ${tripJson(id = "next", start = "2027-01-05", end = "2027-01-09")}
                    ],"activeTrips":[],"completedTrips":[
                    ${tripJson(id = "early", start = "2027-02-01", end = "2027-02-02", status = "COMPLETED")}
                    ],"tripCount":6}}""",
                )
            } else {
                val cancelled = tripJson(id = "cancelled", start = "2026-10-01", end = "2026-10-03", status = "CANCELLED")
                respondJson("""{"data":[$cancelled],"meta":{"nextCursor":null,"limit":100,"hasMore":false}}""")
            }
        }

        val list = travel.getTravelList().getOrThrow()

        assertEquals(
            listOf("now" to TripStatus.ONGOING, "next" to TripStatus.PLANNED),
            list.upcomingTrips.map { it.id to it.status },
        )
        assertEquals(
            listOf(
                "early" to TripStatus.COMPLETED,
                "newer" to TripStatus.COMPLETED,
                "older" to TripStatus.COMPLETED,
                "cancelled" to TripStatus.CANCELLED,
            ),
            list.pastTrips.map { it.id to it.status },
        )
        // The ongoing trip is listed, but it isn't upcoming any more.
        assertEquals(1, list.statistics.upcomingTripCount)
    }

    @Test
    fun tripDetail_knowsTheTasksLinkedToItsItinerary() = runTest {
        respondTo = { request ->
            if (request.url.encodedPath.endsWith("/itinerary")) {
                val linked = item(0, "Uçuş", "MORNING").replace(""""type":"ACTIVITY"""", """"type":"ACTIVITY","taskId":"task-1"""")
                respondJson("""{"data":[$linked,${item(1, "Yürüyüş", "EVENING")}]}""")
            } else {
                respondJson("""{"data":${tripJson()}}""")
            }
        }

        assertEquals(listOf("task-1"), travel.getTripDetail("trip-1").getOrThrow().linkedTaskIds)
    }

    @Test
    fun tripDetail_hasWhatTheEditFormNeeds() = runTest {
        respondTo = { request ->
            val isItinerary = request.url.encodedPath.endsWith("/itinerary")
            respondJson(if (isItinerary) """{"data":[]}""" else """{"data":${tripJson()}}""")
        }

        val detail = travel.getTripDetail("trip-1").getOrThrow()

        assertEquals("t", detail.title)
        assertEquals(LocalDate(2099, 2, 28) to LocalDate(2099, 3, 1), detail.startDate to detail.endDate)
    }

    @Test
    fun updateTrip_sendsOnlyTheChanges_andThePhotoOfANewCity() = runTest {
        respondTo = { respondJson("""{"data":${tripJson()}}""") }

        travel.updateTrip("trip-1", UpdateTripRequest(title = "Yeni", endDate = LocalDate(2099, 3, 4))).getOrThrow()
        travel.updateTrip("trip-1", UpdateTripRequest(destination = "Paris", removeItineraryOutsideDates = true)).getOrThrow()

        assertTrue(recordedRequests.all { it.method == HttpMethod.Patch && it.url.encodedPath.endsWith("/travel/trips/trip-1") })
        val (first, second) = recordedRequests.map { it.jsonBody() }
        assertEquals(Json.parseToJsonElement("""{"title":"Yeni","endDate":"2099-03-04"}"""), first)
        assertEquals(setOf("destination", "coverImageUrl", "removeItineraryOutsideDates"), second.keys)
        assertEquals("true", second.getValue("removeItineraryOutsideDates").jsonPrimitive.content)
        assertTrue("photo-1502602898657" in second.getValue("coverImageUrl").jsonPrimitive.content)
    }

    @Test
    fun updateTrip_tellsAProgramThatDoesNotFitFromAMissingTrip() = runTest {
        val request = UpdateTripRequest(endDate = LocalDate(2099, 2, 28))

        respondTo = { respondError(HttpStatusCode.Conflict, code = "TRIP_ITINERARY_OUTSIDE_DATES") }
        assertIs<TripProgramOutsideDatesException>(travel.updateTrip("trip-1", request).exceptionOrNull())

        respondTo = { respondError(HttpStatusCode.NotFound) }
        assertIs<TripNotFoundException>(travel.updateTrip("trip-1", request).exceptionOrNull())
    }

    @Test
    fun deleteTrip_succeedsOnAnEmptyAnswer() = runTest {
        respondTo = { respond("", HttpStatusCode.NoContent) }

        travel.deleteTrip("trip-1").getOrThrow()

        val request = recordedRequests.single()
        assertEquals(HttpMethod.Delete, request.method)
        assertTrue(request.url.encodedPath.endsWith("/travel/trips/trip-1"))
    }

    @Test
    fun visitedCountries_countOnlyPastTripsThatWereNotCancelled() = runTest {
        respondTo = { request ->
            if (request.url.encodedPath.endsWith("/dashboard")) {
                respondJson(
                    """{"data":{"upcomingTrips":[${tripJson()}],"activeTrips":[],"completedTrips":[
                    ${tripJson(id = "2", country = "Fransa", start = "2020-01-01", end = "2020-01-03", status = "COMPLETED")},
                    ${tripJson(id = "3", country = "fransa", start = "2021-01-01", end = "2021-01-03", status = "COMPLETED")}
                    ],"tripCount":4}}""",
                )
            } else {
                val cancelled = tripJson(id = "4", country = "Peru", start = "2020-01-01", end = "2020-01-03", status = "CANCELLED")
                respondJson("""{"data":[$cancelled],"meta":{"nextCursor":null,"limit":100,"hasMore":false}}""")
            }
        }

        assertEquals(1, travel.getTravelList().getOrThrow().statistics.countriesVisitedCount)
    }

    private fun HttpRequestData.jsonBody(): JsonObject =
        Json.parseToJsonElement((body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject

    private fun MockRequestHandleScope.respondJson(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun MockRequestHandleScope.respondError(status: HttpStatusCode, code: String? = null): HttpResponseData {
        val codeField = code?.let { """"code":"$it",""" }.orEmpty()
        return respondJson("""{"statusCode":${status.value},"error":"ERROR",$codeField"message":"x"}""", status)
    }

    private fun item(order: Int, title: String, period: String) =
        """{"id":"i$order","tripId":"trip-1","title":"$title","date":"2027-02-28","dayPeriod":"$period",
        "orderIndex":$order,"type":"ACTIVITY","createdAt":"x","updatedAt":"x"}"""

    private fun tripJson(
        id: String = "trip-1",
        country: String = "Japonya",
        start: String = "2099-02-28",
        end: String = "2099-03-01",
        status: String = "PLANNED",
        aiPlan: String = "null",
        extra: String = "",
    ) = """{"id":"$id","title":"t","destination":"Kyoto","country":"$country","startDate":"$start","endDate":"$end",
        "status":"$status","category":"RELAX",$extra"aiPlan":$aiPlan,"createdAt":"x","updatedAt":"x"}"""

    private companion object {
        const val BUDGET = """{"currency":"EUR","total":60000,"accommodation":24000,"transportation":18000,
            "food":9000,"activities":6000,"miscellaneous":3000,"note":"Bütçen yeterli."}"""
        const val PACKING = """[{"category":"Belgeler","items":["Pasaport"]}]"""
        const val AI_PLAN =
            """{"summary":"Sakin bir Kyoto planı.","tips":["Nakit al."],"budget":$BUDGET,"packing":$PACKING}"""
        const val PREVIEW_RESPONSE = """{"data":{"provider":"gemini","model":"m","latencyMs":1,"remainingPlans":2,
            "result":{"summary":"Sakin bir Kyoto planı.","tips":["Nakit al."],"budget":$BUDGET,"packing":$PACKING,"days":[
            {"day":1,"date":"2027-02-28","morning":"Sabah 1","afternoon":"Öğle 1","evening":"Akşam 1"},
            {"day":2,"date":"2027-03-01","morning":"Sabah 2","afternoon":"Öğle 2","evening":"Akşam 2"}]}}}"""
    }
}
