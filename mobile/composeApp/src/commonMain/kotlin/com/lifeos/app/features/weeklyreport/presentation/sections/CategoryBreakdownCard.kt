package com.lifeos.app.features.weeklyreport.presentation.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.theme.LifeOSPillShape
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.features.planner.presentation.sections.toLabel
import com.lifeos.app.features.weeklyreport.domain.model.CategoryCount
import com.lifeos.app.features.weeklyreport.presentation.WeeklyReportStrings

/** The finished tasks by category; each bar is its share of all of them. */
@Composable
internal fun CategoryBreakdownCard(categories: List<CategoryCount>, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md)) {
            Text(
                text = WeeklyReportStrings.CATEGORIES_TITLE,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (categories.isEmpty()) {
                Text(
                    text = WeeklyReportStrings.CATEGORIES_EMPTY,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val total = categories.sumOf { it.completedCount }
            categories.forEach { CategoryRow(it, share = it.completedCount.toFloat() / total) }
        }
    }
}

@Composable
private fun CategoryRow(item: CategoryCount, share: Float) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
            Text(
                text = item.category.toLabel(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(text = "${item.completedCount}", style = MaterialTheme.typography.titleSmall)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(LifeOSSpacing.sm)
                .clip(LifeOSPillShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(share)
                    .height(LifeOSSpacing.sm)
                    .clip(LifeOSPillShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
