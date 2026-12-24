package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.BuildingRunStep
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.FreeSiteSpec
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
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.lineLabel
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.features.game.CLIENT_DIALOGUE_TAG
import io.github.jerrycode777.structlens.features.game.CLIENT_REACTION_TAG
import io.github.jerrycode777.structlens.features.game.GAME_PHASES_TAG
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.GAME_WHY_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_CARD_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_GOT_IT_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_HIDE_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_PILL_TAG
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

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
        width: Int = 1000,
        view3d: (
            @Composable (
                BuildingBuild,
                BuildingRun?,
                String?,
                (String?) -> Unit,
                Modifier,
                BuildingRunStep?,
                Boolean,
            ) -> Unit
        )? = null,
        still: Boolean = true,
        level: BuildingLevel = site,
        lesson: String? = LESSON,
        onNext: (() -> Unit)? = null,
        nextLabel: String? = null,
    ) {
        setContentIn(language) {
            Box(Modifier.requiredSize(width.dp, 700.dp)) {
                BuildingPlanScreen(
                    level,
                    "A corner shop",
                    onBack = {},
                    lesson = lesson,
                    hint = "Put a wall at the back too.",
                    onResult = { results += it },
                    onNext = onNext,
                    nextLabel = nextLabel,
                    coach = { _, _, onHighlight -> QuietButton("Light it", { onHighlight(setOf("c-0-0-0")) }) },
                    initialBuild = build,
                    reducedMotion = still,
                    view3d = view3d,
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
                        partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(i, j)), 0)!!,
                    )
                }
            }
        val upper =
            grid.xs.indices.flatMap { i ->
                grid.ys.indices.map { j ->
                    BuildingEdit.Add(
                        partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(i, j)), 1)!!,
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
                    BuildingEdit.Add(partFor(BuildingTool.Slab(SlabType.THIN_SLAB), PlanTarget.Bay(it), storey)!!)
                }
            }
        val build = assertNotNull(applyAll(site, BuildingBuild(), columns + upper + beams + slabs).first)
        assertEquals(emptyList(), buildingGapsOf(site, build), "The fixture has nothing missing")
        return build
    }

    @Test
    fun aPartTheCoinsDoNotReachSaysHowManyMoreItNeeds() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val column = BuildingTool.Column(PartType.LIGHT_COLUMN)
            val first = BuildingBuild(listOf(partFor(column, PlanTarget.Node(PlanNode(0, 0)), 0)!!))
            val second = partFor(column, PlanTarget.Node(PlanNode(1, 0)), 0)!!
            // One coin left over after the first column: the second cannot be paid for.
            val tight = site.copy(budget = first.costIn(grid) + 1)
            val short = first.copy(parts = first.parts + second).costIn(grid) - tight.budget
            assertTrue(short > 0)
            show(first, level = tight)
            pick("Light column")
            tap(at(PlanNode(1, 0)))
            planSays(1)
            val price = second.costIn(grid)
            assertEquals(1 + short, price)
            onNode(
                hasTestTag(BUILDING_STATUS_TAG) and
                    hasText("That costs $price coins, and you have 1 left.", substring = true),
            ).assertExists()
        }

    @Test
    fun onFloorsOnFloorsTheCounterShowsTheCoinsLeftAndATooDearSlabSaysItsPriceAgainstThem() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // As the owner saw it: every frame up, the two lower storeys on heavy columns, the first floor without its slab.
            val level = assertNotNull(BuildingLevels.byId("two-storeys"))
            val frame = BuildingFixtures.frame(level)
            val build =
                frame.copy(
                    parts =
                        frame.parts.mapNotNull { part ->
                            when {
                                part is BuildingPart.Slab && part.level == 1 -> {
                                    null
                                }

                                part is BuildingPart.Column && part.storey < 2 -> {
                                    part.copy(
                                        type = PartType.HEAVY_COLUMN,
                                    )
                                }

                                else -> {
                                    part
                                }
                            }
                        },
                )
            assertEquals(1_224, build.costIn(level.grid))
            show(build, level = level)
            // 1224 of 1250 spent: the counter shows the 26 that are left, not the 1224.
            onNode(hasTestTag(BUILDING_BUDGET_TAG) and hasContentDescription("Coins left: 26 of 1250")).assertExists()
            onNode(hasTestTag(BUILDING_BUDGET_TAG) and hasText("26 left", substring = true)).assertExists()
            pick("Thin slab")
            val middle =
                onNode(hasTestTag(PLAN_STAGE_TAG))
                    .fetchSemanticsNode()
                    .config[PlanViewKey]
                    .cell(2f, 2f)
            tap(middle)
            // The 4 by 4 slab is 48 coins: the line says so, and counts the same 26 left as the counter.
            onNode(
                hasTestTag(BUILDING_STATUS_TAG) and
                    hasText("That costs 48 coins, and you have 26 left.", substring = true),
            ).assertExists()
            onNode(hasTestTag(BUILDING_BUDGET_TAG) and hasContentDescription("Coins left: 26 of 1250")).assertExists()
        }

    @Test
    fun onlyWhatIsMissingBlinksSoAnIdleStageIsNotRedrawnEveryFrame() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val blinks = mutableMapOf<Pair<Boolean, Boolean>, Boolean>()
            setContentIn(AppLanguage.ENGLISH) {
                for (still in listOf(false, true)) {
                    for (missing in listOf(false, true)) {
                        blinks[still to missing] = rememberBlink(still, missing) != null
                    }
                }
            }
            waitForIdle()
            assertEquals(
                mapOf(
                    (false to false) to false,
                    (false to true) to true,
                    (true to false) to false,
                    (true to true) to false,
                ),
                blinks.toMap(),
            )
        }

    @Test
    fun aTapOnACrossingBuildsAColumnAndASecondTapChoosesItInsteadOfBuildingAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            planSays(0)
            tap(at(PlanNode(1, 0)))
            planSays(1)
            tap(at(PlanNode(1, 0)))
            planSays(1)
        }

    @Test
    fun aBeamIsBuiltByTwoTapsAlongALineOneForEachBay() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val columns =
                grid.xs.indices.map {
                    partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(it, 0)), 0)!!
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val columns =
                grid.ys.indices.map {
                    partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(0, it)), 0)!!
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            tap(at(PlanNode(0, 0)))
            planSays(1)
            onNode(hasTestTag(BUILDING_STOREY_TAG + 1)).performClick()
            waitForIdle()
            onNode(
                hasTestTag(PLAN_STAGE_TAG) and hasContentDescription("Storey 2, 0 parts", substring = true),
            ).assertExists()
        }

    @Test
    fun aTestOfAnUnfinishedBuildingSaysInCoresWordsWhatIsMissingAndGivesNoResult() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            val first = buildingGapsOf(site, BuildingBuild()).first()
            assertEquals(1, count(buildingGapSentence(first, site, BuildingBuild(), Language.ENGLISH)))
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
        }

    @Test
    fun aCompleteBuildingIsTestedAndItsOutcomeToldInCoresWords() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            // Core's labels, not the ids: the plan's description still counts parts, and no id is written.
            assertEquals(0, count("X0") + count("Y1"))
        }

    @Test
    fun theClientsJobComesFirstAndBuildingStartsWhenItIsTaken() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val front = site.keepOpen.first()
            val columns =
                grid.xs.indices.map {
                    partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(it, 0)), 0)!!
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
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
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

    /** Where the point [along] the line and [up] from the ground is on the elevation. */
    private fun ComposeUiTest.onFrame(
        along: Float,
        up: Float,
    ): Offset =
        onNode(hasTestTag(ELEVATION_STAGE_TAG))
            .fetchSemanticsNode()
            .config[ElevationViewKey]
            .cell(along, up)

    private fun ComposeUiTest.tapFrame(point: Offset) {
        onNode(hasTestTag(ELEVATION_STAGE_TAG)).performTouchInput { click(point) }
        waitForIdle()
    }

    private fun ComposeUiTest.frameSays(
        line: FrameLine,
        parts: Int,
    ) = onNode(
        hasTestTag(ELEVATION_STAGE_TAG) and hasContentDescription("Frame ${lineLabel(line)}, $parts parts"),
    ).assertExists()

    private val front = FrameLine(Axis.X, 0)

    @Test
    fun aColumnSetInThePlanIsInTheFrameOfItsLineAndOneSetInTheFrameIsInThePlan() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            frameSays(front, 0)
            tap(at(PlanNode(0, 0)))
            frameSays(front, 1)
            // In the frame of the front line, the upright of its far node through the ground storey.
            tapFrame(onFrame(grid.xs.last().toFloat(), grid.storeys[0] / 2f))
            frameSays(front, 2)
            planSays(2)
        }

    @Test
    fun aWallIsBuiltInTheFrameALinesSignOpens() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val back = FrameLine(Axis.X, 1)
            val columns =
                grid.xs.indices.map {
                    partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(it, 1)), 0)!!
                }
            show(BuildingBuild(columns))
            pick("Wall")
            // The frame of the back line, chosen by its sign.
            onNode(hasTestTag(BUILDING_LINE_TAG + back.id)).performClick()
            waitForIdle()
            frameSays(back, columns.size)
            tapFrame(onFrame(grid.xs[1] / 2f, grid.storeys[0] / 2f))
            frameSays(back, columns.size + 1)
        }

    @Test
    fun theFramesAreNamedAsOnADrawingAndChosenByTheirName() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            val side = FrameLine(Axis.Y, 1)
            assertEquals("B", lineLabel(side))
            onNode(hasTestTag(BUILDING_LINE_TAG + side.id)).performClick()
            waitForIdle()
            frameSays(side, 0)
        }

    @Test
    fun onAPhoneThePlanTheFrameAndThe3dViewAreTabs() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(width = 420, view3d = { _, _, _, _, m, _, _ -> Box(m.testTag("fake-3d")) })
            onNode(hasTestTag(PLAN_STAGE_TAG)).assertExists()
            onNode(hasTestTag(ELEVATION_STAGE_TAG)).assertDoesNotExist()
            onNode(hasTestTag(BUILDING_TAB_FRAME_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(ELEVATION_STAGE_TAG)).assertExists()
            onNode(hasTestTag(PLAN_STAGE_TAG)).assertDoesNotExist()
            onNode(hasTestTag(BUILDING_TAB_3D_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag("fake-3d")).assertExists()
        }

    @Test
    fun aPartChosenIn3dIsChosenInThePlanAndTheFrame() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val column = partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(2, 1)), 0)!!
            var shown: String? = null
            show(
                BuildingBuild(listOf(column)),
                view3d = { _, _, selected, onSelect, m, _, _ ->
                    shown = selected
                    QuietButton("Pick in 3D", { onSelect(column.id) }, m)
                },
            )
            onNode(hasTestTag(BUILDING_TAB_3D_TAG)).performClick()
            waitForIdle()
            onNode(hasText("Pick in 3D")).performClick()
            waitForIdle()
            assertEquals(column.id, shown)
            // The frame now shows a line through the chosen column.
            onNode(hasTestTag(BUILDING_TAB_FRAME_TAG)).performClick()
            waitForIdle()
            frameSays(FrameLine(Axis.X, 1), 1)
        }

    @Test
    fun aTestPlaysInTheFrameThatMattersBeforeItsResultAndCanBeSkipped() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = complete()
            show(build, still = false)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(BuildingPlayback.STEP_MILLIS.toLong())
            // Playing: the steps are told, the movement's scale is said, and nothing is built meanwhile.
            onNode(hasTestTag(BUILDING_SKIP_TAG)).assertExists()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
            assertEquals(1, count("larger than in the test"))
            onNode(hasTestTag(BUILDING_SKIP_TAG)).performClick()
            mainClock.advanceTimeBy(100)
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
            onNode(hasTestTag(BUILDING_SKIP_TAG)).assertDoesNotExist()
        }

    @Test
    fun whileATestPlaysTheScreenIsComposedOnceAStepNotEveryFrame() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var composed = 0
            show(
                complete(),
                still = false,
                // As the app's 3D view does, it uses the part chosen and the way to choose one.
                view3d = { _, _, selected, onSelect, m, _, _ ->
                    composed++
                    QuietButton("Pick in 3D ${selected.orEmpty()}", { onSelect(null) }, m)
                },
            )
            onNode(hasTestTag(BUILDING_TAB_3D_TAG)).performClick()
            waitForIdle()
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(STEP / 2)
            val before = composed
            // Two steps of the test, some fifty frames: the 3D view is composed again when the step changes.
            mainClock.advanceTimeBy(STEP * 2)
            assertTrue(composed - before <= 4, "the 3D view was composed ${composed - before} times in two steps")
        }

    @Test
    fun aTestDrawnAsSolvedDoesNotSayItIsDrawnLarger() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // A plain frame that sways too far: it moves enough to be drawn as solved.
            val sway = assertNotNull(BuildingLevels.byId("too-much-sway"))
            val build = BuildingFixtures.frame(sway)
            val run = simulateBuilding(sway, build)
            assertTrue(run.steps.size > 1, "Premise: the test plays")
            assertEquals(1, BuildingPlayback(run).exaggeration, "Premise: drawn as solved")
            show(build, still = false, level = sway)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(BuildingPlayback.STEP_MILLIS.toLong() / 2)
            onNode(hasTestTag(BUILDING_SKIP_TAG)).assertExists()
            assertEquals(0, count("larger than in the test"))
        }

    @Test
    fun whileTheGroundShakesFrontToBackTheFrameShownRunsFrontToBack() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = shopThatStands()
            val run = simulateBuilding(site, build)
            val firstAlongY = run.steps.indexOfFirst { it.direction == Axis.Y }
            assertTrue(firstAlongY > 0, "The corner shop is shaken along Y too")
            show(build, still = false)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(
                firstAlongY * BuildingPlayback.STEP_MILLIS.toLong() + BuildingPlayback.STEP_MILLIS / 2,
            )
            val shown =
                onNode(hasTestTag(ELEVATION_STAGE_TAG))
                    .fetchSemanticsNode()
                    .config[SemanticsProperties.ContentDescription]
                    .single()
            val yLabels = grid.xs.indices.map { lineLabel(FrameLine(Axis.Y, it)) }
            assertTrue(yLabels.any { shown.startsWith("Frame $it,") }, shown)
        }

    @Test
    fun whileATestPlaysItsLoadsAreShownAsPicturesWithTheOneUnderWayInWords() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = shopThatStands()
            val run = simulateBuilding(site, build)
            val firstAlongY = run.steps.indexOfFirst { it.direction == Axis.Y }
            show(build, still = false)
            onNode(hasTestTag(GAME_PHASES_TAG)).assertDoesNotExist()
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            mainClock.advanceTimeBy(BuildingPlayback.STEP_MILLIS.toLong() / 2)
            onNode(hasTestTag(GAME_PHASES_TAG)).assertExists()
            mainClock.advanceTimeBy(firstAlongY * BuildingPlayback.STEP_MILLIS.toLong())
            // The strip is heard as the load under way, and the way it comes.
            onNode(
                hasTestTag(GAME_PHASES_TAG) and hasContentDescription("from front to back", substring = true),
            ).assertExists()
            onNode(hasTestTag(BUILDING_SKIP_TAG)).performClick()
            mainClock.advanceTimeBy(100)
            onNode(hasTestTag(GAME_PHASES_TAG)).assertDoesNotExist()
        }

    @Test
    fun theHeaderShowsTheLevelItsGoalAndTheCoinsAgainstTheBudget() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            assertEquals(1, count("Level ${site.number}"))
            // The corner shop is shaken and keeps its front open: its goal says so in pictures and words.
            onNode(
                hasContentDescription("What it must take:", substring = true) and
                    hasContentDescription("a quake", substring = true),
            ).assertExists()
            onNode(
                hasTestTag(BUILDING_BUDGET_TAG) and
                    hasContentDescription("Coins left: ${site.budget} of ${site.budget}"),
            ).assertExists()
            tap(at(PlanNode(0, 0)))
            mainClock.advanceTimeBy(1_000)
            val cost =
                BuildingBuild(
                    listOf(partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(0, 0)), 0)!!),
                ).costIn(grid)
            onNode(
                hasTestTag(BUILDING_BUDGET_TAG) and
                    hasContentDescription("Coins left: ${site.budget - cost} of ${site.budget}"),
            ).assertExists()
        }

    @Test
    fun aBuildingThatFallsComesDownBeforeItsResultIsTold() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = BuildingFixtures.frame(site)
            val run = simulateBuilding(site, build)
            assertEquals(RunOutcome.COLLAPSES, run.outcome)
            show(build, still = false)
            mainClock.autoAdvance = false
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            // Past the steps of the test and the people leaving: the frame is coming down, the result waits.
            mainClock.advanceTimeBy(run.steps.size * BuildingPlayback.STEP_MILLIS.toLong() + 1_200)
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
            onNode(hasTestTag(BUILDING_SKIP_TAG)).assertExists()
            mainClock.advanceTimeBy(10_000)
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
        }

    @Test
    fun aPassTellsWhatTheLevelTaughtFirstAndGotItShowsTheResult() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = shopThatStands()
            assertEquals(RunOutcome.STANDS, simulateBuilding(site, build).outcome)
            show(build)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            // The lesson, under its heading and the firm's senior, before any stars.
            onNode(hasTestTag(LESSON_CARD_TAG)).assertExists()
            assertEquals(1, count("What you learned"))
            assertEquals(1, count(LESSON))
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
            assertEquals(1, count("Got it"))
            onNode(hasTestTag(LESSON_GOT_IT_TAG)).performClick()
            waitForIdle()
            // Read once, the lesson gives way to the result; the ribbon on it keeps the lesson in a line.
            onNode(hasTestTag(LESSON_CARD_TAG)).assertDoesNotExist()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
            onNode(hasText("Keep building")).assertExists()
            // A new pass is a new lesson moment.
            onNode(hasText("Keep building")).performClick()
            waitForIdle()
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(LESSON_CARD_TAG)).assertExists()
        }

    @Test
    fun theLessonFoldsIntoAPillToShowTheBuildingAndOpensAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(shopThatStands())
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(LESSON_HIDE_TAG) and hasClickAction()).performClick()
            waitForIdle()
            // Folded: the lesson's words make way for the building, and the result still waits for Got it.
            onNode(hasTestTag(LESSON_CARD_TAG)).assertDoesNotExist()
            assertEquals(0, count(LESSON))
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertDoesNotExist()
            onNode(hasTestTag(LESSON_PILL_TAG) and hasClickAction()).assertExists()
            assertEquals(1, count("What you learned"))
            onNode(hasTestTag(LESSON_PILL_TAG)).performClick()
            waitForIdle()
            // Open again, as it was, and Got it leads on to the result.
            onNode(hasTestTag(LESSON_PILL_TAG)).assertDoesNotExist()
            onNode(hasTestTag(LESSON_CARD_TAG)).assertExists()
            assertEquals(1, count(LESSON))
            onNode(hasTestTag(LESSON_GOT_IT_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(LESSON_CARD_TAG)).assertDoesNotExist()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
        }

    @Test
    fun theLessonFoldsAndOpensInSpanishToo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(shopThatStands(), AppLanguage.SPANISH)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count("Ocultar"))
            onNode(hasTestTag(LESSON_HIDE_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count("Lo que aprendiste"))
            onNode(hasTestTag(LESSON_PILL_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(LESSON_CARD_TAG)).assertExists()
        }

    @Test
    fun afterTheLastLevelTheWayOnSaysItLeadsBackToTheTown() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var went = 0
            show(shopThatStands(), onNext = { went++ }, nextLabel = "Back to the town")
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(LESSON_GOT_IT_TAG)).performClick()
            waitForIdle()
            // No next level to promise: the button says where it leads.
            assertEquals(0, count("Next level"))
            onNode(hasText("Back to the town") and hasClickAction()).performClick()
            assertEquals(1, went)
        }

    @Test
    fun theTraySaysEachPriceIsForACell() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show()
            // Every part on the tray of a scored level shows its price for each cell it covers, in words.
            val parts = onAllNodes(hasContentDescription("Build with:", substring = true)).fetchSemanticsNodes().size
            assertTrue(parts > 0)
            assertEquals(parts, onAllNodes(hasText("a cell", substring = true)).fetchSemanticsNodes().size)
        }

    @Test
    fun theLessonCardIsInSpanishToo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(shopThatStands(), AppLanguage.SPANISH)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            assertEquals(1, count("Lo que aprendiste"))
            assertEquals(1, count("Entendido"))
            onNode(hasTestTag(LESSON_GOT_IT_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
        }

    @Test
    fun aCollapseTellsNoLesson() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val build = BuildingFixtures.frame(site)
            assertEquals(RunOutcome.COLLAPSES, simulateBuilding(site, build).outcome)
            show(build)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
            onNode(hasTestTag(LESSON_CARD_TAG)).assertDoesNotExist()
            assertEquals(0, count("What you learned"))
        }

    @Test
    fun theFreeSiteHasNoLessonToTellWhenItsBuildingStands() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val free = BuildingLevels.freeSite(FreeSiteSpec())
            val build = BuildingFixtures.frame(free, PartType.HEAVY_COLUMN, PartType.HEAVY_BEAM)
            assertEquals(RunOutcome.STANDS, simulateBuilding(free, build).outcome)
            // As the free site shows it: no client to take a job from and no lesson.
            show(build, takeTheJob = false, level = free, lesson = null)
            onNode(hasTestTag(GAME_TEST_TAG)).performClick()
            waitForIdle()
            onNode(hasTestTag(BUILDING_RESULT_TAG)).assertExists()
            onNode(hasTestTag(LESSON_CARD_TAG)).assertDoesNotExist()
        }

    /** Core's stored answer to the corner shop: a heavy line B, walls at the back and at both sides. */
    private fun shopThatStands(): BuildingBuild {
        val heavy = setOf("c-B-1-0", "c-B-2-0", "c-B-1-1", "c-B-2-1", "b-B-0-1", "b-B-0-2")
        val frame = BuildingFixtures.frame(site)
        val parts =
            frame.parts.map { part ->
                when {
                    part.id !in heavy -> part
                    part is BuildingPart.Column -> part.copy(type = PartType.HEAVY_COLUMN)
                    part is BuildingPart.Beam -> part.copy(type = PartType.HEAVY_BEAM)
                    else -> part
                }
            }
        val walls =
            listOf(
                FrameLine(Axis.X, 1) to 0,
                FrameLine(Axis.X, 1) to 1,
                FrameLine(Axis.Y, 0) to 0,
                FrameLine(Axis.Y, 2) to 0,
            ).flatMap { (line, bay) -> (0..1).map { BuildingFixtures.wall(line, bay, it) } }
        return BuildingBuild(parts + walls)
    }

    private companion object {
        const val LESSON = "Walls at one side only make a building twist."
        const val STEP = BuildingPlayback.STEP_MILLIS.toLong()
    }
}
