package com.lifeos.app.features.weeklyreport.data.dto

import kotlinx.serialization.Serializable

/** `GET /reports/weekly` (`backend/src/modules/weekly-report/dto/weekly-report-response.dto.ts`). */
@Serializable
data class WeeklyReportDto(
    val days: List<WeeklyReportDayDto>,
    val completedCount: Int,
    val completedDifference: Int,
    val dueCount: Int,
    val dueCompletedCount: Int,
    val dueOverdueCount: Int,
    val categories: List<WeeklyReportCategoryDto>,
    val canComment: Boolean,
)

/** `date` is `YYYY-MM-DD`. */
@Serializable
data class WeeklyReportDayDto(val date: String, val completedCount: Int)

@Serializable
data class WeeklyReportCategoryDto(val category: String, val completedCount: Int)

/** `POST /reports/weekly/comment`; both texts are null when there is too little data. */
@Serializable
data class WeeklyCommentDto(
    val comment: String? = null,
    val suggestion: String? = null,
    val remainingComments: Int,
)
