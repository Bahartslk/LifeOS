package com.lifeos.app.features.ai.presentation.chat.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.lifeos.app.features.ai.domain.model.TaskAction
import com.lifeos.app.features.ai.presentation.chat.AiChatStrings
import com.lifeos.app.features.ai.presentation.chat.TaskActionStatus
import com.lifeos.app.features.ai.presentation.chat.TaskActionUi
import com.lifeos.app.features.ai.presentation.sections.ConfirmActionButton
import com.lifeos.app.features.planner.domain.model.TaskDueDate
import com.lifeos.app.features.planner.presentation.PlannerStrings
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A change to an existing task that the assistant prepared, under its answer:
 * the old and new date for a move, or the task to complete. Nothing changes
 * until "Onayla" is tapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskActionCard(
    task: TaskActionUi,
    onConfirmClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val action = task.action
    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
            Text(
                text = when (action) {
                    is TaskAction.Reschedule -> AiChatStrings.RESCHEDULE_LABEL
                    is TaskAction.Complete -> AiChatStrings.COMPLETE_LABEL
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = action.title, style = MaterialTheme.typography.titleMedium)
            when (action) {
                is TaskAction.Reschedule -> {
                    InfoRow(label = AiChatStrings.RESCHEDULE_OLD_LABEL, value = action.current.toCardLabel())
                    InfoRow(label = AiChatStrings.RESCHEDULE_NEW_LABEL, value = action.updated.toCardLabel())
                    action.reminderMinutesBefore?.let {
                        InfoRow(
                            label = AiChatStrings.SUGGESTED_REMINDER_LABEL,
                            value = PlannerStrings.reminderDetailLabel(it),
                        )
                    }
                }
                is TaskAction.Complete ->
                    InfoRow(label = AiChatStrings.SUGGESTED_DATE_LABEL, value = action.current.toCardLabel())
            }
            task.status.message()?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (task.status == TaskActionStatus.DISMISSED) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (task.status != TaskActionStatus.DISMISSED && task.status != TaskActionStatus.TASK_GONE) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
                    val isDone = task.status == TaskActionStatus.APPLIED
                    val label = when {
                        !isDone -> AiChatStrings.ACTION_CONFIRM
                        action is TaskAction.Complete -> AiChatStrings.COMPLETE_DONE
                        else -> AiChatStrings.RESCHEDULE_DONE
                    }
                    ConfirmActionButton(
                        label = label,
                        description = AiChatStrings.actionButtonDescription(action.title, label),
                        isWorking = task.status == TaskActionStatus.APPLYING,
                        isDone = isDone,
                        onClick = onConfirmClick,
                    )
                    if (task.canDecide) {
                        TextButton(
                            onClick = onDismissClick,
                            modifier = Modifier.semantics {
                                contentDescription =
                                    AiChatStrings.actionButtonDescription(action.title, AiChatStrings.ACTION_DISMISS)
                            },
                        ) {
                            Text(AiChatStrings.ACTION_DISMISS)
                        }
                    }
                }
            }
        }
    }
}

private fun TaskActionStatus.message(): String? = when (this) {
    TaskActionStatus.FAILED -> AiChatStrings.ACTION_ERROR
    TaskActionStatus.TASK_GONE -> AiChatStrings.ACTION_TASK_GONE
    TaskActionStatus.DISMISSED -> AiChatStrings.ACTION_DISMISSED
    TaskActionStatus.READY, TaskActionStatus.APPLYING, TaskActionStatus.APPLIED -> null
}

/** "22 Aralık Salı, 15:00"; only the day for a task without a time. */
private fun TaskDueDate.toCardLabel(): String =
    listOfNotNull(AppDateFormatter.toDayMonthWeekdayLabel(date), time?.let(AppDateFormatter::toTimeLabel))
        .joinToString(", ")

private val previewDate = TaskDueDate(LocalDate(2026, 12, 21), LocalTime(15, 0))

@Preview
@Composable
private fun TaskActionCardReschedulePreview() {
    LifeOSTheme {
        TaskActionCard(
            task = TaskActionUi(
                TaskAction.Reschedule("1", "Dişçi randevusu", previewDate, LocalDate(2026, 12, 22), null, 30),
            ),
            onConfirmClick = {},
            onDismissClick = {},
        )
    }
}

@Preview
@Composable
private fun TaskActionCardGonePreview() {
    LifeOSTheme {
        TaskActionCard(
            task = TaskActionUi(TaskAction.Complete("1", "Kitap okuma", previewDate), TaskActionStatus.TASK_GONE),
            onConfirmClick = {},
            onDismissClick = {},
        )
    }
}
