package com.lifeos.app

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.lifeos.app.core.di.initKoin
import com.lifeos.app.features.notifications.NotificationChannels
import com.lifeos.app.features.notifications.domain.usecase.RetryPendingPushUnregisterUseCase
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class LifeOSApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidLogger()
            androidContext(this@LifeOSApplication)
        }
        NotificationChannels.create(this)
        if (FirebaseApp.getApps(this).isEmpty()) {
            Log.w(TAG, "Firebase is not configured (no google-services.json at build time); push notifications are off.")
        }
        // A sign-out while offline left this device registered; try again now.
        get<RetryPendingPushUnregisterUseCase>().invoke()
    }

    private companion object {
        const val TAG = "LifeOS"
    }
}
