package io.github.jerrycode777.structlens.features.game.free

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.FreeSiteNeed
import io.github.jerrycode777.structlens.core.game.FreeSiteSpec
import io.github.jerrycode777.structlens.core.game.FreeSiteUse
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.freeSiteNeedText
import io.github.jerrycode777.structlens.core.game.freeSiteNeeds
import io.github.jerrycode777.structlens.features.game.building.BUILDING_BUDGET_TAG
import io.github.jerrycode777.structlens.features.game.building.BUILDING_CHANGE_SETUP_TAG
import io.github.jerrycode777.structlens.features.game.building.BUILDING_FREE_TAG
import io.github.jerrycode777.structlens.features.game.building.PLAN_STAGE_TAG
import io.github.jerrycode777.structlens.features.game.building.PlanViewKey
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The free site asks what to build and what the test brings before anything is built, then builds on
 * that site with nothing counted, and can go back to change either, keeping the build where it fits.
 */
@OptIn(ExperimentalTestApi::class)
class FreeBuildingUiTest {
    private fun ComposeUiTest.show(width: Int = 800) {
        setContentIn(AppLanguage.ENGLISH) {
            Box(Modifier.requiredSize(width.dp, 740.dp)) {
                FreeBuildingScreen(onBack = {}, playerName = "Sam", reducedMotion = true)
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.count(text: String) =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    private fun ComposeUiTest.tap(tag: String) {
        // The set-up scrolls; its buttons at the bottom and the building screen do not.
        runCatching { onNodeWithTag(tag).performScrollTo() }
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    /** Puts a column on the crossing [node] of the plan, with the tool the screen starts on. */
    private fun ComposeUiTest.placeAColumnAt(node: PlanNode) {
        val stage = onNode(hasTestTag(PLAN_STAGE_TAG))
        val view = stage.fetchSemanticsNode().config[PlanViewKey]
        val grid = FreeSiteSpec().normalized().grid
        val point: Offset = view.cell(grid.xs[node.i].toFloat(), grid.ys[node.j].toFloat())
        stage.performTouchInput { click(point) }
        waitForIdle()
    }

    private fun ComposeUiTest.planSays(parts: Int) =
        onNode(hasTestTag(PLAN_STAGE_TAG) and hasContentDescription(", $parts parts", substring = true)).assertExists()

    @Test
    fun theSiteAsksWhatToBuildThenWhatTheTestBringsAndSaysWhatThatAsks() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            assertEquals(1, count("What do you want to build?"))
            assertEquals(1, count("Tell me what to build and how we test it, Sam."))
            // The uses are pictures to choose, one at a time.
            tap(FREE_USE_TAG + FreeSiteUse.LIBRARY.name)
            // The size changes in steps, and no further than the site allows.
            assertEquals(1, count("Storeys: 2"))
            repeat(2) { tap(FREE_STEPPER_TAG + "storeys-more") }
            assertEquals(1, count("Storeys: 4"))
            tap(FREE_STEPPER_TAG + "storeys-more")
            assertEquals(1, count("Storeys: 4"), "no more storeys than the site allows")

            tap(FREE_NEXT_TAG)
            assertEquals(1, count("Its weight and furniture: always"))
            // What the test asks is core's reading of the spec, in its own words.
            val spec = FreeSiteSpec(use = FreeSiteUse.LIBRARY, storeys = 4)
            assertTrue(FreeSiteNeed.HEAVY_FLOORS in freeSiteNeeds(spec), "Premise: a library's floors are heavy")
            for (need in freeSiteNeeds(spec)) {
                assertEquals(1, count(freeSiteNeedText(need, Language.ENGLISH)), "$need")
            }
            // People can stay out.
            assertEquals(1, count("People come in: Yes"))
            tap(FREE_PEOPLE_TAG)
            assertEquals(1, count("People come in: No"))
            assertEquals(1, count("Wind: none"))

            tap(FREE_START_TAG)
            // The site is built on with nothing counted: no coins, no stars, and the way back to the set-up.
            onNodeWithTag(FREE_SETUP_TAG).assertDoesNotExist()
            onNodeWithTag(BUILDING_FREE_TAG).assertExists()
            onNodeWithTag(BUILDING_BUDGET_TAG).assertDoesNotExist()
            onNodeWithTag(BUILDING_CHANGE_SETUP_TAG).assertExists()
        }

    @Test
    fun aPlayerWhoLeavesForTheTownFindsTheirBuildingWhereTheyLeftIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val draft = FreeSiteDraft()
            var onSite by mutableStateOf(true)
            setContentIn(AppLanguage.ENGLISH) {
                Box(Modifier.requiredSize(800.dp, 740.dp)) {
                    if (onSite) FreeBuildingScreen(onBack = {}, playerName = "Sam", reducedMotion = true, draft = draft)
                }
            }
            waitForIdle()
            tap(FREE_NEXT_TAG)
            tap(FREE_START_TAG)
            placeAColumnAt(PlanNode(2, 0))
            planSays(1)

            // Out to the town, which takes the screen away, and in again: the same site, the same column.
            onSite = false
            waitForIdle()
            onNodeWithTag(PLAN_STAGE_TAG).assertDoesNotExist()
            onSite = true
            waitForIdle()
            onNodeWithTag(FREE_SETUP_TAG).assertDoesNotExist()
            planSays(1)
        }

    @Test
    fun theBuildIsKeptWhereItStillFitsAndThePlayerIsAskedBeforePartsAreTakenAway() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            tap(FREE_NEXT_TAG)
            tap(FREE_START_TAG)
            // A column on the last line across: line C of a building two bays across.
            placeAColumnAt(PlanNode(2, 0))
            planSays(1)

            // Only the test changes: the build comes back as it was.
            tap(BUILDING_CHANGE_SETUP_TAG)
            tap(FREE_NEXT_TAG)
            tap(FREE_PEOPLE_TAG)
            tap(FREE_START_TAG)
            onNodeWithTag(FREE_CLEAR_TAG).assertDoesNotExist()
            planSays(1)

            // A bay more: line C is still there, so the column stays, and nothing is asked.
            tap(BUILDING_CHANGE_SETUP_TAG)
            tap(FREE_STEPPER_TAG + "bays-x-more")
            tap(FREE_NEXT_TAG)
            tap(FREE_START_TAG)
            onNodeWithTag(FREE_CLEAR_TAG).assertDoesNotExist()
            planSays(1)

            // Down to one bay: line C is gone with its column. The player is told first, and can go back.
            tap(BUILDING_CHANGE_SETUP_TAG)
            repeat(2) { tap(FREE_STEPPER_TAG + "bays-x-less") }
            tap(FREE_NEXT_TAG)
            tap(FREE_START_TAG)
            onNodeWithTag(FREE_CLEAR_TAG).assertExists()
            tap(FREE_CLEAR_KEEP_TAG)
            planSays(1)

            // Or go on without it.
            tap(BUILDING_CHANGE_SETUP_TAG)
            repeat(2) { tap(FREE_STEPPER_TAG + "bays-x-less") }
            tap(FREE_NEXT_TAG)
            tap(FREE_START_TAG)
            tap(FREE_CLEAR_CONFIRM_TAG)
            planSays(0)
        }

    @Test
    fun onAPhoneEveryUseFitsAndTheSetUpReachesTheSite() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(width = 400)
            for (use in FreeSiteUse.entries) onNodeWithTag(FREE_USE_TAG + use.name).assertExists()
            tap(FREE_NEXT_TAG)
            tap(FREE_START_TAG)
            onNodeWithTag(BUILDING_FREE_TAG).assertExists()
        }
}
