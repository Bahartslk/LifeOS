package com.lifeos.app.features.travel.data.dto

import kotlinx.serialization.Serializable

/** `POST /travel/ai/trips/preview`'s request body (backend's `TripPlanRequestDto`). */
@Serializable
data class TripPlanRequestDto(
    val destination: String,
    val country: String,
    val startDate: String,
    val endDate: String,
    val category: String,
    val budgetAmount: Int,
    val currency: String,
    val companions: String,
    val transportation: String,
    val accommodation: String,
    val notes: String,
)

/** The parts of the preview response the app uses; provider, model and usage are ignored. */
@Serializable
data class TripPlanResponseDto(
    val result: TripPlanDto,
    val remainingPlans: Int,
)

@Serializable
data class TripPlanDto(
    val summary: String,
    val days: List<TripPlanDayDto>,
    val tips: List<String>,
    val budget: TripBudgetPlanDto,
    val packing: List<TripPackingCategoryDto>,
)

@Serializable
data class TripPlanDayDto(
    val day: Int,
    val date: String,
    val morning: String,
    val afternoon: String,
    val evening: String,
)

/** A saved trip's AI plan without its program, which is stored as itinerary items (backend's `TripAiPlanDto`). */
@Serializable
data class TripAiPlanDto(
    val summary: String,
    val tips: List<String>,
    val budget: TripBudgetPlanDto,
    val packing: List<TripPackingCategoryDto>,
)

@Serializable
data class TripBudgetPlanDto(
    val currency: String,
    val total: Int,
    val accommodation: Int,
    val transportation: Int,
    val food: Int,
    val activities: Int,
    val miscellaneous: Int,
    val note: String? = null,
)

@Serializable
data class TripPackingCategoryDto(
    val category: String,
    val items: List<String>,
)

/** One program suggestion saved together with a new trip. */
@Serializable
data class TripItineraryEntryDto(
    val date: String,
    val period: String,
    val text: String,
)
