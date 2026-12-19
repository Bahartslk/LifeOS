package com.lifeos.app.core.designsystem.components

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.date.AppToday
import com.lifeos.app.core.date.PickerDates
import com.lifeos.app.core.designsystem.DesignSystemStrings
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A date text field with Material 3's date picker. The picker opens when
 * the user taps the field (while it isn't already being typed in) or its
 * calendar button; the chosen day is written back as text with
 * [formatDate]. Typing stays possible: after closing the picker, tap the
 * field again to type. The value remains free text owned by the caller,
 * so each form keeps its own parsing and validation; [parseDate] only
 * preselects the typed day in the picker.
 */
@Composable
fun AppDateField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    parseDate: (String) -> LocalDate?,
    formatDate: (LocalDate) -> String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    var isPickerVisible by rememberSaveable { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(interactionSource) {
        var isFocused = false
        var wasFocusedAtPress = false
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is FocusInteraction.Focus -> isFocused = true
                is FocusInteraction.Unfocus -> isFocused = false
                is PressInteraction.Press -> wasFocusedAtPress = isFocused
                // A tap on a field already being typed in only moves the cursor.
                is PressInteraction.Release -> if (!wasFocusedAtPress) isPickerVisible = true
            }
        }
    }

    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingContent = {
            IconButton(onClick = { isPickerVisible = true }) {
                AppIcon(imageVector = Icons.Filled.CalendarMonth, contentDescription = DesignSystemStrings.DATE_PICKER_OPEN)
            }
        },
        isError = isError,
        supportingText = supportingText,
        interactionSource = interactionSource,
    )

    if (isPickerVisible) {
        AppDatePickerDialog(
            initialDate = parseDate(value),
            onConfirm = { date ->
                isPickerVisible = false
                focusManager.clearFocus()
                onValueChange(formatDate(date))
            },
            onDismiss = { isPickerVisible = false },
        )
    }
}

/**
 * Material 3's date picker in Turkish, Monday first
 * ([ProvideTurkishCalendarLocale]), whatever the device language is.
 * [initialDate] is preselected; without it the picker opens on today's
 * month with nothing selected. Days go through [PickerDates] (UTC), so the
 * chosen day never shifts with the time zone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialDate: LocalDate?,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate?.let(PickerDates::toPickerMillis),
        initialDisplayedMonthMillis = PickerDates.toPickerMillis(initialDate ?: AppToday.date),
    )
    val selectedDate = state.selectedDateMillis?.let(PickerDates::fromPickerMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { selectedDate?.let(onConfirm) },
                enabled = selectedDate != null,
            ) {
                Text(DesignSystemStrings.DATE_PICKER_CONFIRM)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(DesignSystemStrings.DATE_PICKER_DISMISS) }
        },
    ) {
        // Inside the dialog: its window provides its own configuration, which would replace one set outside.
        ProvideTurkishCalendarLocale {
            DatePicker(
                state = state,
                title = {
                    Text(
                        text = DesignSystemStrings.DATE_PICKER_TITLE,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    )
                },
                headline = {
                    Text(
                        text = selectedDate?.let(AppDateFormatter::toFullLabel) ?: DesignSystemStrings.DATE_PICKER_TITLE,
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                    )
                },
                // The text-entry mode's labels come from the system language; typing happens in the field instead.
                showModeToggle = false,
            )
        }
    }
}

@Preview
@Composable
private fun AppDateFieldPreview() {
    LifeOSTheme {
        AppDateField(
            value = "19 Aralık 2026",
            onValueChange = {},
            label = "Tarih",
            parseDate = { null },
            formatDate = AppDateFormatter::toFullLabel,
        )
    }
}
