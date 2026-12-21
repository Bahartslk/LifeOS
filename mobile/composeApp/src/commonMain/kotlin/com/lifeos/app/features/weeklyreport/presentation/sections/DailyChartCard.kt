package com.lifeos.app.features.weeklyreport.presentation.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.features.weeklyreport.domain.model.DayCount
import com.lifeos.app.features.weeklyreport.presentation.WeeklyReportStrings
import kotlinx.datetime.isoDayNumber

private val MAX_BAR_HEIGHT = 120.dp

/** A day without a finished task still shows a flat line, so it reads as zero rather than missing. */
private val EMPTY_BAR_HEIGHT = 2.dp
private val MAX_BAR_WIDTH = 24.dp
private val BAR_SHAPE = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)

/**
 * Finished tasks per day as 7 bars with their number on top; today, the last
 * one, has a bold label. A screen reader hears the whole chart as one sentence.
 */
@Composable
internal fun DailyChartCard(days: List<DayCount>, modifier: Modifier = Modifier) {
    val highest = days.maxOfOrNull { it.completedCount }?.coerceAtLeast(1) ?: return
    AppCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = WeeklyReportStrings.CHART_TITLE,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(LifeOSSpacing.lg))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = WeeklyReportStrings.chartDescription(days) },
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEachIndexed { index, day ->
                DayBar(
                    day = day,
                    fraction = day.completedCount.toFloat() / highest,
                    isToday = index == days.lastIndex,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DayBar(day: DayCount, fraction: Float, isToday: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.xs),
    ) {
        Text(text = "${day.completedCount}", style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Box(
            modifier = Modifier
                .widthIn(max = MAX_BAR_WIDTH)
                .fillMaxWidth()
                .height(if (day.completedCount == 0) EMPTY_BAR_HEIGHT else MAX_BAR_HEIGHT * fraction)
                .clip(BAR_SHAPE)
                .background(
                    if (day.completedCount == 0) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
        )
        Text(
            text = AppDateFormatter.weekdayShortLabels[day.date.dayOfWeek.isoDayNumber - 1],
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday) FontWeight.Bold else null,
            color = if (isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
