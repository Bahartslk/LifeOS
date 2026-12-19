package com.lifeos.app.features.auth.domain.usecase

import com.lifeos.app.features.auth.domain.repository.AuthRepository
import com.lifeos.app.features.notifications.domain.usecase.UnregisterPushDeviceUseCase

/**
 * Signs out. [AuthRepository.clearSession] revokes the refresh token
 * server-side (`POST /api/v1/auth/logout`, best effort) and clears the local
 * session; then this device is unregistered from push. That order matters:
 * a push registration still queued must already see that nobody is signed
 * in. The unregistration never blocks or fails the sign-out (a failed
 * request is retried at the next app start). Called from Profile's logout
 * confirmation, the app's only logout affordance.
 */
class LogoutUseCase(
    private val authRepository: AuthRepository,
    private val unregisterPushDevice: UnregisterPushDeviceUseCase,
) {
    suspend operator fun invoke() {
        authRepository.clearSession()
        unregisterPushDevice()
    }
}
