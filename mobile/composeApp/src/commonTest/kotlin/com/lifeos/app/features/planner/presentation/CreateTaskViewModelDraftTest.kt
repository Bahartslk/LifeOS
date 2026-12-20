package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskType
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Create Task opened with the chat's suggested task. */
@OptIn(ExperimentalCoroutinesApi::class)
class CreateTaskViewModelDraftTest {

    private val draft = TaskDraft(TaskType.MEETING, "Toplantı", LocalDate(2026, 12, 25), LocalTime(20, 0), 0)
    private val repository = RecordingPlannerRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = CreateTaskViewModel(
        createTask = CreateTaskUseCase(repository),
        updateTask = UpdateTaskUseCase(repository),
        getTaskDetail = GetTaskDetailUseCase(repository),
        draft = draft,
        clock = fixedClock("2026-12-20T12:00:00Z"),
    )

    @Test
    fun theFormOpensFilled_asANewTask() {
        val state = viewModel().uiState.value

        assertFalse(state.isEditing)
        assertEquals("Toplantı", state.title)
        assertEquals("25 Aralık 2026", state.dueDate)
        assertEquals(TaskType.MEETING, state.type)
        assertEquals(LocalTime(20, 0), state.time)
        assertEquals(0, state.reminderMinutesBefore)
    }

    @Test
    fun saving_createsTheTaskWithTheEdits_andReportsTheDraftAsSaved() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(CreateTaskEvent.TitleChanged("Ekip toplantısı"))
        viewModel.onEvent(CreateTaskEvent.SaveClicked)

        val request = repository.requests.single()
        assertEquals("Ekip toplantısı", request.title)
        assertEquals(draft.date, request.dueDate.date)
        assertEquals(draft.time, request.dueDate.time)
        assertEquals(CreateTaskAction.DraftSaved, viewModel.actions.first())
    }

    @Test
    fun leavingWithoutSaving_isPlainBack() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(CreateTaskEvent.BackClicked)

        assertEquals(CreateTaskAction.NavigateBack, viewModel.actions.first())
        assertEquals(emptyList(), repository.requests)
    }
}
