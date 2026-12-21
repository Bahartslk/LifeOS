package com.lifeos.app.features.planner.domain.model

/** What Task Search looks for. A null filter means "any"; all of them combine. */
data class TaskSearchFilter(
    val query: String = "",
    val status: TaskStatusFilter? = null,
    val category: TaskCategory? = null,
    val priority: TaskPriority? = null,
) {
    val hasFilters: Boolean get() = status != null || category != null || priority != null

    /** Nothing to look for yet. */
    val isEmpty: Boolean get() = query.isBlank() && !hasFilters
}

/** [PENDING] is every unfinished task, so it includes the [OVERDUE] ones (unfinished and due before today). */
enum class TaskStatusFilter { PENDING, COMPLETED, OVERDUE }
