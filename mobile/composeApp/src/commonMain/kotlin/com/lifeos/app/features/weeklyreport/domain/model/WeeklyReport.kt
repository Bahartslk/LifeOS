package com.lifeos.app.features.weeklyreport.domain.model

import com.lifeos.app.features.planner.domain.model.TaskCategory
import kotlinx.datetime.LocalDate

/** The last 7 days, today included. Every number is counted by the backend. */
data class WeeklyReport(
    /** 7 days, oldest first; a day without a finished task is there with 0. */
    val days: List<DayCount>,
    val completedCount: Int,
    /** Compared with the 7 days before; negative when fewer. */
    val completedDifference: Int,
    val dueCount: Int,
    val dueCompletedCount: Int,
    val dueOverdueCount: Int,
    /** Finished tasks by category, most first; only categories that have one. */
    val categories: List<CategoryCount>,
    /** Whether there is enough data to ask for an AI comment. */
    val canComment: Boolean,
) {
    /** Nothing finished in either period and nothing due: there is no report to show. */
    val isEmpty: Boolean get() = completedCount == 0 && completedDifference == 0 && dueCount == 0
}

data class DayCount(val date: LocalDate, val completedCount: Int)

data class CategoryCount(val category: TaskCategory, val completedCount: Int)

/** The AI's short comment on the report's numbers, with one suggestion. */
data class WeeklyComment(val comment: String, val suggestion: String, val remainingComments: Int)
