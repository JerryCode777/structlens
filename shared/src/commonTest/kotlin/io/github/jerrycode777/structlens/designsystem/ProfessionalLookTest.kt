package io.github.jerrycode777.structlens.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.github.jerrycode777.structlens.Screen
import io.github.jerrycode777.structlens.duskIn
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The screening is the serious desk inside the same game: its theme is drawn from the game's
 * palette, the game's coral is kept for the one thing to press next, every word stays readable, and
 * it keeps the game's day look when the system is dark.
 */
@OptIn(ExperimentalTestApi::class)
class ProfessionalLookTest {
    private class Look(
        val scheme: ColorScheme,
        val palette: StructLensPalette,
        val game: GameColors,
    )

    private fun lookIn(dark: Boolean): Look {
        var look: Look? = null
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn {
                StructLensTheme(darkTheme = dark) {
                    look = Look(MaterialTheme.colorScheme, StructLensTheme.palette, gameColors())
                }
            }
            waitForIdle()
        }
        return checkNotNull(look)
    }

    private fun contrast(
        text: Color,
        back: Color,
    ): Float {
        val a = text.compositeOver(back).luminance()
        val b = back.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    @Test
    fun byDayTheCardsAreTheGamesSignboardsOutlinedInItsInk() {
        val look = lookIn(dark = false)
        assertEquals(look.game.sign, look.scheme.surface, "A card stands on the game's signboard colour")
        assertEquals(look.game.ink, look.palette.edge, "Cards and buttons are outlined in the game's ink")
        assertEquals(look.game.ink, look.scheme.onSurface, "Words are written in the game's ink")
    }

    @Test
    fun theCoralIsKeptForTheMainButtonAndNeverForAChoiceOrAFinding() {
        for (dark in listOf(false, true)) {
            val look = lookIn(dark)
            val action = look.palette.action
            val elsewhere =
                listOf(
                    look.scheme.primary,
                    look.scheme.primaryContainer,
                    look.scheme.secondary,
                    look.scheme.error,
                    look.palette.attention.accent,
                    look.palette.caution.accent,
                )
            for (colour in elsewhere) {
                assertNotEquals(
                    action,
                    colour,
                    "dark=$dark: the coral is the main button's alone",
                )
            }
        }
    }

    @Test
    fun everyWordOfTheScreeningIsReadableByDayAndAtDusk() {
        for (dark in listOf(false, true)) {
            val look = lookIn(dark)
            val s = look.scheme
            val p = look.palette
            val pairs =
                mapOf(
                    "page" to (s.onBackground to s.background),
                    "header on the sky" to (s.onBackground to p.sky),
                    "card" to (s.onSurface to s.surface),
                    "quiet words on a card" to (s.onSurfaceVariant to s.surface),
                    "quiet words on the page" to (s.onSurfaceVariant to s.background),
                    "link on a card" to (s.primary to s.surface),
                    "link on the page" to (s.primary to s.background),
                    "chosen" to (s.onPrimaryContainer to s.primaryContainer),
                    "chosen segment" to (s.onSecondary to s.secondary),
                    "main button" to (p.onAction to p.action),
                    "attention" to (p.attention.content to p.attention.container),
                    "caution" to (p.caution.content to p.caution.container),
                    "investigate" to (p.investigate.content to p.investigate.container),
                    "unknown" to (p.unknown.content to p.unknown.container),
                )
            for ((name, pair) in pairs) {
                val ratio = contrast(pair.first, pair.second)
                assertTrue(ratio >= MIN_TEXT_CONTRAST, "dark=$dark, $name: contrast $ratio is below $MIN_TEXT_CONTRAST")
            }
            // An outline that marks a control needs to be seen too, against the card and the page.
            for (back in listOf(s.surface, s.background)) {
                val ratio = contrast(p.edge, back)
                assertTrue(ratio >= MIN_LINE_CONTRAST, "dark=$dark: an edge of contrast $ratio is hard to see")
            }
        }
    }

    @Test
    fun professionalModeFollowsTheGameNotTheSystem() {
        val game = listOf(Screen.Welcome, Screen.Game, Screen.GameBuilding("first-beam"))
        val desk = listOf(Screen.Start, Screen.Assessments, Screen.Settings, Screen.Overview("a"), Screen.Report("a"))
        for (screen in game) {
            assertTrue(duskIn(systemDark = true, screen), "$screen: the game turns to dusk")
            assertFalse(duskIn(systemDark = false, screen), "$screen: and is by day otherwise")
        }
        for (screen in desk) {
            assertFalse(duskIn(systemDark = true, screen), "$screen: the firm's desk stays on the game's day look")
        }
    }

    private companion object {
        const val MIN_TEXT_CONTRAST = 4.5f
        const val MIN_LINE_CONTRAST = 3f
    }
}
