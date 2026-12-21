package com.lifeos.app.features.weeklyreport.presentation

import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport

/** The AI comment's own state: whatever happens here, the numbers and the chart stay. */
sealed interface WeeklyCommentState {
    data object Idle : WeeklyCommentState
    data object Loading : WeeklyCommentState
    data class Loaded(val comment: WeeklyComment) : WeeklyCommentState

    /** [canRetry] is false once today's comments are used up. */
    data class Failed(val message: String, val canRetry: Boolean) : WeeklyCommentState
}

/** [errorMessage] is set only while there is no [report] to show. */
data class WeeklyReportUiState(
    val isLoading: Boolean = true,
    val report: WeeklyReport? = null,
    val errorMessage: String? = null,
    val comment: WeeklyCommentState = WeeklyCommentState.Idle,
)

sealed interface WeeklyReportEvent {
    /** The screen came to the front, first of all when it opens. */
    data object ScreenResumed : WeeklyReportEvent
    data object RetryClicked : WeeklyReportEvent
    data object CommentClicked : WeeklyReportEvent
}
