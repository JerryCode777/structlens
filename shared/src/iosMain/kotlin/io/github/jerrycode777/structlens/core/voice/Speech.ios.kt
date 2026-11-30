package io.github.jerrycode777.structlens.core.voice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.cinterop.ObjCSignatureOverride
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.darwin.NSObject

/** Dictation on iOS needs the Speech framework and an audio session; it is not implemented yet. */
@Composable
actual fun rememberSpeechInput(): SpeechInput = UnavailableSpeechInput

@Composable
actual fun rememberSpeechOutput(): SpeechOutput {
    val output = remember { IosSpeechOutput() }
    DisposableEffect(output) { onDispose { output.stop() } }
    return output
}

/** Reads text with the system synthesizer and reports when the reading ends or is stopped. */
private class IosSpeechOutput : SpeechOutput {
    private val synthesizer = AVSpeechSynthesizer()
    private var current: AVSpeechUtterance? = null
    private var onFinished: () -> Unit = {}

    // The synthesizer keeps only a weak reference to its delegate, so it is held here.
    private val delegate = Delegate(::ended)

    init {
        synthesizer.delegate = delegate
    }

    override val isAvailable: Boolean = true

    override fun speak(
        text: String,
        languageTag: String,
        onFinished: () -> Unit,
    ) {
        stop()
        if (text.isBlank()) return onFinished()
        val utterance = AVSpeechUtterance(string = text)
        utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage(languageTag)
        current = utterance
        this.onFinished = onFinished
        synthesizer.speakUtterance(utterance)
    }

    override fun stop() {
        val interrupted = current ?: return
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        ended(interrupted)
    }

    /** Called when an utterance finished or was cancelled. Late events of a replaced utterance are ignored. */
    private fun ended(utterance: AVSpeechUtterance) {
        if (utterance !== current) return
        current = null
        val callback = onFinished
        onFinished = {}
        callback()
    }

    private class Delegate(
        private val onEnd: (AVSpeechUtterance) -> Unit,
    ) : NSObject(),
        AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(
            synthesizer: AVSpeechSynthesizer,
            didFinishSpeechUtterance: AVSpeechUtterance,
        ) = onEnd(didFinishSpeechUtterance)

        @ObjCSignatureOverride
        override fun speechSynthesizer(
            synthesizer: AVSpeechSynthesizer,
            didCancelSpeechUtterance: AVSpeechUtterance,
        ) = onEnd(didCancelSpeechUtterance)
    }
}
