package com.lifeos.app.features.profile.domain.model

/**
 * The push notification kinds the backend actually sends, and whether the
 * user wants each (`notificationPreferences` in `GET /users/me`). A key the
 * backend never stored counts as on, like the backend's own scheduler.
 * `tripReminders` and `aiInsights` are stored too, but nothing sends them
 * yet, so the app doesn't offer them.
 */
data class NotificationPreferences(
    val taskReminders: Boolean = true,
    val dailySummary: Boolean = true,
)

/** One toggleable kind; [key] is its name in `notificationPreferences`. */
enum class NotificationPreferenceType(val key: String) {
    TASK_REMINDERS("taskReminders"),
    DAILY_SUMMARY("dailySummary"),
}
