package com.lifeos.app.features.planner.presentation.sections

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.lifeos.app.core.designsystem.components.SuggestionChip
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.planner.domain.model.TaskCategory
import com.lifeos.app.features.planner.domain.model.TaskPriority
import com.lifeos.app.features.planner.domain.model.TaskSearchFilter
import com.lifeos.app.features.planner.domain.model.TaskStatusFilter
import com.lifeos.app.features.planner.presentation.PlannerStrings
import com.lifeos.app.features.planner.presentation.TaskSearchEvent
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * Task Search's status, category and priority filters: one line each, which
 * scrolls sideways instead of wrapping, so the results keep most of a small
 * screen. The clear button is there only while a filter is on.
 */
@Composable
internal fun TaskSearchFilters(
    filter: TaskSearchFilter,
    onEvent: (TaskSearchEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
        FilterRow(
            options = TaskStatusFilter.entries,
            selected = filter.status,
            anyLabel = PlannerStrings.CATEGORY_ALL,
            labelFor = { it.toLabel() },
            onSelected = { onEvent(TaskSearchEvent.StatusSelected(it)) },
        )
        FilterRow(
            options = TaskCategory.entries,
            selected = filter.category,
            anyLabel = PlannerStrings.SEARCH_ANY_CATEGORY,
            labelFor = { it.toLabel() },
            onSelected = { onEvent(TaskSearchEvent.CategorySelected(it)) },
        )
        FilterRow(
            options = TaskPriority.entries,
            selected = filter.priority,
            anyLabel = PlannerStrings.SEARCH_ANY_PRIORITY,
            labelFor = { it.toLabel() },
            onSelected = { onEvent(TaskSearchEvent.PrioritySelected(it)) },
        )
        if (filter.hasFilters) {
            TextButton(
                onClick = { onEvent(TaskSearchEvent.FiltersCleared) },
                modifier = Modifier.padding(horizontal = LifeOSSpacing.sm),
            ) {
                Text(PlannerStrings.SEARCH_CLEAR_FILTERS)
            }
        }
    }
}

@Composable
private fun <T : Any> FilterRow(
    options: List<T>,
    selected: T?,
    anyLabel: String,
    labelFor: (T) -> String,
    onSelected: (T?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = LifeOSSpacing.lg)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
    ) {
        (listOf<T?>(null) + options).forEach { option ->
            SuggestionChip(
                label = option?.let(labelFor) ?: anyLabel,
                selected = option == selected,
                onClick = { onSelected(option) },
                modifier = Modifier.semantics { this.selected = option == selected },
            )
        }
    }
}

private fun TaskStatusFilter.toLabel(): String = when (this) {
    TaskStatusFilter.PENDING -> PlannerStrings.TASK_STATUS_TODO_LABEL
    TaskStatusFilter.COMPLETED -> PlannerStrings.SEARCH_STATUS_COMPLETED
    TaskStatusFilter.OVERDUE -> PlannerStrings.SEARCH_STATUS_OVERDUE
}

@Preview
@Composable
private fun TaskSearchFiltersPreview() {
    LifeOSTheme {
        TaskSearchFilters(filter = TaskSearchFilter(status = TaskStatusFilter.OVERDUE), onEvent = {})
    }
}
