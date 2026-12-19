package com.lifeos.app.features.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lifeos.app.core.designsystem.components.AppSnackbarHost
import com.lifeos.app.core.designsystem.components.ConfirmationDialog
import com.lifeos.app.core.designsystem.components.ErrorView
import com.lifeos.app.core.designsystem.components.SkeletonListContent
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.core.presentation.CollectActions
import com.lifeos.app.core.storage.ThemeMode
import com.lifeos.app.features.profile.presentation.dialogs.DeleteAccountDialog
import com.lifeos.app.features.profile.presentation.dialogs.EditNameDialog
import com.lifeos.app.features.profile.presentation.sections.AboutSection
import com.lifeos.app.features.profile.presentation.sections.AccountSection
import com.lifeos.app.features.profile.presentation.sections.NotificationsSection
import com.lifeos.app.features.profile.presentation.sections.PreferencesSection
import com.lifeos.app.features.profile.presentation.sections.ProfileHeader
import com.lifeos.app.features.profile.presentation.sections.SessionSection
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

/**
 * Stateful entry point wired into `core/navigation/MainNavGraph.kt` —
 * collects [ProfileViewModel] and forwards its one-shot [ProfileAction]s to
 * a snackbar, per the same Route/Screen split every other feature follows.
 * [onLoggedOut] runs after a logout or an account deletion;
 * [onNavigateToChangePassword] opens the Change Password screen, which sets
 * [passwordChanged] when it closes after a success.
 */
@Composable
fun ProfileRoute(
    onLoggedOut: () -> Unit,
    onNavigateToChangePassword: () -> Unit,
    passwordChanged: Boolean = false,
    onPasswordChangedShown: () -> Unit = {},
    viewModel: ProfileViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Back from the system settings (or anywhere else): re-read whether notifications are allowed,
    // and load the profile again if its notification preferences never arrived.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(ProfileEvent.ScreenResumed) }

    CollectActions(viewModel.actions) { action ->
        when (action) {
            is ProfileAction.ShowMessage -> snackbarHostState.showSnackbar(action.message)
            ProfileAction.NavigateToLogin -> onLoggedOut()
            ProfileAction.NavigateToChangePassword -> onNavigateToChangePassword()
        }
    }

    // Set by the Change Password screen when it closes after a success. The
    // flag is cleared at once so it shows only once; that clearing restarts
    // this effect, so the snackbar runs in a scope the restart can't cancel.
    val messageScope = rememberCoroutineScope()
    LaunchedEffect(passwordChanged) {
        if (passwordChanged) {
            messageScope.launch { snackbarHostState.showSnackbar(ProfileStrings.CHANGE_PASSWORD_SUCCESS) }
            onPasswordChangedShown()
        }
    }

    ProfileScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
    )
}

/** The stateless, previewable screen. Composed entirely from section composables (per this project's "no single huge screen" rule). */
@Composable
private fun ProfileScreen(
    uiState: ProfileUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (ProfileEvent) -> Unit,
) {
    Scaffold(
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        when {
            // Signing out stays possible even when the profile can't load
            // (e.g. the stored session is gone), so the user is never stuck here.
            uiState.errorMessage != null -> ErrorView(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                description = uiState.errorMessage,
                onRetry = { onEvent(ProfileEvent.RetryClicked) },
                secondaryActionLabel = ProfileStrings.LOGOUT_ACTION,
                onSecondaryAction = { onEvent(ProfileEvent.LogoutClicked) },
            )
            uiState.isLoading -> SkeletonListContent(
                count = LOADING_SKELETON_COUNT,
                modifier = Modifier.fillMaxSize().padding(paddingValues),
            )
            else -> ProfileContent(
                uiState = uiState,
                onEvent = onEvent,
                modifier = Modifier.fillMaxSize().padding(paddingValues),
            )
        }
    }

    if (uiState.isLogoutConfirmationVisible) {
        ConfirmationDialog(
            title = ProfileStrings.LOGOUT_CONFIRMATION_TITLE,
            message = ProfileStrings.LOGOUT_CONFIRMATION_MESSAGE,
            confirmLabel = ProfileStrings.LOGOUT_CONFIRMATION_CONFIRM,
            dismissLabel = ProfileStrings.LOGOUT_CONFIRMATION_DISMISS,
            onConfirm = { onEvent(ProfileEvent.LogoutConfirmed) },
            onDismiss = { onEvent(ProfileEvent.LogoutDismissed) },
        )
    }

    uiState.editName?.let { dialog ->
        EditNameDialog(
            state = dialog,
            onNameChange = { onEvent(ProfileEvent.EditNameChanged(it)) },
            onSave = { onEvent(ProfileEvent.EditNameSaved) },
            onDismiss = { onEvent(ProfileEvent.EditNameDismissed) },
        )
    }

    uiState.deleteAccount?.let { dialog ->
        DeleteAccountDialog(
            state = dialog,
            onPasswordChange = { onEvent(ProfileEvent.DeletePasswordChanged(it)) },
            onConfirm = { onEvent(ProfileEvent.DeleteAccountConfirmed) },
            onDismiss = { onEvent(ProfileEvent.DeleteAccountDismissed) },
        )
    }
}

