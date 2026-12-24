package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.jerrycode777.structlens.core.voice.FakeSpeechInput
import io.github.jerrycode777.structlens.core.voice.FakeSpeechOutput
import io.github.jerrycode777.structlens.core.voice.SpeechInput
import io.github.jerrycode777.structlens.core.voice.SpeechResult
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class VoiceTest {
    private val sent = mutableListOf<String>()

    private fun ComposeUiTest.showAnswerField(speechInput: SpeechInput) {
        setContentIn {
            StructLensTheme {
                // The field is stateless; the test plays the caller that keeps the text.
                var draft by remember { mutableStateOf("") }
                AnswerField(
                    value = draft,
                    onValueChange = { draft = it },
                    enabled = true,
                    onSend = { sent += draft },
                    speechInput = speechInput,
                )
            }
        }
    }

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) {
        waitUntil("node to appear", TIMEOUT_MILLIS) { count(matcher) > 0 }
    }

    @Test
    fun dictatedTextGoesIntoTheFieldAndIsNotSentByItself() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val speech = FakeSpeechInput(true, SpeechResult.Recognised("three floors"))
            showAnswerField(speech)
            await(hasContentDescription(MICROPHONE))

            onNode(hasContentDescription(MICROPHONE)).performClick()

            await(hasText("three floors"))
            assertEquals(listOf("en"), speech.languages)
            assertTrue(sent.isEmpty())

            onNode(hasText("Send") and hasClickAction()).performClick()
            assertEquals(listOf("three floors"), sent)
        }

    @Test
    fun aDictationThatHeardNothingSaysSoAndChangesNothing() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showAnswerField(FakeSpeechInput(true, SpeechResult.NothingHeard))
            await(hasContentDescription(MICROPHONE))

            onNode(hasContentDescription(MICROPHONE)).performClick()

            await(hasText("Nothing was recognised", substring = true))
            assertTrue(sent.isEmpty())
        }

    @Test
    fun thereIsNoMicrophoneWhereThePlatformCannotDictate() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showAnswerField(FakeSpeechInput(isAvailable = false))
            await(hasText("Send"))

            assertEquals(0, count(hasContentDescription(MICROPHONE)))
            assertEquals(0, count(hasText("speech service", substring = true)))
        }

    @Test
    fun readingAloudUsesTheAppLanguageAndStopsOnASecondRequest() {
        val output = FakeSpeechOutput()
        val readAloud = ReadAloud(output, languageTag = "es")

        readAloud.toggle("¿Cuántos pisos tiene?")
        assertEquals(listOf("¿Cuántos pisos tiene?" to "es"), output.spoken)
        assertEquals("¿Cuántos pisos tiene?", readAloud.speaking)

        readAloud.toggle("¿Cuántos pisos tiene?")
        assertFalse(output.isSpeaking)
        assertNull(readAloud.speaking)
    }

    @Test
    fun theSpeakingMarkClearsWhenTheEngineFinishes() {
        val output = FakeSpeechOutput()
        val readAloud = ReadAloud(output, languageTag = "en")

        readAloud.toggle("How many storeys are there?")
        output.finishSpeaking()

        assertNull(readAloud.speaking)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MICROPHONE = "Answer by voice"
    }
}
