package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.date.AppDateParser
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppDateField
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * "Travel Dates" (create-travel.png / this task's screen content). Each date
 * is "GG.AA.YYYY" text, typed or chosen with Material 3's date picker
 * ([AppDateField]): the picker writes the same shape, which the save step
 * parses back ([AppDateParser.parseNumericDate]).
 */
@Composable
fun TravelDatesSection(
    startDate: String,
    onStartDateChanged: (String) -> Unit,
    endDate: String,
    onEndDateChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Text(text = TravelStrings.DATES_TITLE, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(LifeOSSpacing.lg))
        val startField: @Composable (Modifier) -> Unit = { fieldModifier ->
            TravelDateField(startDate, onStartDateChanged, TravelStrings.DATES_START_LABEL, fieldModifier)
        }
        val endField: @Composable (Modifier) -> Unit = { fieldModifier ->
            TravelDateField(endDate, onEndDateChanged, TravelStrings.DATES_END_LABEL, fieldModifier)
        }
        if (LocalDensity.current.fontScale > MAX_SIDE_BY_SIDE_FONT_SCALE) {
            Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg)) {
                startField(Modifier.fillMaxWidth())
                endField(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
            ) {
                startField(Modifier.weight(1f))
                endField(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TravelDateField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier) {
    AppDateField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        parseDate = AppDateParser::parseNumericDate,
        formatDate = AppDateFormatter::toNumericLabel,
        placeholder = TravelStrings.DATES_PLACEHOLDER,
        modifier = modifier,
    )
}

/** With larger text a half-width field would cut off the year. */
private const val MAX_SIDE_BY_SIDE_FONT_SCALE = 1.2f

@Preview
@Composable
private fun TravelDatesSectionPreview() {
    LifeOSTheme {
        TravelDatesSection(
            startDate = "15.09.2026",
            onStartDateChanged = {},
            endDate = "22.09.2026",
            onEndDateChanged = {},
        )
    }
}
