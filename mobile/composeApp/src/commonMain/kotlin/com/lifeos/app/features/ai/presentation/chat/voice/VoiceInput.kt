package com.lifeos.app.features.ai.presentation.chat.voice

import androidx.compose.runtime.Composable

/** How one round of speaking ended. */
sealed interface VoiceInputResult {
    data class Recognized(val text: String) : VoiceInputResult

    /** The user closed the speech screen. */
    data object Cancelled : VoiceInputResult

    /** Nothing was said, or it could not be understood. */
    data object NotUnderstood : VoiceInputResult

    /** The speech screen could not open or stopped with an error. */
    data object Failed : VoiceInputResult
}

/**
 * The device's own speech recognition. The system's screen listens and
 * returns only text: the app never receives, records or stores audio.
 */
interface VoiceInput {
    /** False when the device has no speech recognition; the microphone is hidden then. */
    val isSupported: Boolean

    /** Opens the system's speech screen, listening in Turkish. */
    fun start()
}

/** The platform's [VoiceInput]; [onResult] gets the outcome of every [VoiceInput.start]. */
@Composable
expect fun rememberVoiceInput(onResult: (VoiceInputResult) -> Unit): VoiceInput
