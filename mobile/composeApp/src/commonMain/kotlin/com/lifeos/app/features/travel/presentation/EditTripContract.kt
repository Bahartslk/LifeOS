package com.lifeos.app.features.travel.presentation

/**
 * Edit Trip's form. Dates are "GG.AA.YYYY" text, as in the AI planner's form.
 * [shortenedDayCount] is set while the user is asked whether the program may
 * lose the days that don't fit the new dates; it is the trip's new length.
 */
data class EditTripUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val name: String = "",
    val country: String = "",
    val city: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val hasProgram: Boolean = false,
    val hasAiPlan: Boolean = false,
    val isSaving: Boolean = false,
    val shortenedDayCount: Int? = null,
)

sealed interface EditTripEvent {
    data object BackClicked : EditTripEvent
    data object RetryLoadClicked : EditTripEvent
    data class NameChanged(val value: String) : EditTripEvent
    data class CountryChanged(val value: String) : EditTripEvent
    data class CityChanged(val value: String) : EditTripEvent
    data class StartDateChanged(val value: String) : EditTripEvent
    data class EndDateChanged(val value: String) : EditTripEvent
    data object SaveClicked : EditTripEvent
    data object ShorteningConfirmed : EditTripEvent
    data object ShorteningDismissed : EditTripEvent
}

sealed interface EditTripAction {
    data object NavigateBack : EditTripAction
    data class ShowMessage(val message: String) : EditTripAction
}
