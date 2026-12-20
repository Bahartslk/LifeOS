package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The AI plan's short summary, with a reminder that it is only a suggestion. */
@Composable
fun AiSummaryCard(
    summary: String,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        AiCardHeader(title = TravelStrings.AI_SUMMARY_TITLE)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Text(text = summary, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Text(
            text = TravelStrings.AI_SUGGESTION_NOTE,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun AiSummaryCardPreview() {
    LifeOSTheme {
        AiSummaryCard(summary = "İki günde vadileri ve yeraltı şehirlerini sakin bir tempoda gezebilirsin.")
    }
}
