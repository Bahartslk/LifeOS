package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.TaskDetail

/**
 * [isDeleteConfirmationVisible] gates the [com.lifeos.app.core.designsystem.components.ConfirmationDialog]
 * shown by `TaskDetailScreen.kt`.
 */
data class TaskDetailUiState(
    val isLoading: Boolean = true,
    val detail: TaskDetail? = null,
    val errorMessage: String? = null,
    val isNotFound: Boolean = false,
    val isDeleteConfirmationVisible: Boolean = false,
)

sealed interface TaskDetailEvent {
    data object BackClicked : TaskDetailEvent
    data object RetryClicked : TaskDetailEvent
    data object CompleteToggleClicked : TaskDetailEvent
    data object DeleteClicked : TaskDetailEvent
    data object DeleteConfirmed : TaskDetailEvent
    data object DeleteDismissed : TaskDetailEvent
    data object EditClicked : TaskDetailEvent
    /** The screen came back to the foreground (e.g. after Edit Task): refresh quietly. */
    data object ScreenResumed : TaskDetailEvent
}

sealed interface TaskDetailAction {
    data object NavigateBack : TaskDetailAction
    data class NavigateToEdit(val taskId: String) : TaskDetailAction
    data class ShowMessage(val message: String) : TaskDetailAction
}
