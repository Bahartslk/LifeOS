package com.lifeos.app.features.planner.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.date.AppDateParser
import com.lifeos.app.features.planner.domain.model.CreateTaskRequest
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskChanges
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskType
import com.lifeos.app.features.planner.domain.model.isReminderPast
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone

/**
 * "Create Task"'s own ViewModel, alongside [PlannerViewModel] and
 * [TaskDetailViewModel] in the same feature module — extending
 * `features/planner/` rather than a new module, per this task's scope.
 *
 * Depends only on [CreateTaskUseCase], which depends on the
 * [com.lifeos.app.features.planner.domain.repository.PlannerRepository]
 * *interface* — this class never imports anything from `data`. [RepeatOption]
 * never leaves this class: it is read from [CreateTaskUiState] and written
 * back to it, but never appears in the [CreateTaskRequest] built for saving,
 * per this task's "Repeat Option is UI only" requirement.
 *
 * [save] is also where [CreateTaskUiState.dueDate]'s free-typed text stops
 * being a string — [AppDateParser] turns it into a real
 * [com.lifeos.app.features.planner.domain.model.TaskDueDate] before
 * [CreateTaskRequest] is ever built, so nothing downstream of this
 * ViewModel (the domain, `data`, or a future backend) ever sees a
 * formatted date string again. An unparseable value surfaces as the same
 * field-level `dueDateError` a blank value already did.
 *
 * Also edits an existing task when given a [taskId] (issue #39): the same
 * form is filled from the task, validated with the same rules, and saved
 * with only the changed fields ([TaskChanges.between]). Nothing changed
 * means no request at all. The form cannot be saved before the task has
 * loaded, so an empty form never overwrites it.
 *
 * A reminder whose moment has already passed (on [clock], in the device's
 * [timeZone]) is saved too, but only after the user confirms a warning:
 * the backend skips reminders that are too late, so it might never arrive.
 * An edit warns only when it changes the date, time or reminder.
 *
 * A new task can also start from a [draft] (the chat's suggested task): the
 * form is filled from it, and saving it is reported separately
 * ([CreateTaskAction.DraftSaved]) so the caller knows the draft is now a task.
 */
