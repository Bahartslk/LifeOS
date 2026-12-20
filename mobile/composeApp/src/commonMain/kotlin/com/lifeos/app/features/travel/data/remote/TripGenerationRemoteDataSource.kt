package com.lifeos.app.features.travel.data.remote

import com.lifeos.app.core.network.ApiConfig
import com.lifeos.app.core.network.dataOrThrow
import com.lifeos.app.features.travel.data.dto.TripPlanRequestDto
import com.lifeos.app.features.travel.data.dto.TripPlanResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Calls `POST /travel/ai/trips/preview` with the shared authenticated
 * client. The server answers only once the whole plan is written, so both
 * the request timeout and the socket timeout (how long the connection may
 * stay silent) are raised.
 */
class TripGenerationRemoteDataSource(private val httpClient: HttpClient) {

    suspend fun generatePlan(request: TripPlanRequestDto): TripPlanResponseDto =
        httpClient.post("${ApiConfig.BASE_URL}/travel/ai/trips/preview") {
            contentType(ContentType.Application.Json)
            setBody(request)
            timeout {
                requestTimeoutMillis = PLAN_TIMEOUT_MILLIS
                socketTimeoutMillis = PLAN_TIMEOUT_MILLIS
            }
        }.dataOrThrow()

    private companion object {
        /** Above the backend's own limit: 40 s for each of its three AI models. */
        const val PLAN_TIMEOUT_MILLIS: Long = 130_000
    }
}
