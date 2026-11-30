package io.github.jerrycode777.structlens.core.voice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Dictation through the system's speech dialog. The dialog belongs to the device's speech service,
 * which records the audio itself, so this app needs no microphone permission.
 */
@Composable
actual fun rememberSpeechInput(): SpeechInput {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<((SpeechResult) -> Unit)?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val text =
                result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.takeIf { result.resultCode == Activity.RESULT_OK && it.isNotBlank() }
            pending?.invoke(text?.let(SpeechResult::Recognised) ?: SpeechResult.NothingHeard)
            pending = null
        }
    return remember(context, launcher) {
        object : SpeechInput {
            override val isAvailable: Boolean =
                recognitionIntent("en").resolveActivity(context.packageManager) != null

            override fun listen(
                languageTag: String,
                onResult: (SpeechResult) -> Unit,
            ) {
                pending = onResult
                try {
                    launcher.launch(recognitionIntent(languageTag))
                } catch (_: ActivityNotFoundException) {
                    pending = null
                    onResult(SpeechResult.Failed)
                }
            }
        }
    }
}

private fun recognitionIntent(languageTag: String): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

@Composable
actual fun rememberSpeechOutput(): SpeechOutput {
    val context = LocalContext.current
    val output = remember(context) { AndroidSpeechOutput(context.applicationContext) }
    DisposableEffect(output) { onDispose { output.release() } }
    return output
}

/** Reads text with the device's text-to-speech engine. Available once the engine reports it is ready. */
private class AndroidSpeechOutput(
    context: Context,
) : SpeechOutput {
    private var ready by mutableStateOf(false)
    private var onFinished: () -> Unit = {}
    private val engine: TextToSpeech = TextToSpeech(context) { status -> ready = status == TextToSpeech.SUCCESS }

    init {
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) = finished()

                @Deprecated("Replaced by onError(String, Int) in the platform, still required to override")
                override fun onError(utteranceId: String?) = finished()
            },
        )
    }

    override val isAvailable: Boolean get() = ready

    override fun speak(
        text: String,
        languageTag: String,
        onFinished: () -> Unit,
    ) {
        if (!ready || text.isBlank()) return onFinished()
        this.onFinished = onFinished
        engine.setLanguage(Locale.forLanguageTag(languageTag))
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID) != TextToSpeech.SUCCESS) finished()
    }

    override fun stop() {
        if (ready) engine.stop()
        finished()
    }

    fun release() {
        engine.stop()
        engine.shutdown()
    }

    private fun finished() {
        val callback = onFinished
        onFinished = {}
        callback()
    }

    private companion object {
        const val UTTERANCE_ID = "structlens-reply"
    }
}
