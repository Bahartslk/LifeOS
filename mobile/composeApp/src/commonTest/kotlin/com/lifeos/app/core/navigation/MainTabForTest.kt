package com.lifeos.app.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MainTabForTest {

    @Test
    fun everyScreen_selectsItsOwnTab() {
        val expected = mapOf(
            Destination.Dashboard to Destination.Dashboard,
            Destination.WeeklyReport to Destination.Dashboard,
            Destination.Travel to Destination.Travel,
            Destination.TripDetail to Destination.Travel,
            Destination.EditTrip to Destination.Travel,
            Destination.CreateTravel to Destination.Travel,
            Destination.Planner to Destination.Planner,
            Destination.TaskDetail to Destination.Planner,
            Destination.CreateTask to Destination.Planner,
            Destination.CreateTaskFromDraft to Destination.Planner,
            Destination.EditTask to Destination.Planner,
            Destination.Calendar to Destination.Planner,
            Destination.TaskSearch to Destination.Planner,
            Destination.AiChat to Destination.AiChat,
            Destination.AiConversation to Destination.AiChat,
            Destination.Profile to Destination.Profile,
            Destination.ChangePassword to Destination.Profile,
        )

        assertEquals(expected, expected.mapValues { (screen, _) -> mainTabFor(screen.route) })
    }

    @Test
    fun noScreenYet_selectsNoTab() = assertNull(mainTabFor(null))
}
