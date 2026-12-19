package com.lifeos.app.features.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.notifications.domain.repository.NotificationPermissionPromptRepository
import com.lifeos.app.features.notifications.domain.repository.SystemNotificationSettings
import com.lifeos.app.features.notifications.domain.usecase.RegisterPushDeviceUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface PushSetupAction {
    data object RequestPermission : PushSetupAction
}

/**
 * Runs once per entry into the signed-in app shell (after sign-in or
 * sign-up, or at app start with a session): registers this device for push
 * and, on Android 13+ without the permission, explains why the app asks
 * before the system dialog appears. The explanation shows once per install;
 * "Şimdi değil" or a denial leaves the app working as usual, and Profile
 * points to the system settings from then on.
 *
 * Each return to the foreground retries a registration whose retries all
 * failed ([onAppForegrounded]); a registered device isn't sent again.
 */
class PushSetupViewModel(
    private val registerPushDevice: RegisterPushDeviceUseCase,
    private val systemSettings: SystemNotificationSettings,
    private val permissionPrompt: NotificationPermissionPromptRepository,
) : ViewModel() {

    private val _isRationaleVisible = MutableStateFlow(false)
    val isRationaleVisible: StateFlow<Boolean> = _isRationaleVisible.asStateFlow()

    private val _actions = Channel<PushSetupAction>(Channel.BUFFERED)
    val actions = _actions.receiveAsFlow()

    init {
        registerPushDevice()
        viewModelScope.launch {
            val shouldExplain = systemSettings.isPushSupported &&
                systemSettings.needsRuntimePermission() &&
                !permissionPrompt.isPromptShown()
            _isRationaleVisible.value = shouldExplain
        }
    }

    fun onAppForegrounded() {
        registerPushDevice.retryIfFailed()
    }

    fun onAllowClicked() {
        _isRationaleVisible.value = false
        viewModelScope.launch {
            permissionPrompt.markPromptShown()
            _actions.send(PushSetupAction.RequestPermission)
        }
    }

    fun onLaterClicked() {
        _isRationaleVisible.value = false
        viewModelScope.launch { permissionPrompt.markPromptShown() }
    }
}
