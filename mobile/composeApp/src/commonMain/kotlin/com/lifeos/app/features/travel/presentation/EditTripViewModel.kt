package com.lifeos.app.features.travel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.date.AppDateParser
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import com.lifeos.app.features.travel.domain.model.TripProgramOutsideDatesException
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.domain.usecase.GetTripDetailUseCase
import com.lifeos.app.features.travel.domain.usecase.UpdateTripUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * Edits a saved trip's name, place and dates. The form is filled from the
 * trip and only the changed fields are sent; nothing changed means no
 * request. The AI is never asked again.
 *
 * The backend moves the program with the start date. When its last days would
 * not fit the new dates it saves nothing, and the user decides here whether
 * those days may be deleted.
 */
class EditTripViewModel(
    private val tripId: String,
    private val getTripDetail: GetTripDetailUseCase,
    private val updateTrip: UpdateTripUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditTripUiState())
    val uiState: StateFlow<EditTripUiState> = _uiState.asStateFlow()

    private val _actions = Channel<EditTripAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    /** The trip as loaded; changes are measured against it, and nothing can be saved before it. */
    private var original: TripDetail? = null

    init {
        load()
    }

    fun onEvent(event: EditTripEvent) {
        when (event) {
            EditTripEvent.BackClicked -> sendAction(EditTripAction.NavigateBack)
            EditTripEvent.RetryLoadClicked -> load()
            is EditTripEvent.NameChanged -> update { it.copy(name = event.value.take(MAX_NAME_LENGTH)) }
            is EditTripEvent.CountryChanged -> update {
                it.copy(country = event.value.take(TripGenerationRequest.MAX_PLACE_LENGTH))
            }
            is EditTripEvent.CityChanged -> update {
                it.copy(city = event.value.take(TripGenerationRequest.MAX_PLACE_LENGTH))
            }
            is EditTripEvent.StartDateChanged -> update { it.copy(startDate = event.value) }
            is EditTripEvent.EndDateChanged -> update { it.copy(endDate = event.value) }
            EditTripEvent.SaveClicked -> save(removeDaysOutsideDates = false)
            EditTripEvent.ShorteningConfirmed -> save(removeDaysOutsideDates = true)
            EditTripEvent.ShorteningDismissed -> update { it.copy(shortenedDayCount = null) }
        }
    }

    private fun load() {
        update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            getTripDetail(tripId)
                .onSuccess { detail ->
                    original = detail
                    _uiState.value = detail.toFormState()
                }
                .onFailure {
                    update { it.copy(isLoading = false, loadError = TravelStrings.EDIT_LOAD_ERROR_MESSAGE) }
                }
        }
    }

    private fun save(removeDaysOutsideDates: Boolean) {
        val trip = original
        if (trip == null || _uiState.value.isSaving) return
        update { it.copy(shortenedDayCount = null) }

        val form = when (val result = _uiState.value.validate()) {
            is EditFormResult.Invalid -> {
                sendAction(EditTripAction.ShowMessage(result.message))
                return
            }
            is EditFormResult.Valid -> result
        }
        val changes = form.changesTo(trip)
        if (changes == UpdateTripRequest()) {
            sendAction(EditTripAction.NavigateBack)
            return
        }

        update { it.copy(isSaving = true) }
        viewModelScope.launch {
            updateTrip(tripId, changes.copy(removeItineraryOutsideDates = removeDaysOutsideDates))
                .onSuccess {
                    update { it.copy(isSaving = false) }
                    sendAction(EditTripAction.NavigateBack)
                }
                .onFailure { throwable ->
                    if (throwable is TripProgramOutsideDatesException) {
                        val dayCount = form.startDate.daysUntil(form.endDate) + 1
                        update { it.copy(isSaving = false, shortenedDayCount = dayCount) }
                    } else {
                        update { it.copy(isSaving = false) }
                        sendAction(EditTripAction.ShowMessage(TravelStrings.EDIT_SAVE_ERROR_MESSAGE))
                    }
                }
        }
    }

    private fun update(transform: (EditTripUiState) -> EditTripUiState) {
        _uiState.value = transform(_uiState.value)
    }

    private fun sendAction(action: EditTripAction) {
        viewModelScope.launch { _actions.send(action) }
    }

    private companion object {
        /** The backend's limit for a trip's title. */
        const val MAX_NAME_LENGTH = 200
    }
}

private sealed interface EditFormResult {
    data class Valid(
        val name: String,
        val country: String,
        val city: String,
        val startDate: LocalDate,
        val endDate: LocalDate,
    ) : EditFormResult

    data class Invalid(val message: String) : EditFormResult
}

/** The form's values, or the first thing the user has to fix. */
private fun EditTripUiState.validate(): EditFormResult {
    if (name.isBlank()) return EditFormResult.Invalid(TravelStrings.EDIT_NAME_REQUIRED_MESSAGE)
    if (country.isBlank() || city.isBlank()) {
        return EditFormResult.Invalid(TravelStrings.CREATE_DESTINATION_REQUIRED_MESSAGE)
    }
    val start = AppDateParser.parseNumericDate(startDate)
    val end = AppDateParser.parseNumericDate(endDate)
    if (start == null || end == null) return EditFormResult.Invalid(TravelStrings.CREATE_DATES_INVALID_MESSAGE)
    if (end < start) return EditFormResult.Invalid(TravelStrings.CREATE_DATE_ORDER_MESSAGE)
    return EditFormResult.Valid(name.trim(), country.trim(), city.trim(), start, end)
}

/** Only what differs from the saved [trip]. */
private fun EditFormResult.Valid.changesTo(trip: TripDetail) = UpdateTripRequest(
    title = name.takeIf { it != trip.title },
    destination = city.takeIf { it != trip.trip.destinationCity },
    country = country.takeIf { it != trip.trip.destinationCountry },
    startDate = startDate.takeIf { it != trip.startDate },
    endDate = endDate.takeIf { it != trip.endDate },
)

private fun TripDetail.toFormState(): EditTripUiState = EditTripUiState(
    isLoading = false,
    name = title,
    country = trip.destinationCountry,
    city = trip.destinationCity,
    startDate = AppDateFormatter.toNumericLabel(startDate),
    endDate = AppDateFormatter.toNumericLabel(endDate),
    hasProgram = itinerary.isNotEmpty(),
    hasAiPlan = trip.hasAiPlan,
)
