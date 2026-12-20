package com.lifeos.app.features.ai.domain.usecase

import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskType
import com.lifeos.app.features.planner.domain.usecase.CreateTaskUseCase
import com.lifeos.app.features.planner.presentation.RecordingPlannerRepository
import com.lifeos.app.features.planner.presentation.fixedClock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "Now" is 15:00 in Istanbul on 20 December 2026. */
class AddSuggestedTaskUseCaseTest {

    private val repository = RecordingPlannerRepository()
    private val useCase = AddSuggestedTaskUseCase(
        createTask = CreateTaskUseCase(repository),
        clock = fixedClock("2026-12-20T12:00:00Z"),
        timeZone = { TimeZone.of("Europe/Istanbul") },
    )

    private fun draft(time: LocalTime?, reminder: Int? = null, date: LocalDate = LocalDate(2026, 12, 20)) =
        TaskDraft(TaskType.MEETING, "Toplantı", date, time, reminder)

    @Test
    fun savesExactlyWhatTheCardShows_withTheFormsDefaults() = runTest {
        useCase(draft(LocalTime(20, 0), reminder = 0))

        val request = repository.requests.single()
        assertEquals("Toplantı", request.title)
        assertEquals(TaskType.MEETING, request.type)
        assertEquals(LocalDate(2026, 12, 20), request.dueDate.date)
        assertEquals(LocalTime(20, 0), request.dueDate.time)
        assertEquals(0, request.reminderMinutesBefore)
        assertEquals(TaskPriority.MEDIUM, request.priority)
        assertEquals(TaskCategory.PERSONAL, request.category)
    }

    @Test
    fun aPassedTimeReminderOrDay_isPast() {
        assertTrue(useCase.isPast(draft(LocalTime(14, 59))))
        assertTrue(useCase.isPast(draft(LocalTime(15, 5), reminder = 10)))
        assertTrue(useCase.isPast(draft(time = null, date = LocalDate(2026, 12, 19))))
    }

    @Test
    fun anUpcomingTime_orToday_isNot() {
        assertFalse(useCase.isPast(draft(LocalTime(15, 5), reminder = 0)))
        assertFalse(useCase.isPast(draft(time = null)))
    }
}
