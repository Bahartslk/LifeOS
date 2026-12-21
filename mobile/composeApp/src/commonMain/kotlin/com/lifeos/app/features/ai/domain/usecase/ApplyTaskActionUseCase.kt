package com.lifeos.app.features.ai.domain.usecase

import com.lifeos.app.features.ai.domain.model.TaskAction
import com.lifeos.app.features.planner.domain.model.TaskChanges
import com.lifeos.app.features.planner.domain.model.isPast
import com.lifeos.app.features.planner.domain.model.isReminderPast
import com.lifeos.app.features.planner.domain.usecase.CompleteTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone

/**
 * Applies a change the assistant prepared, through Planner's own use cases
 * and only when the user approved it. A move sends just the new date or time,
 * so everything else about the task stays as it is.
 */
class ApplyTaskActionUseCase(
    private val updateTask: UpdateTaskUseCase,
    private val completeTask: CompleteTaskUseCase,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {
    suspend operator fun invoke(action: TaskAction): Result<Unit> = when (action) {
        is TaskAction.Reschedule ->
            updateTask(action.taskId, TaskChanges(dueDate = action.newDate, dueTime = action.newTime)).map { }
        is TaskAction.Complete -> completeTask(action.taskId)
    }

    /** The new time or its reminder has already passed, so the user should confirm first. */
    fun isPast(action: TaskAction): Boolean = action is TaskAction.Reschedule &&
        (
            action.updated.isPast(clock.now(), timeZone()) ||
                action.updated.isReminderPast(action.reminderMinutesBefore, clock.now(), timeZone())
            )
}
