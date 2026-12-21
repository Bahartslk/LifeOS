package com.lifeos.app.features.weeklyreport.data.repository

import com.lifeos.app.core.network.AuthTokenProvider
import com.lifeos.app.core.network.HttpClientFactory
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.weeklyreport.data.remote.WeeklyReportRemoteDataSource
import com.lifeos.app.features.weeklyreport.domain.model.CategoryCount
import com.lifeos.app.features.weeklyreport.domain.model.DayCount
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyCommentLimitReachedException
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeeklyReportRepositoryImplTest {

    private val requests = mutableListOf<HttpRequestData>()
    private var responseBody = ""
    private var responseStatus = HttpStatusCode.OK

    private val repository = WeeklyReportRepositoryImpl(
        WeeklyReportRemoteDataSource(
            HttpClientFactory.create(
                engine = MockEngine { request ->
                    requests += request
                    respond(responseBody, responseStatus, headersOf(HttpHeaders.ContentType, "application/json"))
                },
                tokenProvider = object : AuthTokenProvider {
                    override suspend fun currentAccessToken(): String = "token"
                    override suspend fun refreshAccessToken(): String? = null
                },
            ),
        ),
    )

    @Test
    fun getReport_mapsTheNumbers() = runTest {
        responseBody = """{"data":{"days":[{"date":"2026-12-20","completedCount":0},{"date":"2026-12-21","completedCount":2}],
            "completedCount":2,"completedDifference":-1,"dueCount":3,"dueCompletedCount":1,"dueOverdueCount":1,
            "categories":[{"category":"HEALTH","completedCount":2}],"canComment":true}}"""

        val report = repository.getReport().getOrThrow()

        assertEquals(
            WeeklyReport(
                days = listOf(DayCount(LocalDate(2026, 12, 20), 0), DayCount(LocalDate(2026, 12, 21), 2)),
                completedCount = 2,
                completedDifference = -1,
                dueCount = 3,
                dueCompletedCount = 1,
                dueOverdueCount = 1,
                categories = listOf(CategoryCount(TaskCategory.HEALTH, 2)),
                canComment = true,
            ),
            report,
        )
        assertEquals("GET", requests.single().method.value)
        assertTrue(requests.single().url.encodedPath.endsWith("api/v1/reports/weekly"))
    }

    @Test
    fun getComment_postsAndMaps_andIsNullWithoutEnoughData() = runTest {
        responseBody = """{"data":{"comment":"Güzel.","suggestion":"Devam et.","remainingComments":2}}"""
        assertEquals(WeeklyComment("Güzel.", "Devam et.", 2), repository.getComment().getOrThrow())
        assertEquals("POST", requests.single().method.value)
        assertTrue(requests.single().url.encodedPath.endsWith("api/v1/reports/weekly/comment"))

        responseBody = """{"data":{"comment":null,"suggestion":null,"remainingComments":3}}"""
        assertNull(repository.getComment().getOrThrow())
    }

    @Test
    fun getComment_tellsTheTwoKindsOf429Apart() = runTest {
        responseStatus = HttpStatusCode.TooManyRequests
        responseBody =
            """{"statusCode":429,"error":"TOO_MANY_REQUESTS","code":"WEEKLY_COMMENT_DAILY_LIMIT_REACHED","message":"x"}"""
        assertIs<WeeklyCommentLimitReachedException>(repository.getComment().exceptionOrNull())

        responseBody = """{"statusCode":429,"error":"TOO_MANY_REQUESTS","message":"x"}"""
        assertIs<AiQuotaExceededException>(repository.getComment().exceptionOrNull())
    }
}
