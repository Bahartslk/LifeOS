package com.lifeos.app.features.travel.domain.model

import kotlinx.datetime.LocalDate

/**
 * The Travel Detail aggregate, per docs/07-functional-requirements.md#travel
 * (trip itinerary and detail). Deliberately wraps the existing [Trip]
 * rather than duplicating its fields — the Hero Section's destination
 * name, country, dates, countdown, and AI badge all come straight from
 * [trip], per this task's "Reuse Trip wherever possible" rule. Everything
 * here is detail-specific information [Trip] has no reason to carry for
 * every list-row use (list rows never show a flight number or a packing
 * checklist).
 *
 * Everything the trip may not have is nullable or an empty list, and Travel
 * Detail leaves out its section: [aiSummary], [budget] and
 * [packingCategories] exist only for a trip saved with an AI plan, [flight]
 * and [accommodation] only when the user really has one.
 */
data class TripDetail(
    val trip: Trip,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val aiSummary: AiTripSummary?,
    val itinerary: List<ItineraryDay>,
    val flight: FlightInfo?,
    val accommodation: AccommodationInfo?,
    val budget: BudgetSummary?,
    val packingCategories: List<PackingCategory>,
    /** The Planner tasks created for this trip's itinerary items; empty when none is linked. */
    val linkedTaskIds: List<String> = emptyList(),
)
