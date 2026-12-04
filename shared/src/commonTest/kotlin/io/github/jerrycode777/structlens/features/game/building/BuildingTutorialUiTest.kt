package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_LINE_TAG
import io.github.jerrycode777.structlens.features.game.TUTORIAL_SKIP_TAG
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BuildingTutorialUiTest {
    private var done = 0
    private var skipped = 0

    private fun ComposeUiTest.show() {
        setContentIn(AppLanguage.ENGLISH) {
            Box(Modifier.requiredSize(1000.dp, 720.dp)) {
                BuildingTutorialScreen(
                    onDone = { done++ },
                    onSkip = { skipped++ },
                    reducedMotion = true,
                    playerName = "Ana",
                )
            }
        }
        waitForIdle()
        // The firm greets the player by name before the first step.
        onNode(hasTestTag(BUILDING_WELCOME_TAG) and hasAnyDescendant(hasText("Ana", substring = true))).assertExists()
        onNode(hasText("Start")).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.says(text: String) =
        onNode(hasTestTag(TUTORIAL_LINE_TAG) and hasText(text, substring = true)).assertExists()

    private fun ComposeUiTest.tapPlan(part: BuildingPart) {
        val grid = BuildingGuide.firstDay(words()).level.grid
        val at = grid.pointOf(part)
        tapPlanAt(at.x, at.y)
    }

    private fun ComposeUiTest.tapPlanAt(
        x: Float,
        y: Float,
    ) {
        val point = onNode(hasTestTag(PLAN_STAGE_TAG)).fetchSemanticsNode().config[PlanViewKey].cell(x, y)
        onNode(hasTestTag(PLAN_STAGE_TAG)).performTouchInput { click(point) }
        waitForIdle()
    }

    private fun ComposeUiTest.pick(name: String) {
        onNode(hasContentDescription("Build with: $name", substring = true)).performClick()
        waitForIdle()
    }

    private fun words() = BuildingGuideWords("", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "")

    @Test
    fun theFirstDayIsPlayedThroughToAStandingBuildingSeenIn3d() =
        runComposeUiTest {
            show()
            val steps = BuildingGuide.firstDay(words()).steps
            val grid = BuildingGuide.firstDay(words()).level.grid
            says("Take a light column")
            pick("Light column")
            says("B-1")
            tapPlan((steps[1] as BuildingGuideStep.Place).part)
            says("B-2")
            tapPlan((steps[2] as BuildingGuideStep.Place).part)
            pick("Light beam")
            val beam = (steps[4] as BuildingGuideStep.Place).part as BuildingPart.Beam
            val a = grid.nodeOn(beam.line, beam.bay)
            val b = grid.nodeOn(beam.line, beam.bay + 1)
            tapPlanAt(grid.xs[a.i].toFloat(), grid.ys[a.j].toFloat())
            tapPlanAt(grid.xs[b.i].toFloat(), grid.ys[b.j].toFloat())
            pick("Thin slab")
            tapPlan((steps[6] as BuildingGuideStep.Place).part)
            says("Test it")
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            says("It fell")
            onNode(hasText("Keep building")).performClick()
            waitForIdle()
            says("removes parts")
            onNode(hasContentDescription("Remove")).performClick()
            waitForIdle()
            tapPlan(beam)
            pick("Heavy beam")
            tapPlanAt(grid.xs[a.i].toFloat(), grid.ys[a.j].toFloat())
            tapPlanAt(grid.xs[b.i].toFloat(), grid.ys[b.j].toFloat())
            says("Test it again")
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            says("in 3D")
            onNode(hasTestTag(BUILDING_TAB_3D_TAG)).performClick()
            waitForIdle()
            says("first building")
            onNode(hasText("Next level")).performClick()
            waitForIdle()
            assertEquals(1, done)
            assertEquals(0, skipped)
        }

    @Test
    fun theTutorialCanBeLeftAtAnyStep() =
        runComposeUiTest {
            show()
            onNode(hasTestTag(TUTORIAL_SKIP_TAG)).performClick()
            waitForIdle()
            assertEquals(1, skipped)
        }
}
