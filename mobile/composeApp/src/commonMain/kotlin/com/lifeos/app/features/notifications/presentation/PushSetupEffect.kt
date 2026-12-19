package com.lifeos.app.features.notifications.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.lifeos.app.core.designsystem.components.ConfirmationDialog
import com.lifeos.app.core.presentation.CollectActions
import org.koin.compose.viewmodel.koinViewModel

/** Placed once in the signed-in app shell; see [PushSetupViewModel]. Draws nothing but the one-time explanation dialog. */
@Composable
fun PushSetupEffect(viewModel: PushSetupViewModel = koinViewModel()) {
    val isRationaleVisible by viewModel.isRationaleVisible.collectAsState()
    val requestPermission = rememberNotificationPermissionRequest()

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
