package com.lifeos.app.features.notifications.presentation

import androidx.compose.runtime.Composable

/** Never called while iOS has no push (the explanation only shows when push is supported). */
@Composable
actual fun rememberNotificationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit = { onResult(false) }
