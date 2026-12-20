package com.lifeos.app.features.ai.domain.usecase

import com.lifeos.app.features.planner.domain.model.CreateTaskRequest
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.isDuePast
import com.lifeos.app.features.planner.domain.model.isReminderPast
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone

/**
 * Saves the task the assistant prepared in the chat, through Planner's own
 * [CreateTaskUseCase] and only when the user approved it. What the chat
 * doesn't ask for gets the Create Task form's own defaults:
 * [TaskPriority.MEDIUM] and [TaskCategory.PERSONAL].
 */
class AddSuggestedTaskUseCase(
    private val createTask: CreateTaskUseCase,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {
    suspend operator fun invoke(draft: TaskDraft): Result<Task> = createTask(draft.toRequest())

    /** The task's time or its reminder has already passed, so the user should confirm first. */
    fun isPast(draft: TaskDraft): Boolean {
        val request = draft.toRequest()
        return request.isDuePast(clock.now(), timeZone()) || request.isReminderPast(clock.now(), timeZone())
    }

    private fun TaskDraft.toRequest() = CreateTaskRequest(
        title = title,
        description = null,
        dueDate = TaskDueDate(date = date, time = time),
        priority = TaskPriority.MEDIUM,
        category = TaskCategory.PERSONAL,
        tags = emptyList(),
        notes = null,
        type = type,
        reminderMinutesBefore = reminderMinutesBefore,
    )
}
