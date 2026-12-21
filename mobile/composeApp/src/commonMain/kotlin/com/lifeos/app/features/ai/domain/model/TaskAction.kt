package com.lifeos.app.features.ai.domain.model

import com.lifeos.app.features.planner.domain.model.TaskDueDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * A change to an existing task that the assistant prepared in the chat.
 * Nothing happens to the task until the user approves it.
 */
sealed interface TaskAction {
    val taskId: String
    val title: String

    /** The task's date and time as they are now. */
    val current: TaskDueDate

    /** Moves the task. [newDate] or [newTime] is null when that part stays as it is; never both. */
    data class Reschedule(
        override val taskId: String,
        override val title: String,
        override val current: TaskDueDate,
        val newDate: LocalDate?,
        val newTime: LocalTime?,
        /** The task's own reminder; it moves along with the new time. */
        val reminderMinutesBefore: Int?,
    ) : TaskAction {
        val updated: TaskDueDate get() = TaskDueDate(date = newDate ?: current.date, time = newTime ?: current.time)
    }

    data class Complete(
        override val taskId: String,
        override val title: String,
        override val current: TaskDueDate,
    ) : TaskAction
}
