package com.lifeos.app.features.profile.presentation.timezone

import androidx.compose.runtime.Composable
import org.koin.compose.viewmodel.koinViewModel

/**
 * Starts [TimezoneSyncViewModel] for the signed-in shell, next to
 * `PushSetupEffect`. Shows nothing; the ViewModel outlives recomposition
 * and rotation, so the sync runs once per shell entry.
 */
@Composable
fun TimezoneSyncEffect() {
    koinViewModel<TimezoneSyncViewModel>()
}
