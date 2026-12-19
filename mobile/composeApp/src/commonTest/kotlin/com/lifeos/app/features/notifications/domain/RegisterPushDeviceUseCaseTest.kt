package com.lifeos.app.features.notifications.domain

import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult.FAILED
import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult.NOT_NEEDED
import com.lifeos.app.testing.FakePushDeviceRepository
import com.lifeos.app.testing.eagerApplicationScope
import com.lifeos.app.testing.registerPushDevice
import com.lifeos.app.testing.unregisterPushDevice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterPushDeviceUseCaseTest {

    private val pushDevices = FakePushDeviceRepository()

    private fun TestScope.useCase() = registerPushDevice(pushDevices, eagerApplicationScope(testScheduler))

    private fun TestScope.advance(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    private fun registerCalls() = pushDevices.calls.count { it == "register" }

    @Test
    fun aSuccessfulRegistration_isNotSentAgain() = runTest {
        val register = useCase()

        register()
        advance(1.hours)
        register.retryIfFailed()

        assertEquals(1, registerCalls())
    }

    @Test
    fun aFailedRegistration_isRetriedAtGrowingIntervals_untilItSucceeds() = runTest {
        pushDevices.registerResults += listOf(FAILED, FAILED)
        val register = useCase()

        register()
        assertEquals(1, registerCalls())
        advance(9.seconds)
        assertEquals(1, registerCalls())
        advance(1.seconds)
        assertEquals(2, registerCalls())
        advance(29.seconds)
        assertEquals(2, registerCalls())
        advance(1.seconds)
        assertEquals(3, registerCalls()) // succeeds

        advance(1.hours)
        assertEquals(3, registerCalls())
    }

    @Test
    fun retriesAreLimited_andTheForegroundStartsAnotherRound() = runTest {
        pushDevices.registerResults += List(7) { FAILED }
        val register = useCase()

        register()
        advance(1.hours)
        assertEquals(6, registerCalls()) // the attempt and its 5 retries

        register.retryIfFailed()
        assertEquals(7, registerCalls())
    }

    @Test
    fun theForeground_doesNotAddAnAttemptWhileARoundIsWaiting() = runTest {
        pushDevices.registerResults += FAILED
        val register = useCase()

        register()
        register.retryIfFailed()

        assertEquals(1, registerCalls())
        advance(10.seconds)
        assertEquals(2, registerCalls())
    }

    @Test
    fun nothingToRegister_stopsTheRound() = runTest {
        pushDevices.registerResults += listOf(FAILED, NOT_NEEDED)
        val register = useCase()

        register()
        advance(1.hours)
        register.retryIfFailed()

        assertEquals(2, registerCalls())
    }

    @Test
    fun signingOut_stopsTheRetries() = runTest {
        pushDevices.registerResults += List(3) { FAILED }
        val register = useCase()

        register()
        unregisterPushDevice(pushDevices, register)()
        advance(1.hours)
        register.retryIfFailed()

        assertEquals(listOf("register", "mark", "flush"), pushDevices.calls)
    }

    @Test
    fun aNewTrigger_replacesTheWaitingRound() = runTest {
        pushDevices.registerResults += FAILED
        val register = useCase()

        register()
        advance(5.seconds)
        register() // e.g. a new token: tries at once, and succeeds
        advance(1.hours)

        assertEquals(2, registerCalls())
    }
}
