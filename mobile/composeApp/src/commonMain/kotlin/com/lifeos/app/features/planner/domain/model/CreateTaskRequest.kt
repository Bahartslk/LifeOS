package com.lifeos.app.features.planner.domain.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes

/**
 * The raw, user-editable fields "Create Task" collects — deliberately not a
 * second Task-like model (`CreateTaskModel`/`TaskFormModel`): [Task]'s
 * system-assigned fields ([Task.id], [Task.status], [Task.source],
 * [Task.createdAt]) don't exist yet while the form is being filled in, so
 * [com.lifeos.app.features.planner.data.datasource.FakePlannerDataSource.createTask]
 * assigns them once this request reaches it — the same
 * request-in/full-domain-object-out shape [com.lifeos.app.features.travel.domain.model.TripGenerationRequest]
 * already established for Travel's own creation flow.
 *
 * [notes] seeds [com.lifeos.app.features.planner.domain.model.TaskDetail.notes]
 * for this task specifically — Task Detail's own notes *editing* still never
 * persists past the session (see
 * [com.lifeos.app.features.planner.presentation.TaskDetailUiState]'s KDoc);
 * this is a one-time initial value, not a change to that rule.
 */
data class CreateTaskRequest(
    val title: String,
    val description: String?,
    val dueDate: TaskDueDate,
    val priority: TaskPriority,
    val category: TaskCategory,
    val tags: List<String>,
    val notes: String?,
    val type: TaskType = TaskType.TASK,
    val durationMinutes: Int? = null,
    val location: String? = null,
    /** Null = no reminder. The backend also gives a new meeting 10 minutes when this is left out; the form always sends its choice. */
    val reminderMinutesBefore: Int? = null,
)

/** True when the task has a reminder whose moment (start minus the lead) is already past at [now]. */
fun CreateTaskRequest.isReminderPast(now: Instant, timeZone: TimeZone): Boolean {
    val time = dueDate.time ?: return false
    val leadMinutes = reminderMinutesBefore ?: return false
    return LocalDateTime(dueDate.date, time).toInstant(timeZone) - leadMinutes.minutes < now
}

/** True when the task's own time has passed at [now]; without a time, when its whole day has. */
fun CreateTaskRequest.isDuePast(now: Instant, timeZone: TimeZone): Boolean {
    val time = dueDate.time ?: return dueDate.date < now.toLocalDateTime(timeZone).date
    return LocalDateTime(dueDate.date, time).toInstant(timeZone) < now
}
