package com.lifeos.app.features.planner.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * A task or meeting that is prepared but not saved, e.g. suggested by the
 * assistant. Create Task can open filled with it.
 */
data class TaskDraft(
    val type: TaskType,
    val title: String,
    val date: LocalDate,
    val time: LocalTime?,
    /** Minutes before [time], 0 = at the time, null = no reminder. */
    val reminderMinutesBefore: Int?,
)
