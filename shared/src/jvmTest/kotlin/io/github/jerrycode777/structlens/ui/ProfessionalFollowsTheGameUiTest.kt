package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Professional mode is the firm's desk inside the game: it keeps the game's day look when the
 * system is dark, so going there from the town, at the player's real home, is not a jump into another
 * app. Only the game's own screens turn to dusk.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class ProfessionalFollowsTheGameUiTest {
    private var bars: SystemBarAppearance? = null

    private fun ComposeUiTest.showApp(dark: Boolean) {
        val dir = Path(SystemTemporaryDirectory, "sl-pro-theme-${Random.nextLong().toString(16)}", "assessments")
        tutorialBehind(dir)
        setContentIn(AppLanguage.ENGLISH) {
            CompositionLocalProvider(LocalSystemTheme provides if (dark) SystemTheme.Dark else SystemTheme.Light) {
                Box(Modifier.requiredSize(1000.dp, 760.dp).testTag(ROOT)) {
                    App(
                        dir.toString(),
                        AppSettings(AppLanguage.ENGLISH),
                        onSystemBarAppearanceChange = { bars = it },
                        // These tests are about the look of professional mode; nothing may go to the demo access.
                        demoAccessByDefault = false,
                    )
                }
            }
        }
        waitUntil("the title", 15_000L) { onAllNodes(hasTestTag(PLAY)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        // A new player's first launch opens on the opening story, over the title; these tests skip it.
        val skip = onAllNodes(hasTestTag("game-story-skip")).fetchSemanticsNodes()
        if (skip.isNotEmpty()) onNode(hasTestTag("game-story-skip")).performClick()
        waitForIdle()
    }

    /** Whether the top of the window is a day page or sky: light, where dusk and the dark theme are deep blue. */
    private fun ComposeUiTest.dayAtTheTop(): Boolean {
        val top = onNode(hasTestTag(ROOT)).captureToImage().toPixelMap()[2, 2]
        return top.luminance() > DAY_LUMINANCE
    }

    /** Play, into the town, and in at the player's real home. */
    private fun ComposeUiTest.enterProfessionalMode() = walkIntoTheRealHome(15_000L)

    @Test
    fun withTheSystemDarkProfessionalModeStaysOnTheGamesDaySky() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showApp(dark = true)
            // The title is the game's own: at dusk, with light icons on its bars.
            assertEquals(SystemBarAppearance.LIGHT_ICONS, bars)
            assertFalse(dayAtTheTop(), "the title is at dusk")
            enterProfessionalMode()
            assertTrue(dayAtTheTop(), "the day page, not the dark theme's")
            assertEquals(SystemBarAppearance.DARK_ICONS, bars, "dark icons over the day sky")
        }

    @Test
    fun withTheSystemDarkTheSettingsOpenedFromTheGameStayOnTheDaySkyToo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showApp(dark = true)
            onAllNodes(hasContentDescription("Settings")).onFirst().performClick()
            waitForIdle()
            assertTrue(dayAtTheTop())
            assertEquals(SystemBarAppearance.DARK_ICONS, bars)
        }

    @Test
    fun byDayTheTitleAndProfessionalModeShareTheSameBars() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showApp(dark = false)
            assertEquals(SystemBarAppearance.DARK_ICONS, bars)
            enterProfessionalMode()
            assertTrue(dayAtTheTop())
            assertEquals(SystemBarAppearance.DARK_ICONS, bars)
        }

    private companion object {
        const val ROOT = "window"
        const val PLAY = "game-title-play"
        const val DAY_LUMINANCE = 0.4f
    }
}
