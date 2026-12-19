package com.lifeos.app.features.profile.presentation.timezone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.profile.domain.usecase.SyncDeviceTimezoneUseCase
import kotlinx.coroutines.launch

/**
 * Copies the device time zone to the backend once per entry into the
 * signed-in shell (after sign-in or sign-up, or at app start with a
 * session), in the background. It has no state: nothing waits for it, and
 * a failure is ignored ([SyncDeviceTimezoneUseCase] is best effort and
 * sends nothing when the zones already match).
 */
class TimezoneSyncViewModel(syncDeviceTimezone: SyncDeviceTimezoneUseCase) : ViewModel() {
    init {
        viewModelScope.launch { syncDeviceTimezone() }
    }
}
