package com.lifeos.app.features.notifications

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings

class AndroidSystemNotificationSettings(
    private val context: Context,
    private val tokenSource: PushTokenSource,
) : SystemNotificationSettings {

    override val isPushSupported: Boolean
        get() = tokenSource.isAvailable

    /** Covers both the app-wide switch in the system settings and Android 13+'s runtime permission. */
    override fun areNotificationsEnabled(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    override fun needsRuntimePermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    override fun openSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
