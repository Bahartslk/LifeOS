package com.lifeos.app.features.weeklyreport.presentation

import com.lifeos.app.features.ai.domain.model.AiQuotaExceededException
import com.lifeos.app.features.ai.presentation.AiAssistantStrings
import com.lifeos.app.features.weeklyreport.domain.model.DayCount
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyCommentLimitReachedException
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport
import com.lifeos.app.features.weeklyreport.domain.repository.WeeklyReportRepository
import com.lifeos.app.features.weeklyreport.domain.usecase.GetWeeklyCommentUseCase
import com.lifeos.app.features.weeklyreport.domain.usecase.GetWeeklyReportUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WeeklyReportViewModelTest {

    private val repository = FakeWeeklyReportRepository()
    private lateinit var viewModel: WeeklyReportViewModel
    private val state get() = viewModel.uiState.value

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = WeeklyReportViewModel(GetWeeklyReportUseCase(repository), GetWeeklyCommentUseCase(repository))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun resume() = viewModel.onEvent(WeeklyReportEvent.ScreenResumed)
    private fun askForComment() = viewModel.onEvent(WeeklyReportEvent.CommentClicked)

    @Test
    fun opening_loadsTheReport_andNeverAsksTheAi() {
        assertTrue(state.isLoading)

        resume()

        assertEquals(REPORT, state.report)
        assertFalse(state.isLoading)
        assertEquals(WeeklyCommentState.Idle, state.comment)
        assertEquals(0, repository.commentCalls)
    }

    @Test
    fun aFailedFirstLoad_showsAnError_andRetryLoads() {
        repository.report = Result.failure(Exception("offline"))
        resume()
        assertEquals(WeeklyReportStrings.LOAD_ERROR_MESSAGE, state.errorMessage)
        assertFalse(state.isLoading)

        repository.report = Result.success(REPORT)
        viewModel.onEvent(WeeklyReportEvent.RetryClicked)
        assertEquals(REPORT, state.report)
        assertNull(state.errorMessage)
    }

    @Test
    fun comingBack_refreshesTheNumbers_andAFailedRefreshKeepsThem() {
        resume()
        val updated = REPORT.copy(completedCount = 5)
        repository.report = Result.success(updated)
        resume()
        assertEquals(updated, state.report)

        repository.report = Result.failure(Exception("offline"))
        resume()
        assertEquals(updated, state.report)
        assertNull(state.errorMessage)
    }

    @Test
    fun comment_isAskedOncePerTap_andStaysWhileTheNumbersAreTheSame() {
        resume()
        val gate = CompletableDeferred<Unit>()
        repository.commentGate = gate
        askForComment()
        askForComment()
        assertEquals(WeeklyCommentState.Loading, state.comment)
        gate.complete(Unit)

        assertEquals(1, repository.commentCalls)
        assertEquals(WeeklyCommentState.Loaded(COMMENT), state.comment)
        resume()
        assertEquals(WeeklyCommentState.Loaded(COMMENT), state.comment)
    }

    @Test
    fun comment_goesAway_whenTheNumbersChange() {
        resume()
        askForComment()
        repository.report = Result.success(REPORT.copy(completedCount = 5))

        resume()

        assertEquals(WeeklyCommentState.Idle, state.comment)
    }

    @Test
    fun aFailedComment_keepsTheReport_andSaysWhy() {
        resume()
        val expected = mapOf(
            Exception("503") to WeeklyCommentState.Failed(WeeklyReportStrings.COMMENT_ERROR_MESSAGE, canRetry = true),
            AiQuotaExceededException() to
                WeeklyCommentState.Failed(AiAssistantStrings.AI_QUOTA_EXCEEDED_MESSAGE, canRetry = true),
            WeeklyCommentLimitReachedException() to
                WeeklyCommentState.Failed(WeeklyReportStrings.COMMENT_LIMIT_MESSAGE, canRetry = false),
        )
        expected.forEach { (error, commentState) ->
            repository.comment = Result.failure(error)
            askForComment()
            assertEquals(commentState, state.comment)
            assertEquals(REPORT, state.report)
            assertNull(state.errorMessage)
        }
    }

    @Test
    fun withoutEnoughData_theAiIsNotAsked() {
        repository.report = Result.success(REPORT.copy(canComment = false))
        resume()

        askForComment()

        assertEquals(0, repository.commentCalls)
    }

    @Test
    fun isEmpty_onlyWhenThereIsNothingAtAll() {
        val nothing = REPORT.copy(completedCount = 0, completedDifference = 0, dueCount = 0)
        assertTrue(nothing.isEmpty)
        assertFalse(nothing.copy(completedDifference = -2).isEmpty)
        assertFalse(nothing.copy(dueCount = 1).isEmpty)
    }

    @Test
    fun texts_describeTheDifferenceAndEveryDay() {
        assertEquals("Önceki 7 günden 2 fazla", WeeklyReportStrings.difference(2))
        assertEquals("Önceki 7 günden 3 az", WeeklyReportStrings.difference(-3))
        assertEquals("Önceki 7 günle aynı", WeeklyReportStrings.difference(0))
        assertEquals(
            "Gün gün tamamlanan görevler. 20 Aralık Pazar: 0, 21 Aralık Pazartesi: 2",
            WeeklyReportStrings.chartDescription(REPORT.days),
        )
    }

    private companion object {
        val REPORT = WeeklyReport(
            days = listOf(DayCount(LocalDate(2026, 12, 20), 0), DayCount(LocalDate(2026, 12, 21), 2)),
            completedCount = 2,
            completedDifference = 2,
            dueCount = 3,
            dueCompletedCount = 1,
            dueOverdueCount = 1,
            categories = emptyList(),
            canComment = true,
        )
        val COMMENT = WeeklyComment("Güzel gidiyorsun.", "Böyle devam et.", remainingComments = 2)
    }

    private class FakeWeeklyReportRepository : WeeklyReportRepository {
        var report: Result<WeeklyReport> = Result.success(REPORT)
        var comment: Result<WeeklyComment?> = Result.success(COMMENT)
        var commentGate: CompletableDeferred<Unit>? = null
        var commentCalls = 0

        override suspend fun getReport(): Result<WeeklyReport> = report

        override suspend fun getComment(): Result<WeeklyComment?> {
            commentCalls++
            commentGate?.await()
            return comment
        }
    }
}
