package com.lifeos.app.features.weeklyreport.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lifeos.app.core.designsystem.components.AppTopBar
import com.lifeos.app.core.designsystem.components.EmptyState
import com.lifeos.app.core.designsystem.components.ErrorView
import com.lifeos.app.core.designsystem.components.SkeletonListContent
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.weeklyreport.domain.model.CategoryCount
import com.lifeos.app.features.weeklyreport.domain.model.DayCount
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport
import com.lifeos.app.features.weeklyreport.presentation.sections.CategoryBreakdownCard
import com.lifeos.app.features.weeklyreport.presentation.sections.DailyChartCard
import com.lifeos.app.features.weeklyreport.presentation.sections.ReportSummaryCard
import com.lifeos.app.features.weeklyreport.presentation.sections.WeeklyCommentCard
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

/** The weekly report, opened from Home. Resuming also covers the first load. */
@Composable
fun WeeklyReportRoute(
    onNavigateBack: () -> Unit,
    viewModel: WeeklyReportViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onEvent(WeeklyReportEvent.ScreenResumed)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    WeeklyReportScreen(uiState = uiState, onEvent = viewModel::onEvent, onNavigateBack = onNavigateBack)
}

@Composable
private fun WeeklyReportScreen(
    uiState: WeeklyReportUiState,
    onEvent: (WeeklyReportEvent) -> Unit,
    onNavigateBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = WeeklyReportStrings.TITLE,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navigationContentDescription = WeeklyReportStrings.BACK_DESCRIPTION,
                onNavigationClick = onNavigateBack,
            )
        },
    ) { paddingValues ->
        val modifier = Modifier.fillMaxSize().padding(paddingValues)
        when {
            uiState.errorMessage != null -> ErrorView(
                modifier = modifier.verticalScroll(rememberScrollState()),
                description = uiState.errorMessage,
                onRetry = { onEvent(WeeklyReportEvent.RetryClicked) },
            )
            uiState.report == null -> SkeletonListContent(count = LOADING_SKELETON_COUNT, modifier = modifier)
            uiState.report.isEmpty -> EmptyState(
                title = WeeklyReportStrings.EMPTY_TITLE,
                description = WeeklyReportStrings.EMPTY_DESCRIPTION,
                icon = Icons.Filled.BarChart,
                modifier = modifier.verticalScroll(rememberScrollState()),
            )
            else -> Column(
                modifier = modifier.verticalScroll(rememberScrollState()).padding(LifeOSSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg),
            ) {
                Text(
                    text = WeeklyReportStrings.PERIOD,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ReportSummaryCard(uiState.report)
                DailyChartCard(uiState.report.days)
                CategoryBreakdownCard(uiState.report.categories)
                WeeklyCommentCard(
                    state = uiState.comment,
                    canComment = uiState.report.canComment,
                    onRequestClick = { onEvent(WeeklyReportEvent.CommentClicked) },
                )
            }
        }
    }
}

private const val LOADING_SKELETON_COUNT = 3

@Preview
@Composable
private fun WeeklyReportScreenPreview() {
    LifeOSTheme {
        WeeklyReportScreen(
            uiState = WeeklyReportUiState(
                isLoading = false,
                report = WeeklyReport(
                    days = listOf(1, 0, 3, 2, 0, 1, 2).mapIndexed { index, count ->
                        DayCount(LocalDate(2026, 12, 15 + index), count)
                    },
                    completedCount = 9,
                    completedDifference = 2,
                    dueCount = 8,
                    dueCompletedCount = 6,
                    dueOverdueCount = 1,
                    categories = listOf(CategoryCount(TaskCategory.WORK, 6), CategoryCount(TaskCategory.HEALTH, 3)),
                    canComment = true,
                ),
            ),
            onEvent = {},
            onNavigateBack = {},
        )
    }
}

@Preview
@Composable
private fun WeeklyReportScreenErrorPreview() {
    LifeOSTheme {
        WeeklyReportScreen(
            uiState = WeeklyReportUiState(isLoading = false, errorMessage = WeeklyReportStrings.LOAD_ERROR_MESSAGE),
            onEvent = {},
            onNavigateBack = {},
        )
    }
}
