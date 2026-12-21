package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTextStyles
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.domain.model.TravelStatistics
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * "Quick Statistics" (this task's requirement, not literally pictured in
 * travel-list.png — see this feature's "Deviations from Stitch" note):
 * three stat tiles, following the same [AppCard] tile pattern Home's
 * Overview section already established. When the screen is too narrow for the
 * text size, the tiles would break words in half, so the numbers are listed
 * under each other in one card instead.
 */
@Composable
fun TravelStatisticsSection(
    statistics: TravelStatistics,
    modifier: Modifier = Modifier,
) {
    val stats = listOf(
        TravelStrings.STAT_TOTAL_TRIPS to statistics.totalTripCount,
        TravelStrings.STAT_COUNTRIES_VISITED to statistics.countriesVisitedCount,
        TravelStrings.STAT_UPCOMING_TRIPS to statistics.upcomingTripCount,
    )
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth / LocalDensity.current.fontScale < MIN_WIDTH_FOR_TILES) {
            StatList(stats)
        } else {
            StatTiles(stats)
        }
    }
}

@Composable
private fun StatTiles(stats: List<Pair<String, Int>>) {
    Row(
        // Equal heights, also when only some of the labels wrap.
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
    ) {
        stats.forEach { (label, value) ->
            AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Text(text = label, style = LifeOSTextStyles.overline)
                Spacer(modifier = Modifier.height(LifeOSSpacing.sm))
                Text(text = value.toString(), style = LifeOSTextStyles.statDisplay)
            }
        }
    }
}

@Composable
private fun StatList(stats: List<Pair<String, Int>>) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        stats.forEach { (label, value) ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = label, style = LifeOSTextStyles.overline, modifier = Modifier.weight(1f))
                Text(text = value.toString(), style = LifeOSTextStyles.statDisplay)
            }
        }
    }
}

/** The narrowest section, at the normal text size, whose tiles fit the labels' longest word. */
private val MIN_WIDTH_FOR_TILES = 340.dp

@Preview
@Composable
private fun TravelStatisticsSectionPreview() {
    LifeOSTheme {
        TravelStatisticsSection(
            statistics = TravelStatistics(
                totalTripCount = 16,
                countriesVisitedCount = 8,
                upcomingTripCount = 2,
            ),
        )
    }
}
