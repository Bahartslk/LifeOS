package com.lifeos.app.features.travel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.core.date.AppDateParser
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest
import com.lifeos.app.features.travel.domain.model.TripPlanLimitReachedException
import com.lifeos.app.features.travel.domain.usecase.GenerateTripUseCase
import com.lifeos.app.features.travel.domain.usecase.SaveTripUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * The AI trip planner: checks the form, asks the backend for a plan
 * ([GenerateTripUseCase]) and saves the accepted draft ([SaveTripUseCase]).
 *
 * Every generated plan costs one of the user's daily plans, so the form is
 * checked here first and taps during a running call are ignored. A failed
 * call shows an error and keeps the form, and a failed regeneration also
 * keeps the earlier plan. No text is ever made up to replace a missing plan.
 */
class CreateTripViewModel(
    private val generateTrip: GenerateTripUseCase,
    private val saveTrip: SaveTripUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateTripUiState())
    val uiState: StateFlow<CreateTripUiState> = _uiState.asStateFlow()

    private val _actions = Channel<CreateTripAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    fun onEvent(event: CreateTripEvent) {
        when (event) {
            CreateTripEvent.BackClicked -> sendAction(CreateTripAction.NavigateBack)
            is CreateTripEvent.CountryChanged -> update {
                it.copy(destinationCountry = event.value.take(TripGenerationRequest.MAX_PLACE_LENGTH))
            }
            is CreateTripEvent.CityChanged -> update {
                it.copy(destinationCity = event.value.take(TripGenerationRequest.MAX_PLACE_LENGTH))
            }
            is CreateTripEvent.StartDateChanged -> update { it.copy(startDate = event.value) }
            is CreateTripEvent.EndDateChanged -> update { it.copy(endDate = event.value) }
            is CreateTripEvent.StyleSelected -> update { it.copy(travelStyle = event.style) }
            is CreateTripEvent.BudgetAmountChanged -> update { it.copy(budgetAmountText = event.value) }
            is CreateTripEvent.CurrencySelected -> update { it.copy(currency = event.currency) }
            is CreateTripEvent.CompanionsSelected -> update { it.copy(companions = event.companions) }
            is CreateTripEvent.TransportationSelected -> update { it.copy(transportation = event.transportation) }
            is CreateTripEvent.AccommodationPreferenceSelected -> {
                update { it.copy(accommodationPreference = event.preference) }
            }
            is CreateTripEvent.NotesChanged -> update {
                it.copy(additionalNotes = event.value.take(TripGenerationRequest.MAX_NOTES_LENGTH))
            }
            CreateTripEvent.GenerateClicked -> generateDraft()
            CreateTripEvent.RegenerateClicked -> generateDraft()
            CreateTripEvent.EditClicked -> update { it.copy(generatedDraft = null, generationError = null) }
            CreateTripEvent.SaveClicked -> saveDraft()
            is CreateTripEvent.DayExpandToggled -> toggleDayExpanded(event.dayNumber)
            is CreateTripEvent.PackingItemToggled -> togglePackingItem(event.itemId)
        }
    }

    private fun generateDraft() {
        val state = _uiState.value
        if (state.isGenerating || state.isSaving) return

        val request = when (val form = state.validate()) {
            is FormResult.Invalid -> {
                sendAction(CreateTripAction.ShowMessage(form.message))
                return
            }
            is FormResult.Valid -> form.request
        }

        update { it.copy(isGenerating = true, generationError = null) }
        viewModelScope.launch {
            generateTrip(request)
                .onSuccess { draft ->
                    update {
                        it.copy(
                            isGenerating = false,
                            generatedDraft = draft,
                            remainingPlans = draft.remainingPlans,
                            expandedDayNumbers = emptySet(),
                        )
                    }
                }
                .onFailure { error -> onGenerationFailed(error) }
        }
    }

    private fun onGenerationFailed(error: Throwable) = update {
        when (error) {
            is TripPlanLimitReachedException -> it.copy(isGenerating = false, remainingPlans = 0)
            is AiQuotaExceededException -> {
                it.copy(isGenerating = false, generationError = TravelStrings.CREATE_AI_QUOTA_MESSAGE)
            }
            else -> it.copy(isGenerating = false, generationError = TravelStrings.CREATE_GENERATION_ERROR_MESSAGE)
        }
    }

    private fun saveDraft() {
        val state = _uiState.value
        val draft = state.generatedDraft ?: return
        if (state.isSaving || state.isGenerating) return

        update { it.copy(isSaving = true) }
        viewModelScope.launch {
            saveTrip(draft)
                .onSuccess { savedTripId ->
                    update { it.copy(isSaving = false) }
                    sendAction(CreateTripAction.NavigateToTripDetail(savedTripId))
                }
                .onFailure {
                    update { it.copy(isSaving = false) }
                    sendAction(CreateTripAction.ShowMessage(TravelStrings.CREATE_SAVE_ERROR_MESSAGE))
                }
        }
    }

    private fun toggleDayExpanded(dayNumber: Int) {
        val current = _uiState.value.expandedDayNumbers
        val updated = if (dayNumber in current) current - dayNumber else current + dayNumber
        update { it.copy(expandedDayNumbers = updated) }
    }

    private fun togglePackingItem(itemId: String) {
        val draft = _uiState.value.generatedDraft ?: return
        val updatedCategories = draft.packingCategories.map { category ->
            category.copy(
                items = category.items.map { item ->
                    if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
                },
            )
        }
        update { it.copy(generatedDraft = draft.copy(packingCategories = updatedCategories)) }
    }

    private fun update(transform: (CreateTripUiState) -> CreateTripUiState) {
        _uiState.value = transform(_uiState.value)
    }

    private fun sendAction(action: CreateTripAction) {
        viewModelScope.launch { _actions.send(action) }
    }
}

