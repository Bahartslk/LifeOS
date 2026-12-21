package com.lifeos.app.features.travel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.travel.domain.usecase.GetTravelListUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * [TravelEvent.TripClicked] navigates to the real Travel Detail screen, and
 * [TravelEvent.CreateTripClicked] now navigates to the real Create Travel
 * (AI) screen.
 *
 * [TravelEvent.ScreenResumed] is dispatched by `TravelRoute`'s
 * `DisposableEffect` on `ON_RESUME` — the exact same mechanism
 * [com.lifeos.app.features.planner.presentation.PlannerViewModel] already
 * uses: this ViewModel persists across navigation (it's tied to the Travel
 * tab's back-stack entry, not to Create Travel/Trip Detail), so without
 * this, saving a new trip and navigating back here would keep showing the
 * list as it was before that trip existed until the process restarted.
 */
class TravelViewModel(
    private val getTravelList: GetTravelListUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TravelUiState())
    val uiState: StateFlow<TravelUiState> = _uiState.asStateFlow()

    private val _actions = Channel<TravelAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    init {
        loadTravelList()
    }

    fun onEvent(event: TravelEvent) {
        when (event) {
            TravelEvent.ScreenResumed -> loadTravelList(showLoading = false)
            TravelEvent.RetryClicked -> loadTravelList()
            is TravelEvent.TripClicked -> sendAction(TravelAction.NavigateToTripDetail(event.tripId))
            TravelEvent.CreateTripClicked -> sendAction(TravelAction.NavigateToCreateTravel)
        }
    }

    private fun loadTravelList(showLoading: Boolean = true) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = showLoading, errorMessage = null)
            getTravelList()
                .onSuccess { data ->
                    _uiState.value = _uiState.value.copy(isLoading = false, data = data)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = TravelStrings.LOAD_ERROR_MESSAGE,
                    )
                }
        }
    }

    private fun sendAction(action: TravelAction) {
        viewModelScope.launch { _actions.send(action) }
    }
}
