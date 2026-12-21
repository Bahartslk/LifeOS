package com.lifeos.app.features.weeklyreport.domain.usecase

import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport
import com.lifeos.app.features.weeklyreport.domain.repository.WeeklyReportRepository

/** Loads the last 7 days' numbers; no AI call. */
class GetWeeklyReportUseCase(private val repository: WeeklyReportRepository) {
    suspend operator fun invoke(): Result<WeeklyReport> = repository.getReport()
}
