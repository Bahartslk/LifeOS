package com.lifeos.app.features.notifications.data.repository

import com.lifeos.app.features.notifications.data.local.PushDeviceLocalDataSource
import com.lifeos.app.features.notifications.data.remote.NotificationsRemoteDataSource
import com.lifeos.app.features.notifications.data.remote.RegisterDeviceRequestDto
import com.lifeos.app.features.notifications.data.remote.UnregisterDeviceRequestDto
import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult
import com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile

/**
 * [PushDeviceRepository] over `/notifications/devices`.
 *
 * One [mutex] orders every registration and every unregistration request
 * (kotlinx's `Mutex` is fair, so they run in call order). Marking a token
 * for unregistration stays outside the lock, so sign-out never waits for a
 * request in flight. Together with the session check, that keeps the
 * sign-out races harmless:
 *
 * - A registration already sending when the user signs out finishes first;
 *   the unregistration queued behind it removes the device again. The mark
 *   knows that token even before it is saved ([inFlightToken]), and the
 *   registration never cancels a mark made after it started
 *   ([signOutGeneration]).
 * - A registration that runs after sign-out sees [isSignedIn] false and
 *   sends nothing (callers clear the session before marking).
 * - Signing in again on the same device cancels the pending unregistration
 *   of that token before registering, so a retried `DELETE` can't remove
 *   the new registration.
 *
 * Failures never throw: [register] reports them as
 * [PushRegistrationResult.FAILED], and [RegisterPushDeviceUseCase] retries.
 * Nothing here logs a token.
 */
class PushDeviceRepositoryImpl(
    private val tokenSource: PushTokenSource,
    private val remoteDataSource: NotificationsRemoteDataSource,
    private val localDataSource: PushDeviceLocalDataSource,
    private val isSignedIn: suspend () -> Boolean,
) : PushDeviceRepository {

    private val mutex = Mutex()

    @Volatile
    private var inFlightToken: String? = null

    @Volatile
    private var signOutGeneration = 0

    override suspend fun register(): PushRegistrationResult = mutex.withLock {
        val generationAtStart = signOutGeneration
        val token = bestEffort { tokenSource.currentToken() }
            ?: return@withLock if (tokenSource.isAvailable) PushRegistrationResult.FAILED else PushRegistrationResult.NOT_NEEDED
        inFlightToken = token
        try {
            if (!isSignedIn()) return@withLock PushRegistrationResult.NOT_NEEDED
            val pending = localDataSource.pendingUnregisterToken()
            if (pending == token && signOutGeneration == generationAtStart) {
                localDataSource.setPendingUnregisterToken(null)
            }
            // Saved before the request: if it fails or the app dies mid-request,
            // sign-out still knows which token to unregister.
            localDataSource.setRegisteredToken(token)
            val sent = bestEffort {
                remoteDataSource.registerDevice(
                    RegisterDeviceRequestDto(token = token, platform = tokenSource.platform.name),
                )
            } != null
            if (sent) PushRegistrationResult.REGISTERED else PushRegistrationResult.FAILED
        } finally {
            inFlightToken = null
        }
    }

    override suspend fun markForUnregister() {
        signOutGeneration++
        val token = localDataSource.registeredToken() ?: inFlightToken ?: return
        localDataSource.setPendingUnregisterToken(token)
        localDataSource.setRegisteredToken(null)
    }

    override suspend fun flushPendingUnregister() = mutex.withLock {
        val token = localDataSource.pendingUnregisterToken() ?: return@withLock
        val sent = bestEffort { remoteDataSource.unregisterDevice(UnregisterDeviceRequestDto(token = token)) } != null
        if (sent) localDataSource.setPendingUnregisterToken(null)
    }

    private suspend fun <T> bestEffort(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
