package com.lifeos.app.features.notifications.domain.usecase

import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import com.lifeos.app.features.notifications.domain.repository.PendingNotificationTargetRepository

/** Called by the platform entry point when the user taps a notification; the app shell opens it once signed in. */
class OpenNotificationUseCase(private val pendingTargets: PendingNotificationTargetRepository) {
    operator fun invoke(data: Map<String, String?>) {
        NotificationTarget.fromData(data)?.let(pendingTargets::offer)
    }
}
