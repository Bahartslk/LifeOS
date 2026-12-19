package com.lifeos.app.features.profile.presentation.timezone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.core.util.BACKGROUND_RETRY_DELAYS
import com.lifeos.app.features.profile.domain.usecase.SyncDeviceTimezoneUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * Copies the device time zone to the backend once per entry into the
 * signed-in shell (after sign-in or sign-up, or at app start with a
 * session), in the background. It has no state: nothing waits for it.
 * A sync that fails (offline, the backend asleep) is retried after each of
 * [retryDelays], and once more at the next return to the foreground
 * ([onAppForegrounded]) if all of those failed. A settled sync isn't
 * repeated ([SyncDeviceTimezoneUseCase] sends nothing when the zones
 * already match). Leaving the shell (sign-out) clears this ViewModel and
 * stops the retries with it.
 */
class TimezoneSyncViewModel(
    private val syncDeviceTimezone: SyncDeviceTimezoneUseCase,
    private val retryDelays: List<Duration> = BACKGROUND_RETRY_DELAYS,
) : ViewModel() {

    private var round: Job? = null
    private var lastAttemptFailed = false

    init {
        startRound()
    }

    fun onAppForegrounded() {
        if (lastAttemptFailed && round?.isActive != true) startRound()
    }

    private fun startRound() {
        round = viewModelScope.launch {
            for (delayBeforeAttempt in listOf(Duration.ZERO) + retryDelays) {
                delay(delayBeforeAttempt)
                lastAttemptFailed = !syncDeviceTimezone()
                if (!lastAttemptFailed) return@launch
            }
        }
    }
}
