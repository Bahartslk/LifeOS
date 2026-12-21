package com.lifeos.app.features.travel.presentation

import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDetail
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSource
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.domain.repository.PlannerRepository
import com.lifeos.app.features.planner.domain.usecase.GetTaskDetailUseCase
import com.lifeos.app.features.planner.presentation.RecordingPlannerRepository
import com.lifeos.app.features.travel.RecordingTravelRepository
import com.lifeos.app.features.travel.data.datasource.FakeTravelDataSource
import com.lifeos.app.features.travel.domain.model.TripNotFoundException
import com.lifeos.app.features.travel.domain.usecase.DeleteTripUseCase
import com.lifeos.app.features.travel.domain.usecase.GetTripDetailUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which Planner tasks Trip Details shows, and deleting or editing the trip from it. */
@OptIn(ExperimentalCoroutinesApi::class)
class TravelDetailViewModelTest {

    /** Planner's tasks by id; any other id fails like a deleted task. */
    private val tasks = mutableMapOf<String, Task>()
    private val requestedIds = mutableListOf<String>()
    private val planner = object : PlannerRepository by RecordingPlannerRepository() {
        override suspend fun getTaskDetail(taskId: String): Result<TaskDetail> {
            requestedIds += taskId
            return tasks[taskId]?.let { Result.success(TaskDetail(it)) } ?: Result.failure(Exception("404"))
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun onlyTheTripsOwnTasks_areShown_inDateOrder() {
        addTask("late", day = 12)
        addTask("early", day = 10)
        addTask("other-trip", day = 11)

        val state = stateFor(linkedTaskIds = listOf("late", "early"))

        assertEquals(listOf("early", "late"), state.relatedTasks.map { it.id })
        assertFalse("other-trip" in requestedIds)
    }

    @Test
    fun withoutALink_noTaskIsShown_orEvenAskedFor() {
        addTask("other-trip", day = 11)

        val state = stateFor(linkedTaskIds = emptyList())

        assertTrue(state.relatedTasks.isEmpty())
        assertTrue(requestedIds.isEmpty())
    }

    @Test
    fun aTaskThatCannotBeLoaded_isLeftOut_andTheTripStays() {
        addTask("kept", day = 10)

        val state = stateFor(linkedTaskIds = listOf("deleted", "kept"))

        assertEquals(listOf("kept"), state.relatedTasks.map { it.id })
        assertEquals("trip-cappadocia", state.detail?.trip?.id)
        assertNull(state.errorMessage)
    }

    @Test
    fun delete_asksFirst_thenGoesBackToTheList() = runTest {
        val repository = RecordingTravelRepository()
        val viewModel = viewModel(repository)

        viewModel.onEvent(TravelDetailEvent.DeleteClicked)
        assertTrue(viewModel.uiState.value.isDeleteConfirmationVisible)
        viewModel.onEvent(TravelDetailEvent.DeleteDismissed)
        assertFalse(viewModel.uiState.value.isDeleteConfirmationVisible)
        assertTrue(repository.deletedIds.isEmpty())

        viewModel.onEvent(TravelDetailEvent.DeleteClicked)
        viewModel.onEvent(TravelDetailEvent.DeleteConfirmed)
        viewModel.onEvent(TravelDetailEvent.DeleteConfirmed)

        assertEquals(listOf("trip-cappadocia"), repository.deletedIds)
        assertEquals(TravelDetailAction.NavigateBack, viewModel.actions.first())
    }

    @Test
    fun aFailedDelete_keepsTheTrip_andCanBeTriedAgain() = runTest {
        val repository = RecordingTravelRepository().apply { deleteResult = Result.failure(Exception("offline")) }
        val viewModel = viewModel(repository)

        viewModel.onEvent(TravelDetailEvent.DeleteConfirmed)

        assertEquals(
            TravelDetailAction.ShowMessage(TravelStrings.DELETE_ERROR_MESSAGE),
            viewModel.actions.first(),
        )
        assertFalse(viewModel.uiState.value.isDeleting)
        assertEquals("trip-cappadocia", viewModel.uiState.value.detail?.trip?.id)
    }

    @Test
    fun aTripDeletedElsewhere_goesBackToTheListToo() = runTest {
        val repository = RecordingTravelRepository().apply {
            deleteResult = Result.failure(TripNotFoundException("trip-cappadocia"))
        }
        val viewModel = viewModel(repository)

        viewModel.onEvent(TravelDetailEvent.DeleteConfirmed)

        assertEquals(TravelDetailAction.NavigateBack, viewModel.actions.first())
    }

    @Test
    fun afterAnEdit_theTripIsLoadedAgain_andThePackingTicksStay() = runTest {
        val repository = RecordingTravelRepository()
        val viewModel = viewModel(repository)
        val itemId = viewModel.uiState.value.detail!!.packingCategories.flatMap { it.items }.first { !it.isChecked }.id
        viewModel.onEvent(TravelDetailEvent.PackingItemToggled(itemId))

        // Coming back from anywhere else doesn't load anything.
        viewModel.onEvent(TravelDetailEvent.ScreenResumed)
        assertEquals(1, repository.loadCount)

        viewModel.onEvent(TravelDetailEvent.EditClicked)
        assertEquals(TravelDetailAction.NavigateToEdit("trip-cappadocia"), viewModel.actions.first())
        repository.detail = repository.detail.map { it.copy(title = "Balon Turu") }
        viewModel.onEvent(TravelDetailEvent.ScreenResumed)
        viewModel.onEvent(TravelDetailEvent.ScreenResumed)

        assertEquals(2, repository.loadCount)
        val detail = viewModel.uiState.value.detail!!
        assertEquals("Balon Turu", detail.title)
        assertTrue(detail.packingCategories.flatMap { it.items }.single { it.id == itemId }.isChecked)
    }

    private fun stateFor(linkedTaskIds: List<String>): TravelDetailUiState {
        val detail = FakeTravelDataSource().getTripDetail().copy(linkedTaskIds = linkedTaskIds)
        return viewModel(RecordingTravelRepository(Result.success(detail))).uiState.value
    }

    private fun viewModel(repository: RecordingTravelRepository) = TravelDetailViewModel(
        tripId = "trip-cappadocia",
        getTripDetail = GetTripDetailUseCase(repository),
        getTaskDetail = GetTaskDetailUseCase(planner),
        deleteTrip = DeleteTripUseCase(repository),
    )

    private fun addTask(id: String, day: Int) {
        tasks[id] = Task(
            id = id,
            title = id,
            description = null,
            dueDate = TaskDueDate(LocalDate(2026, 11, day)),
            priority = TaskPriority.MEDIUM,
            category = TaskCategory.TRAVEL,
            status = TaskStatus.TODO,
            source = TaskSource.TRAVEL,
            createdAt = LocalDate(2026, 11, 1),
        )
    }
}
