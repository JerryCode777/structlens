package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The town's two special places: the free site, locked or open, and the player's own home. */
@OptIn(ExperimentalTestApi::class)
class GameTownPlacesTest {
    @Test
    fun aLockedFreeSiteShowsItsPadlockAndTheExperienceItStillNeeds() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPlaces(AppLanguage.ENGLISH, locked = true, xpNeeded = 30, experience = 10)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertTrue("Locked" in words, "$words")
            assertTrue("You need more experience to build this project" in words, "$words")
            assertTrue("Needs 30 XP · you have 10" in words, "$words")
            onNodeWithText("Free site").assertExists()
            onNodeWithText("Needs 30 XP · you have 10").assertExists()
        }

    @Test
    fun anOpenFreeSiteHasNoPadlock() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPlaces(AppLanguage.ENGLISH, locked = false, xpNeeded = 30, experience = 40)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertEquals(1, words.size, "$words")
            assertFalse(words.any { "Locked" in it || "XP" in it }, "$words")
            onNodeWithText("Free site").assertExists()
            onNodeWithText("Choose a building and a test, then build").assertExists()
            onNodeWithText("XP", substring = true).assertDoesNotExist()
        }

    @Test
    fun theOwnHomeSaysItIsTheRealHomeWithNoStarsAndNoTest() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPlaces(AppLanguage.ENGLISH, locked = false)
            val home = descriptionOf(GAME_TOWN_OWN_HOME_TAG)
            // The tag of the technology used inside, read first, and then the picture.
            assertEquals("AI Vision", home.first(), "$home")
            assertTrue(home.last().contains("drawing board"), "$home")
            onNodeWithText("Your real home").assertExists()
            onNodeWithText(
                "Draw it, an AI reads it, and you see what an engineer should check. No stars, no test.",
            ).assertExists()
        }

    @Test
    fun bothPlacesSpeakSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPlaces(AppLanguage.SPANISH, locked = true, xpNeeded = 30, experience = 20)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertTrue("Cerrado" in words, "$words")
            assertTrue("Necesitas más experiencia para construir este proyecto" in words, "$words")
            assertTrue("Pide 30 XP · tienes 20" in words, "$words")
            onNodeWithText("Pide 30 XP · tienes 20").assertExists()
            onNodeWithText("Obra libre").assertExists()
            onNodeWithText("Tu casa real").assertExists()
            onNodeWithText(
                "Dibújala, una IA la lee y ves qué debería revisar un ingeniero. Sin estrellas ni prueba.",
            ).assertExists()
            val home = descriptionOf(GAME_TOWN_OWN_HOME_TAG)
            assertEquals("Visión IA", home.first(), "$home")
            assertTrue(home.last().contains("tablero de dibujo"), "$home")
        }

    @Test
    fun anOpenFreeSiteInSpanishHasNoPadlock() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPlaces(AppLanguage.SPANISH, locked = false)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertFalse("Cerrado" in words, "$words")
            onNodeWithText("Elige un edificio y una prueba, y construye").assertExists()
        }

    private fun ComposeUiTest.descriptionOf(tag: String): List<String> =
        onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty()

    private fun ComposeUiTest.showPlaces(
        language: AppLanguage,
        locked: Boolean,
        xpNeeded: Int = 30,
        experience: Int = 30,
    ) {
        setContentIn(language) {
            StructLensTheme {
                Column {
                    FreeSitePlacePicture(locked, xpNeeded, experience, Modifier.size(168.dp, 112.dp))
                    FreeSitePlaceCaption(locked, xpNeeded, experience, Modifier.width(200.dp))
                    OwnHomePlacePicture(Modifier.size(168.dp, 112.dp))
                    OwnHomePlaceCaption(Modifier.width(200.dp))
                }
            }
        }
    }
}
