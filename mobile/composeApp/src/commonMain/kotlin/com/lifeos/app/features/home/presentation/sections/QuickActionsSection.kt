package com.lifeos.app.features.home.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.QuickActionTile
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.home.presentation.HomeQuickAction
import com.lifeos.app.features.home.presentation.HomeStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The shortcut tiles: "New Task" and "Create Trip" side by side, "Ask AI"
 * and "Weekly Report" across the rows below. home.png also shows "Notes", which is hidden until
 * a notes feature exists (no screen for it is defined in
 * docs/05-screen-inventory.md), rather than a tile that does nothing.
 */
@Composable
fun QuickActionsSection(
    onActionClick: (HomeQuickAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Equal heights, also when only one of the labels wraps.
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
        ) {
            QuickActionTile(
                label = HomeStrings.QUICK_ACTION_NEW_TASK,
                icon = Icons.Filled.AddTask,
                onClick = { onActionClick(HomeQuickAction.NEW_TASK) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            QuickActionTile(
                label = HomeStrings.QUICK_ACTION_CREATE_TRIP,
                icon = Icons.Filled.FlightTakeoff,
                onClick = { onActionClick(HomeQuickAction.CREATE_TRIP) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
        ) {
            QuickActionTile(
                label = HomeStrings.QUICK_ACTION_ASK_AI,
                icon = Icons.Filled.AutoAwesome,
                onClick = { onActionClick(HomeQuickAction.ASK_AI) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        QuickActionTile(
            label = HomeStrings.QUICK_ACTION_WEEKLY_REPORT,
            icon = Icons.Filled.BarChart,
            onClick = { onActionClick(HomeQuickAction.WEEKLY_REPORT) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun QuickActionsSectionPreview() {
    LifeOSTheme {
        QuickActionsSection(onActionClick = {})
    }
}
