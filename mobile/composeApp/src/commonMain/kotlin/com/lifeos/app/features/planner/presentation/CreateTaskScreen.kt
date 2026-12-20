package com.lifeos.app.features.planner.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppNotesField
import com.lifeos.app.core.designsystem.components.AppSnackbarHost
import com.lifeos.app.core.designsystem.components.AppTopBar
import com.lifeos.app.core.designsystem.components.ConfirmationDialog
import com.lifeos.app.core.designsystem.components.ErrorView
import com.lifeos.app.core.designsystem.components.SkeletonListContent
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.core.presentation.CollectActions
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskType
import kotlinx.datetime.LocalTime
import com.lifeos.app.features.planner.presentation.sections.CategorySelector
import com.lifeos.app.features.planner.presentation.sections.DescriptionField
import com.lifeos.app.features.planner.presentation.sections.DueDateField
import com.lifeos.app.features.planner.presentation.sections.DurationSection
import com.lifeos.app.features.planner.presentation.sections.MeetingLocationField
import com.lifeos.app.features.planner.presentation.sections.PrioritySelector
import com.lifeos.app.features.planner.presentation.sections.ReminderSection
import com.lifeos.app.features.planner.presentation.sections.RepeatSection
import com.lifeos.app.features.planner.presentation.sections.SaveActionsSection
import com.lifeos.app.features.planner.presentation.sections.TagsSection
import com.lifeos.app.features.planner.presentation.sections.TaskTimePickerDialog
import com.lifeos.app.features.planner.presentation.sections.TaskTimeSection
import com.lifeos.app.features.planner.presentation.sections.TaskTitleField
import com.lifeos.app.features.planner.presentation.sections.TaskTypeSection
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Stateful entry point wired into `core/navigation/MainNavGraph.kt` —
 * collects [CreateTaskViewModel] and forwards its one-shot
 * [CreateTaskAction]s to navigation or a snackbar, per the same Route/Screen
 * split established by every other feature.
 *
 * With a [taskId] the same form edits that task (issue #39) instead of
 * creating a new one. With a [draft] a new task's form opens filled, and
 * [onDraftSaved] is called instead of [onNavigateBack] once it is saved.
 */
@Composable
fun CreateTaskRoute(
    onNavigateBack: () -> Unit,
    taskId: String? = null,
    draft: TaskDraft? = null,
    onDraftSaved: () -> Unit = onNavigateBack,
    viewModel: CreateTaskViewModel = koinViewModel(
        parameters = (taskId ?: draft)?.let { start -> { parametersOf(start) } },
    ),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    CollectActions(viewModel.actions) { action ->
        when (action) {
            CreateTaskAction.NavigateBack -> onNavigateBack()
            CreateTaskAction.DraftSaved -> onDraftSaved()
            is CreateTaskAction.ShowMessage -> snackbarHostState.showSnackbar(action.message)
        }
    }

    CreateTaskScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
    )
}

/**
 * The stateless, previewable screen. Composed entirely from section
 * composables (per this feature's "no single huge screen" rule), the same
 * "form is always the natural state, failures surface as a snackbar"
 * approach [com.lifeos.app.features.travel.presentation.CreateTripRoute]'s
 * screen already established — there is no separate loading/empty/error
 * full-screen state here either. Editing adds two: a skeleton while the
 * task loads (no form, so nothing can be saved) and an [ErrorView] with
 * "Tekrar dene" if it cannot be loaded. The tags, repeat and notes
 * sections are hidden when editing: the backend stores none of them.
 */
@Composable
private fun CreateTaskScreen(
    uiState: CreateTaskUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (CreateTaskEvent) -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = if (uiState.isEditing) PlannerStrings.EDIT_TASK_TITLE else PlannerStrings.CREATE_TASK_TITLE,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navigationContentDescription = PlannerStrings.BACK_CONTENT_DESCRIPTION,
                onNavigationClick = { onEvent(CreateTaskEvent.BackClicked) },
            )
        },
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        val contentModifier = Modifier.fillMaxSize().padding(paddingValues)
        when {
            uiState.loadError != null -> ErrorView(
                modifier = contentModifier,
                description = uiState.loadError,
                onRetry = { onEvent(CreateTaskEvent.RetryLoadClicked) },
            )
            uiState.isLoadingTask -> SkeletonListContent(count = EDIT_LOADING_SKELETON_COUNT, modifier = contentModifier)
            else -> CreateTaskForm(uiState = uiState, onEvent = onEvent, modifier = contentModifier)
        }
    }

    if (uiState.isTimePickerVisible) {
        TaskTimePickerDialog(
            initialTime = uiState.time,
            onConfirm = { onEvent(CreateTaskEvent.TimeSelected(it)) },
            onClear = { onEvent(CreateTaskEvent.TimeCleared) },
            onDismiss = { onEvent(CreateTaskEvent.TimePickerDismissed) },
            canClear = uiState.canClearTime,
        )
    }

    if (uiState.isPastReminderWarningVisible) {
        ConfirmationDialog(
            title = PlannerStrings.PAST_REMINDER_TITLE,
            message = PlannerStrings.PAST_REMINDER_MESSAGE,
            confirmLabel = PlannerStrings.PAST_REMINDER_CONFIRM,
            dismissLabel = PlannerStrings.PAST_REMINDER_DISMISS,
            onConfirm = { onEvent(CreateTaskEvent.PastReminderSaveConfirmed) },
            onDismiss = { onEvent(CreateTaskEvent.PastReminderWarningDismissed) },
        )
    }
}

