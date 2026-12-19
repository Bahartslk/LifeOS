package com.lifeos.app.features.notifications

import android.content.Intent
import com.lifeos.app.features.notifications.domain.model.NotificationTarget

/**
 * A tapped notification reaches [com.lifeos.app.MainActivity] with the
 * push's `data` as intent extras: put there by Android itself for a push
 * shown while the app was in the background or closed, or by
 * [ForegroundNotifications] for one shown while it was open.
 */
object NotificationIntents {

    private val KEYS = listOf(NotificationTarget.KEY_TYPE, NotificationTarget.KEY_TASK_ID)

    /** The push data in [intent], or `null` when it isn't a notification tap. */
    fun data(intent: Intent): Map<String, String?>? {
        val extras = intent.extras ?: return null
        if (extras.getString(NotificationTarget.KEY_TYPE) == null) return null
        return KEYS.associateWith { extras.getString(it) }
    }

    /** Removes the push data, so the same intent can never open the target twice. */
    fun strip(intent: Intent) {
        KEYS.forEach(intent::removeExtra)
    }
}
