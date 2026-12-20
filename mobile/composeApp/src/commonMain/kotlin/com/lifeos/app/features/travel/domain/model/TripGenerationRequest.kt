package com.lifeos.app.features.travel.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * The user's input to "Create Travel (AI)" (create-travel.png's underlying
 * intent, expressed here as a structured form rather than free text — see
 * this feature's "Deviations from Stitch" note). Framework-agnostic: no
 * dependency on any particular AI provider's request shape, so it can be
 * mapped to a real LLM prompt later without this type changing.
 */
data class TripGenerationRequest(
    val destinationCity: String,
    val destinationCountry: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val travelStyle: TravelStyle,
    val budgetAmount: Int,
    val currency: TripCurrency,
    val companions: TravelCompanions,
    val transportation: TransportationType,
    val accommodationPreference: AccommodationPreference,
    val additionalNotes: String,
) {
    /** The trip's length, first and last day included. */
    val dayCount: Int get() = startDate.daysUntil(endDate) + 1

    /** The backend's limits for one plan; the form checks them before spending one of the day's plans. */
    companion object {
        const val MAX_DAYS = 14
        const val MAX_BUDGET = 100_000_000
        const val MAX_PLACE_LENGTH = 100
        const val MAX_NOTES_LENGTH = 500
    }
}

enum class TravelStyle {
    RELAX,
    ADVENTURE,
    LUXURY,
    FAMILY,
    BUSINESS,
}

enum class TravelCompanions {
    SOLO,
    COUPLE,
    FAMILY,
    FRIENDS,
}

enum class TransportationType {
    FLIGHT,
    TRAIN,
    CAR,
    ANY,
}

enum class AccommodationPreference {
    HOTEL,
    RESORT,
    BOUTIQUE,
    HOSTEL,
}
