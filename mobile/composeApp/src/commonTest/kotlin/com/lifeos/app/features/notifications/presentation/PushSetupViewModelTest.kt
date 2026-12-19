package com.lifeos.app.features.notifications.presentation

import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult
import com.lifeos.app.features.notifications.domain.repository.NotificationPermissionPromptRepository
import com.lifeos.app.features.notifications.domain.usecase.RegisterPushDeviceUseCase
import com.lifeos.app.testing.FakePushDeviceRepository
import com.lifeos.app.testing.FakeSystemNotificationSettings
import com.lifeos.app.testing.eagerApplicationScope
import com.lifeos.app.testing.registerPushDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PushSetupViewModelTest {

    private val pushDevices = FakePushDeviceRepository()
    private val settings = FakeSystemNotificationSettings(needsPermission = true)
    private val prompt = FakePrompt()

    private fun createViewModel() = PushSetupViewModel(registerPushDevice(pushDevices), settings, prompt)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun enteringTheSignedInApp_registersTheDevice() {
        createViewModel()

        assertEquals(listOf("register"), pushDevices.calls)
    }

    @Test
    fun comingToTheForeground_retriesOnlyAFailedRegistration() {
        pushDevices.registerResults += PushRegistrationResult.FAILED
        val register = RegisterPushDeviceUseCase(pushDevices, eagerApplicationScope(), retryDelays = emptyList())
        val viewModel = PushSetupViewModel(register, settings, prompt)

        viewModel.onAppForegrounded() // the first attempt failed: try again
        viewModel.onAppForegrounded() // that one succeeded: nothing more to send

        assertEquals(listOf("register", "register"), pushDevices.calls)
    }

    @Test
    fun withoutThePermission_explainsFirst_thenAsksTheSystem() = runTest {
        val viewModel = createViewModel()
        assertTrue(viewModel.isRationaleVisible.value)

        viewModel.onAllowClicked()

        assertEquals(PushSetupAction.RequestPermission, viewModel.actions.first())
        assertFalse(viewModel.isRationaleVisible.value)
        assertTrue(prompt.shown)
    }

    @Test
    fun notNow_closesTheExplanation_withoutAskingTheSystem_andItDoesNotComeBack() {
        val viewModel = createViewModel()

        viewModel.onLaterClicked()

        assertFalse(viewModel.isRationaleVisible.value)
        assertTrue(prompt.shown)
        assertFalse(createViewModel().isRationaleVisible.value)
    }

    @Test
    fun noExplanation_whenThePermissionIsNotNeeded_orPushIsUnavailable() {
        settings.needsPermission = false
        assertFalse(createViewModel().isRationaleVisible.value)

        settings.needsPermission = true
        settings.isPushSupported = false
        assertFalse(createViewModel().isRationaleVisible.value)
    }

    private class FakePrompt : NotificationPermissionPromptRepository {
        var shown = false
        override suspend fun isPromptShown() = shown
        override suspend fun markPromptShown() {
            shown = true
        }
    }
}
