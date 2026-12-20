package com.lifeos.app.features.travel.data.dto

import kotlinx.serialization.Serializable

/** `POST /travel/trips`'s request body: the fields of the backend's `CreateTripDto` the app sends. */
@Serializable
data class CreateTripRequestDto(
    val title: String,
    val destination: String,
    val country: String,
    val startDate: String,
    val endDate: String,
    val category: String,
    val coverImageUrl: String? = null,
    val aiPlan: TripAiPlanDto,
    val itinerary: List<TripItineraryEntryDto>,
)
