package com.lifeos.app.features.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lifeos.app.MainActivity
import com.lifeos.app.R

/**
 * Android shows a push with a `notification` part by itself only while the
 * app is in the background; in the foreground it is handed to the app,
 * which shows it here the same way (same channel, title and text) so
 * reminders appear either way.
 */
object ForegroundNotifications {

    fun show(context: Context, title: String?, body: String?, channelId: String?, data: Map<String, String>) {
        if (!canNotify(context)) return
        val notificationId = data.hashCode() xor (title?.hashCode() ?: 0)
        val notification = NotificationCompat.Builder(context, channelId ?: NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, notificationId, data))
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    /** Opens the app on top of what's already running, carrying the push data like Android's own notifications do. */
    private fun contentIntent(context: Context, requestCode: Int, data: Map<String, String>): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data.forEach { (key, value) -> putExtra(key, value) }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canNotify(context: Context): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
