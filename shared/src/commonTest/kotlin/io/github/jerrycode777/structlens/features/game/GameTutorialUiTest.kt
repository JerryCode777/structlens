package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.Tutorial
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

/** The tutorial played as a newcomer would: doing what the hand shows, or something else, or leaving. */
@OptIn(ExperimentalTestApi::class)
class GameTutorialUiTest {
    private fun ask(id: String) = Tutorial.text(Tutorial.steps.first { it.id == id }, Language.ENGLISH).ask

    private fun shows(id: String) = Tutorial.text(Tutorial.steps.first { it.id == id }, Language.ENGLISH).shows

    private var done = 0
    private var skipped = 0

    private fun ComposeUiTest.show(
        language: AppLanguage = AppLanguage.ENGLISH,
        width: Int = 900,
    ) {
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(width.dp, 700.dp)) {
                    GameTutorialScreen(onDone = { done++ }, onSkip = { skipped++ }, reducedMotion = true)
                }
            }
        }
        waitForIdle()
        startTheDay()
    }

    /** The first day at the firm is read first; the hand shows the way once the player starts. */
    private fun ComposeUiTest.startTheDay() {
        val start = hasText("Build") or hasText("Construir")
        onNode(start and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.line(): String =
        onNode(hasTestTag(TUTORIAL_LINE_TAG))
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
            .text

    private fun ComposeUiTest.drag(
        fromX: Int,
        fromY: Int,
        toX: Int,
        toY: Int,
    ) {
        val view = onNode(hasTestTag(GAME_STAGE_TAG)).fetchSemanticsNode().config[StageViewKey]
        val from = view.cell(fromX.toFloat(), fromY.toFloat())
        val to = view.cell(toX.toFloat(), toY.toFloat())
        onNode(hasTestTag(GAME_STAGE_TAG)).performTouchInput {
            down(from)
            for (step in 1..6) {
                advanceEventTime(16)
                moveTo(from + (to - from) * (step / 6f))
            }
            up()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.pick(description: String) {
        onNode(hasContentDescription(description, substring = true) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(text: String) {
        onNode(hasText(text) and hasClickAction()).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.awaitLine(text: String) {
        waitUntil("the tutorial to say \"$text\"", TIMEOUT) { line() == text }
    }

    @Test
    fun aStepWaitsForWhatItAsksAndNothingElseMovesItOn() =
        runComposeUiTest {
            show()
            assertEquals(ask("left-column"), line())

            // A column, but not where the hand shows: built, and the step stays.
            drag(1, 0, 1, 2)
            assertEquals(ask("left-column"), line())
            // Picking another piece does not move it on either.
            pick("Build with: Light beam.")
            assertEquals(ask("left-column"), line())

            pick("Build with: Light column.")
            drag(0, 0, 0, 2)
            assertEquals(ask("right-column"), line())
        }

    @Test
    fun theTutorialIsPlayedThroughToAStructureThatStands() =
        runComposeUiTest {
            show()
            drag(0, 0, 0, 2)
            drag(2, 0, 2, 2)
            assertEquals("Pick a beam from the tray.", line())
            pick("Build with: Light beam.")
            assertEquals(ask("beam"), line())
            drag(0, 2, 2, 2)
            assertEquals(ask("first-test"), line())

            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            // The first try falls on purpose, and the tutorial says why in one line.
            awaitLine(shows("first-test") + " Press Keep building.")
            press("Keep building")
            assertEquals("Pick a column again.", line())
            pick("Build with: Light column.")
            drag(1, 0, 1, 2)
            assertEquals(ask("second-test"), line())

            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            awaitLine(shows("second-test"))
            assertEquals(
                1,
                onAllNodes(hasContentDescription("of 3 stars", substring = true)).fetchSemanticsNodes().size,
            )
            press("Next level")
            assertEquals(1, done)
            assertEquals(0, skipped)
        }

    @Test
    fun theTutorialCanBeSkippedAtAnyStepAndStartsAgainWhenItIsOpenedAgain() =
        runComposeUiTest {
            val round = mutableIntStateOf(0)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(900.dp, 700.dp)) {
                        // Opened again: a new tutorial, from its first step.
                        key(round.intValue) {
                            GameTutorialScreen(onDone = { done++ }, onSkip = { skipped++ }, reducedMotion = true)
                        }
                    }
                }
            }
            waitForIdle()
            startTheDay()
            drag(0, 0, 0, 2)
            assertEquals(ask("right-column"), line())

            onNode(hasTestTag(TUTORIAL_SKIP_TAG)).performClick()
            assertEquals(1, skipped)

            round.intValue++
            waitForIdle()
            startTheDay()
            assertEquals(ask("left-column"), line())
            onNode(hasContentDescription("The site of the level, with 0 parts built")).assertExists()
        }

    @Test
    fun theFirstDayAtTheFirmIsReadBeforeTheHandShowsAnything() =
        runComposeUiTest {
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(900.dp, 700.dp)) {
                        GameTutorialScreen(onDone = {}, onSkip = {}, reducedMotion = true, playerName = "Ana")
                    }
                }
            }
            waitForIdle()
            val day = GameStory.firstDay(Language.ENGLISH, "Ana")
            assertEquals(1, onAllNodes(hasText(day.line)).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodes(hasTestTag(TUTORIAL_LINE_TAG)).fetchSemanticsNodes().size)
            startTheDay()
            assertEquals(ask("left-column"), line())
        }

    @Test
    fun theTutorialSpeaksSpanishAndSaysItIsAGame() =
        runComposeUiTest {
            show(AppLanguage.SPANISH, width = 400)
            assertEquals(Tutorial.text(Tutorial.steps.first(), Language.SPANISH).ask, line())
            assertEquals(
                1,
                onAllNodes(hasText("Un juego con física simplificada", substring = true)).fetchSemanticsNodes().size,
            )
            drag(0, 0, 0, 2)
            assertEquals(Tutorial.text(Tutorial.steps[1], Language.SPANISH).ask, line())
        }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
