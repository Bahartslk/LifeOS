package com.lifeos.app.features.notifications.domain

import com.lifeos.app.features.auth.domain.usecase.LogoutUseCase
import com.lifeos.app.features.auth.presentation.session.SessionGuardViewModel
import com.lifeos.app.features.auth.data.SessionExpiryRepositoryImpl
import com.lifeos.app.features.auth.domain.usecase.ObserveSessionExpiredUseCase
import com.lifeos.app.features.profile.presentation.FakeAuthRepository
import com.lifeos.app.testing.FakePushDeviceRepository
import com.lifeos.app.testing.unregisterPushDevice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PushDeviceUseCasesTest {

    private val pushDevices = FakePushDeviceRepository()
    private val authRepository = FakeAuthRepository()

    @Test
    fun logout_clearsTheSessionBeforeUnregistering() = runTest {
        val order = mutableListOf<String>()
        authRepository.onClearSession = { order += "clearSession" }

        LogoutUseCase(authRepository, unregisterPushDevice(pushDevices))()
        order += pushDevices.calls

        // A registration still queued must already see that nobody is signed in.
        assertEquals(listOf("clearSession", "mark", "flush"), order)
    }

    @Test
    fun logout_isNotStoppedByAFailingUnregistration() = runTest {
        pushDevices.markFailure = IllegalStateException("storage")

        LogoutUseCase(authRepository, unregisterPushDevice(pushDevices))()

        assertEquals(1, authRepository.clearSessionCalls)
        assertEquals(listOf("mark", "flush"), pushDevices.calls)
    }

    @Test
    fun anExpiredSession_unregistersTheDevice() = runTest {
        val sessionExpiry = SessionExpiryRepositoryImpl()
        val guard = SessionGuardViewModel(ObserveSessionExpiredUseCase(sessionExpiry), unregisterPushDevice(pushDevices))

        sessionExpiry.markSessionExpired()
        guard.sessionExpired.first()

        assertEquals(listOf("mark", "flush"), pushDevices.calls)
    }
}