@Composable
private fun ProfileContent(
    uiState: ProfileUiState,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = LifeOSSpacing.lg, vertical = LifeOSSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.xl),
    ) {
        item {
            ProfileHeader(
                userName = uiState.userName,
                userEmail = uiState.userEmail,
                onEditProfileClick = { onEvent(ProfileEvent.EditProfileClicked) },
            )
        }
        item {
            AccountSection(
                onSecurityClick = { onEvent(ProfileEvent.SecurityClicked) },
                onChangePasswordClick = { onEvent(ProfileEvent.ChangePasswordClicked) },
            )
        }
        item {
            PreferencesSection(
                themeMode = uiState.themeMode,
                onThemeModeSelected = { mode -> onEvent(ProfileEvent.AppearanceOptionSelected(mode)) },
                onLanguageClick = { onEvent(ProfileEvent.LanguageClicked) },
                onAiPreferencesClick = { onEvent(ProfileEvent.AiPreferencesClicked) },
                onTravelPreferencesClick = { onEvent(ProfileEvent.TravelPreferencesClicked) },
            )
        }
        item {
            NotificationsSection(
                state = uiState.notifications,
                onTaskRemindersToggled = { onEvent(ProfileEvent.TaskRemindersToggled(it)) },
                onDailySummaryToggled = { onEvent(ProfileEvent.DailySummaryToggled(it)) },
                onOpenSystemSettingsClick = { onEvent(ProfileEvent.OpenSystemNotificationSettingsClicked) },
                onRetryLoadClick = { onEvent(ProfileEvent.NotificationPreferencesRetryClicked) },
            )
        }
        item {
            AboutSection(
                onPrivacyPolicyClick = { onEvent(ProfileEvent.PrivacyPolicyClicked) },
                onTermsOfServiceClick = { onEvent(ProfileEvent.TermsOfServiceClicked) },
            )
        }
        item {
            SessionSection(
                isLoggingOut = uiState.isLoggingOut,
                onLogoutClick = { onEvent(ProfileEvent.LogoutClicked) },
                onDeleteAccountClick = { onEvent(ProfileEvent.DeleteAccountClicked) },
            )
        }
    }
}

private const val LOADING_SKELETON_COUNT = 4

@Preview
@Composable
private fun ProfileScreenLoadingPreview() {
    LifeOSTheme {
        ProfileScreen(
            uiState = ProfileUiState(isLoading = true),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun ProfileScreenErrorPreview() {
    LifeOSTheme {
        ProfileScreen(
            uiState = ProfileUiState(isLoading = false, errorMessage = ProfileStrings.LOAD_ERROR_MESSAGE),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun ProfileScreenPreview() {
    LifeOSTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                isLoading = false,
                userName = "Bahar Toslak",
                userEmail = "bahar.toslak@lifeos.app",
                themeMode = ThemeMode.SYSTEM,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}

/** The Logout confirmation overlay, shown mid-screen. */
@Preview
@Composable
private fun ProfileScreenLogoutConfirmationPreview() {
    LifeOSTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                isLoading = false,
                userName = "Bahar Toslak",
                userEmail = "bahar.toslak@lifeos.app",
                themeMode = ThemeMode.DARK,
                isLogoutConfirmationVisible = true,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        )
    }
}
