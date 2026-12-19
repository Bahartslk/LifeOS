package com.lifeos.app.features.notifications.domain

import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotificationTargetTest {

    @Test
    fun aTaskReminder_opensItsTask() {
        assertEquals(
            NotificationTarget.Task("task-1"),
            NotificationTarget.fromData(mapOf("type" to "TASK_REMINDER", "taskId" to "task-1")),
        )
    }

    @Test
    fun aTaskReminderWithoutATaskId_opensThePlanner() {
        assertEquals(NotificationTarget.Planner, NotificationTarget.fromData(mapOf("type" to "TASK_REMINDER")))
        assertEquals(
            NotificationTarget.Planner,
            NotificationTarget.fromData(mapOf("type" to "TASK_REMINDER", "taskId" to " ")),
        )
    }

    @Test
    fun theDailySummary_opensTheDailyBrief() {
        assertEquals(
            NotificationTarget.DailyBrief,
            NotificationTarget.fromData(mapOf("type" to "DAILY_SUMMARY", "date" to "2026-12-19")),
        )
    }

    @Test
    fun anythingElse_opensNothingInParticular() {
        assertNull(NotificationTarget.fromData(mapOf("type" to "SOMETHING_NEW")))
        assertNull(NotificationTarget.fromData(emptyMap()))
    }
}
