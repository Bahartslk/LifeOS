package com.lifeos.app.features.notifications.domain.repository

import com.lifeos.app.features.notifications.domain.model.PushPlatform

/**
 * This device's push token, from the platform's push service. Android reads
 * Firebase Cloud Messaging; iOS has no implementation yet (it would need
 * APNs), so [isAvailable] is false there, as it is on an Android build made
 * without `google-services.json`. Implementations never log the token.
 */
interface PushTokenSource {
    val platform: PushPlatform

    val isAvailable: Boolean

    /** The current token, or `null` when push is unavailable or the token can't be read right now. */
    suspend fun currentToken(): String?
}
