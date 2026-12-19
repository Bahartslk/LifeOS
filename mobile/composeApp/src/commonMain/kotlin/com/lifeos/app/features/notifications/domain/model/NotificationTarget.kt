package com.lifeos.app.features.notifications.domain.model

/**
 * Where tapping a push notification takes the user. Built from the push's
 * `data` (see `backend/src/modules/notifications/reminders/reminder-messages.ts`):
 * `TASK_REMINDER` carries `taskId`, `DAILY_SUMMARY` carries `date`.
 */
sealed interface NotificationTarget {
    /** A task or meeting reminder: its Task Detail, with Planner beneath it. */
    data class Task(val taskId: String) : NotificationTarget

    /** A task reminder without a task id: the Planner. */
    data object Planner : NotificationTarget

    /** The 08:00 morning summary: the Daily Brief (AI Assistant tab). */
    data object DailyBrief : NotificationTarget

    companion object {
        const val KEY_TYPE = "type"
        const val KEY_TASK_ID = "taskId"
        const val TYPE_TASK_REMINDER = "TASK_REMINDER"
        const val TYPE_DAILY_SUMMARY = "DAILY_SUMMARY"

        /** `null` for anything that isn't one of the app's own pushes, so an unknown tap just opens the app. */
        fun fromData(data: Map<String, String?>): NotificationTarget? = when (data[KEY_TYPE]) {
            TYPE_TASK_REMINDER -> data[KEY_TASK_ID]?.takeIf { it.isNotBlank() }?.let(::Task) ?: Planner
            TYPE_DAILY_SUMMARY -> DailyBrief
            else -> null
        }
    }
}
