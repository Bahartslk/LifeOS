package com.lifeos.app.core.di

import com.lifeos.app.core.storage.AesGcmSecretCipher
import com.lifeos.app.core.storage.AndroidKeystoreKeys
import com.lifeos.app.core.storage.DataStoreFactory
import com.lifeos.app.core.storage.SecretCipher
import com.lifeos.app.features.notifications.AndroidSystemNotificationSettings
import com.lifeos.app.features.notifications.FirebasePushTokenSource
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.android.Android
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<HttpClientEngine> { Android.create() }
    single { DataStoreFactory(context = androidContext()) }
    single<SecretCipher> { AesGcmSecretCipher(keys = AndroidKeystoreKeys()) }
    single<PushTokenSource> { FirebasePushTokenSource(context = androidContext()) }
    single<SystemNotificationSettings> {
        AndroidSystemNotificationSettings(context = androidContext(), tokenSource = get())
    }
}
