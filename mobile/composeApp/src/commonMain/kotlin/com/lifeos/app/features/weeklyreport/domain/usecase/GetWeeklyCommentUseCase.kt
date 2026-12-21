package com.lifeos.app.features.weeklyreport.domain.usecase

import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.domain.repository.WeeklyReportRepository

/** Asks for the AI comment; only on the user's own tap. */
class GetWeeklyCommentUseCase(private val repository: WeeklyReportRepository) {
    suspend operator fun invoke(): Result<WeeklyComment?> = repository.getComment()
}
