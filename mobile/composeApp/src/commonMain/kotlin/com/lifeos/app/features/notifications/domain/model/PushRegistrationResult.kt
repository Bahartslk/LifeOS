package com.lifeos.app.features.notifications.domain.model

/** What one [com.lifeos.app.features.notifications.domain.repository.PushDeviceRepository.register] call achieved. */
enum class PushRegistrationResult {
    /** The backend accepted this device's token. */
    REGISTERED,

    /** Nothing to send: push isn't available on this device, or nobody is signed in. Trying again won't help. */
    NOT_NEEDED,

    /** The token couldn't be read or the request failed; worth trying again later. */
    FAILED,
}
