package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.GameNotice
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.buildingGapSentence
import io.github.jerrycode777.structlens.core.game.buildingGapsOf
import io.github.jerrycode777.structlens.core.game.buildingRunSentence
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.features.game.CLIENT_DIALOGUE_TAG
import io.github.jerrycode777.structlens.features.game.CLIENT_REACTION_TAG
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.GAME_WHY_TAG
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalTestApi::class)
class BuildingPlanUiTest {
    // The corner shop: three lines across, two deep, two storeys, and a shop front kept open.
    private val site = assertNotNull(BuildingLevels.byId("corner-shop"))
    private val grid = site.grid
    private val results = mutableListOf<BuildingRun>()

    private fun ComposeUiTest.show(
        build: BuildingBuild = BuildingBuild(),
        language: AppLanguage = AppLanguage.ENGLISH,
        takeTheJob: Boolean = true,
    ) {
        setContentIn(language) {
            Box(Modifier.requiredSize(1000.dp, 700.dp)) {
                BuildingPlanScreen(
                    site,
                    "A corner shop",
                    onBack = {},
                    lesson = "Walls at one side only make a building twist.",
                    hint = "Put a wall at the back too.",
                    onResult = { results += it },
                    coach = { _, _, onHighlight -> QuietButton("Light it", { onHighlight(setOf("c-0-0-0")) }) },
                    initialBuild = build,
                    reducedMotion = true,
                )
            }
        }
        waitForIdle()
        if (takeTheJob) {
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertExists()
            onNode(
                hasText(
                    if (language ==
                        AppLanguage.SPANISH
                    ) {
                        "Aceptar el encargo"
                    } else {
                        "Take the job"
                    },
                ),
            ).performClick()
            waitForIdle()
        }
    }

    private fun ComposeUiTest.count(text: String): Int =
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    /** Where node [node] of the plan is on screen, as the plan itself says. */
    private fun ComposeUiTest.at(node: PlanNode): Offset =
        onNode(hasTestTag(PLAN_STAGE_TAG))
            .fetchSemanticsNode()
            .config[PlanViewKey]
            .cell(grid.xs[node.i].toFloat(), grid.ys[node.j].toFloat())

    private fun ComposeUiTest.tap(point: Offset) {
        onNode(hasTestTag(PLAN_STAGE_TAG)).performTouchInput { click(point) }
        waitForIdle()
    }

