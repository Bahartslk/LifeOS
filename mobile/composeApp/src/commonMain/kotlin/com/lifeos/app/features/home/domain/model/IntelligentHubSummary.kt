package com.lifeos.app.features.home.domain.model

/**
 * The "Intelligent Hub" hero card's content (home.png), per
 * docs/07-functional-requirements.md#home-dashboard (FR-HOME-03, an
 * daily highlight). The rows are computed from the user's own tasks and
 * trips, not written by AI.
 *
 * [highlights] is an ordered list, not fixed named fields — a user
 * with no trip or no unfinished task gets fewer rows.
 */
data class IntelligentHubSummary(
    val highlights: List<HubHighlight>,
)

data class HubHighlight(
    val type: HubHighlightType,
    val message: String,
)

enum class HubHighlightType {
    TRIP,
    TASK,
}
