package com.lifeos.app.features.notifications.domain.repository

/** What the operating system allows, per app. Read again whenever the app returns to the foreground. */
interface SystemNotificationSettings {
    /** False when the app can't receive push at all on this build/platform (see [PushTokenSource.isAvailable]). */
    val isPushSupported: Boolean

    /** False when notifications are off for the app in the system settings, or Android 13+'s permission is missing. */
    fun areNotificationsEnabled(): Boolean

    /** True only on Android 13+ while the notification permission hasn't been granted. */
    fun needsRuntimePermission(): Boolean

    /** Opens this app's notification page in the system settings. */
    fun openSettings()
}
