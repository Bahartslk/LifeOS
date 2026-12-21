package com.lifeos.app.features.ai.presentation.chat.voice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

private const val SPEECH_LANGUAGE = "tr-TR"

/**
 * Uses the system's speech screen ([RecognizerIntent.ACTION_RECOGNIZE_SPEECH]).
 * That screen belongs to the phone's speech service, which does the recording,
 * so LifeOS needs no `RECORD_AUDIO` permission. Finding it on Android 11+
 * needs the `<queries>` entry in the manifest.
 */
@Composable
actual fun rememberVoiceInput(onResult: (VoiceInputResult) -> Unit): VoiceInput {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val texts = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        currentOnResult(toVoiceInputResult(result.resultCode, texts))
    }
    return remember(context, launcher) {
        AndroidVoiceInput(
            isSupported = speechIntent().resolveActivity(context.packageManager) != null,
            launcher = launcher,
            onFailed = { currentOnResult(VoiceInputResult.Failed) },
        )
    }
}

private class AndroidVoiceInput(
    override val isSupported: Boolean,
    private val launcher: ActivityResultLauncher<Intent>,
    private val onFailed: () -> Unit,
) : VoiceInput {
    override fun start() {
        try {
            launcher.launch(speechIntent())
        } catch (_: ActivityNotFoundException) {
            // The speech app was removed or disabled while the chat was open.
            onFailed()
        } catch (_: SecurityException) {
            onFailed()
        }
    }
}

private fun speechIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, SPEECH_LANGUAGE)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, SPEECH_LANGUAGE)
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

/** [texts] holds the recognizer's guesses, the best one first. */
internal fun toVoiceInputResult(resultCode: Int, texts: List<String>?): VoiceInputResult = when (resultCode) {
    Activity.RESULT_OK -> texts?.firstOrNull()?.takeIf { it.isNotBlank() }
        ?.let(VoiceInputResult::Recognized)
        ?: VoiceInputResult.NotUnderstood
    Activity.RESULT_CANCELED -> VoiceInputResult.Cancelled
    RecognizerIntent.RESULT_NO_MATCH -> VoiceInputResult.NotUnderstood
    else -> VoiceInputResult.Failed
}
