package com.lifeos.app.features.planner.domain.usecase

import com.lifeos.app.features.planner.domain.repository.PlannerRepository

/** Marks a task as completed. Unlike [ToggleTaskCompletionUseCase], doing it twice never reopens the task. */
class CompleteTaskUseCase(private val plannerRepository: PlannerRepository) {
    suspend operator fun invoke(taskId: String): Result<Unit> = plannerRepository.completeTask(taskId)
}