    private fun ComposeUiTest.pick(name: String) {
        onNode(hasContentDescription("Build with: $name", substring = true)).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.planSays(parts: Int) =
        onNode(hasTestTag(PLAN_STAGE_TAG) and hasContentDescription(", $parts parts", substring = true)).assertExists()

    private fun complete(): BuildingBuild {
        val columns =
            grid.xs.indices.flatMap { i ->
                grid.ys.indices.map { j ->
                    BuildingEdit.Add(
                        partFor(PlanTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(i, j)), 0)!!,
                    )
                }
            }
        val upper =
            grid.xs.indices.flatMap { i ->
                grid.ys.indices.map { j ->
                    BuildingEdit.Add(
                        partFor(PlanTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(i, j)), 1)!!,
                    )
                }
            }
        // Every line of both floors, front and back across, and each Y line front to back.
        val lines =
            listOf(PlanNode(0, 0) to PlanNode(2, 0), PlanNode(0, 1) to PlanNode(2, 1)) +
                grid.xs.indices.map { PlanNode(it, 0) to PlanNode(it, 1) }
        val beams =
            (1..2)
                .flatMap { level ->
                    lines.flatMap { (a, b) ->
                        beamsBetween(a, b, level, PartType.HEAVY_BEAM)
                    }
                }.map { BuildingEdit.Add(it) }
        val slabs =
            (0..1).flatMap { storey ->
                listOf(PlanBay(0, 0), PlanBay(1, 0)).map {
                    BuildingEdit.Add(partFor(PlanTool.Slab(SlabType.THIN_SLAB), PlanTarget.Bay(it), storey)!!)
                }
            }
        val build = assertNotNull(applyAll(site, BuildingBuild(), columns + upper + beams + slabs).first)
        assertEquals(emptyList(), buildingGapsOf(site, build), "The fixture has nothing missing")
        return build
    }

    @Test
    fun aTapOnACrossingBuildsAColumnAndASecondTapChoosesItInsteadOfBuildingAgain() =
        runComposeUiTest {
            show()
            planSays(0)
            tap(at(PlanNode(1, 0)))
            planSays(1)
            tap(at(PlanNode(1, 0)))
            planSays(1)
        }

    @Test
    fun aBeamIsBuiltByTwoTapsAlongALineOneForEachBay() =
        runComposeUiTest {
            val columns =
                grid.xs.indices.map {
                    partFor(PlanTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(it, 0)), 0)!!
                }
            show(BuildingBuild(columns))
            pick("Light beam")
            tap(at(PlanNode(0, 0)))
            assertEquals(1, count("Now tap where the beam ends"))
            tap(at(PlanNode(2, 0)))
            planSays(columns.size + 2)
        }

    @Test
    fun aBeamIsBuiltByADragAlongALineToo() =
        runComposeUiTest {
            val columns =
                grid.ys.indices.map {
                    partFor(PlanTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(0, it)), 0)!!
                }
            show(BuildingBuild(columns))
            pick("Light beam")
            val from = at(PlanNode(0, 0))
            val to = at(PlanNode(0, 1))
            onNode(hasTestTag(PLAN_STAGE_TAG)).performTouchInput {
                down(from)
                for (step in 1..8) {
                    advanceEventTime(16)
                    moveTo(from + (to - from) * (step / 8f))
                }
                up()
            }
            waitForIdle()
            planSays(columns.size + 1)
        }

    @Test
    fun eachStoreyHasItsOwnPlan() =
        runComposeUiTest {
            show()
            tap(at(PlanNode(0, 0)))
            planSays(1)
            onNode(hasTestTag(BUILDING_STOREY_TAG + 1)).performClick()
            waitForIdle()
            onNode(
                hasTestTag(PLAN_STAGE_TAG) and hasContentDescription("storey 1, 0 parts", substring = true),
            ).assertExists()
        }

    @Test
    fun aTestOfAnUnfinishedBuildingSaysInCoresWordsWhatIsMissingAndGivesNoResult() =
        runComposeUiTest {
            show()
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            val first = buildingGapsOf(site, BuildingBuild()).first()
            assertEquals(1, count(buildingGapSentence(first, site, BuildingBuild(), Language.ENGLISH)))
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
        }

    @Test
    fun aCompleteBuildingIsTestedAndItsOutcomeToldInCoresWords() =
        runComposeUiTest {
            val build = complete()
            val run = simulateBuilding(site, build)
            assertNotEquals(RunOutcome.NOT_READY, run.outcome)
            show(build)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count(buildingRunSentence(site, build, run, Language.ENGLISH)))
            assertEquals(1, count(GameNotice.ENGLISH))
            // Back to building: the card goes, the build stays.
            onNode(hasText("Keep building")).performClick()
            waitForIdle()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
            planSays(build.parts.count { it.isOnStorey(0) })
        }

    @Test
    fun theOutcomeIsToldInSpanishToo() =
        runComposeUiTest {
            val build = complete()
            show(build, AppLanguage.SPANISH)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count(buildingRunSentence(site, build, simulateBuilding(site, build), Language.SPANISH)))
        }

    @Test
    fun theLinesAreNamedAsOnADrawing() =
        runComposeUiTest {
            show()
            // Core's labels, not the ids: the plan's description still counts parts, and no id is written.
            assertEquals(0, count("X0") + count("Y1"))
        }

    @Test
    fun theClientsJobComesFirstAndBuildingStartsWhenItIsTaken() =
        runComposeUiTest {
            show(takeTheJob = false)
            val story = assertNotNull(GameStory.commission(site.id)).text(Language.ENGLISH, null)
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertExists()
            assertEquals(1, count(story.request))
            onNode(hasText("Take the job")).performClick()
            waitForIdle()
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertDoesNotExist()
            planSays(0)
        }

    @Test
    fun theShopFrontTheLevelKeepsOpenRefusesAWall() =
        runComposeUiTest {
            val front = site.keepOpen.first()
            val columns =
                grid.xs.indices.map {
                    partFor(PlanTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(it, 0)), 0)!!
                }
            show(BuildingBuild(columns))
            pick("Wall")
            val a = at(grid.nodeOn(front.line, front.bay))
            val b = at(grid.nodeOn(front.line, front.bay + 1))
            tap((a + b) / 2f)
            planSays(columns.size)
            assertEquals(1, count("keeps that space open"))
        }

    @Test
    fun everyOutcomeIsHeardOnceAndTheReadingWaitsBehindWhy() =
        runComposeUiTest {
            val build = complete()
            val run = simulateBuilding(site, build)
            show(build)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            assertEquals(listOf(run.outcome), results.map { it.outcome })
            val story = assertNotNull(GameStory.commission(site.id)).text(Language.ENGLISH, null)
            onNode(hasTestTag(CLIENT_REACTION_TAG)).assertExists()
            assertEquals(1, count(if (run.outcome == RunOutcome.STANDS) story.afterWin else story.afterCollapse))
            // Core's sentence and the coach wait behind Why.
            val words = buildingRunSentence(site, build, run, Language.ENGLISH)
            assertEquals(0, count(words))
            onNode(hasTestTag(GAME_WHY_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count(words))
            onNode(hasText("Light it")).assertExists()
        }
}
