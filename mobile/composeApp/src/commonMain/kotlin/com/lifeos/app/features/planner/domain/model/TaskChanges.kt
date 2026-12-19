package com.lifeos.app.features.planner.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** A new value for a field that can also be cleared: `Change(null)` clears it. */
data class Change<out T>(val value: T?)

/**
 * What an edit changes on an existing [Task], for `PATCH /planner/tasks/:id`.
 * A `null` property means "unchanged" and is never sent.
 *
 * [title], [dueDate] and [dueTime] are plain values on purpose: they can be
 * changed but never cleared (the backend cannot turn a timed task back into
 * an all-day one). Only the fields that may be emptied use [Change].
 */
data class TaskChanges(
    val title: String? = null,
    val description: Change<String>? = null,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val type: TaskType? = null,
    val durationMinutes: Change<Int>? = null,
    val location: Change<String>? = null,
    val reminderMinutesBefore: Change<Int>? = null,
    val priority: TaskPriority? = null,
    val category: TaskCategory? = null,
) {
    val isEmpty: Boolean get() = this == NONE

    /** Whether the reminder's moment can move: the date, the time or the reminder itself changes. */
    val affectsReminder: Boolean get() = dueDate != null || dueTime != null || reminderMinutesBefore != null

    companion object {
        private val NONE = TaskChanges()

        /**
         * Compares the form's result ([edited], built exactly as for creating)
         * with the task it was filled from. Text is compared trimmed, so an
         * untouched field never counts as changed. [CreateTaskRequest.tags] and
         * [CreateTaskRequest.notes] have no backend columns and are ignored.
         */
        fun between(original: Task, edited: CreateTaskRequest): TaskChanges = TaskChanges(
            title = edited.title.trim().takeIf { it != original.title.trim() },
            description = changeOf(original.description.normalized(), edited.description.normalized()),
            dueDate = edited.dueDate.date.takeIf { it != original.dueDate.date },
            // Never null: a time can be changed, not removed.
            dueTime = edited.dueDate.time?.takeIf { it != original.dueDate.time },
            type = edited.type.takeIf { it != original.type },
            durationMinutes = changeOf(original.durationMinutes, edited.durationMinutes),
            location = changeOf(original.location.normalized(), edited.location.normalized()),
            reminderMinutesBefore = changeOf(original.reminderMinutesBefore, edited.reminderMinutesBefore),
            priority = edited.priority.takeIf { it != original.priority },
            category = edited.category.takeIf { it != original.category },
        )

        private fun <T> changeOf(original: T?, edited: T?): Change<T>? =
            if (original == edited) null else Change(edited)

        private fun String?.normalized(): String? = this?.trim()?.ifBlank { null }
    }
}
