package com.lifeos.app.features.weeklyreport.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppIcon
import com.lifeos.app.core.designsystem.components.AppSecondaryButton
import com.lifeos.app.core.designsystem.theme.LifeOSSize
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.features.weeklyreport.domain.model.WeeklyComment
import com.lifeos.app.features.weeklyreport.presentation.WeeklyCommentState
import com.lifeos.app.features.weeklyreport.presentation.WeeklyReportStrings

/** The optional AI comment. Nothing is asked until the button is tapped. */
@Composable
internal fun WeeklyCommentCard(
    state: WeeklyCommentState,
    canComment: Boolean,
    onRequestClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = WeeklyReportStrings.COMMENT_TITLE,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            when {
                state is WeeklyCommentState.Loaded -> LoadedComment(state.comment)
                state is WeeklyCommentState.Loading -> LoadingComment()
                !canComment -> SupportingText(WeeklyReportStrings.COMMENT_NOT_ENOUGH_DATA)
                state is WeeklyCommentState.Failed -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (state.canRetry) {
                        AppSecondaryButton(text = WeeklyReportStrings.COMMENT_RETRY, onClick = onRequestClick)
                    }
                }
                else -> {
                    SupportingText(WeeklyReportStrings.COMMENT_DESCRIPTION)
                    AppSecondaryButton(text = WeeklyReportStrings.COMMENT_ACTION, onClick = onRequestClick)
                }
            }
        }
    }
}

@Composable
private fun LoadedComment(comment: WeeklyComment) {
    Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
    ) {
        Text(text = comment.comment, style = MaterialTheme.typography.bodyLarge)
        Column {
            Text(
                text = WeeklyReportStrings.SUGGESTION_LABEL,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = comment.suggestion, style = MaterialTheme.typography.bodyLarge)
        }
        SupportingText(WeeklyReportStrings.remainingComments(comment.remainingComments))
    }
}

@Composable
private fun LoadingComment() {
    Row(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(LifeOSSize.iconMedium))
        SupportingText(WeeklyReportStrings.COMMENT_LOADING)
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
