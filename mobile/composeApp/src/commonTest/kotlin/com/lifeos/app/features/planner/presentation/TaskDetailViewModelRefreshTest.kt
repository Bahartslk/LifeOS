package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDetail
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import kotlinx.coroutines.CompletableDeferred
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
import kotlin.test.assertNull

/** Task Detail's "Düzenle" action and its quiet refresh when it comes back on screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskDetailViewModelRefreshTest {

    private val repository = RecordingPlannerRepository(TASK)
    private val viewModel by lazy { taskDetailViewModel(repository, TASK.id) }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun theFirstResume_doesNotLoadASecondTime() {
        viewModel.onEvent(TaskDetailEvent.ScreenResumed)

        assertEquals(1, repository.detailLoads)
    }

    @Test
    fun comingBackFromEdit_showsTheEditedTask_withoutASkeleton_andKeepsTypedNotes() {
        viewModel.onEvent(TaskDetailEvent.ScreenResumed)
        viewModel.onEvent(TaskDetailEvent.NotesChanged("yazılıyor"))
        repository.task = TASK.copy(title = "Düzenlendi")
        val pending = CompletableDeferred<Result<TaskDetail>>()
        repository.nextDetail = pending

        viewModel.onEvent(TaskDetailEvent.ScreenResumed)
        // While refreshing, the old task stays on screen.
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Eski", viewModel.uiState.value.detail?.task?.title)

        pending.complete(Result.success(detailOf(repository.task!!)))

        val state = viewModel.uiState.value
        assertEquals(2, repository.detailLoads)
        assertEquals("Düzenlendi", state.detail?.task?.title)
        assertEquals("yazılıyor", state.notesText)
    }

    @Test
    fun aFailedRefresh_leavesTheScreenAsItWas() {
        viewModel.onEvent(TaskDetailEvent.ScreenResumed)
        repository.nextDetail = CompletableDeferred(Result.failure(IllegalStateException("offline")))

        viewModel.onEvent(TaskDetailEvent.ScreenResumed)

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertEquals("Eski", state.detail?.task?.title)
    }

    @Test
    fun aResumeDuringALoad_doesNotStartAnother() {
        val pending = CompletableDeferred<Result<TaskDetail>>()
        repository.nextDetail = pending
        viewModel.onEvent(TaskDetailEvent.ScreenResumed)
        viewModel.onEvent(TaskDetailEvent.ScreenResumed)

        assertEquals(1, repository.detailLoads)
        pending.complete(Result.success(detailOf(TASK)))
    }

    @Test
    fun edit_opensTheEditForm() = runTest {
        viewModel.onEvent(TaskDetailEvent.EditClicked)

        assertEquals(TaskDetailAction.NavigateToEdit(TASK.id), viewModel.actions.first())
    }

    private companion object {
        val TASK = Task(
            id = "task-1",
            title = "Eski",
            description = null,
            dueDate = TaskDueDate(LocalDate(2026, 12, 24), LocalTime(9, 0)),
            priority = TaskPriority.MEDIUM,
            category = TaskCategory.PERSONAL,
            status = TaskStatus.TODO,
            source = TaskSource.PLANNER,
            tags = emptyList(),
            createdAt = LocalDate(2026, 12, 1),
        )
    }
}
