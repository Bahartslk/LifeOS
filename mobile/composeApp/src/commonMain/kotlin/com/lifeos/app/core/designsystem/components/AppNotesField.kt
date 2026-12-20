package com.lifeos.app.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A labeled, multi-line free-text field (Create Trip's "Ek Notlar"). Reuses
 * [AppTextField] with its `minLines` parameter rather than a new text-area
 * component. [label]/[placeholder] have no default: "notes" copy is
 * feature-specific.
 */
@Composable
fun AppNotesField(
    notes: String,
    onNotesChanged: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    AppTextField(
        value = notes,
        onValueChange = onNotesChanged,
        label = label,
        placeholder = placeholder,
        modifier = modifier.fillMaxWidth(),
        singleLine = false,
        minLines = NOTES_MIN_LINES,
    )
}

private const val NOTES_MIN_LINES = 4
