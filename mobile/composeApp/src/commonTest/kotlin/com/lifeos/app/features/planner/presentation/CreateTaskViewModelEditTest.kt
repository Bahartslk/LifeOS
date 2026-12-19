package com.lifeos.app.features.planner.presentation

import com.lifeos.app.core.date.AppToday
import com.lifeos.app.features.planner.domain.model.Change
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskChanges
import com.lifeos.app.features.planner.domain.model.TaskDetail
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.domain.model.TaskType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Editing an existing task or meeting with the Create Task form (issue #39). */
@OptIn(ExperimentalCoroutinesApi::class)
class CreateTaskViewModelEditTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun editing(task: Task): Pair<RecordingPlannerRepository, CreateTaskViewModel> {
        val repository = RecordingPlannerRepository(task)
        return repository to createTaskViewModel(repository, taskId = task.id)
    }

    private fun CreateTaskViewModel.save() = onEvent(CreateTaskEvent.SaveClicked)

    private fun RecordingPlannerRepository.onlyChanges(): TaskChanges = updates.single().second

    @Test
    fun theFormIsFilledFromTheTask_withThePastDateWrittenSoItParsesBack() {
        val (_, viewModel) = editing(MEETING)

        val state = viewModel.uiState.value
        assertTrue(state.isEditing)
        assertFalse(state.isLoadingTask)
        assertEquals("Haftalık senkron", state.title)
        assertEquals("Gündem", state.description)
        assertEquals("3 Aralık 2025", state.dueDate)
        assertEquals(TaskType.MEETING, state.type)
        assertEquals(LocalTime(10, 0), state.time)
        assertEquals(25, state.durationMinutes)
        assertEquals("Ofis", state.location)
        assertEquals(10, state.reminderMinutesBefore)
        assertEquals(TaskPriority.HIGH, state.priority)
        assertEquals(TaskCategory.WORK, state.category)
        assertFalse(state.canClearTime)
    }

    @Test
    fun aValueThatIsNotAStandardChip_isOfferedAndKeptWhenUntouched() {
        val (repository, viewModel) = editing(MEETING.copy(reminderMinutesBefore = 25))

        val state = viewModel.uiState.value
        assertTrue(25 in state.durationOptions)
        assertTrue(25 in state.reminderOptions)
        assertEquals(state.durationOptions.sortedWith(nullsFirst(naturalOrder())), state.durationOptions)

        viewModel.onEvent(CreateTaskEvent.TitleChanged("Yeni"))
        viewModel.save()
        assertEquals(TaskChanges(title = "Yeni"), repository.onlyChanges())
    }

    @Test
    fun changingOnlyTheTitleOfAPastMeeting_sendsOnlyTheTitle() = runTest {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.TitleChanged("  Yeni başlık "))
        viewModel.save()

        assertEquals(CreateTaskAction.NavigateBack, viewModel.actions.first())
        assertEquals(MEETING.id to TaskChanges(title = "Yeni başlık"), repository.updates.single())
    }

    @Test
    fun savingWithoutChanges_sendsNoRequest_andLeaves() = runTest {
        val (repository, viewModel) = editing(MEETING)

        viewModel.save()

        assertEquals(CreateTaskAction.NavigateBack, viewModel.actions.first())
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun emptyingTheOptionalFields_clearsThemWithNulls() {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.DescriptionChanged("  "))
        viewModel.onEvent(CreateTaskEvent.DurationSelected(null))
        viewModel.onEvent(CreateTaskEvent.LocationChanged(""))
        viewModel.onEvent(CreateTaskEvent.ReminderSelected(null))
        viewModel.save()

        assertEquals(
            TaskChanges(
                description = Change(null),
                durationMinutes = Change(null),
                location = Change(null),
                reminderMinutesBefore = Change(null),
            ),
            repository.onlyChanges(),
        )
    }

    @Test
    fun turningAMeetingIntoATask_clearsItsHiddenPlace_andKeepsTheRest() {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.TypeSelected(TaskType.TASK))
        viewModel.save()

        assertEquals(TaskChanges(type = TaskType.TASK, location = Change(null)), repository.onlyChanges())
    }

    @Test
    fun turningATaskIntoAMeeting_keepsItsReminder() {
        val (repository, viewModel) = editing(TIMED_TASK.copy(reminderMinutesBefore = 30))

        viewModel.onEvent(CreateTaskEvent.TypeSelected(TaskType.MEETING))
        viewModel.save()

        assertEquals(30, viewModel.uiState.value.reminderMinutesBefore)
        assertEquals(TaskChanges(type = TaskType.MEETING), repository.onlyChanges())
    }

    @Test
    fun aTaskWithoutAReminder_getsTheMeetingDefault_likeWhenCreating() {
        val (repository, viewModel) = editing(TIMED_TASK)

        viewModel.onEvent(CreateTaskEvent.TypeSelected(TaskType.MEETING))
        viewModel.save()

        assertEquals(
            TaskChanges(type = TaskType.MEETING, reminderMinutesBefore = Change(DEFAULT_MEETING_REMINDER_MINUTES)),
            repository.onlyChanges(),
        )
    }

    @Test
    fun aTimeTypedIntoTheDate_becomesTheTime_soTheTwoNeverDisagree() {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.DueDateChanged("Yarın, 15:30"))
        assertEquals(LocalTime(15, 30), viewModel.uiState.value.time)
        viewModel.save()

        assertEquals(
            TaskChanges(dueDate = AppToday.date.plus(1, DateTimeUnit.DAY), dueTime = LocalTime(15, 30)),
            repository.onlyChanges(),
        )
    }

    @Test
    fun aTimePickedAfterTyping_wins() {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.DueDateChanged("Yarın, 15:30"))
        viewModel.onEvent(CreateTaskEvent.TimeSelected(LocalTime(8, 45)))
        viewModel.save()

        assertEquals(LocalTime(8, 45), repository.onlyChanges().dueTime)
    }

    @Test
    fun anExistingTimeCannotBeCleared() {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.TimeCleared)
        viewModel.save()

        assertEquals(LocalTime(10, 0), viewModel.uiState.value.time)
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun anAllDayTask_canGetATime_andThenAReminder() {
        val (repository, viewModel) = editing(ALL_DAY_TASK)
        assertTrue(viewModel.uiState.value.canClearTime)

        viewModel.onEvent(CreateTaskEvent.TimeSelected(LocalTime(9, 0)))
        viewModel.onEvent(CreateTaskEvent.ReminderSelected(10))
        viewModel.save()

        assertEquals(
            TaskChanges(dueTime = LocalTime(9, 0), reminderMinutesBefore = Change(10)),
            repository.onlyChanges(),
        )
    }

    @Test
    fun aReminderWithoutATime_isRejectedLikeWhenCreating() {
        val (repository, viewModel) = editing(ALL_DAY_TASK)

        viewModel.onEvent(CreateTaskEvent.ReminderSelected(10))
        viewModel.save()

        assertEquals(PlannerStrings.REMINDER_TIME_REQUIRED_ERROR, viewModel.uiState.value.timeError)
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun aBlankTitle_isRejectedWithoutSaving() {
        val (repository, viewModel) = editing(MEETING)

        viewModel.onEvent(CreateTaskEvent.TitleChanged(" "))
        viewModel.save()

        assertEquals(PlannerStrings.TITLE_REQUIRED_ERROR, viewModel.uiState.value.titleError)
        assertTrue(repository.updates.isEmpty())
    }

    @Test
    fun whileTheTaskLoads_nothingCanBeSaved() {
        val repository = RecordingPlannerRepository(MEETING)
        val pending = CompletableDeferred<Result<TaskDetail>>()
        repository.nextDetail = pending
        val viewModel = createTaskViewModel(repository, taskId = MEETING.id)

        assertTrue(viewModel.uiState.value.isLoadingTask)
        viewModel.onEvent(CreateTaskEvent.TitleChanged("Yazıldı"))
        viewModel.save()
        assertTrue(repository.updates.isEmpty())

        pending.complete(Result.success(detailOf(MEETING)))
        assertFalse(viewModel.uiState.value.isLoadingTask)
        assertEquals("Haftalık senkron", viewModel.uiState.value.title)
    }

    @Test
    fun aFailedLoad_offersRetry_andNeverSavesAnEmptyForm() {
        val repository = RecordingPlannerRepository(MEETING)
        repository.nextDetail = CompletableDeferred(Result.failure(IllegalStateException("offline")))
        val viewModel = createTaskViewModel(repository, taskId = MEETING.id)

        assertEquals(PlannerStrings.EDIT_TASK_LOAD_ERROR_MESSAGE, viewModel.uiState.value.loadError)
        viewModel.save()
        assertTrue(repository.updates.isEmpty())

        viewModel.onEvent(CreateTaskEvent.RetryLoadClicked)

        assertNull(viewModel.uiState.value.loadError)
        assertEquals("Haftalık senkron", viewModel.uiState.value.title)
        assertEquals(2, repository.detailLoads)
    }

    @Test
    fun aFailedSave_keepsEverythingTyped() = runTest {
        val (repository, viewModel) = editing(MEETING)
        repository.updateFailure = IllegalStateException("offline")

        viewModel.onEvent(CreateTaskEvent.TitleChanged("Yeni başlık"))
        viewModel.onEvent(CreateTaskEvent.LocationChanged("Toplantı odası 2"))
        viewModel.save()

        assertEquals(
            CreateTaskAction.ShowMessage(PlannerStrings.EDIT_TASK_SAVE_ERROR_MESSAGE),
            viewModel.actions.first(),
        )
        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertEquals("Yeni başlık", state.title)
        assertEquals("Toplantı odası 2", state.location)

        // Trying again sends the same changes.
        repository.updateFailure = null
        viewModel.save()
        assertEquals(repository.updates[0].second, repository.updates[1].second)
    }

    @Test
    fun creatingStillWorksWithoutATaskId() {
        val repository = RecordingPlannerRepository()
        val viewModel = createTaskViewModel(repository)

        assertFalse(viewModel.uiState.value.isEditing)
        assertEquals(0, repository.detailLoads)
    }

    private companion object {
        val MEETING = Task(
            id = "meeting-1",
            title = "Haftalık senkron",
            description = "Gündem",
            dueDate = TaskDueDate(LocalDate(2025, 12, 3), LocalTime(10, 0)),
            priority = TaskPriority.HIGH,
            category = TaskCategory.WORK,
            status = TaskStatus.TODO,
            source = TaskSource.PLANNER,
            tags = emptyList(),
            createdAt = LocalDate(2025, 11, 1),
            type = TaskType.MEETING,
            durationMinutes = 25,
            location = "Ofis",
            reminderMinutesBefore = 10,
        )
        val TIMED_TASK = MEETING.copy(
            id = "task-1",
            type = TaskType.TASK,
            durationMinutes = null,
            location = null,
            reminderMinutesBefore = null,
        )
        val ALL_DAY_TASK = TIMED_TASK.copy(id = "task-2", dueDate = TaskDueDate(LocalDate(2026, 12, 24), null))
    }
}
