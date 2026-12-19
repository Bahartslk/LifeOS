package com.lifeos.app.core.di

import com.lifeos.app.core.storage.DataStoreFactory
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
    single<PushTokenSource> { IosPushTokenSource() }
    single<SystemNotificationSettings> { IosSystemNotificationSettings() }
}