@Composable
private fun CreateTaskForm(
    uiState: CreateTaskUiState,
    onEvent: (CreateTaskEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(LifeOSSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg),
    ) {
        item {
            Text(
                text = if (uiState.isEditing) PlannerStrings.EDIT_TASK_SUBTITLE else PlannerStrings.CREATE_TASK_SUBTITLE,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item {
            TaskTitleField(
                title = uiState.title,
                onTitleChanged = { onEvent(CreateTaskEvent.TitleChanged(it)) },
                errorMessage = uiState.titleError,
            )
        }
        item {
            DescriptionField(
                description = uiState.description,
                onDescriptionChanged = { onEvent(CreateTaskEvent.DescriptionChanged(it)) },
            )
        }
        item {
            TaskTypeSection(
                selectedType = uiState.type,
                onTypeSelected = { onEvent(CreateTaskEvent.TypeSelected(it)) },
            )
        }
        item {
            DueDateField(
                dueDate = uiState.dueDate,
                onDueDateChanged = { onEvent(CreateTaskEvent.DueDateChanged(it)) },
                errorMessage = uiState.dueDateError,
            )
        }
        item {
            TaskTimeSection(
                time = uiState.time,
                errorMessage = uiState.timeError,
                onClick = { onEvent(CreateTaskEvent.TimeFieldClicked) },
                hint = if (uiState.canClearTime) PlannerStrings.TIME_OPTIONAL_HINT else PlannerStrings.EDIT_TIME_HINT,
            )
        }
        item {
            DurationSection(
                durationMinutes = uiState.durationMinutes,
                onDurationSelected = { onEvent(CreateTaskEvent.DurationSelected(it)) },
                options = uiState.durationOptions,
            )
        }
        if (uiState.type == TaskType.MEETING) {
            item {
                MeetingLocationField(
                    location = uiState.location,
                    onLocationChanged = { onEvent(CreateTaskEvent.LocationChanged(it)) },
                )
            }
        }
        item {
            ReminderSection(
                reminderMinutesBefore = uiState.reminderMinutesBefore,
                onReminderSelected = { onEvent(CreateTaskEvent.ReminderSelected(it)) },
                options = uiState.reminderOptions,
            )
        }
        item {
            PrioritySelector(
                selectedPriority = uiState.priority,
                onPrioritySelected = { onEvent(CreateTaskEvent.PrioritySelected(it)) },
            )
        }
        item {
            CategorySelector(
                selectedCategory = uiState.category,
                onCategorySelected = { onEvent(CreateTaskEvent.CategorySelected(it)) },
            )
        }
        if (!uiState.isEditing) {
            item {
                TagsSection(
                    tags = uiState.tags,
                    tagInput = uiState.tagInput,
                    onTagInputChanged = { onEvent(CreateTaskEvent.TagInputChanged(it)) },
                    onTagAdded = { onEvent(CreateTaskEvent.TagAdded) },
                    onTagRemoved = { onEvent(CreateTaskEvent.TagRemoved(it)) },
                )
            }
            item {
                RepeatSection(
                    selectedOption = uiState.repeatOption,
                    onOptionSelected = { onEvent(CreateTaskEvent.RepeatOptionSelected(it)) },
                )
            }
            item {
                AppNotesField(
                    notes = uiState.notes,
                    onNotesChanged = { onEvent(CreateTaskEvent.NotesChanged(it)) },
                    label = PlannerStrings.TASK_NOTES_LABEL,
                    placeholder = PlannerStrings.TASK_NOTES_PLACEHOLDER,
                )
            }
        }
        item {
            SaveActionsSection(
                isSaving = uiState.isSaving,
                onSaveClick = { onEvent(CreateTaskEvent.SaveClicked) },
                onCancelClick = { onEvent(CreateTaskEvent.BackClicked) },
            )
        }
    }
}

private const val EDIT_LOADING_SKELETON_COUNT = 4

@Preview
@Composable
private fun CreateTaskScreenEmptyPreview() {
    LifeOSTheme {
        CreateTaskScreen(
            uiState = CreateTaskUiState(),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun CreateTaskScreenValidationErrorPreview() {
    LifeOSTheme {
        CreateTaskScreen(
            uiState = CreateTaskUiState(
                titleError = PlannerStrings.TITLE_REQUIRED_ERROR,
                dueDateError = PlannerStrings.DUE_DATE_REQUIRED_ERROR,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun CreateTaskScreenFilledPreview() {
    LifeOSTheme {
        CreateTaskScreen(
            uiState = CreateTaskUiState(
                title = "Sunum hazırlığı",
                description = "Yönetim kurulu için slaytları tamamla",
                dueDate = "Yarın",
                type = TaskType.MEETING,
                time = LocalTime(14, 0),
                durationMinutes = 60,
                location = "Ofis, toplantı odası 2",
                reminderMinutesBefore = 10,
                priority = TaskPriority.HIGH,
                category = TaskCategory.WORK,
                tags = listOf("yönetim", "sunum"),
                repeatOption = RepeatOption.WEEKLY,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun CreateTaskScreenSavingPreview() {
    LifeOSTheme {
        CreateTaskScreen(
            uiState = CreateTaskUiState(title = "Sunum hazırlığı", dueDate = "Yarın, 14:00", isSaving = true),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}
