package com.lifeos.app.features.travel.presentation

import com.lifeos.app.features.travel.domain.model.TravelListData

data class TravelUiState(
    val isLoading: Boolean = true,
    val data: TravelListData? = null,
    val errorMessage: String? = null,
)

sealed interface TravelEvent {
    /** Dispatched by `TravelRoute`'s `DisposableEffect` on `ON_RESUME` — see [TravelViewModel]'s KDoc. */
    data object ScreenResumed : TravelEvent
    data object RetryClicked : TravelEvent
    data class TripClicked(val tripId: String) : TravelEvent
    data object CreateTripClicked : TravelEvent
}

sealed interface TravelAction {
    data class NavigateToTripDetail(val tripId: String) : TravelAction
    data object NavigateToCreateTravel : TravelAction
}
