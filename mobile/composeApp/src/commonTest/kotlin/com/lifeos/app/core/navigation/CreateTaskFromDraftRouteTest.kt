package com.lifeos.app.core.navigation

import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskType
import io.ktor.http.parseQueryString
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CreateTaskFromDraftRouteTest {

    private fun roundTrip(draft: TaskDraft): TaskDraft? {
        val query = parseQueryString(Destination.CreateTaskFromDraft.createRoute(draft).substringAfter("?"))
        return Destination.CreateTaskFromDraft.draftFrom { query[it] }
    }

    @Test
    fun aDraft_survivesTheRoute_evenWithSpecialCharactersInTheTitle() {
        val meeting = TaskDraft(
            TaskType.MEETING, "Ar&Ge / %50 bütçe? görüşme + çay", LocalDate(2026, 12, 25), LocalTime(20, 0), 0,
        )
        assertEquals(meeting, roundTrip(meeting))

        val allDay = TaskDraft(TaskType.TASK, "Alışveriş", LocalDate(2026, 12, 21), null, null)
        assertEquals(allDay, roundTrip(allDay))
    }

    @Test
    fun withoutADate_thereIsNoDraft() {
        assertNull(Destination.CreateTaskFromDraft.draftFrom { "" })
    }
}
