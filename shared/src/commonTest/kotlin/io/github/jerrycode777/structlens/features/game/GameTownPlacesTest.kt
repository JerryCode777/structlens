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
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The town's two special places: the free site, locked or open, and the player's own home. */
@OptIn(ExperimentalTestApi::class)
class GameTownPlacesTest {
    @Test
    fun aLockedFreeSiteShowsItsPadlockAndTheStarsItStillNeeds() =
        runComposeUiTest {
            showPlaces(AppLanguage.ENGLISH, locked = true, starsMissing = 4)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertTrue("Locked" in words, "$words")
            assertTrue("Opens with 4 more stars" in words, "$words")
            onNodeWithText("Free site").assertExists()
            onNodeWithText("Opens with 4 more stars").assertExists()
        }

    @Test
    fun oneStarMoreIsSaidInTheSingular() =
        runComposeUiTest {
            showPlaces(AppLanguage.ENGLISH, locked = true, starsMissing = 1)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertTrue("Opens with 1 more star" in words, "$words")
            onNodeWithText("1 more stars", substring = true).assertDoesNotExist()
        }

    @Test
    fun anOpenFreeSiteHasNoPadlock() =
        runComposeUiTest {
            showPlaces(AppLanguage.ENGLISH, locked = false, starsMissing = 0)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertEquals(1, words.size, "$words")
            assertFalse(words.any { "Locked" in it || "Opens with" in it }, "$words")
            onNodeWithText("Free site").assertExists()
            onNodeWithText("Choose a building and a test, then build").assertExists()
            onNodeWithText("Opens with", substring = true).assertDoesNotExist()
        }

    @Test
    fun theOwnHomeSaysItIsTheRealHomeWithNoStarsAndNoTest() =
        runComposeUiTest {
            showPlaces(AppLanguage.ENGLISH, locked = false, starsMissing = 0)
            assertTrue(descriptionOf(GAME_TOWN_OWN_HOME_TAG).single().contains("drawing board"))
            onNodeWithText("Your real home").assertExists()
            onNodeWithText(
                "Draw it, an AI reads it, and you see what an engineer should check. No stars, no test.",
            ).assertExists()
        }

    @Test
    fun bothPlacesSpeakSpanish() =
        runComposeUiTest {
            showPlaces(AppLanguage.SPANISH, locked = true, starsMissing = 1)
            val words = descriptionOf(GAME_TOWN_FREE_SITE_TAG)
            assertTrue("Cerrado" in words, "$words")
            assertTrue("Se abre con 1 estrella más" in words, "$words")
            onNodeWithText("Obra libre").assertExists()
            onNodeWithText("Tu casa real").assertExists()
            onNodeWithText(
                "Dibújala, una IA la lee y ves qué debería revisar un ingeniero. Sin estrellas ni prueba.",
            ).assertExists()
            assertTrue(descriptionOf(GAME_TOWN_OWN_HOME_TAG).single().contains("tablero de dibujo"))
        }

    @Test
    fun anOpenFreeSiteInSpanishHasNoPadlock() =
        runComposeUiTest {
            showPlaces(AppLanguage.SPANISH, locked = false, starsMissing = 0)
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
        starsMissing: Int,
    ) {
        setContentIn(language) {
            StructLensTheme {
                Column {
                    FreeSitePlacePicture(locked, starsMissing, Modifier.size(168.dp, 112.dp))
                    FreeSitePlaceCaption(locked, starsMissing, Modifier.width(200.dp))
                    OwnHomePlacePicture(Modifier.size(168.dp, 112.dp))
                    OwnHomePlaceCaption(Modifier.width(200.dp))
                }
            }
        }
    }
}
