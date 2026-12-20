package com.lifeos.app.features.ai.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.lifeos.app.core.date.RelativeDateFormatter
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.features.ai.domain.model.DailyReminder
import com.lifeos.app.features.ai.presentation.AiAssistantStrings

/**
 * "Hatırlatma önerileri": each AI suggestion with its reason, suggested date
 * and an "Ajandaya ekle" button. The button shows progress while saving and
 * turns into a disabled "Eklendi" once the task exists, so a suggestion can't
 * be added twice. Shows nothing when there are no suggestions.
 */
@Composable
fun AiReminderSuggestions(
    reminders: List<DailyReminder>,
    addingReminders: Set<DailyReminder>,
    addedReminders: Set<DailyReminder>,
    onAddClick: (DailyReminder) -> Unit,
) {
    if (reminders.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
        reminders.forEach { reminder ->
            ReminderSuggestionRow(
                reminder = reminder,
                isAdding = reminder in addingReminders,
                isAdded = reminder in addedReminders,
                onAddClick = { onAddClick(reminder) },
            )
        }
    }
}

@Composable
private fun ReminderSuggestionRow(
    reminder: DailyReminder,
    isAdding: Boolean,
    isAdded: Boolean,
    onAddClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.xs)) {
        Text(text = reminder.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        if (reminder.reason.isNotEmpty()) {
            Text(
                text = reminder.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        reminder.recommendedDate?.let { date ->
            Text(
                text = AiAssistantStrings.reminderDateLabel(RelativeDateFormatter.format(date)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AddToAgendaButton(title = reminder.title, isAdding = isAdding, isAdded = isAdded, onClick = onAddClick)
    }
}
