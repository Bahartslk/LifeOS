package com.lifeos.app.features.notifications.domain.repository

import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import kotlinx.coroutines.flow.StateFlow

/**
 * The notification the user tapped, waiting for the signed-in app shell to
 * open it. In memory only, so it survives a screen rotation but never
 * outlives the process, and each target is handed out once.
 */
interface PendingNotificationTargetRepository {
    val target: StateFlow<NotificationTarget?>

    fun offer(target: NotificationTarget)

    /** Returns the pending target and forgets it, atomically: two callers never both get it. */
    fun consume(): NotificationTarget?

    fun clear()
}
