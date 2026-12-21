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
import com.lifeos.app.features.travel.data.datasource.FakeTravelDataSource
import com.lifeos.app.features.travel.domain.model.TravelListData
import com.lifeos.app.features.travel.domain.model.TripDetail
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.domain.model.UpdateTripRequest
import com.lifeos.app.features.travel.domain.repository.TravelRepository
import com.lifeos.app.features.travel.domain.usecase.GetTripDetailUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which Planner tasks Trip Details shows. */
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

    private fun stateFor(linkedTaskIds: List<String>): TravelDetailUiState {
        val detail = FakeTravelDataSource().getTripDetail().copy(linkedTaskIds = linkedTaskIds)
        return TravelDetailViewModel(
            tripId = "trip-cappadocia",
            getTripDetail = GetTripDetailUseCase(OneTripRepository(detail)),
            getTaskDetail = GetTaskDetailUseCase(planner),
        ).uiState.value
    }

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

    private class OneTripRepository(private val detail: TripDetail) : TravelRepository {
        override suspend fun getTripDetail(tripId: String): Result<TripDetail> = Result.success(detail)
        override suspend fun getTravelList(): Result<TravelListData> = error("unused")
        override suspend fun saveTrip(draft: TripDraft): Result<String> = error("unused")
        override suspend fun updateTrip(tripId: String, request: UpdateTripRequest): Result<Unit> = error("unused")
        override suspend fun deleteTrip(tripId: String): Result<Unit> = error("unused")
    }
}
