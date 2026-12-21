package com.lifeos.app.features.planner.domain.usecase

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.repository.PlannerRepository

class SearchTasksUseCase(private val plannerRepository: PlannerRepository) {
    suspend operator fun invoke(filter: TaskSearchFilter): Result<List<Task>> = plannerRepository.searchTasks(filter)
}
