package com.lifeos.app.features.weeklyreport.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTextStyles
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyReport
import com.lifeos.app.features.weeklyreport.presentation.WeeklyReportStrings

/** The report's headline numbers, one per line so large text never squeezes them. */
@Composable
internal fun ReportSummaryCard(report: WeeklyReport, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md)) {
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(text = WeeklyReportStrings.COMPLETED_LABEL, style = MaterialTheme.typography.titleSmall)
                Text(text = "${report.completedCount}", style = LifeOSTextStyles.statDisplay)
                Text(
                    text = WeeklyReportStrings.difference(report.completedDifference),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
            SummaryRow(WeeklyReportStrings.DUE_LABEL, report.dueCount)
            SummaryRow(WeeklyReportStrings.DUE_COMPLETED_LABEL, report.dueCompletedCount)
            SummaryRow(WeeklyReportStrings.DUE_OVERDUE_LABEL, report.dueOverdueCount)
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(text = "$value", style = MaterialTheme.typography.titleMedium)
    }
}
