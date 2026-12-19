package com.lifeos.app.features.notifications.di

import com.lifeos.app.features.auth.domain.repository.AuthRepository
import com.lifeos.app.features.notifications.data.local.NotificationPermissionPromptRepositoryImpl
import com.lifeos.app.features.notifications.data.local.PushDeviceLocalDataSource
import com.lifeos.app.features.notifications.data.remote.NotificationsRemoteDataSource
import com.lifeos.app.features.notifications.data.repository.InMemoryPendingNotificationTargetRepository
import com.lifeos.app.features.notifications.data.repository.PushDeviceRepositoryImpl
import com.lifeos.app.features.notifications.domain.repository.NotificationPermissionPromptRepository
import com.lifeos.app.features.notifications.domain.repository.PendingNotificationTargetRepository
import com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository
import com.lifeos.app.features.notifications.domain.usecase.OpenNotificationUseCase
import com.lifeos.app.features.notifications.domain.usecase.RegisterPushDeviceUseCase
import com.lifeos.app.features.notifications.domain.usecase.RetryPendingPushUnregisterUseCase
import com.lifeos.app.features.notifications.domain.usecase.UnregisterPushDeviceUseCase
import com.lifeos.app.features.notifications.presentation.NotificationNavigationViewModel
import com.lifeos.app.features.notifications.presentation.PushSetupViewModel
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Push notifications. The platform pieces ([com.lifeos.app.features.notifications.domain.repository.PushTokenSource],
 * [com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings]) come from each
 * platform's `platformModule()`; Firebase exists only in `androidMain`.
 */
val notificationsModule: Module = module {
    single {
        NotificationsRemoteDataSource(
            authenticatedClient = get<HttpClient>(),
            unauthenticatedClient = get<HttpClient>(named("unauthenticated")),
        )
    }
    single { PushDeviceLocalDataSource(preferencesStorage = get()) }
    single<PushDeviceRepository> {
        val authRepository = get<AuthRepository>()
        PushDeviceRepositoryImpl(
            tokenSource = get(),
            remoteDataSource = get(),
            localDataSource = get(),
            isSignedIn = { authRepository.getSession() != null },
        )
    }
    single<PendingNotificationTargetRepository> { InMemoryPendingNotificationTargetRepository() }
    single<NotificationPermissionPromptRepository> { NotificationPermissionPromptRepositoryImpl(preferencesStorage = get()) }

    // Single: it holds the retry round (see its KDoc).
    single { RegisterPushDeviceUseCase(repository = get(), applicationScope = get()) }
    factory { UnregisterPushDeviceUseCase(repository = get(), registerPushDevice = get(), applicationScope = get()) }
    factory { RetryPendingPushUnregisterUseCase(repository = get(), applicationScope = get()) }
    factory { OpenNotificationUseCase(pendingTargets = get()) }

    viewModel { PushSetupViewModel(registerPushDevice = get(), systemSettings = get(), permissionPrompt = get()) }
    viewModel { NotificationNavigationViewModel(pendingTargets = get()) }
}
