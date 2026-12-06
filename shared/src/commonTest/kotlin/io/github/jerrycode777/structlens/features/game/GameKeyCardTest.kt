package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.KeySaving
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The card at the door of the real home that asks for the AI key: what it says, and what each answer leads to. */
@OptIn(ExperimentalTestApi::class)
class GameKeyCardTest {
    private val saved = mutableListOf<String>()
    private var entered = false
    private var cancelled = false
    private var example = false
    private var demoChosen = 0

    private fun ComposeUiTest.showCard(
        language: AppLanguage,
        answer: KeySaving,
        demoStored: Boolean = true,
    ) {
        setContentIn(language) {
            StructLensTheme {
                GameKeyCard(
                    save = { draft ->
                        saved += draft
                        answer
                    },
                    onEntered = { entered = true },
                    onCancel = { cancelled = true },
                    onSeeExample = { example = true },
                    useDemoAccess = {
                        demoChosen++
                        demoStored
                    },
                )
            }
        }
    }

    @Test
    fun theContestDemoAccessEntersTheHomeWithoutAKeyAndSaysWhereTheDataGoes() =
        runComposeUiTest {
            showCard(AppLanguage.ENGLISH, KeySaving.SAVED)
            onNodeWithText(
                "Your drawing and photos go through the author's server to the AI; nothing is kept.",
            ).assertExists()
            onNodeWithText("Use the contest demo access").assertIsEnabled().performClick()
            waitForIdle()
            assertEquals(1, demoChosen)
            assertTrue(entered)
            assertTrue(saved.isEmpty(), "No key is saved for the demo access")
        }

    @Test
    fun aDemoAccessThatCannotBeStoredKeepsTheCardAndSaysWhy() =
        runComposeUiTest {
            showCard(AppLanguage.ENGLISH, KeySaving.SAVED, demoStored = false)
            onNodeWithText("Use the contest demo access").performClick()
            onNodeWithText("The setting could not be saved on this device.", substring = true).assertExists()
            assertFalse(entered)
        }

    @Test
    fun theDemoAccessSpeaksSpanish() =
        runComposeUiTest {
            showCard(AppLanguage.SPANISH, KeySaving.SAVED)
            onNodeWithText(
                "Tu dibujo y tus fotos pasan por el servidor del autor hacia la IA; no se guarda nada.",
            ).assertExists()
            onNodeWithText("Usar el acceso de demostración del concurso").performClick()
            waitForIdle()
            assertTrue(entered)
        }

    @Test
    fun aKeyThatIsStoredEntersTheHome() =
        runComposeUiTest {
            showCard(AppLanguage.ENGLISH, KeySaving.SAVED)
            onNodeWithText("How AI Vision reads").assertExists()
            onNodeWithText("Save and enter").assertIsNotEnabled()
            onNodeWithTag(GAME_KEY_FIELD_TAG).performTextInput("sk-test-not-a-real-key")
            onNodeWithText("Save and enter").assertIsEnabled().performClick()
            waitForIdle()
            assertEquals(listOf("sk-test-not-a-real-key"), saved)
            assertTrue(entered)
        }

    @Test
    fun aKeyThatIsRefusedOrCannotBeStoredKeepsTheCardAndSaysWhy() =
        runComposeUiTest {
            // Read at each press: the first is refused, the second cannot be stored.
            var answer = KeySaving.REJECTED
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    GameKeyCard(
                        save = { answer },
                        onEntered = { entered = true },
                        onCancel = {},
                        onSeeExample = {},
                        useDemoAccess = { false },
                    )
                }
            }
            onNodeWithTag(GAME_KEY_FIELD_TAG).performTextInput("not a key")
            onNodeWithText("Save and enter").performClick()
            onNodeWithText("That does not look like a key", substring = true).assertExists()

            answer = KeySaving.FAILED
            onNodeWithText("Save and enter").performClick()
            onNodeWithText("The setting could not be saved on this device.", substring = true).assertExists()
            assertFalse(entered)
        }

    @Test
    fun theCardSpeaksSpanishAndOffersTheWayBackAndTheExample() =
        runComposeUiTest {
            showCard(AppLanguage.SPANISH, KeySaving.SAVED)
            onNodeWithText("Cómo lee la Visión IA").assertExists()
            onNodeWithText("La Visión IA lee el plano que dibujas", substring = true).assertExists()
            onNodeWithText("Guardar y entrar").assertExists()
            onNodeWithText("Ver un ejemplo etiquetado sin clave").performClick()
            assertTrue(example)
            onNodeWithText("Cancelar").performClick()
            assertTrue(cancelled)
            assertTrue(saved.isEmpty())
        }
}
