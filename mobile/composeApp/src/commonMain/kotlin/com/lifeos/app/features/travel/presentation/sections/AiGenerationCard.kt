package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AiThinkingIndicator
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppPrimaryButton
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The planner form's generate step and its states: ready, generating, failed
 * (the button becomes "Tekrar dene"), and out of today's plans (no button,
 * since another try can't succeed before tomorrow).
 */
@Composable
fun AiGenerationCard(
    isGenerating: Boolean,
    onGenerateClicked: () -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    remainingPlans: Int? = null,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        AiCardHeader(title = TravelStrings.AI_GENERATION_CARD_TITLE)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Text(
            text = TravelStrings.AI_GENERATION_CARD_DESCRIPTION,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(LifeOSSpacing.lg))
        if (isGenerating) {
            AiThinkingIndicator(label = TravelStrings.GENERATING_LABEL)
        } else {
            PlanGenerationStatus(errorMessage = errorMessage, remainingPlans = remainingPlans)
            if (remainingPlans != 0) {
                AppPrimaryButton(
                    text = if (errorMessage != null) TravelStrings.RETRY_ACTION else TravelStrings.GENERATE_TRIP_BUTTON,
                    onClick = onGenerateClicked,
                    trailingIcon = Icons.Filled.AutoAwesome,
                )
            }
        }
    }
}

/** The last generation's error, or today's remaining plans; nothing until either is known. */
@Composable
internal fun PlanGenerationStatus(errorMessage: String?, remainingPlans: Int?) {
    val isLimitReached = remainingPlans == 0
    val text = when {
        isLimitReached -> TravelStrings.PLAN_LIMIT_REACHED_MESSAGE
        errorMessage != null -> errorMessage
        remainingPlans != null -> TravelStrings.remainingPlans(remainingPlans)
        else -> return
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (errorMessage != null && !isLimitReached) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    Spacer(modifier = Modifier.height(LifeOSSpacing.md))
}

@Preview
@Composable
private fun AiGenerationCardIdlePreview() {
    LifeOSTheme {
        AiGenerationCard(isGenerating = false, onGenerateClicked = {})
    }
}

@Preview
@Composable
private fun AiGenerationCardGeneratingPreview() {
    LifeOSTheme {
        AiGenerationCard(isGenerating = true, onGenerateClicked = {})
    }
}

@Preview
@Composable
private fun AiGenerationCardErrorPreview() {
    LifeOSTheme {
        AiGenerationCard(
            isGenerating = false,
            onGenerateClicked = {},
            errorMessage = TravelStrings.CREATE_GENERATION_ERROR_MESSAGE,
        )
    }
}

@Preview
@Composable
private fun AiGenerationCardLimitReachedPreview() {
    LifeOSTheme {
        AiGenerationCard(isGenerating = false, onGenerateClicked = {}, remainingPlans = 0)
    }
}