class CreateTaskViewModel(
    private val createTask: CreateTaskUseCase,
    private val updateTask: UpdateTaskUseCase,
    private val getTaskDetail: GetTaskDetailUseCase,
    /** Null creates a new task; otherwise the id of the task to edit. */
    private val taskId: String? = null,
    /** Fills the form of a new task; ignored when editing. */
    private val draft: TaskDraft? = null,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        if (taskId == null && draft != null) draft.toFormState() else CreateTaskUiState(isEditing = taskId != null),
    )
    val uiState: StateFlow<CreateTaskUiState> = _uiState.asStateFlow()

    private val _actions = Channel<CreateTaskAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    /** The task as loaded (editing only); changes are measured against it. */
    private var originalTask: Task? = null

    init {
        taskId?.let(::loadTask)
    }

    fun onEvent(event: CreateTaskEvent) {
        when (event) {
            CreateTaskEvent.BackClicked -> sendAction(CreateTaskAction.NavigateBack)
            is CreateTaskEvent.TitleChanged -> update { it.copy(title = event.value, titleError = null) }
            is CreateTaskEvent.DescriptionChanged -> update { it.copy(description = event.value) }
            is CreateTaskEvent.DueDateChanged -> changeDueDate(event.value)
            is CreateTaskEvent.TypeSelected -> selectType(event.type)
            CreateTaskEvent.TimeFieldClicked -> update { it.copy(isTimePickerVisible = true) }
            is CreateTaskEvent.TimeSelected ->
                update { it.copy(time = event.time, isTimePickerVisible = false, timeError = null) }
            CreateTaskEvent.TimeCleared -> update {
                it.copy(time = if (it.canClearTime) null else it.time, isTimePickerVisible = false)
            }
            CreateTaskEvent.TimePickerDismissed -> update { it.copy(isTimePickerVisible = false) }
            is CreateTaskEvent.DurationSelected -> update { it.copy(durationMinutes = event.minutes) }
            is CreateTaskEvent.LocationChanged -> update { it.copy(location = event.value) }
            is CreateTaskEvent.ReminderSelected ->
                update { it.copy(reminderMinutesBefore = event.minutes, timeError = null) }
            is CreateTaskEvent.PrioritySelected -> update { it.copy(priority = event.priority) }
            is CreateTaskEvent.CategorySelected -> update { it.copy(category = event.category) }
            is CreateTaskEvent.TagInputChanged -> update { it.copy(tagInput = event.value) }
            CreateTaskEvent.TagAdded -> addTag()
            is CreateTaskEvent.TagRemoved -> update { it.copy(tags = it.tags - event.tag) }
            is CreateTaskEvent.RepeatOptionSelected -> update { it.copy(repeatOption = event.option) }
            is CreateTaskEvent.NotesChanged -> update { it.copy(notes = event.value) }
            CreateTaskEvent.SaveClicked -> save()
            CreateTaskEvent.PastReminderSaveConfirmed -> {
                update { it.copy(isPastReminderWarningVisible = false) }
                save(pastReminderConfirmed = true)
            }
            CreateTaskEvent.PastReminderWarningDismissed -> update { it.copy(isPastReminderWarningVisible = false) }
            CreateTaskEvent.RetryLoadClicked -> taskId?.let(::loadTask)
        }
    }

    private fun loadTask(id: String) {
        viewModelScope.launch {
            update { it.copy(isLoadingTask = true, loadError = null) }
            getTaskDetail(id)
                .onSuccess { detail ->
                    originalTask = detail.task
                    _uiState.value = detail.task.toFormState()
                }
                .onFailure {
                    update { it.copy(isLoadingTask = false, loadError = PlannerStrings.EDIT_TASK_LOAD_ERROR_MESSAGE) }
                }
        }
    }

    /**
     * A time typed into the date field ("Yarın, 14:00") also becomes the
     * picked time, so the two can never disagree: whichever was entered
     * last wins, and the time field shows it.
     */
    private fun changeDueDate(value: String) = update {
        val typedTime = AppDateParser.parse(value)?.second
        it.copy(dueDate = value, time = typedTime ?: it.time, dueDateError = null, timeError = null)
    }

    /** A meeting starts with the default reminder unless one was already chosen. */
    private fun selectType(type: TaskType) = update {
        val reminder = if (type == TaskType.MEETING && it.reminderMinutesBefore == null) {
            DEFAULT_MEETING_REMINDER_MINUTES
        } else {
            it.reminderMinutesBefore
        }
        it.copy(type = type, reminderMinutesBefore = reminder, timeError = null)
    }

    private fun addTag() {
        val tag = _uiState.value.tagInput.trim()
        if (tag.isEmpty() || tag in _uiState.value.tags) {
            update { it.copy(tagInput = "") }
            return
        }
        update { it.copy(tags = it.tags + tag, tagInput = "") }
    }

    private fun save(pastReminderConfirmed: Boolean = false) {
        val state = _uiState.value
        if (state.isSaving || (state.isEditing && originalTask == null)) return
        val titleError = if (state.title.isBlank()) PlannerStrings.TITLE_REQUIRED_ERROR else null
        val parsedDueDate = if (state.dueDate.isBlank()) null else AppDateParser.parse(state.dueDate)
        val dueDateError = when {
            state.dueDate.isBlank() -> PlannerStrings.DUE_DATE_REQUIRED_ERROR
            parsedDueDate == null -> PlannerStrings.DUE_DATE_INVALID_FORMAT_ERROR
            else -> null
        }
        // The picked time wins over one typed into the date field.
        val time = state.time ?: parsedDueDate?.second
        val timeError = when {
            time != null -> null
            state.type == TaskType.MEETING -> PlannerStrings.MEETING_TIME_REQUIRED_ERROR
            state.reminderMinutesBefore != null -> PlannerStrings.REMINDER_TIME_REQUIRED_ERROR
            else -> null
        }
        if (titleError != null || parsedDueDate == null || timeError != null) {
            update { it.copy(titleError = titleError, dueDateError = dueDateError, timeError = timeError) }
            return
        }

        val request = state.toRequest(TaskDueDate(date = parsedDueDate.first, time = time))
        val original = originalTask
        val changes = original?.let { TaskChanges.between(it, request) }
        if (changes?.isEmpty == true) {
            sendAction(CreateTaskAction.NavigateBack)
            return
        }
        val reminderChanged = changes == null || changes.affectsReminder
        if (!pastReminderConfirmed && reminderChanged && request.isReminderPast(clock.now(), timeZone())) {
            update { it.copy(isPastReminderWarningVisible = true) }
            return
        }
        if (original == null || changes == null) {
            submit(PlannerStrings.CREATE_TASK_SAVE_ERROR_MESSAGE) { createTask(request) }
            return
        }
        submit(PlannerStrings.EDIT_TASK_SAVE_ERROR_MESSAGE) {
            updateTask(original.id, changes).onSuccess { originalTask = it }
        }
    }

    /** Saves, then leaves the screen; on failure the form stays exactly as typed and a snackbar says so. */
    private fun submit(errorMessage: String, request: suspend () -> Result<Task>) {
        viewModelScope.launch {
            update { it.copy(isSaving = true) }
            request()
                .onSuccess {
                    update { it.copy(isSaving = false) }
                    val savedDraft = taskId == null && draft != null
                    sendAction(if (savedDraft) CreateTaskAction.DraftSaved else CreateTaskAction.NavigateBack)
                }
                .onFailure {
                    update { it.copy(isSaving = false) }
                    sendAction(CreateTaskAction.ShowMessage(errorMessage))
                }
        }
    }

    private fun update(transform: (CreateTaskUiState) -> CreateTaskUiState) {
        _uiState.value = transform(_uiState.value)
    }

    private fun sendAction(action: CreateTaskAction) {
        viewModelScope.launch { _actions.send(action) }
    }
}

