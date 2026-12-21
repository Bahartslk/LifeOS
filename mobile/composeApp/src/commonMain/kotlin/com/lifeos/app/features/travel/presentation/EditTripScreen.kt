package com.lifeos.app.features.travel.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.AppSnackbarHost
import com.lifeos.app.core.designsystem.components.AppTextField
import com.lifeos.app.core.designsystem.components.AppTopBar
import com.lifeos.app.core.designsystem.components.ConfirmationDialog
import com.lifeos.app.core.designsystem.components.ErrorView
import com.lifeos.app.core.designsystem.components.SkeletonListContent
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.core.presentation.CollectActions
import com.lifeos.app.features.planner.presentation.sections.SaveActionsSection
import com.lifeos.app.features.travel.presentation.sections.DestinationSection
import com.lifeos.app.features.travel.presentation.sections.TravelDatesSection
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point of Edit Trip, opened from Travel Detail's "Düzenle". */
@Composable
fun EditTripRoute(
    tripId: String,
    onNavigateBack: () -> Unit,
    viewModel: EditTripViewModel = koinViewModel(parameters = { parametersOf(tripId) }),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    CollectActions(viewModel.actions) { action ->
        when (action) {
            EditTripAction.NavigateBack -> onNavigateBack()
            is EditTripAction.ShowMessage -> snackbarHostState.showSnackbar(action.message)
        }
    }

    EditTripScreen(uiState = uiState, snackbarHostState = snackbarHostState, onEvent = viewModel::onEvent)
}

@Composable
private fun EditTripScreen(
    uiState: EditTripUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (EditTripEvent) -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = TravelStrings.EDIT_TITLE,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navigationContentDescription = TravelStrings.BACK_CONTENT_DESCRIPTION,
                onNavigationClick = { onEvent(EditTripEvent.BackClicked) },
            )
        },
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        val contentModifier = Modifier.fillMaxSize().padding(paddingValues)
        when {
            uiState.loadError != null -> ErrorView(
                modifier = contentModifier,
                description = uiState.loadError,
                onRetry = { onEvent(EditTripEvent.RetryLoadClicked) },
            )
            uiState.isLoading -> SkeletonListContent(count = EDIT_LOADING_SKELETON_COUNT, modifier = contentModifier)
            else -> EditTripForm(uiState = uiState, onEvent = onEvent, modifier = contentModifier)
        }
    }

    if (uiState.shortenedDayCount != null) {
        ConfirmationDialog(
            title = TravelStrings.SHORTEN_CONFIRMATION_TITLE,
            message = TravelStrings.shortenConfirmationMessage(uiState.shortenedDayCount),
            confirmLabel = TravelStrings.SHORTEN_CONFIRMATION_CONFIRM,
            dismissLabel = TravelStrings.DELETE_CONFIRMATION_DISMISS,
            onConfirm = { onEvent(EditTripEvent.ShorteningConfirmed) },
            onDismiss = { onEvent(EditTripEvent.ShorteningDismissed) },
        )
    }
}

@Composable
private fun EditTripForm(
    uiState: EditTripUiState,
    onEvent: (EditTripEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(LifeOSSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg),
    ) {
        item {
            Text(text = TravelStrings.EDIT_SUBTITLE, style = MaterialTheme.typography.bodyMedium)
        }
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                AppTextField(
                    value = uiState.name,
                    onValueChange = { onEvent(EditTripEvent.NameChanged(it)) },
                    label = TravelStrings.EDIT_NAME_LABEL,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            DestinationSection(
                title = TravelStrings.EDIT_DESTINATION_TITLE,
                country = uiState.country,
                onCountryChanged = { onEvent(EditTripEvent.CountryChanged(it)) },
                city = uiState.city,
                onCityChanged = { onEvent(EditTripEvent.CityChanged(it)) },
            )
        }
        item {
            TravelDatesSection(
                startDate = uiState.startDate,
                onStartDateChanged = { onEvent(EditTripEvent.StartDateChanged(it)) },
                endDate = uiState.endDate,
                onEndDateChanged = { onEvent(EditTripEvent.EndDateChanged(it)) },
            )
        }
        val hints = listOfNotNull(
            TravelStrings.EDIT_PROGRAM_HINT.takeIf { uiState.hasProgram },
            TravelStrings.EDIT_AI_PLAN_HINT.takeIf { uiState.hasAiPlan },
        )
        if (hints.isNotEmpty()) {
            item {
                Text(
                    text = hints.joinToString(" "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            SaveActionsSection(
                isSaving = uiState.isSaving,
                onSaveClick = { onEvent(EditTripEvent.SaveClicked) },
                onCancelClick = { onEvent(EditTripEvent.BackClicked) },
            )
        }
    }
}

private const val EDIT_LOADING_SKELETON_COUNT = 4

private val previewState = EditTripUiState(
    isLoading = false,
    name = "Kyoto Seyahati",
    country = "Japonya",
    city = "Kyoto",
    startDate = "15.09.2026",
    endDate = "22.09.2026",
    hasProgram = true,
    hasAiPlan = true,
)

@Preview
@Composable
private fun EditTripScreenPreview() {
    LifeOSTheme {
        EditTripScreen(uiState = previewState, snackbarHostState = remember { SnackbarHostState() }, onEvent = {})
    }
}

@Preview
@Composable
private fun EditTripScreenShorteningPreview() {
    LifeOSTheme {
        EditTripScreen(
            uiState = previewState.copy(shortenedDayCount = 3),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}
