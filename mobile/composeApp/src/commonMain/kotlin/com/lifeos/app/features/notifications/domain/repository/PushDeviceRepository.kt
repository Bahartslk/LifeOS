package com.lifeos.app.features.notifications.domain.repository

import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult

/**
 * Keeps the backend's list of this device's push tokens in step with the
 * session (`PUT`/`DELETE /notifications/devices`). Every call is serialized,
 * so a registration and an unregistration never overlap, and none of them
 * throws: push must never break signing in or out.
 */
interface PushDeviceRepository {
    /**
     * Registers this device for the signed-in user. Cancels a pending
     * unregistration of the same token first, and does nothing when nobody
     * is signed in by the time it runs ([PushRegistrationResult.NOT_NEEDED]).
     * A token that can't be read or a failed request is
     * [PushRegistrationResult.FAILED], for the caller to retry.
     */
    suspend fun register(): PushRegistrationResult

    /**
     * Remembers the registered token as "to unregister" on the device.
     * Instant and network-free, so sign-out never waits for it; the
     * request itself is [flushPendingUnregister].
     */
    suspend fun markForUnregister()

    /** Sends the pending unregistration, if any; it stays pending on failure, for the next try. */
    suspend fun flushPendingUnregister()
}
