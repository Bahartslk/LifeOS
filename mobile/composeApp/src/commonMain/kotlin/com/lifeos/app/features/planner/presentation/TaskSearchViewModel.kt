package com.lifeos.app.features.planner.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.usecase.SearchTasksUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Task Search. Typing waits for a pause before asking the backend, a filter
 * asks at once. There is only ever one search: a new one cancels the one
 * before it, so a late answer can't replace a newer one.
 */
class TaskSearchViewModel(private val searchTasks: SearchTasksUseCase) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskSearchUiState())
    val uiState: StateFlow<TaskSearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun onEvent(event: TaskSearchEvent) {
        val filter = _uiState.value.filter
        when (event) {
            is TaskSearchEvent.QueryChanged -> onQueryChanged(event.query.take(MAX_QUERY_LENGTH))
            is TaskSearchEvent.StatusSelected -> applyFilter(filter.copy(status = event.status))
            is TaskSearchEvent.CategorySelected -> applyFilter(filter.copy(category = event.category))
            is TaskSearchEvent.PrioritySelected -> applyFilter(filter.copy(priority = event.priority))
            TaskSearchEvent.FiltersCleared -> applyFilter(TaskSearchFilter(query = filter.query))
            TaskSearchEvent.RetryClicked -> search()
            TaskSearchEvent.ScreenResumed -> refresh()
        }
    }

    private fun onQueryChanged(query: String) {
        val previous = _uiState.value.filter
        val filter = previous.copy(query = query)
        _uiState.update { it.copy(filter = filter) }
        // Only spaces around the text changed: the same search.
        if (query.trim() == previous.query.trim()) return
        search(delayMillis = TYPING_PAUSE_MILLIS)
    }

    private fun applyFilter(filter: TaskSearchFilter) {
        if (filter == _uiState.value.filter) return
        _uiState.update { it.copy(filter = filter) }
        search()
    }

    /** Quiet when there are results for the current filter; a search still running is simply restarted. */
    private fun refresh() {
        val state = _uiState.value
        if (state.filter.isEmpty) return
        search(isQuiet = state.results != null && !state.isLoading)
    }

    private fun search(delayMillis: Long = 0, isQuiet: Boolean = false) {
        searchJob?.cancel()
        val filter = _uiState.value.filter
        if (filter.isEmpty) {
            _uiState.update { TaskSearchUiState(filter = it.filter) }
            return
        }
        if (!isQuiet) _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        searchJob = viewModelScope.launch {
            delay(delayMillis)
            val result = searchTasks(filter)
            // Cancelled while waiting: this answer belongs to an older search.
            ensureActive()
            result
                .onSuccess { tasks ->
                    _uiState.update { it.copy(isLoading = false, results = tasks, errorMessage = null) }
                }
                .onFailure {
                    if (isQuiet) return@onFailure
                    _uiState.update {
                        it.copy(isLoading = false, results = null, errorMessage = PlannerStrings.SEARCH_ERROR_MESSAGE)
                    }
                }
        }
    }

    companion object {
        const val TYPING_PAUSE_MILLIS = 400L

        /** The backend's limit for `search`. */
        const val MAX_QUERY_LENGTH = 100
    }
}
