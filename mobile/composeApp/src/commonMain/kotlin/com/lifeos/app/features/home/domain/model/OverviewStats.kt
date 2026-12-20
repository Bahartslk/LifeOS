package com.lifeos.app.features.home.domain.model

/**
 * The "Overview" section's two tiles, both about today's tasks: how many are
 * done, and the same as a percentage. No week-over-week figure: the backend
 * keeps no completion history to compute one from.
 */
data class OverviewStats(
    val completedTaskCount: Int,
    val totalTaskCount: Int,
    val completionPercent: Int,
)
