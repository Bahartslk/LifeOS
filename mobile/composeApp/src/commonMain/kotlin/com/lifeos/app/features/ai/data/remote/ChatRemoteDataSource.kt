package com.lifeos.app.features.ai.data.remote

import com.lifeos.app.core.network.ApiConfig
import com.lifeos.app.core.network.dataOrThrow
import com.lifeos.app.features.ai.data.dto.ChatRequestDto
import com.lifeos.app.features.ai.data.dto.ChatResponseDto
import com.lifeos.app.features.ai.data.dto.ChatUsageDto
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Calls the backend's stateless `POST /api/v1/ai/chat` with the shared
 * authenticated client. Like the Daily Brief, the AI call gets a longer
 * timeout than a normal request, since the backend may retry and fall back
 * between Gemini models before answering.
 *
 * `suggestions=true` tells the backend that this app can show a suggested
 * task, and `taskActions=true` a change to an existing one; app versions
 * before those cards never send them and never hear of a card.
 */
class ChatRemoteDataSource(private val httpClient: HttpClient) {

    suspend fun sendMessage(request: ChatRequestDto): ChatResponseDto =
        httpClient.post("${ApiConfig.BASE_URL}/ai/chat") {
            parameter("suggestions", true)
            parameter("taskActions", true)
            contentType(ContentType.Application.Json)
            setBody(request)
            timeout { requestTimeoutMillis = AI_REQUEST_TIMEOUT_MILLIS }
        }.dataOrThrow()

    /** Today's remaining messages; uses none of them up. */
    suspend fun getUsage(): ChatUsageDto = httpClient.get("${ApiConfig.BASE_URL}/ai/chat/usage").dataOrThrow()

    private companion object {
        const val AI_REQUEST_TIMEOUT_MILLIS: Long = 60_000
    }
}
