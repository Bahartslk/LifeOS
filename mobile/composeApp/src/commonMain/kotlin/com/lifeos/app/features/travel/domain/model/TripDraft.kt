package com.lifeos.app.features.travel.domain.model

/**
 * A plan the AI generated for [request] that isn't saved yet. Day `n` of
 * [itinerary] is the trip's `n`th day, so its date follows from
 * [TripGenerationRequest.startDate].
 */
data class TripDraft(
    val request: TripGenerationRequest,
    val summary: AiTripSummary,
    val itinerary: List<ItineraryDay>,
    val budget: BudgetSummary,
    val packingCategories: List<PackingCategory>,
    /** Plans the user can still generate today. */
    val remainingPlans: Int,
)