private sealed interface FormResult {
    data class Valid(val request: TripGenerationRequest) : FormResult
    data class Invalid(val message: String) : FormResult
}

/** The form as a request, or the first thing the user has to fix. */
private fun CreateTripUiState.validate(): FormResult {
    val city = destinationCity.trim()
    val country = destinationCountry.trim()
    if (city.isEmpty() || country.isEmpty()) {
        return FormResult.Invalid(TravelStrings.CREATE_DESTINATION_REQUIRED_MESSAGE)
    }
    val start = AppDateParser.parseNumericDate(startDate)
    val end = AppDateParser.parseNumericDate(endDate)
    if (start == null || end == null) return FormResult.Invalid(TravelStrings.CREATE_DATES_INVALID_MESSAGE)
    if (end < start) return FormResult.Invalid(TravelStrings.CREATE_DATE_ORDER_MESSAGE)
    val budget = parseBudget(budgetAmountText)
        ?: return FormResult.Invalid(TravelStrings.CREATE_BUDGET_INVALID_MESSAGE)

    val request = TripGenerationRequest(
        destinationCity = city,
        destinationCountry = country,
        startDate = start,
        endDate = end,
        travelStyle = travelStyle,
        budgetAmount = budget,
        currency = currency,
        companions = companions,
        transportation = transportation,
        accommodationPreference = accommodationPreference,
        additionalNotes = additionalNotes.trim(),
    )
    if (request.dayCount > TripGenerationRequest.MAX_DAYS) {
        return FormResult.Invalid(TravelStrings.CREATE_TOO_LONG_MESSAGE)
    }
    return FormResult.Valid(request)
}

/** "15000" or "15.000" (Turkish thousands separators); anything else, or out of range, is `null`. */
private fun parseBudget(text: String): Int? {
    val trimmed = text.trim()
    if (!BUDGET_PATTERN.matches(trimmed)) return null
    return trimmed.replace(".", "").toIntOrNull()?.takeIf { it in 1..TripGenerationRequest.MAX_BUDGET }
}

private val BUDGET_PATTERN = Regex("""\d+|\d{1,3}(\.\d{3})+""")
