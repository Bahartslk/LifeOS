package com.lifeos.app.features.ai.presentation.sections

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.features.ai.presentation.AiAssistantStrings

/**
 * "Ajandaya ekle" for something the AI suggested: progress while saving,
 * then a disabled "Eklendi", so it can't be added twice. Shared by the Daily
 * Brief's reminder suggestions and the chat's suggested task.
 */
@Composable
fun AddToAgendaButton(title: String, isAdding: Boolean, isAdded: Boolean, onClick: () -> Unit) {
    val description = if (isAdded) {
        AiAssistantStrings.reminderAddedDescription(title)
    } else {
        AiAssistantStrings.reminderAddDescription(title)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = !isAdding && !isAdded,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                isAdding -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                isAdded -> Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            if (isAdding || isAdded) Spacer(Modifier.width(LifeOSSpacing.xs))
            Text(if (isAdded) AiAssistantStrings.REMINDER_ADDED_LABEL else AiAssistantStrings.REMINDER_ADD_ACTION)
        }
    }
}
