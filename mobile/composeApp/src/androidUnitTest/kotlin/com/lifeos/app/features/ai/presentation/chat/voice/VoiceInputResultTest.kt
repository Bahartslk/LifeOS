package com.lifeos.app.features.ai.presentation.chat.voice

import android.app.Activity
import android.speech.RecognizerIntent
import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceInputResultTest {

    @Test
    fun ok_givesTheBestGuess() {
        assertEquals(
            VoiceInputResult.Recognized("yarın toplantı ekle"),
            toVoiceInputResult(Activity.RESULT_OK, listOf("yarın toplantı ekle", "yarın toplantı ekler")),
        )
    }

    @Test
    fun ok_withoutText_isNotUnderstood() {
        listOf(null, emptyList(), listOf("  ")).forEach { texts ->
            assertEquals(VoiceInputResult.NotUnderstood, toVoiceInputResult(Activity.RESULT_OK, texts))
        }
    }

    @Test
    fun closing_isCancelled_andNoMatchIsNotUnderstood() {
        assertEquals(VoiceInputResult.Cancelled, toVoiceInputResult(Activity.RESULT_CANCELED, null))
        assertEquals(VoiceInputResult.NotUnderstood, toVoiceInputResult(RecognizerIntent.RESULT_NO_MATCH, null))
    }

    @Test
    fun everyRecognizerError_isAFailure() {
        listOf(
            RecognizerIntent.RESULT_CLIENT_ERROR,
            RecognizerIntent.RESULT_SERVER_ERROR,
            RecognizerIntent.RESULT_NETWORK_ERROR,
            RecognizerIntent.RESULT_AUDIO_ERROR,
        ).forEach { code -> assertEquals(VoiceInputResult.Failed, toVoiceInputResult(code, null)) }
    }
}
