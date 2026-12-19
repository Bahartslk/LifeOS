package com.lifeos.app.features.notifications.presentation

import androidx.compose.runtime.Composable

/**
 * Returns a function that shows the system's notification permission
 * dialog. Android 13+ asks for `POST_NOTIFICATIONS`; elsewhere it does
 * nothing. [onResult] gets whether notifications are now allowed.
 */
@Composable
expect fun rememberNotificationPermissionRequest(onResult: (granted: Boolean) -> Unit = {}): () -> Unit
