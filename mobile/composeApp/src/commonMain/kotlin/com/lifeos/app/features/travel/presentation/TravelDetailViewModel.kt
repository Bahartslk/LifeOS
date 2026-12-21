package com.lifeos.app.features.travel.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.travel.domain.model.TripNotFoundException
import com.lifeos.app.features.travel.domain.usecase.DeleteTripUseCase
import com.lifeos.app.features.travel.domain.usecase.GetTripDetailUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Travel Detail's own ViewModel, alongside [TravelViewModel] in the same
 * feature module — extending `features/travel/` rather than a new module,
 * per this task's scope. [tripId] is supplied at creation time (via Koin's
 * parameter injection in `di/TravelModule.kt`), the same way a `NavHost`
 * hands a route argument to whichever screen owns it.
 *
 * The trip's tasks come from Planner's own [GetTaskDetailUseCase], one per
 * linked id: the two features are composed here, at the ViewModel layer, so
 * [com.lifeos.app.features.travel.domain.repository.TravelRepository] never
 * depends on Planner's repository.
 */
class TravelDetailViewModel(
    private val tripId: String,
    private val getTripDetail: GetTripDetailUseCase,
    private val getTaskDetail: GetTaskDetailUseCase,
    private val deleteTrip: DeleteTripUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TravelDetailUiState())
    val uiState: StateFlow<TravelDetailUiState> = _uiState.asStateFlow()

    private val _actions = Channel<TravelDetailAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    /** Set when Edit Trip was opened; only then is the trip loaded again on return. */
    private var refreshOnResume = false

    init {
        loadDetail()
    }

    fun onEvent(event: TravelDetailEvent) {
        when (event) {
            TravelDetailEvent.BackClicked -> sendAction(TravelDetailAction.NavigateBack)
            TravelDetailEvent.RetryClicked -> loadDetail()
            is TravelDetailEvent.DayExpandToggled -> toggleDayExpanded(event.dayNumber)
            is TravelDetailEvent.PackingItemToggled -> togglePackingItem(event.itemId)
            is TravelDetailEvent.TaskClicked -> sendAction(TravelDetailAction.NavigateToTaskDetail(event.taskId))
            TravelDetailEvent.EditClicked -> {
                refreshOnResume = true
                sendAction(TravelDetailAction.NavigateToEdit(tripId))
            }
            TravelDetailEvent.DeleteClicked -> setDeleteConfirmationVisible(true)
            TravelDetailEvent.DeleteDismissed -> setDeleteConfirmationVisible(false)
            TravelDetailEvent.DeleteConfirmed -> confirmDelete()
            TravelDetailEvent.ScreenResumed -> if (refreshOnResume) {
                refreshOnResume = false
                refreshDetail()
            }
        }
    }

    private fun setDeleteConfirmationVisible(isVisible: Boolean) {
        _uiState.value = _uiState.value.copy(isDeleteConfirmationVisible = isVisible)
    }

    /** Success only navigates back: the trip's disappearance from the list, reloaded on resume, is the confirmation. */
    private fun confirmDelete() {
        if (_uiState.value.isDeleting) return
        _uiState.value = _uiState.value.copy(isDeleteConfirmationVisible = false, isDeleting = true)
        viewModelScope.launch {
            deleteTrip(tripId)
                .onSuccess { sendAction(TravelDetailAction.NavigateBack) }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(isDeleting = false)
                    // Already gone (deleted on another device): back to the list as well.
                    sendAction(
                        if (throwable is TripNotFoundException) {
                            TravelDetailAction.NavigateBack
                        } else {
                            TravelDetailAction.ShowMessage(TravelStrings.DELETE_ERROR_MESSAGE)
                        },
                    )
                }
        }
    }

    /**
     * Loads the trip again without a skeleton; a failed refresh leaves the
     * screen as it was. An edit never changes the packing list, so the ticks
     * the user made on it are kept.
     */
    private fun refreshDetail() {
        viewModelScope.launch {
            getTripDetail(tripId).onSuccess { detail ->
                val packingCategories = _uiState.value.detail?.packingCategories ?: detail.packingCategories
                _uiState.value = _uiState.value.copy(detail = detail.copy(packingCategories = packingCategories))
                val tasks = loadTasks(detail.linkedTaskIds)
                _uiState.value = _uiState.value.copy(relatedTasks = tasks)
            }
        }
    }

    private fun toggleDayExpanded(dayNumber: Int) {
        val current = _uiState.value.expandedDayNumbers
        val updated = if (dayNumber in current) current - dayNumber else current + dayNumber
        _uiState.value = _uiState.value.copy(expandedDayNumbers = updated)
    }

    /**
     * Flips one packing item's checked state. Purely an in-memory UI-state
     * transform (no repository call) per this sprint's scope — see this
     * feature's technical-debt note on persisting packing progress.
     */
    private fun togglePackingItem(itemId: String) {
        val detail = _uiState.value.detail ?: return
        val updatedCategories = detail.packingCategories.map { category ->
            category.copy(
                items = category.items.map { item ->
                    if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
                },
            )
        }
        _uiState.value = _uiState.value.copy(detail = detail.copy(packingCategories = updatedCategories))
    }

    /**
     * Shows the trip as soon as it is loaded, then adds its tasks. The tasks
     * are a supplementary section: one that was deleted meanwhile, or can't be
     * loaded, is left out and the rest of the screen stays usable.
     */
    private fun loadDetail() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, isNotFound = false)
            getTripDetail(tripId)
                .onSuccess { detail ->
                    _uiState.value = _uiState.value.copy(isLoading = false, detail = detail)
                    val tasks = loadTasks(detail.linkedTaskIds)
                    _uiState.value = _uiState.value.copy(relatedTasks = tasks)
                }
                .onFailure { throwable ->
                    _uiState.value = if (throwable is TripNotFoundException) {
                        _uiState.value.copy(isLoading = false, isNotFound = true)
                    } else {
                        _uiState.value.copy(isLoading = false, errorMessage = TravelStrings.DETAIL_LOAD_ERROR_MESSAGE)
                    }
                }
        }
    }

    private suspend fun loadTasks(taskIds: List<String>): List<Task> = coroutineScope {
        taskIds.map { id -> async { getTaskDetail(id).getOrNull()?.task } }
            .awaitAll()
            .filterNotNull()
            .sortedWith(compareBy({ it.dueDate.date }, { it.dueDate.time }))
    }

    private fun sendAction(action: TravelDetailAction) {
        viewModelScope.launch { _actions.send(action) }
    }
}
