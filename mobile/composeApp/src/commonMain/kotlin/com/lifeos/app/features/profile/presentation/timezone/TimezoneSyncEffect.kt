package com.lifeos.app.features.profile.presentation.timezone

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import org.koin.compose.viewmodel.koinViewModel

/**
 * Starts [TimezoneSyncViewModel] for the signed-in shell, next to
 * `PushSetupEffect`. Shows nothing; the ViewModel outlives recomposition
 * and rotation, so the sync runs once per shell entry (plus its retries).
 */
@Composable
fun TimezoneSyncEffect() {
    val viewModel = koinViewModel<TimezoneSyncViewModel>()
    // ON_START also fires on the first composition, while init's attempt runs: a no-op then.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAppForegrounded() }
}
