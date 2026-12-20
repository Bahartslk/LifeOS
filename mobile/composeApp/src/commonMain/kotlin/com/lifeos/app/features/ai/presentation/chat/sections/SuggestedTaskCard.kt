package com.lifeos.app.features.ai.presentation.chat.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.InfoRow
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.ai.presentation.chat.AiChatStrings
import com.lifeos.app.features.ai.presentation.chat.SuggestedTaskUi
import com.lifeos.app.features.ai.presentation.chat.SuggestionStatus
import com.lifeos.app.features.ai.presentation.sections.AddToAgendaButton
import com.lifeos.app.features.planner.domain.model.TaskDraft
import com.lifeos.app.features.planner.domain.model.TaskType
import com.lifeos.app.features.planner.presentation.PlannerStrings
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The task or meeting the assistant prepared, under its answer. Nothing is
 * saved until "Ajandaya ekle" is tapped. The date is written out with its
 * weekday, so the user can check what "cuma" was understood as.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuggestedTaskCard(
    task: SuggestedTaskUi,
    onAddClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = task.draft
    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
            Text(
                text = when (draft.type) {
                    TaskType.TASK -> AiChatStrings.SUGGESTED_TASK_LABEL
                    TaskType.MEETING -> AiChatStrings.SUGGESTED_MEETING_LABEL
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = draft.title, style = MaterialTheme.typography.titleMedium)
            InfoRow(
                label = AiChatStrings.SUGGESTED_DATE_LABEL,
                value = AppDateFormatter.toDayMonthWeekdayLabel(draft.date),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg)) {
                InfoRow(
                    label = AiChatStrings.SUGGESTED_TIME_LABEL,
                    value = draft.time?.let(AppDateFormatter::toTimeLabel) ?: AiChatStrings.SUGGESTED_TIME_NONE,
                    modifier = Modifier.weight(1f),
                )
                InfoRow(
                    label = AiChatStrings.SUGGESTED_REMINDER_LABEL,
                    value = draft.reminderMinutesBefore?.let(PlannerStrings::reminderDetailLabel)
                        ?: AiChatStrings.SUGGESTED_REMINDER_NONE,
                    modifier = Modifier.weight(1f),
                )
            }
            if (task.status == SuggestionStatus.FAILED) {
                Text(
                    text = AiChatStrings.SUGGESTED_ADD_ERROR,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
                AddToAgendaButton(
                    title = draft.title,
                    isAdding = task.status == SuggestionStatus.ADDING,
                    isAdded = task.status == SuggestionStatus.ADDED,
                    onClick = onAddClick,
                )
                if (task.canAdd) {
                    TextButton(
                        onClick = onEditClick,
                        modifier = Modifier.semantics {
                            contentDescription = AiChatStrings.suggestedEditDescription(draft.title)
                        },
                    ) {
                        Text(AiChatStrings.SUGGESTED_EDIT_ACTION)
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun SuggestedTaskCardPreview() {
    LifeOSTheme {
        SuggestedTaskCard(
            task = SuggestedTaskUi(
                TaskDraft(TaskType.TASK, "Diş randevusu", LocalDate(2026, 12, 21), LocalTime(15, 0), 0),
            ),
            onAddClick = {},
            onEditClick = {},
        )
    }
}

@Preview
@Composable
private fun SuggestedTaskCardFailedPreview() {
    LifeOSTheme {
        SuggestedTaskCard(
            task = SuggestedTaskUi(
                TaskDraft(TaskType.MEETING, "Toplantı", LocalDate(2026, 12, 25), LocalTime(20, 0), null),
                status = SuggestionStatus.FAILED,
            ),
            onAddClick = {},
            onEditClick = {},
        )
    }
}
