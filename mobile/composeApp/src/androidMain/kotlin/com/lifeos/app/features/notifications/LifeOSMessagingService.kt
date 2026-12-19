package com.lifeos.app.features.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.lifeos.app.features.notifications.domain.usecase.RegisterPushDeviceUseCase
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Firebase's entry point. A new token is registered with the backend (only
 * while someone is signed in; the repository checks). A push arriving
 * while the app is in the foreground is shown by [ForegroundNotifications];
 * in the background Android shows it without calling this.
 * Never logs the token or the message.
 */
class LifeOSMessagingService : FirebaseMessagingService(), KoinComponent {

    private val registerPushDevice: RegisterPushDeviceUseCase by inject()

    override fun onNewToken(token: String) {
        registerPushDevice()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        ForegroundNotifications.show(
            context = this,
            title = notification.title,
            body = notification.body,
            channelId = notification.channelId,
            data = message.data,
        )
    }
}
