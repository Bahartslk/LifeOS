package com.lifeos.app.features.ai.presentation.sections

import androidx.compose.runtime.Composable
import com.lifeos.app.features.ai.presentation.AiAssistantStrings

/**
 * "Ajandaya ekle" for something the AI suggested, then "Eklendi". Shared by
 * the Daily Brief's reminder suggestions and the chat's suggested task.
 */
@Composable
fun AddToAgendaButton(title: String, isAdding: Boolean, isAdded: Boolean, onClick: () -> Unit) {
    ConfirmActionButton(
        label = if (isAdded) AiAssistantStrings.REMINDER_ADDED_LABEL else AiAssistantStrings.REMINDER_ADD_ACTION,
        description = if (isAdded) {
            AiAssistantStrings.reminderAddedDescription(title)
        } else {
            AiAssistantStrings.reminderAddDescription(title)
        },
        isWorking = isAdding,
        isDone = isAdded,
        onClick = onClick,
    )
}
