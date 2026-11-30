package io.github.jerrycode777.structlens.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Scripted dictation for tests: answers every [listen] with the next prepared result. */
class FakeSpeechInput(
    override val isAvailable: Boolean = true,
    vararg results: SpeechResult,
) : SpeechInput {
    private val remaining = ArrayDeque(results.toList())

    /** Language tags requested so far. */
    val languages = mutableListOf<String>()

    override fun listen(
        languageTag: String,
        onResult: (SpeechResult) -> Unit,
    ) {
        languages += languageTag
        onResult(remaining.removeFirstOrNull() ?: SpeechResult.NothingHeard)
    }
}

/** Records what was read aloud; [finishSpeaking] plays the role of the engine reaching the end. */
class FakeSpeechOutput(
    override val isAvailable: Boolean = true,
) : SpeechOutput {
    private var onFinished: (() -> Unit)? = null

    /** Every text passed to [speak], with its language. */
    val spoken = mutableListOf<Pair<String, String>>()

    val isSpeaking: Boolean get() = onFinished != null

    override fun speak(
        text: String,
        languageTag: String,
        onFinished: () -> Unit,
    ) {
        stop()
        spoken += text to languageTag
        this.onFinished = onFinished
    }

    override fun stop() = finishSpeaking()

    fun finishSpeaking() {
        val callback = onFinished
        onFinished = null
        callback?.invoke()
    }
}

class SpeechTest {
    @Test
    fun dictatedTextIsAddedToTheDraftAndNeverReplacesWhatTheOwnerTyped() {
        val input = FakeSpeechInput(true, SpeechResult.Recognised("  tiene dos   pisos\n"), SpeechResult.NothingHeard)
        var draft = "La casa "

        repeat(2) {
            input.listen("es") { result ->
                if (result is SpeechResult.Recognised) draft = Dictation.appendTo(draft, result.text)
            }
        }

        assertEquals("La casa tiene dos pisos", draft)
        assertEquals(listOf("es", "es"), input.languages)
    }

    @Test
    fun appendingHandlesEmptyDraftsEmptySpeechAndVeryLongSpeech() {
        assertEquals("two storeys", Dictation.appendTo("", "two storeys"))
        assertEquals("two storeys", Dictation.appendTo("   ", " two storeys "))
        assertEquals("It has", Dictation.appendTo("It has", "   "))
        assertEquals("It has two storeys", Dictation.appendTo("It has  ", "two storeys"))
        assertEquals(Dictation.MAX_LENGTH, Dictation.appendTo("", "a".repeat(5000)).length)
    }

    @Test
    fun readingAloudIsStoppableAndANewReplyReplacesTheOldOne() {
        val output = FakeSpeechOutput()
        val finished = mutableListOf<String>()

        output.speak("First reply.", "en") { finished += "first" }
        output.speak("Segunda respuesta.", "es") { finished += "second" }

        assertEquals(listOf("first"), finished)
        assertTrue(output.isSpeaking)
        output.stop()
        assertEquals(listOf("first", "second"), finished)
        assertFalse(output.isSpeaking)
        output.stop()
        assertEquals(2, finished.size)
        assertEquals(listOf("First reply." to "en", "Segunda respuesta." to "es"), output.spoken)
    }

    @Test
    fun unavailablePlatformsAnswerAtOnceInsteadOfHanging() {
        var result: SpeechResult? = null
        var finished = false

        UnavailableSpeechInput.listen("en") { result = it }
        UnavailableSpeechOutput.speak("Hello", "en") { finished = true }
        UnavailableSpeechOutput.stop()

        assertFalse(UnavailableSpeechInput.isAvailable)
        assertFalse(UnavailableSpeechOutput.isAvailable)
        assertEquals(SpeechResult.Failed, result)
        assertTrue(finished)
    }
}
