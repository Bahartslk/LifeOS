package com.lifeos.app.core.designsystem.components

import androidx.compose.runtime.Composable

/**
 * Runs [content] with Turkish (Turkey) as the locale Material 3's date
 * picker formats with: Turkish month and weekday names, and weeks that
 * start on Monday, whatever the device language is (LifeOS is
 * Turkish-only, see DesignSystemStrings).
 *
 * A wrapper rather than a locale argument: `DatePicker` ignores the locale
 * given to its state and builds its calendar from the platform's current
 * locale on every composition (on Android, `LocalConfiguration`).
 */
@Composable
expect fun ProvideTurkishCalendarLocale(content: @Composable () -> Unit)
