package com.lifeos.app.features.home.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.SectionHeader
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTextStyles
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.home.domain.model.OverviewStats
import com.lifeos.app.features.home.presentation.HomeStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The "Overview" section (home.png): today's completed tasks and completion
 * rate. The mockup's weekly trend is left out, since no history exists.
 */
@Composable
fun OverviewSection(
    stats: OverviewStats,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(title = HomeStrings.OVERVIEW_TITLE)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))

        // Equal heights, also when only one of the labels wraps.
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
        ) {
            TasksCompletedTile(stats = stats, modifier = Modifier.weight(1f).fillMaxHeight())
            CompletionRateTile(stats = stats, modifier = Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun TasksCompletedTile(stats: OverviewStats, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier) {
        Text(text = HomeStrings.OVERVIEW_TASKS_COMPLETED_LABEL, style = LifeOSTextStyles.overline)
        Spacer(modifier = Modifier.height(LifeOSSpacing.sm))
        Row {
            Text(
                text = "${stats.completedTaskCount}",
                style = LifeOSTextStyles.statDisplay,
            )
            Text(
                text = " / ${stats.totalTaskCount}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.sm))
        LinearProgressIndicator(
            progress = { stats.completionRatio() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CompletionRateTile(stats: OverviewStats, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier) {
        Text(text = HomeStrings.OVERVIEW_COMPLETION_RATE_LABEL, style = LifeOSTextStyles.overline)
        Spacer(modifier = Modifier.height(LifeOSSpacing.sm))
        Text(text = "${stats.completionPercent}%", style = LifeOSTextStyles.statDisplay)
    }
}

private fun OverviewStats.completionRatio(): Float =
    if (totalTaskCount == 0) 0f else completedTaskCount.toFloat() / totalTaskCount.toFloat()

@Preview
@Composable
private fun OverviewSectionPreview() {
    LifeOSTheme {
        OverviewSection(
            stats = OverviewStats(
                completedTaskCount = 18,
                totalTaskCount = 24,
                completionPercent = 75,
            ),
        )
    }
}
