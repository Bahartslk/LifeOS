package com.lifeos.app.features.planner.presentation

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.domain.model.TaskStatusFilter
import com.lifeos.app.features.planner.domain.repository.PlannerRepository
import com.lifeos.app.features.planner.domain.usecase.SearchTasksUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TaskSearchViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val repository = FakeSearchRepository()
    private val viewModel by lazy { TaskSearchViewModel(SearchTasksUseCase(repository)) }
    private val state get() = viewModel.uiState.value

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun type(text: String) = viewModel.onEvent(TaskSearchEvent.QueryChanged(text))
    private fun pause() = scope.advanceTimeBy(TaskSearchViewModel.TYPING_PAUSE_MILLIS + 1)

    @Test
    fun nothingToLookFor_asksNothing() = scope.runTest {
        viewModel.onEvent(TaskSearchEvent.ScreenResumed)
        type("   ")
        pause()

        assertTrue(repository.searches.isEmpty())
        assertNull(state.results)
        assertFalse(state.isLoading)
    }

    @Test
    fun typing_asksOnce_afterAPause() = scope.runTest {
        repository.answers["ışık"] = Result.success(listOf(TASK))
        "ışık".indices.forEach { end ->
            type("ışık".take(end + 1))
            advanceTimeBy(100)
        }
        assertTrue(repository.searches.isEmpty())
        assertTrue(state.isLoading)

        pause()

        assertEquals(listOf(TaskSearchFilter(query = "ışık")), repository.searches)
        assertEquals(listOf(TASK), state.results)
        assertFalse(state.isLoading)

        type("ışık ")
        pause()
        assertEquals("ışık ", state.filter.query)
        assertEquals(1, repository.searches.size)
    }

    @Test
    fun aLateAnswer_neverReplacesANewerOne() = scope.runTest {
        val slow = CompletableDeferred<Unit>()
        repository.gates["ra"] = slow
        repository.answers["ra"] = Result.success(listOf(TASK, OTHER_TASK))
        repository.answers["rapor"] = Result.success(listOf(TASK))
        type("ra")
        pause()
        type("rapor")
        pause()
        assertEquals(listOf(TASK), state.results)

        slow.complete(Unit)
        runCurrent()

        assertEquals(listOf(TASK), state.results)
        assertFalse(state.isLoading)
    }

    @Test
    fun aLateFailure_isIgnoredToo_andClearingTheTextDropsTheRunningSearch() = scope.runTest {
        val slow = CompletableDeferred<Unit>()
        repository.gates["ra"] = slow
        repository.answers["ra"] = Result.failure(Exception("offline"))
        type("ra")
        pause()
        type("")

        slow.complete(Unit)
        runCurrent()

        assertEquals(TaskSearchUiState(), state)
    }

    @Test
    fun filters_combineWithTheText_applyAtOnce_andClearInOneTap() = scope.runTest {
        type("rapor")
        pause()
        viewModel.onEvent(TaskSearchEvent.StatusSelected(TaskStatusFilter.OVERDUE))
        runCurrent()
        viewModel.onEvent(TaskSearchEvent.CategorySelected(TaskCategory.WORK))
        runCurrent()
        viewModel.onEvent(TaskSearchEvent.PrioritySelected(TaskPriority.HIGH))
        runCurrent()

        val all = TaskSearchFilter("rapor", TaskStatusFilter.OVERDUE, TaskCategory.WORK, TaskPriority.HIGH)
        assertEquals(all, repository.searches.last())
        assertEquals(4, repository.searches.size)

        viewModel.onEvent(TaskSearchEvent.FiltersCleared)
        runCurrent()
        assertEquals(TaskSearchFilter("rapor"), repository.searches.last())
        assertFalse(state.filter.hasFilters)
    }

    @Test
    fun aFilterAlone_searches_andClearingItGoesBackToTheStart() = scope.runTest {
        viewModel.onEvent(TaskSearchEvent.StatusSelected(TaskStatusFilter.COMPLETED))
        runCurrent()
        assertEquals(emptyList(), state.results)

        viewModel.onEvent(TaskSearchEvent.FiltersCleared)
        runCurrent()
        assertEquals(TaskSearchUiState(), state)
        assertEquals(1, repository.searches.size)
    }

    @Test
    fun aFailedSearch_showsAnError_andRetrySearchesAgain() = scope.runTest {
        repository.answers["rapor"] = Result.failure(Exception("offline"))
        type("rapor")
        pause()
        assertEquals(PlannerStrings.SEARCH_ERROR_MESSAGE, state.errorMessage)
        assertNull(state.results)
        assertFalse(state.isLoading)

        repository.answers["rapor"] = Result.success(listOf(TASK))
        viewModel.onEvent(TaskSearchEvent.RetryClicked)
        runCurrent()
        assertNull(state.errorMessage)
        assertEquals(listOf(TASK), state.results)
    }

    @Test
    fun comingBack_keepsTheSearch_andRefreshesQuietly() = scope.runTest {
        repository.answers["rapor"] = Result.success(listOf(TASK, OTHER_TASK))
        type("rapor")
        pause()
        val filter = state.filter

        repository.answers["rapor"] = Result.success(listOf(OTHER_TASK))
        viewModel.onEvent(TaskSearchEvent.ScreenResumed)
        assertFalse(state.isLoading)
        runCurrent()
        assertEquals(filter, state.filter)
        assertEquals(listOf(OTHER_TASK), state.results)

        repository.answers["rapor"] = Result.failure(Exception("offline"))
        viewModel.onEvent(TaskSearchEvent.ScreenResumed)
        runCurrent()
        assertEquals(listOf(OTHER_TASK), state.results)
        assertNull(state.errorMessage)
    }

    /** Ignores cancellation while a gate is closed, like a request whose answer is already on its way. */
    private class FakeSearchRepository : PlannerRepository by RecordingPlannerRepository() {
        val searches = mutableListOf<TaskSearchFilter>()
        val answers = mutableMapOf<String, Result<List<Task>>>()
        val gates = mutableMapOf<String, CompletableDeferred<Unit>>()

        override suspend fun searchTasks(filter: TaskSearchFilter): Result<List<Task>> {
            searches += filter
            val answer = answers[filter.query] ?: Result.success(emptyList())
            withContext(NonCancellable) { gates[filter.query]?.await() }
            return answer
        }
    }

    private companion object {
        val TASK = Task(
            id = "task-1",
            title = "Rapor",
            description = null,
            dueDate = TaskDueDate(LocalDate(2026, 12, 21), null),
            priority = TaskPriority.MEDIUM,
            category = TaskCategory.WORK,
            status = TaskStatus.TODO,
            source = TaskSource.PLANNER,
            createdAt = LocalDate(2026, 12, 1),
        )
        val OTHER_TASK = TASK.copy(id = "task-2")
    }
}
