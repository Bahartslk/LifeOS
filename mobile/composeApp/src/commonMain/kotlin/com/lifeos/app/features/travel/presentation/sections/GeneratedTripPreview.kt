package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.data.datasource.FakeTravelDataSource
import com.lifeos.app.features.travel.domain.model.TripDraft
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The generated plan before it is saved, composed from the same sections
 * Travel Detail shows it with afterwards.
 *
 * A plain [Column], not a `LazyColumn` — this is one item inside
 * `CreateTripScreen`'s own `LazyColumn`, and nesting a scrollable list
 * inside another is never correct in Compose.
 */
@Composable
fun GeneratedTripPreview(
    draft: TripDraft,
    expandedDayNumbers: Set<Int>,
    onDayExpandToggle: (Int) -> Unit,
    onPackingItemToggled: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg)) {
        Text(text = TravelStrings.PREVIEW_TITLE, style = MaterialTheme.typography.titleLarge)
        AiSummaryCard(summary = draft.summary.highlightMessage)
        TimelineSection(
            days = draft.itinerary,
            expandedDayNumbers = expandedDayNumbers,
            onDayExpandToggle = onDayExpandToggle,
            onManageBookingClick = {},
        )
        TravelTipsSection(tips = draft.summary.travelTips)
        BudgetSection(budget = draft.budget)
        PackingChecklistSection(categories = draft.packingCategories, onItemToggled = onPackingItemToggled)
    }
}

@Preview
@Composable
private fun GeneratedTripPreviewPreview() {
    LifeOSTheme {
        GeneratedTripPreview(
            draft = FakeTravelDataSource().getTripDraft(),
            expandedDayNumbers = setOf(1),
            onDayExpandToggle = {},
            onPackingItemToggled = {},
        )
    }
}
