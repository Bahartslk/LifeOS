package com.lifeos.app.features.ai.presentation.chat.voice

import androidx.compose.runtime.Composable

/** Not supported on iOS yet, so the microphone is hidden there. */
private object UnsupportedVoiceInput : VoiceInput {
    override val isSupported: Boolean = false
    override fun start() = Unit
}

@Composable
actual fun rememberVoiceInput(onResult: (VoiceInputResult) -> Unit): VoiceInput = UnsupportedVoiceInput
