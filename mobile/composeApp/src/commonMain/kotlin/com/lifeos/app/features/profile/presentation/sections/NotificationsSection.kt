package com.lifeos.app.features.profile.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppIcon
import com.lifeos.app.core.designsystem.components.AppOutlinedButton
import com.lifeos.app.core.designsystem.components.SectionHeader
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.profile.presentation.NotificationSettingsState
import com.lifeos.app.features.profile.presentation.ProfileStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * "Bildirimler": a notice with a shortcut to the system settings when the
 * system blocks LifeOS's notifications, then one switch per push kind the
 * backend actually sends (task/meeting reminders, the 08:00 summary).
 * The switches stay disabled until their values load; when that fails, a
 * notice says why, with "Tekrar dene".
 * Where push isn't available at all (iOS for now), a single line says so.
 */
@Composable
fun NotificationsSection(
    state: NotificationSettingsState,
    onTaskRemindersToggled: (Boolean) -> Unit,
    onDailySummaryToggled: (Boolean) -> Unit,
    onOpenSystemSettingsClick: () -> Unit,
    onRetryLoadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(title = ProfileStrings.NOTIFICATIONS_TITLE)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        AppCard(modifier = Modifier.fillMaxWidth()) {
            if (!state.isPushSupported) {
                Text(
                    text = ProfileStrings.NOTIFICATIONS_UNSUPPORTED,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@AppCard
            }
            Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md)) {
                if (!state.areSystemNotificationsEnabled) {
                    SystemNotificationsOffNotice(onOpenSystemSettingsClick = onOpenSystemSettingsClick)
                }
                state.loadErrorMessage?.let { message ->
                    PreferencesLoadErrorNotice(
                        message = message,
                        isRetrying = state.isLoadingPreferences,
                        onRetryClick = onRetryLoadClick,
                    )
                }
                NotificationSwitchRow(
                    icon = Icons.Filled.Alarm,
                    label = ProfileStrings.TASK_REMINDERS_LABEL,
                    description = ProfileStrings.TASK_REMINDERS_DESCRIPTION,
                    checked = state.taskReminders,
                    enabled = state.arePreferencesLoaded,
                    onCheckedChange = onTaskRemindersToggled,
                )
                NotificationSwitchRow(
                    icon = Icons.Filled.WbSunny,
                    label = ProfileStrings.DAILY_SUMMARY_LABEL,
                    description = ProfileStrings.DAILY_SUMMARY_DESCRIPTION,
                    checked = state.dailySummary,
                    enabled = state.arePreferencesLoaded,
                    onCheckedChange = onDailySummaryToggled,
                )
            }
        }
    }
}

@Composable
private fun SystemNotificationsOffNotice(onOpenSystemSettingsClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(
                imageVector = Icons.Filled.NotificationsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.width(LifeOSSpacing.md))
            Text(
                text = ProfileStrings.NOTIFICATIONS_OFF_TITLE,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(
            text = ProfileStrings.NOTIFICATIONS_OFF_DESCRIPTION,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppOutlinedButton(
            text = ProfileStrings.NOTIFICATIONS_OPEN_SETTINGS,
            onClick = onOpenSystemSettingsClick,
        )
    }
}

/** Why the switches are locked (their values didn't load), with a retry. */
@Composable
private fun PreferencesLoadErrorNotice(message: String, isRetrying: Boolean, onRetryClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        AppOutlinedButton(
            text = ProfileStrings.NOTIFICATION_PREFERENCES_RETRY,
            onClick = onRetryClick,
            enabled = !isRetrying,
        )
    }
}

/** The whole row toggles (a large touch target), announced as one switch. */
@Composable
private fun NotificationSwitchRow(
    icon: ImageVector,
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(LifeOSSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(LifeOSSpacing.sm))
        // Null: the row's `toggleable` handles the tap, so the switch isn't a second target.
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Preview
@Composable
private fun NotificationsSectionPreview() {
    LifeOSTheme {
        NotificationsSection(
            state = NotificationSettingsState(arePreferencesLoaded = true, dailySummary = false),
            onTaskRemindersToggled = {},
            onDailySummaryToggled = {},
            onOpenSystemSettingsClick = {},
            onRetryLoadClick = {},
        )
    }
}

@Preview
@Composable
private fun NotificationsSectionSystemOffPreview() {
    LifeOSTheme(darkTheme = true) {
        NotificationsSection(
            state = NotificationSettingsState(areSystemNotificationsEnabled = false, arePreferencesLoaded = true),
            onTaskRemindersToggled = {},
            onDailySummaryToggled = {},
            onOpenSystemSettingsClick = {},
            onRetryLoadClick = {},
        )
    }
}

@Preview
@Composable
private fun NotificationsSectionLoadErrorPreview() {
    LifeOSTheme {
        NotificationsSection(
            state = NotificationSettingsState(loadErrorMessage = ProfileStrings.NOTIFICATION_PREFERENCES_CONNECTION_ERROR),
            onTaskRemindersToggled = {},
            onDailySummaryToggled = {},
            onOpenSystemSettingsClick = {},
            onRetryLoadClick = {},
        )
    }
}
