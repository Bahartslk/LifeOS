package com.lifeos.app.features.ai.domain.usecase

import com.lifeos.app.features.ai.domain.model.TaskAction
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.domain.usecase.CompleteTaskUseCase
import com.lifeos.app.features.planner.domain.usecase.UpdateTaskUseCase
import com.lifeos.app.features.planner.presentation.RecordingPlannerRepository
import com.lifeos.app.features.planner.presentation.fixedClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "Now" is 15:00 in Istanbul on 20 December 2026. What is sent is covered in `AiChatViewModelTest`. */
class ApplyTaskActionUseCaseTest {

    private val today = LocalDate(2026, 12, 20)
    private val repository = RecordingPlannerRepository()
    private val useCase = ApplyTaskActionUseCase(
        updateTask = UpdateTaskUseCase(repository),
        completeTask = CompleteTaskUseCase(repository),
        clock = fixedClock("2026-12-20T12:00:00Z"),
        timeZone = { TimeZone.of("Europe/Istanbul") },
    )

    private fun move(newDate: LocalDate?, newTime: LocalTime?, time: LocalTime? = LocalTime(10, 0), reminder: Int? = null) =
        TaskAction.Reschedule("t1", "Dişçi", TaskDueDate(today, time), newDate, newTime, reminder)

    @Test
    fun aNewTimeOrItsReminderThatHasPassed_isPast() {
        assertTrue(useCase.isPast(move(newDate = null, newTime = LocalTime(14, 59))))
        assertTrue(useCase.isPast(move(newDate = null, newTime = LocalTime(15, 5), reminder = 10)))
        assertTrue(useCase.isPast(move(newDate = LocalDate(2026, 12, 19), newTime = null, time = null)))
    }

    @Test
    fun theKeptTimeCounts_onTheNewDay() {
        assertFalse(useCase.isPast(move(newDate = LocalDate(2026, 12, 21), newTime = null, reminder = 30)))
        assertFalse(useCase.isPast(move(newDate = null, newTime = LocalTime(16, 0), reminder = 30)))
    }

    @Test
    fun completingAnOverdueTask_needsNoWarning() {
        assertFalse(useCase.isPast(TaskAction.Complete("t1", "Dişçi", TaskDueDate(LocalDate(2026, 12, 1)))))
    }
}
