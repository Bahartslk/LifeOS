package com.lifeos.app.features.planner.domain.usecase

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskChanges
import com.lifeos.app.features.planner.domain.repository.PlannerRepository

class UpdateTaskUseCase(private val plannerRepository: PlannerRepository) {
    suspend operator fun invoke(taskId: String, changes: TaskChanges): Result<Task> =
        plannerRepository.updateTask(taskId, changes)
}
