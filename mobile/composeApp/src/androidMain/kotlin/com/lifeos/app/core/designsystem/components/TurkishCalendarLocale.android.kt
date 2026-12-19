package com.lifeos.app.core.designsystem.components

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/** Material 3 reads the picker's locale from `LocalConfiguration`; only its locale is replaced here. */
@Composable
actual fun ProvideTurkishCalendarLocale(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val turkish = remember(configuration) {
        Configuration(configuration).apply { setLocale(TURKISH) }
    }
    CompositionLocalProvider(LocalConfiguration provides turkish, content = content)
}

private val TURKISH: Locale = Locale.forLanguageTag("tr-TR")
