package com.lifeos.app.features.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/**
 * The Android notification channels. The ids must match what the backend
 * sends as `channel_id` (`REMINDERS_CHANNEL`/`DAILY_SUMMARY_CHANNEL` in
 * `backend/src/modules/notifications/reminders/reminder-messages.ts`).
 * Created at every app start; Android ignores a channel that already
 * exists, so a user's own changes to it are kept.
 */
object NotificationChannels {
    const val REMINDERS = "reminders"
    const val DAILY_SUMMARY = "daily_summary"

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(REMINDERS, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Görev ve toplantı hatırlatmaların"
                },
                NotificationChannel(DAILY_SUMMARY, "Günün özeti", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Her sabah 08:00'de günün görevleri"
                },
            ),
        )
    }
}
