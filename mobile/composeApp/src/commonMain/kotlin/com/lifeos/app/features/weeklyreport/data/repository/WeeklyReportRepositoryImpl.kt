package com.lifeos.app.features.weeklyreport.data.repository

import com.lifeos.app.core.network.ApiException
import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.weeklyreport.data.dto.WeeklyReportDto
import com.lifeos.app.features.weeklyreport.data.remote.WeeklyReportRemoteDataSource
import com.lifeos.app.features.weeklyreport.domain.model.CategoryCount
import com.lifeos.app.features.weeklyreport.domain.model.DayCount
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyCommentLimitReachedException
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport
import com.lifeos.app.features.weeklyreport.domain.repository.WeeklyReportRepository
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate

class WeeklyReportRepositoryImpl(private val remoteDataSource: WeeklyReportRemoteDataSource) : WeeklyReportRepository {

    override suspend fun getReport(): Result<WeeklyReport> = try {
        Result.success(remoteDataSource.getReport().toDomain())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun getComment(): Result<WeeklyComment?> = try {
        val response = remoteDataSource.getComment()
        val comment = response.comment
        val suggestion = response.suggestion
        Result.success(
            if (comment == null || suggestion == null) {
                null
            } else {
                WeeklyComment(comment, suggestion, response.remainingComments)
            },
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.toCommentFailure())
    }

    /** A `429` is either the user's daily comment limit (it has a `code`) or the AI provider's quota. */
    private fun Exception.toCommentFailure(): Exception = when {
        this !is ApiException || statusCode != HttpStatusCode.TooManyRequests.value -> this
        code == COMMENT_LIMIT_REACHED_CODE -> WeeklyCommentLimitReachedException(this)
        else -> AiQuotaExceededException(this)
    }

    private companion object {
        const val COMMENT_LIMIT_REACHED_CODE = "WEEKLY_COMMENT_DAILY_LIMIT_REACHED"
    }
}

private fun WeeklyReportDto.toDomain() = WeeklyReport(
    days = days.map { DayCount(LocalDate.parse(it.date), it.completedCount) },
    completedCount = completedCount,
    completedDifference = completedDifference,
    dueCount = dueCount,
    dueCompletedCount = dueCompletedCount,
    dueOverdueCount = dueOverdueCount,
    categories = categories.map { CategoryCount(TaskCategory.valueOf(it.category), it.completedCount) },
    canComment = canComment,
)
