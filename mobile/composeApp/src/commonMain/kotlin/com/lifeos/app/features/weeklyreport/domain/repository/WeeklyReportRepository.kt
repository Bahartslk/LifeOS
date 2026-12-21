package com.lifeos.app.features.weeklyreport.domain.repository

import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport

interface WeeklyReportRepository {
    suspend fun getReport(): Result<WeeklyReport>

    /**
     * Asks the AI for a comment, which uses one of today's comments. Null when
     * the backend has too little data to ask. Fails with
     * [com.lifeos.app.features.weeklyreport.domain.model.WeeklyCommentLimitReachedException]
     * when today's comments are used up, and with
     * [com.lifeos.app.features.ai.domain.model.AiQuotaExceededException] when
     * the AI provider's quota is.
     */
    suspend fun getComment(): Result<WeeklyComment?>
}
