package com.lifeos.app.features.travel.presentation

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.travel.domain.model.TripDetail

/**
 * [relatedTasks] are the Planner tasks linked to this trip's itinerary
 * ([TripDetail.linkedTaskIds]), loaded after [detail]. It stays empty, and its
 * section hidden, when nothing is linked or Planner can't be reached.
 */
data class TravelDetailUiState(
    val isLoading: Boolean = true,
    val detail: TripDetail? = null,
    val errorMessage: String? = null,
    val isNotFound: Boolean = false,
    val expandedDayNumbers: Set<Int> = emptySet(),
    val relatedTasks: List<Task> = emptyList(),
    val isDeleteConfirmationVisible: Boolean = false,
    val isDeleting: Boolean = false,
)

sealed interface TravelDetailEvent {
    data object BackClicked : TravelDetailEvent
    data object RetryClicked : TravelDetailEvent
    data class DayExpandToggled(val dayNumber: Int) : TravelDetailEvent
    data class PackingItemToggled(val itemId: String) : TravelDetailEvent
    data class TaskClicked(val taskId: String) : TravelDetailEvent
    data object EditClicked : TravelDetailEvent
    data object DeleteClicked : TravelDetailEvent
    data object DeleteConfirmed : TravelDetailEvent
    data object DeleteDismissed : TravelDetailEvent

    /** Dispatched on `ON_RESUME`, so an edit shows up on return. */
    data object ScreenResumed : TravelDetailEvent
}

sealed interface TravelDetailAction {
    data object NavigateBack : TravelDetailAction
    data class NavigateToTaskDetail(val taskId: String) : TravelDetailAction
    data class NavigateToEdit(val tripId: String) : TravelDetailAction
    data class ShowMessage(val message: String) : TravelDetailAction
}
