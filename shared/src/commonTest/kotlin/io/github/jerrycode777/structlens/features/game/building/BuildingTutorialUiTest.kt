package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingTutorial
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BuildingTutorialUiTest {
    private var done = 0
    private var skipped = 0
    private val guide = BuildingGuide.fromCore(Language.ENGLISH, "")

    private fun ComposeUiTest.show() {
        setContentIn(AppLanguage.ENGLISH) {
            CompositionLocalProvider(LocalHelpWaits provides TEST_HELP_WAITS) {
                Box(Modifier.requiredSize(1000.dp, 720.dp)) {
                    BuildingTutorialScreen(
                        onDone = { done++ },
                        onSkip = { skipped++ },
                        reducedMotion = true,
                        playerName = "Ana",
                    )
                }
            }
        }
        waitForIdle()
        // The firm greets the player by name before the first step.
        onNode(hasTestTag(BUILDING_WELCOME_TAG) and hasAnyDescendant(hasText("Ana", substring = true))).assertExists()
        onNode(hasText("Start")).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.says(text: String) =
        onNode(hasTestTag(TUTORIAL_LINE_TAG) and hasText(text.take(30), substring = true)).assertExists()

    @Test
    fun coresFirstDayIsPlayedThroughByTapsToAStandingBuildingSeenIn3d() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            playTheTutorial(
                guide,
                eachStep = { step -> if (step !is BuildingGuideStep.Look3d && step.line.isNotEmpty()) says(step.line) },
                finish = { onNode(hasText("Next level")).performClick() },
            )
            assertEquals(1, done)
            assertEquals(0, skipped)
        }

    @Test
    fun theBeamsAreDrawnBothWaysFirstByADragOnThePlanThenOnTopInTheirFrames() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            val core = BuildingTutorial.steps
            val inPlan = BuildingTutorial.text(core.first { it.id == "plan-beams" }, Language.ENGLISH).ask
            val inFrames = BuildingTutorial.text(core.first { it.id == "frame-beams" }, Language.ENGLISH).ask
            val slab = BuildingTutorial.text(core.first { it.id == "slab" }, Language.ENGLISH).ask
            val firstPlanBeam: (BuildingGuideStep) -> Boolean = {
                it is BuildingGuideStep.Place && it.part is BuildingPart.Beam && !it.inFrame
            }
            // Up to the first beam on the plan: the hand shows a drag, from column to column.
            playTheTutorial(guide, stopAt = firstPlanBeam)
            says(inPlan)
            onNode(hasTestTag(GUIDE_DRAG_TAG)).assertExists()
            // The two drags draw the front and back beams; then the frames, the other way, are asked for.
            playTheTutorial(guide, stopAt = { it is BuildingGuideStep.OpenFrame }, skipUntil = firstPlanBeam)
            says(inFrames)
            onNode(hasTestTag(GUIDE_DRAG_TAG)).assertDoesNotExist()
            // A beam on top in the frames of the two sides, and the slab is next.
            playTheTutorial(
                guide,
                stopAt = { it is BuildingGuideStep.Pick && it.tool is BuildingTool.Slab },
                skipUntil = { it is BuildingGuideStep.OpenFrame },
            )
            says(slab)
        }

    @Test
    fun theWindAndTheEarthquakeAreMetByABraceInEachSideFrameAndAWallInEachEndFrameWithTheHandAndItsNudge() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            val core = BuildingTutorial.steps

            fun ask(id: String) = BuildingTutorial.text(core.first { it.id == id }, Language.ENGLISH).ask

            fun shows(id: String) = BuildingTutorial.text(core.first { it.id == id }, Language.ENGLISH).shows
            val firstBrace: (BuildingGuideStep) -> Boolean = {
                it is BuildingGuideStep.Place &&
                    it.part is BuildingPart.Brace
            }
            val firstWall: (BuildingGuideStep) -> Boolean = {
                it is BuildingGuideStep.Place &&
                    it.part is BuildingPart.Wall
            }
            // Up to the brace: the wind test fell, as it says, and the braces are asked for in the side frames.
            playTheTutorial(
                guide,
                eachStep = { step ->
                    if (step is BuildingGuideStep.KeepBuilding && step.line == shows("wind-test")) says(step.line)
                },
                stopAt = firstBrace,
            )
            says(ask("braces"))
            onNode(hasTestTag(GUIDE_DRAG_TAG)).assertDoesNotExist()
            onNode(hasTestTag(BUILDING_LINE_TAG + "Y0")).assertExists()
            // Left waiting, the step is shown again with the hand ringed.
            mainClock.advanceTimeBy(TEST_TUTORIAL_NUDGE_MILLIS + 1_000)
            onNode(hasTestTag(GUIDE_NUDGE_TAG)).assertExists()
            // Both braces, the earthquake test that falls, and the walls in the front and back frames.
            playTheTutorial(guide, stopAt = firstWall, skipUntil = firstBrace)
            says(ask("walls"))
            mainClock.advanceTimeBy(TEST_TUTORIAL_NUDGE_MILLIS + 1_000)
            onNode(hasTestTag(GUIDE_NUDGE_TAG)).assertExists()
            playTheTutorial(guide, skipUntil = firstWall, finish = { onNode(hasText("Next level")).performClick() })
            assertEquals(1, done)
        }

    @Test
    fun theTutorialCanBeLeftAtAnyStep() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            onNode(hasTestTag(TUTORIAL_SKIP_TAG)).performClick()
            waitForIdle()
            assertEquals(1, skipped)
        }
}
