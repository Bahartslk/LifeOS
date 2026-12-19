package com.lifeos.app.features.notifications.domain.usecase

import com.lifeos.app.core.util.ApplicationScope
import com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Registers this device for push in the background: after sign-in, at app
 * start with a session, when the push token changes and after a password
 * change (the backend forgets every device then). Never blocks the caller.
 */
class RegisterPushDeviceUseCase(
    private val repository: PushDeviceRepository,
    private val applicationScope: ApplicationScope,
) {
    operator fun invoke() {
        applicationScope.launch { repository.register() }
    }
}

/**
 * Unregisters this device at sign-out or when the session ends. Call it
 * after the local session is cleared, so a registration still queued can
 * see that nobody is signed in. Only the local "pending" mark is awaited;
 * the request runs in the background and is retried at the next app start
 * if it fails ([RetryPendingPushUnregisterUseCase]). Never throws, so it
 * can't stop a sign-out.
 */
class UnregisterPushDeviceUseCase(
    private val repository: PushDeviceRepository,
    private val applicationScope: ApplicationScope,
) {
    suspend operator fun invoke() {
        try {
            repository.markForUnregister()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Local storage failed; the request below still covers a token marked earlier.
        }
        applicationScope.launch { repository.flushPendingUnregister() }
    }
}

/** Retries an unregistration that failed earlier (e.g. a sign-out while offline). Run at app start. */
class RetryPendingPushUnregisterUseCase(
    private val repository: PushDeviceRepository,
    private val applicationScope: ApplicationScope,
) {
    operator fun invoke() {
        applicationScope.launch { repository.flushPendingUnregister() }
    }
}
