package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.domain.model.TaskType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A reminder whose moment has passed is saved only after a warning. "Now"
 * is 22:00 in Istanbul on 19 December 2026 (19:00 UTC).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CreateTaskViewModelPastReminderTest {

    private val istanbul = TimeZone.of("Europe/Istanbul")
    private val now = fixedClock("2026-12-19T19:00:00Z")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newForm(
        repository: RecordingPlannerRepository,
        zone: TimeZone = istanbul,
        taskId: String? = null,
    ) = createTaskViewModel(repository, taskId = taskId, clock = now, timeZone = zone)

    private fun CreateTaskViewModel.fill(time: LocalTime, reminder: Int?) {
        onEvent(CreateTaskEvent.TitleChanged("Akşam koşusu"))
        onEvent(CreateTaskEvent.DueDateChanged("19 Aralık 2026"))
        onEvent(CreateTaskEvent.TimeSelected(time))
        onEvent(CreateTaskEvent.ReminderSelected(reminder))
    }

    @Test
    fun aPastReminder_warnsFirst_andSavesOnlyAfterConfirming() {
        val repository = RecordingPlannerRepository()
        val viewModel = newForm(repository)
        viewModel.fill(LocalTime(21, 50), reminder = 10) // reminder 21:40 < 22:00

        viewModel.onEvent(CreateTaskEvent.SaveClicked)
        assertTrue(viewModel.uiState.value.isPastReminderWarningVisible)
        assertTrue(repository.requests.isEmpty())

        viewModel.onEvent(CreateTaskEvent.PastReminderSaveConfirmed)
        assertFalse(viewModel.uiState.value.isPastReminderWarningVisible)
        assertEquals(10, repository.requests.single().reminderMinutesBefore)
    }

    @Test
    fun goingBackFromTheWarning_keepsTheFormAndSavesNothing() {
        val repository = RecordingPlannerRepository()
        val viewModel = newForm(repository)
        viewModel.fill(LocalTime(21, 50), reminder = 10)

        viewModel.onEvent(CreateTaskEvent.SaveClicked)
        viewModel.onEvent(CreateTaskEvent.PastReminderWarningDismissed)

        val state = viewModel.uiState.value
        assertFalse(state.isPastReminderWarningVisible)
        assertEquals("Akşam koşusu", state.title)
        assertEquals(LocalTime(21, 50), state.time)
        assertTrue(repository.requests.isEmpty())

        // A later reminder time saves straight away.
        viewModel.onEvent(CreateTaskEvent.TimeSelected(LocalTime(23, 0)))
        viewModel.onEvent(CreateTaskEvent.SaveClicked)
        assertFalse(viewModel.uiState.value.isPastReminderWarningVisible)
        assertEquals(1, repository.requests.size)
    }

    @Test
    fun aFutureReminder_orNoReminder_savesWithoutAWarning() {
        val future = RecordingPlannerRepository()
        newForm(future).apply {
            fill(LocalTime(22, 15), reminder = 10) // reminder 22:05 > 22:00
            onEvent(CreateTaskEvent.SaveClicked)
            assertFalse(uiState.value.isPastReminderWarningVisible)
        }
        assertEquals(1, future.requests.size)

        val noReminder = RecordingPlannerRepository()
        newForm(noReminder).apply {
            fill(LocalTime(8, 0), reminder = null) // the task itself may be in the past
            onEvent(CreateTaskEvent.SaveClicked)
            assertFalse(uiState.value.isPastReminderWarningVisible)
        }
        assertEquals(1, noReminder.requests.size)
    }

    @Test
    fun theReminderIsMeasuredInTheDeviceTimeZone() {
        // 21:50 in UTC is still ahead of 19:00 UTC, so the same form saves without a warning.
        val repository = RecordingPlannerRepository()
        val viewModel = newForm(repository, zone = TimeZone.UTC)
        viewModel.fill(LocalTime(21, 50), reminder = 10)

        viewModel.onEvent(CreateTaskEvent.SaveClicked)

        assertFalse(viewModel.uiState.value.isPastReminderWarningVisible)
        assertEquals(1, repository.requests.size)
    }

    @Test
    fun editingAPastTask_warnsOnlyWhenTheReminderMoves() {
        val repository = RecordingPlannerRepository(PAST_MEETING)
        val viewModel = newForm(repository, taskId = PAST_MEETING.id)

        viewModel.onEvent(CreateTaskEvent.TitleChanged("Yeni başlık"))
        viewModel.onEvent(CreateTaskEvent.SaveClicked)
        assertFalse(viewModel.uiState.value.isPastReminderWarningVisible)
        assertEquals("Yeni başlık", repository.updates.single().second.title)

        val second = newForm(repository, taskId = PAST_MEETING.id)
        second.onEvent(CreateTaskEvent.TimeSelected(LocalTime(11, 0)))
        second.onEvent(CreateTaskEvent.SaveClicked)
        assertTrue(second.uiState.value.isPastReminderWarningVisible)
        assertEquals(1, repository.updates.size)
    }

    private companion object {
        val PAST_MEETING = Task(
            id = "meeting-1",
            title = "Haftalık senkron",
            description = null,
            dueDate = TaskDueDate(LocalDate(2026, 12, 1), LocalTime(10, 0)),
            priority = TaskPriority.MEDIUM,
            category = TaskCategory.WORK,
            status = TaskStatus.TODO,
            source = TaskSource.PLANNER,
            tags = emptyList(),
            createdAt = LocalDate(2026, 11, 1),
            type = TaskType.MEETING,
            durationMinutes = null,
            location = null,
            reminderMinutesBefore = 10,
        )
    }
}
