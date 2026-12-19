package com.lifeos.app.core.designsystem.components

import androidx.compose.runtime.Composable

/** Not replaced on iOS: the picker follows the device language there (not built or tried yet). */
@Composable
actual fun ProvideTurkishCalendarLocale(content: @Composable () -> Unit) {
    content()
}
