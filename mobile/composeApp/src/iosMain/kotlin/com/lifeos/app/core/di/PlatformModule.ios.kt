package com.lifeos.app.core.di

import com.lifeos.app.core.storage.DataStoreFactory
import com.lifeos.app.core.storage.PlainSecretCipher
import com.lifeos.app.core.storage.SecretCipher
import com.lifeos.app.features.notifications.IosPushTokenSource
import com.lifeos.app.features.notifications.IosSystemNotificationSettings
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<HttpClientEngine> { Darwin.create() }
    single { DataStoreFactory() }
    // Session tokens are not encrypted on iOS yet; see docs/12-project-architecture.md#session-storage-on-the-phone.
    single<SecretCipher> { PlainSecretCipher() }
    single<PushTokenSource> { IosPushTokenSource() }
    single<SystemNotificationSettings> { IosSystemNotificationSettings() }
}
