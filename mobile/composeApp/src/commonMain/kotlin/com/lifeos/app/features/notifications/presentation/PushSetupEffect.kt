package com.lifeos.app.features.notifications.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lifeos.app.core.designsystem.components.ConfirmationDialog
import com.lifeos.app.core.presentation.CollectActions
import org.koin.compose.viewmodel.koinViewModel

/** Placed once in the signed-in app shell; see [PushSetupViewModel]. Draws nothing but the one-time explanation dialog. */
@Composable
fun PushSetupEffect(viewModel: PushSetupViewModel = koinViewModel()) {
    val isRationaleVisible by viewModel.isRationaleVisible.collectAsState()
    val requestPermission = rememberNotificationPermissionRequest()

    // ON_START also fires on the first composition, right after init's attempt: a no-op then.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAppForegrounded() }

    CollectActions(viewModel.actions) { action ->
        when (action) {
            PushSetupAction.RequestPermission -> requestPermission()
        }
    }

    if (isRationaleVisible) {
        ConfirmationDialog(
            title = NotificationsStrings.PERMISSION_TITLE,
            message = NotificationsStrings.PERMISSION_MESSAGE,
            confirmLabel = NotificationsStrings.PERMISSION_ALLOW,
            dismissLabel = NotificationsStrings.PERMISSION_LATER,
            onConfirm = viewModel::onAllowClicked,
            onDismiss = viewModel::onLaterClicked,
        )
    }
}
