package io.github.jerrycode777.structlens.core.voice

import androidx.compose.runtime.Composable

/** What came of one dictation. */
sealed interface SpeechResult {
    /** The owner said something; [text] is offered for review and is never sent automatically. */
    data class Recognised(
        val text: String,
    ) : SpeechResult

    /** The owner cancelled or nothing was understood. */
    data object NothingHeard : SpeechResult

    /** The platform's speech service could not be used. */
    data object Failed : SpeechResult
}

/**
 * Port for dictating an answer. The recognised text goes back to the caller, which puts it in the
 * answer field for the owner to read, correct and send. Recognition is done by the platform's
 * speech service, which may process the audio outside the device.
 */
interface SpeechInput {
    /** False where the platform has no usable speech recogniser; hide the microphone control then. */
    val isAvailable: Boolean

    /** Listens once in the language of [languageTag] ("en", "es") and reports the outcome. */
    fun listen(
        languageTag: String,
        onResult: (SpeechResult) -> Unit,
    )
}

/** Port for reading the assistant's reply aloud, on request only. */
interface SpeechOutput {
    /** False where the platform has no usable speech engine; hide the read-aloud control then. */
    val isAvailable: Boolean

    /** Reads [text] in the language of [languageTag], replacing anything still being read. */
    fun speak(
        text: String,
        languageTag: String,
        onFinished: () -> Unit = {},
    )

    /** Stops reading. Does nothing when silent. */
    fun stop()
}

/** Used on platforms without a speech recogniser. */
object UnavailableSpeechInput : SpeechInput {
    override val isAvailable: Boolean = false

    override fun listen(
        languageTag: String,
        onResult: (SpeechResult) -> Unit,
    ) = onResult(SpeechResult.Failed)
}

/** Used on platforms without a speech engine. */
object UnavailableSpeechOutput : SpeechOutput {
    override val isAvailable: Boolean = false

    override fun speak(
        text: String,
        languageTag: String,
        onFinished: () -> Unit,
    ) = onFinished()

    override fun stop() = Unit
}

/** The platform's dictation, remembered for the calling screen. */
@Composable
expect fun rememberSpeechInput(): SpeechInput

/** The platform's speech engine, remembered for the calling screen and released when it leaves. */
@Composable
expect fun rememberSpeechOutput(): SpeechOutput

/** Shared rules for putting dictated text into an answer the owner may already be typing. */
object Dictation {
    /** Longest dictated text accepted at once; the rest is dropped. */
    const val MAX_LENGTH = 1000

    /**
     * Adds [recognised] to [draft] with a single space between them. The draft is never replaced,
     * so dictating again continues the answer instead of erasing what the owner wrote.
     */
    fun appendTo(
        draft: String,
        recognised: String,
    ): String {
        val spoken = recognised.replace(WHITESPACE, " ").trim().take(MAX_LENGTH)
        val written = draft.trimEnd()
        return when {
            spoken.isEmpty() -> draft
            written.isEmpty() -> spoken
            else -> "$written $spoken"
        }
    }

    private val WHITESPACE = Regex("\\s+")
}
