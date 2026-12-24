package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The opening story: five pictures, a line each, a tap anywhere goes on and the last one ends it;
 * Skip leaves from any picture. It says it is a game, as every screen of the game does.
 */
@OptIn(ExperimentalTestApi::class)
class GameStoryIntroUiTest {
    private var done = 0
    private var skipped = 0

    private fun ComposeUiTest.show(
        language: AppLanguage = AppLanguage.ENGLISH,
        width: Int = 800,
        reducedMotion: Boolean = false,
        height: Int = 740,
    ) {
        setContentIn(language) {
            Box(Modifier.requiredSize(width.dp, height.dp)) {
                GameStoryIntro(onDone = { done++ }, onSkip = { skipped++ }, reducedMotion = reducedMotion)
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.count(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private fun ComposeUiTest.tapOn() {
        onNodeWithTag(STORY_TAP_TAG).performClick()
        waitForIdle()
    }

    @Test
    fun aTapAnywhereTellsTheStoryALineAtATimeAndTheLastEndsIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            val lines =
                listOf(
                    "In a town on the hills, families build their homes one storey at a time.",
                    "Sometimes the ground shakes, and some houses crack.",
                    "You join Beam & Sway. The firm's senior hands you a hard hat.",
                    "Mrs. Petronila waits with her books. Every building is a promise to someone.",
                    "Let's build!",
                )
            lines.forEachIndexed { i, line ->
                assertEquals(1, count(line), line)
                // Only the last picture has a button of its own, and it is the way in.
                assertEquals(if (i == lines.lastIndex) 1 else 0, count("Start"))
                onNodeWithTag(STORY_SKIP_TAG).assertExists()
                assertEquals(1, count("A game with simplified physics. It says nothing about a real building."))
                if (i < lines.lastIndex) tapOn()
            }
            assertEquals(0, done)
            tapOn()
            assertEquals(1, done)
            assertEquals(0, skipped)
        }

    @Test
    fun skipLeavesFromAnyPictureAndTheStartButtonEndsTheStory() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(width = 400, reducedMotion = true)
            tapOn()
            tapOn()
            onNodeWithTag(STORY_SKIP_TAG).performClick()
            assertEquals(1, skipped)
            assertEquals(0, done)
        }

    @Test
    fun theStoryIsToldInSpanishTooAndItsLastButtonStartsTheGame() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(language = AppLanguage.SPANISH, width = 400)
            assertEquals(1, count("En un pueblo entre cerros, las familias construyen sus casas piso a piso."))
            assertEquals(1, count("Saltar"))
            repeat(4) { tapOn() }
            assertEquals(1, count("¡A construir!"))
            onNodeWithTag(STORY_BEGIN_TAG).performClick()
            assertEquals(1, done)
        }

    /** Shows the picture with the longest line on a [width] by [height] screen: it ends at the line's sign. */
    private fun pictureEndsAtTheLine(
        width: Int,
        height: Int,
    ) = runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
        setContentIn(AppLanguage.ENGLISH) {
            Box(Modifier.requiredSize(width.dp, height.dp)) {
                GameStoryIntro(onDone = {}, onSkip = {}, reducedMotion = true, startAt = StoryScene.CLIENT)
            }
        }
        waitForIdle()
        val picture = onNodeWithTag(STORY_PICTURE_TAG, useUnmergedTree = true).getBoundsInRoot()
        val line = onNodeWithTag(STORY_LINE_TAG, useUnmergedTree = true).getBoundsInRoot()
        // The people stand on the ground near the picture's foot; the sign may only just overlap it.
        assertTrue(
            picture.bottom < line.top + 28.dp,
            "${width}x$height: picture to ${picture.bottom}, line at ${line.top}",
        )
    }

    @Test
    fun onASmallPhoneThePictureEndsAtTheLineSoItsPeopleAreNotHiddenUnderIt() = pictureEndsAtTheLine(320, 568)

    @Test
    fun onASquatWindowThePictureEndsAtTheLineSoItsPeopleAreNotHiddenUnderIt() = pictureEndsAtTheLine(1000, 480)
}
