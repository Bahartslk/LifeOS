package com.lifeos.app.features.notifications.data.remote

import com.lifeos.app.core.network.ApiConfig
import com.lifeos.app.core.network.dataOrThrow
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable

@Serializable
data class RegisterDeviceRequestDto(val token: String, val platform: String)

@Serializable
data class UnregisterDeviceRequestDto(val token: String)

@Serializable
data class DeviceResponseDto(val success: Boolean)

/**
 * `/api/v1/notifications/devices`. Registering needs the signed-in user, so
 * it uses the shared authenticated client; unregistering needs no access
 * token (it runs after the session is cleared), so it uses the
 * unauthenticated one and never triggers a token refresh.
 */
class NotificationsRemoteDataSource(
    private val authenticatedClient: HttpClient,
    private val unauthenticatedClient: HttpClient,
) {
    suspend fun registerDevice(request: RegisterDeviceRequestDto): DeviceResponseDto =
        authenticatedClient.put(ENDPOINT) {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.dataOrThrow()

    suspend fun unregisterDevice(request: UnregisterDeviceRequestDto): DeviceResponseDto =
        unauthenticatedClient.delete(ENDPOINT) {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.dataOrThrow()

    private companion object {
        val ENDPOINT = "${ApiConfig.BASE_URL}/notifications/devices"
    }
}
