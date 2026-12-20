package com.lifeos.app.features.planner.domain.model

/**
 * The Task Detail screen's aggregate. It wraps [Task] so that anything only
 * this screen needs can be added here without growing every list row. Today
 * the backend stores nothing beyond the task itself.
 */
data class TaskDetail(
    val task: Task,
)