/**
 * The edit form, filled from the task. The date is written with its year
 * ("3 Aralık 2025") so it parses back to the very same day — a past date
 * included — and is not sent unless the user changes it. The time goes to
 * the time field only, never into the date text.
 */
private fun Task.toFormState(): CreateTaskUiState = CreateTaskUiState(
    title = title,
    description = description.orEmpty(),
    dueDate = AppDateFormatter.toFullLabel(dueDate.date),
    type = type,
    time = dueDate.time,
    durationMinutes = durationMinutes,
    location = location.orEmpty(),
    reminderMinutesBefore = reminderMinutesBefore,
    priority = priority,
    category = category,
    isEditing = true,
    canClearTime = dueDate.time == null,
    durationOptions = optionsIncluding(DURATION_OPTIONS, durationMinutes),
    reminderOptions = optionsIncluding(REMINDER_OPTIONS, reminderMinutesBefore),
)

/** A new task's form, filled from a draft; the date is written so it parses back to the same day. */
private fun TaskDraft.toFormState(): CreateTaskUiState = CreateTaskUiState(
    title = title,
    dueDate = AppDateFormatter.toFullLabel(date),
    type = type,
    time = time,
    reminderMinutesBefore = reminderMinutesBefore,
    reminderOptions = optionsIncluding(REMINDER_OPTIONS, reminderMinutesBefore),
)

private fun CreateTaskUiState.toRequest(dueDate: TaskDueDate): CreateTaskRequest = CreateTaskRequest(
    title = title.trim(),
    description = description.trim().ifBlank { null },
    dueDate = dueDate,
    priority = priority,
    category = category,
    tags = tags,
    notes = notes.trim().ifBlank { null },
    type = type,
    durationMinutes = durationMinutes,
    // A place only describes a meeting; a plain task never sends one.
    location = location.trim().ifBlank { null }?.takeIf { type == TaskType.MEETING },
    reminderMinutesBefore = reminderMinutesBefore,
)
