package com.lifeos.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.lifeos.app.features.notifications.NotificationIntents
import com.lifeos.app.features.notifications.domain.usecase.OpenNotificationUseCase
import org.koin.android.ext.android.inject

/**
 * `singleTop` (see the manifest): a notification tapped while the app is
 * running arrives in [onNewIntent] instead of starting a second copy.
 */
class MainActivity : ComponentActivity() {

    private val openNotification: OpenNotificationUseCase by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A restored activity (rotation, process restored from recents) was
        // started by an intent that was already handled.
        if (savedInstanceState == null) handleNotificationTap(intent)
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationTap(intent)
    }

    private fun handleNotificationTap(intent: Intent?) {
        if (intent == null) return
        // Reopening from recents replays the intent that first started the task.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val data = NotificationIntents.data(intent) ?: return
        openNotification(data)
        NotificationIntents.strip(intent)
    }
}
