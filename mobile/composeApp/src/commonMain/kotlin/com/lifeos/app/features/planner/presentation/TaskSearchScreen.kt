package com.lifeos.app.features.planner.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lifeos.app.core.date.AppToday
import com.lifeos.app.core.designsystem.components.AppTopBar
import com.lifeos.app.core.designsystem.components.EmptyState
import com.lifeos.app.core.designsystem.components.ErrorView
import com.lifeos.app.core.designsystem.components.SearchField
import com.lifeos.app.core.designsystem.components.SkeletonCard
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.planner.data.datasource.FakePlannerDataSource
import com.lifeos.app.features.planner.domain.model.Task
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.model.TaskStatus
import com.lifeos.app.features.planner.presentation.sections.AgendaTaskCard
import com.lifeos.app.features.planner.presentation.sections.TaskSearchFilters
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

/** Task Search, opened from the agenda's header. Its ViewModel lives on while a result's detail is open. */
@Composable
fun TaskSearchRoute(
    onNavigateBack: () -> Unit,
    onNavigateToTaskDetail: (String) -> Unit,
    viewModel: TaskSearchViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onEvent(TaskSearchEvent.ScreenResumed)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The keyboard opens with the screen, but not again on coming back from a result.
    val searchFocus = remember { FocusRequester() }
    var hasFocusedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hasFocusedOnce) {
            searchFocus.requestFocus()
            hasFocusedOnce = true
        }
    }

    TaskSearchScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        onTaskClick = onNavigateToTaskDetail,
        searchFocus = searchFocus,
    )
}

/** The field stays in place; the filters scroll with the results, leaving room for them above the keyboard. */
@Composable
private fun TaskSearchScreen(
    uiState: TaskSearchUiState,
    onEvent: (TaskSearchEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onTaskClick: (String) -> Unit,
    searchFocus: FocusRequester = remember { FocusRequester() },
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = PlannerStrings.SEARCH_TITLE,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navigationContentDescription = PlannerStrings.BACK_CONTENT_DESCRIPTION,
                onNavigationClick = onNavigateBack,
            )
        },
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues).imePadding()) {
            SearchField(
                value = uiState.filter.query,
                onValueChange = { onEvent(TaskSearchEvent.QueryChanged(it)) },
                placeholder = PlannerStrings.SEARCH_PLACEHOLDER,
                modifier = Modifier.padding(horizontal = LifeOSSpacing.lg).focusRequester(searchFocus),
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = LifeOSSpacing.md),
                verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
            ) {
                item(key = "filters") { TaskSearchFilters(filter = uiState.filter, onEvent = onEvent) }
                searchContent(uiState = uiState, onEvent = onEvent, onTaskClick = onTaskClick)
            }
        }
    }
}

private fun LazyListScope.searchContent(
    uiState: TaskSearchUiState,
    onEvent: (TaskSearchEvent) -> Unit,
    onTaskClick: (String) -> Unit,
) {
    val results = uiState.results
    when {
        uiState.errorMessage != null -> item {
            ErrorView(description = uiState.errorMessage, onRetry = { onEvent(TaskSearchEvent.RetryClicked) })
        }
        uiState.filter.isEmpty -> item {
            EmptyState(
                title = PlannerStrings.SEARCH_START_TITLE,
                description = PlannerStrings.SEARCH_START_DESCRIPTION,
                icon = Icons.Filled.Search,
            )
        }
        results == null -> items(LOADING_SKELETON_COUNT) {
            SkeletonCard(modifier = Modifier.fillMaxWidth().padding(horizontal = LifeOSSpacing.lg))
        }
        else -> {
            if (uiState.isLoading) {
                item(key = "progress") {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = LifeOSSpacing.lg),
                    )
                }
            }
            if (results.isEmpty()) {
                item {
                    EmptyState(
                        title = PlannerStrings.SEARCH_EMPTY_TITLE,
                        description = PlannerStrings.SEARCH_EMPTY_DESCRIPTION,
                        icon = Icons.Filled.SearchOff,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            } else {
                searchResults(results, showCount = !uiState.isLoading, onTaskClick = onTaskClick)
            }
        }
    }
}

private fun LazyListScope.searchResults(results: List<Task>, showCount: Boolean, onTaskClick: (String) -> Unit) {
    if (showCount) item(key = "count") {
        Text(
            text = PlannerStrings.searchResultCount(results.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = LifeOSSpacing.lg)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    items(results, key = { it.id }) { task ->
        AgendaTaskCard(
            task = task,
            onClick = { onTaskClick(task.id) },
            isOverdue = task.status != TaskStatus.DONE && task.dueDate.date < AppToday.date,
            alwaysShowDay = true,
            modifier = Modifier.padding(horizontal = LifeOSSpacing.lg),
        )
    }
}

private const val LOADING_SKELETON_COUNT = 3

@Preview
@Composable
private fun TaskSearchScreenPreview() {
    LifeOSTheme {
        TaskSearchScreen(
            uiState = TaskSearchUiState(
                filter = TaskSearchFilter(query = "toplantı"),
                results = FakePlannerDataSource().getDashboard().todayTasks,
            ),
            onEvent = {},
            onNavigateBack = {},
            onTaskClick = {},
        )
    }
}

@Preview
@Composable
private fun TaskSearchScreenEmptyPreview() {
    LifeOSTheme {
        TaskSearchScreen(
            uiState = TaskSearchUiState(filter = TaskSearchFilter(query = "xyz"), results = emptyList()),
            onEvent = {},
            onNavigateBack = {},
            onTaskClick = {},
        )
    }
}
