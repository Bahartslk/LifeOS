package com.lifeos.app.features.notifications.domain.usecase

import com.lifeos.app.core.util.ApplicationScope
import com.lifeos.app.core.util.BACKGROUND_RETRY_DELAYS
import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult
import com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import kotlin.time.Duration

/**
 * Registers this device for push in the background: after sign-in, at app
 * start with a session, when the push token changes and after a password
 * change (the backend forgets every device then). Never blocks the caller.
 *
 * A failed attempt (offline, the backend asleep, the token not readable
 * yet) is retried after each of [retryDelays] in turn ([BACKGROUND_RETRY_DELAYS]),
 * and stops at the first attempt that isn't a failure: a registered
 * device isn't sent again. When every retry has failed, [retryIfFailed]
 * (the app coming to the foreground) starts the round again. A new trigger
 * replaces a round still waiting, and sign-out stops it ([cancelRetries]).
 * The repository keeps its own guarantees under all of this: requests stay
 * serialized, and an attempt after sign-out sends nothing.
 *
 * One instance per app (a Koin `single`), since it holds the round.
 */
class RegisterPushDeviceUseCase(
    private val repository: PushDeviceRepository,
    private val applicationScope: ApplicationScope,
    private val retryDelays: List<Duration> = BACKGROUND_RETRY_DELAYS,
) {
    private val lock = Mutex()
    private var round: Job? = null

    @Volatile
    private var lastAttemptFailed = false

    operator fun invoke() {
        applicationScope.launch { lock.withLock { startRound() } }
    }

    /** Starts a new round only when the last attempt failed and no round is still waiting. */
    fun retryIfFailed() {
        applicationScope.launch {
            lock.withLock {
                if (lastAttemptFailed && round?.isActive != true) startRound()
            }
        }
    }

    /** Stops a round still waiting, and forgets the last failure, so the foreground doesn't start another. */
    suspend fun cancelRetries() = lock.withLock {
        round?.cancel()
        round = null
        lastAttemptFailed = false
    }

    private fun startRound() {
        round?.cancel()
        round = applicationScope.launch {
            for (delayBeforeAttempt in listOf(Duration.ZERO) + retryDelays) {
                delay(delayBeforeAttempt)
                val result = repository.register()
                lastAttemptFailed = result == PushRegistrationResult.FAILED
                if (!lastAttemptFailed) return@launch
            }
        }
    }
}

/**
 * Unregisters this device at sign-out or when the session ends. Call it
 * after the local session is cleared, so a registration still queued can
 * see that nobody is signed in. Only the local "pending" mark is awaited;
 * the request runs in the background and is retried at the next app start
 * if it fails ([RetryPendingPushUnregisterUseCase]). Never throws, so it
 * can't stop a sign-out. Also stops registration retries still waiting.
 */
class UnregisterPushDeviceUseCase(
    private val repository: PushDeviceRepository,
    private val registerPushDevice: RegisterPushDeviceUseCase,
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
        registerPushDevice.cancelRetries()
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
