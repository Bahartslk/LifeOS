package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppIcon
import com.lifeos.app.core.designsystem.theme.LifeOSSize
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The AI plan's practical tips. */
@Composable
fun TravelTipsSection(tips: List<String>, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Text(text = TravelStrings.TRAVEL_TIPS_TITLE, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
            tips.forEach { tip ->
                Row(verticalAlignment = Alignment.Top) {
                    AppIcon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        size = LifeOSSize.iconSmall,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(LifeOSSpacing.sm))
                    Text(text = tip, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Preview
@Composable
private fun TravelTipsSectionPreview() {
    LifeOSTheme {
        TravelTipsSection(tips = listOf("Rahat yürüyüş ayakkabısı giy.", "Yanına biraz nakit al."))
    }
}
