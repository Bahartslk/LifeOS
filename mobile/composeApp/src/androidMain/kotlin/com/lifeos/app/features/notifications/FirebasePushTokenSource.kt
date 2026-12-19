package com.lifeos.app.features.notifications

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.lifeos.app.features.notifications.domain.model.PushPlatform
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * The Firebase Cloud Messaging token. Firebase starts itself only when the
 * build had `google-services.json` (the Gradle plugin turns it into
 * resources); without it [isAvailable] is false and nothing here touches
 * Firebase, so such a build runs normally with push off. Never logs the token.
 */
class FirebasePushTokenSource(private val context: Context) : PushTokenSource {

    override val platform: PushPlatform = PushPlatform.ANDROID

    override val isAvailable: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    override suspend fun currentToken(): String? {
        if (!isAvailable) return null
        return withTimeoutOrNull(TOKEN_TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    continuation.resume(if (task.isSuccessful) task.result else null)
                }
            }
        }
    }

    private companion object {
        const val TOKEN_TIMEOUT_MILLIS = 15_000L
    }
}
