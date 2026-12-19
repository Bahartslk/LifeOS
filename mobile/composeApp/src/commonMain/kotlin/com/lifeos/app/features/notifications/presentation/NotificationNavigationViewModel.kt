package com.lifeos.app.features.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.app.features.notifications.domain.model.NotificationTarget
import com.lifeos.app.features.notifications.domain.repository.PendingNotificationTargetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull

/**
 * Hands a tapped notification's target to the signed-in app shell exactly
 * once, and drops it whenever a signed-out screen is showing (sign-in,
 * sign-up, onboarding...): a tap while signed out, or one left over from
 * before a sign-out, must never open in the next user's session.
 *
 * Owned by the root navigation host (one instance per activity, kept
 * across rotation), which reports via [onSignedOutScreenVisible] and passes
 * [targets] to the app shell.
 */
class NotificationNavigationViewModel(
    private val pendingTargets: PendingNotificationTargetRepository,
) : ViewModel() {

    private val signedOutScreenVisible = MutableStateFlow(false)

    /** Each pending target, taken (and so forgotten) as it is emitted. */
    val targets: Flow<NotificationTarget> = pendingTargets.target
        .filterNotNull()
        .mapNotNull { pendingTargets.consume() }

    init {
        combine(pendingTargets.target, signedOutScreenVisible) { target, signedOut ->
            if (target != null && signedOut) pendingTargets.clear()
        }.launchIn(viewModelScope)
    }

    fun onSignedOutScreenVisible(visible: Boolean) {
        signedOutScreenVisible.value = visible
    }
}
