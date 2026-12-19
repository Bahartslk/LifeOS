package com.lifeos.app.features.auth.presentation.session

import androidx.lifecycle.ViewModel
import com.lifeos.app.features.auth.domain.usecase.ObserveSessionExpiredUseCase
import com.lifeos.app.features.notifications.domain.usecase.UnregisterPushDeviceUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach

/**
 * Lets the root navigation react when the session expires while the app is
 * running: [sessionExpired] emits, and the nav host returns to sign-in with a
 * cleared back stack, so no screen is left showing errors it can't recover
 * from. The device is unregistered from push on the way out (the local
 * session is already cleared by then, and the backend's `DELETE` needs no
 * access token), so the next user of this phone gets no one else's
 * reminders.
 */
class SessionGuardViewModel(
    observeSessionExpired: ObserveSessionExpiredUseCase,
    private val unregisterPushDevice: UnregisterPushDeviceUseCase,
) : ViewModel() {
    val sessionExpired: Flow<Unit> = observeSessionExpired().onEach { unregisterPushDevice() }
}
