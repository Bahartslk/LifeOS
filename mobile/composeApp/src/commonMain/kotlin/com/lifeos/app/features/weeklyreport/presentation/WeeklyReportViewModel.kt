package com.lifeos.app.features.weeklyreport.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.ai.presentation.AiAssistantStrings
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyCommentLimitReachedException
import com.lifeos.app.features.weeklyreport.domain.usecase.GetWeeklyCommentUseCase
import com.lifeos.app.features.weeklyreport.domain.usecase.GetWeeklyReportUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads the report each time the screen comes to the front, so a task finished
 * elsewhere is counted on return. The AI is asked only on the user's tap. A
 * comment is about the numbers it was made from, so it goes away when they change.
 */
class WeeklyReportViewModel(
    private val getWeeklyReport: GetWeeklyReportUseCase,
    private val getWeeklyComment: GetWeeklyCommentUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeeklyReportUiState())
    val uiState: StateFlow<WeeklyReportUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun onEvent(event: WeeklyReportEvent) {
        when (event) {
            WeeklyReportEvent.ScreenResumed, WeeklyReportEvent.RetryClicked -> loadReport()
            WeeklyReportEvent.CommentClicked -> loadComment()
        }
    }

    /** With a report on screen this refreshes silently, and a failure keeps the old numbers. */
    private fun loadReport() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = it.report == null, errorMessage = null) }
        loadJob = viewModelScope.launch {
            getWeeklyReport()
                .onSuccess { report ->
                    _uiState.update {
                        val outdated = it.comment is WeeklyCommentState.Loaded && it.report != report
                        it.copy(
                            isLoading = false,
                            report = report,
                            comment = if (outdated) WeeklyCommentState.Idle else it.comment,
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (it.report == null) WeeklyReportStrings.LOAD_ERROR_MESSAGE else null,
                        )
                    }
                }
        }
    }

    private fun loadComment() {
        val state = _uiState.value
        if (state.report?.canComment != true || state.comment is WeeklyCommentState.Loading) return
        _uiState.update { it.copy(comment = WeeklyCommentState.Loading) }
        viewModelScope.launch {
            val result = getWeeklyComment().fold(
                onSuccess = { comment ->
                    comment?.let(WeeklyCommentState::Loaded)
                        ?: WeeklyCommentState.Failed(WeeklyReportStrings.COMMENT_NOT_ENOUGH_DATA, canRetry = false)
                },
                onFailure = { it.toCommentFailure() },
            )
            _uiState.update { it.copy(comment = result) }
        }
    }

    private fun Throwable.toCommentFailure() = when (this) {
        is WeeklyCommentLimitReachedException ->
            WeeklyCommentState.Failed(WeeklyReportStrings.COMMENT_LIMIT_MESSAGE, canRetry = false)
        is AiQuotaExceededException ->
            WeeklyCommentState.Failed(AiAssistantStrings.AI_QUOTA_EXCEEDED_MESSAGE, canRetry = true)
        else -> WeeklyCommentState.Failed(WeeklyReportStrings.COMMENT_ERROR_MESSAGE, canRetry = true)
    }
}
