package com.lifeos.app.features.travel.domain.model

/** The text parts of a trip's AI plan: a short summary and practical tips. */
data class AiTripSummary(
    val highlightMessage: String,
    val travelTips: List<String> = emptyList(),
)
