package com.lifeos.app.features.notifications.data.repository

import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import com.lifeos.app.features.notifications.domain.repository.PendingNotificationTargetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** A Koin `single`, so the Android activity that receives the tap and the Compose shell that opens it share it. */
class InMemoryPendingNotificationTargetRepository : PendingNotificationTargetRepository {

    private val pending = MutableStateFlow<NotificationTarget?>(null)

    override val target: StateFlow<NotificationTarget?> = pending.asStateFlow()

    override fun offer(target: NotificationTarget) {
        pending.value = target
    }

    override fun consume(): NotificationTarget? = pending.getAndUpdate { null }

    override fun clear() {
        pending.value = null
    }
}
