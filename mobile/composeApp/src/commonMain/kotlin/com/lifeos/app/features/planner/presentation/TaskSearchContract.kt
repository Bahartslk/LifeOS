package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.model.TaskStatusFilter

/**
 * [results] is null until the first search answers, and again when there is
 * nothing to look for. While [isLoading] they are still the previous search's.
 */
data class TaskSearchUiState(
    val filter: TaskSearchFilter = TaskSearchFilter(),
    val isLoading: Boolean = false,
    val results: List<Task>? = null,
    val errorMessage: String? = null,
)

sealed interface TaskSearchEvent {
    data class QueryChanged(val query: String) : TaskSearchEvent
    data class StatusSelected(val status: TaskStatusFilter?) : TaskSearchEvent
    data class CategorySelected(val category: TaskCategory?) : TaskSearchEvent
    data class PrioritySelected(val priority: TaskPriority?) : TaskSearchEvent

    /** Resets the three filters and keeps the text. */
    data object FiltersCleared : TaskSearchEvent
    data object RetryClicked : TaskSearchEvent

    /** Back from a task, which may have been changed or deleted. */
    data object ScreenResumed : TaskSearchEvent
}
