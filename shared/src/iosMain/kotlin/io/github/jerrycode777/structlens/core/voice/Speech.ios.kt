package io.github.jerrycode777.structlens.core.voice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance

/** Dictation on iOS needs the Speech framework and an audio session; it is not implemented yet. */
@Composable
actual fun rememberSpeechInput(): SpeechInput = UnavailableSpeechInput

@Composable
actual fun rememberSpeechOutput(): SpeechOutput {
    val output = remember { IosSpeechOutput() }
    DisposableEffect(output) { onDispose { output.stop() } }
    return output
}

/** Reads text with the system synthesizer. It does not report when reading ends. */
private class IosSpeechOutput : SpeechOutput {
    private val synthesizer = AVSpeechSynthesizer()

    override val isAvailable: Boolean = true

    override fun speak(
        text: String,
        languageTag: String,
        onFinished: () -> Unit,
    ) {
        stop()
        if (text.isNotBlank()) {
            val utterance = AVSpeechUtterance(string = text)
            utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage(languageTag)
            synthesizer.speakUtterance(utterance)
        }
        // Without a delegate the end of speech is unknown, so the caller is told at once.
        onFinished()
    }

    override fun stop() {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }
}
