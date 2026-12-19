package com.lifeos.app.features.planner.presentation.sections

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.date.AppDateParser
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppDateField
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.planner.presentation.PlannerStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * "Due Date" (Create Task's requirement): free text with Material 3's date
 * picker ([AppDateField]). Tapping the field or its calendar button opens
 * the picker, which writes the chosen day as "19 Aralık 2026"; typing
 * "Yarın", "bugün 14:00" or "19 aralık 14.00" still works.
 * [com.lifeos.app.features.planner.presentation.CreateTaskViewModel] parses
 * the text with [AppDateParser] before saving and reports an unparseable
 * value as [errorMessage]. A time typed here also fills the time field.
 */
@Composable
fun DueDateField(
    dueDate: String,
    onDueDateChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        AppDateField(
            value = dueDate,
            onValueChange = onDueDateChanged,
            label = PlannerStrings.DUE_DATE_LABEL,
            parseDate = { AppDateParser.parse(it)?.first },
            formatDate = AppDateFormatter::toFullLabel,
            placeholder = PlannerStrings.DUE_DATE_FIELD_PLACEHOLDER,
            isError = errorMessage != null,
            supportingText = errorMessage,
        )
    }
}

@Preview
@Composable
private fun DueDateFieldPreview() {
    LifeOSTheme {
        DueDateField(dueDate = "Yarın, 14:00", onDueDateChanged = {})
    }
}

@Preview
@Composable
private fun DueDateFieldErrorPreview() {
    LifeOSTheme {
        DueDateField(dueDate = "", onDueDateChanged = {}, errorMessage = PlannerStrings.DUE_DATE_REQUIRED_ERROR)
    }
}
