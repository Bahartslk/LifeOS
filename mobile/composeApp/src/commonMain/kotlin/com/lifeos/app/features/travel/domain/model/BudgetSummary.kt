package com.lifeos.app.features.travel.domain.model

/**
 * How the AI plan suggests splitting the budget the user entered. These are
 * shares of [total], not prices or spending: the app tracks neither. The
 * five parts add up to [total] (the backend guarantees it).
 */
data class BudgetSummary(
    val currency: TripCurrency,
    val total: Int,
    val accommodation: Int,
    val transportation: Int,
    val food: Int,
    val activities: Int,
    val miscellaneous: Int,
    val note: String? = null,
)

/** The currencies the trip planner accepts; the names match the backend's codes. */
enum class TripCurrency(val symbol: String) {
    TRY("₺"),
    USD("$"),
    EUR("€"),
    GBP("£"),
}
