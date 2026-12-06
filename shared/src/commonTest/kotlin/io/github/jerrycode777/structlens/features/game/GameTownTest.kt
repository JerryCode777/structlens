package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The map as a town: lots, sites and finished buildings, and the engineer at the plot reached. */
@OptIn(ExperimentalTestApi::class)
class GameTownTest {
    @Test
    fun aPlotIsALotUntilItOpensASiteUntilPassedThenFinished() {
        assertEquals(PlotState.LOCKED, plotStateOf(open = false, stars = 0))
        assertEquals(PlotState.LOCKED, plotStateOf(open = false, stars = 2))
        assertEquals(PlotState.OPEN, plotStateOf(open = true, stars = 0))
        assertEquals(PlotState.PASSED, plotStateOf(open = true, stars = 1))
    }

    @Test
    fun theEngineerStandsByThePlotReachedAndThePlotsStillOpenTheirLevels() =
        runComposeUiTest {
            val opened = mutableListOf<String>()
            showTown(passed = 3, opened)
            val reached = BuildingLevels.all[3].id
            onNodeWithTag(GAME_LEVEL_CARD_TAG + reached).performScrollTo()
            assertNear(reached)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + reached).performClick()
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all[1].id).performScrollTo().performClick()
            // A locked lot opens nothing.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all[5].id).performScrollTo().performClick()
            assertEquals(listOf(reached, BuildingLevels.all[1].id), opened)
        }

    @Test
    fun aWalkGoesAtAnEvenPacePastEveryPointBetween() {
        val points = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 30f))
        assertEquals(Offset(0f, 0f), walkPoint(points, 0f))
        assertEquals(Offset(10f, 0f), walkPoint(points, 0.25f))
        assertEquals(Offset(10f, 15f), walkPoint(points, 0.625f))
        assertEquals(Offset(10f, 30f), walkPoint(points, 1f))
        assertEquals(Offset(5f, 5f), walkPoint(listOf(Offset(5f, 5f)), 0.5f))
    }

    @Test
    fun tappingAPlotWalksTheEngineerThereAndOnlyThenOpensIt() =
        runComposeUiTest {
            val opened = mutableListOf<String>()
            val left = mutableListOf<TownWalker>()
            val (first, second, third) = BuildingLevels.all
            // The clock moves only as the test says, from the first frame.
            mainClock.autoAdvance = false
            showTown(passed = 2, opened, animated = true, walker = TownWalker(third.id, third.id), onWalker = {
                left +=
                    it
            })
            mainClock.advanceTimeBy(FRAME)
            assertNear(third.id)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + first.id).performClick()
            mainClock.advanceTimeBy(FRAME * 10)
            assertEquals(emptyList(), opened, "still walking")
            // A tap on the way does nothing more.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + second.id).performClick()
            mainClock.advanceTimeBy(WALK)
            assertEquals(listOf(first.id), opened)
            assertEquals(TownWalker(first.id, third.id), left.last())
            assertNear(first.id)
        }

    @Test
    fun afterALevelIsPassedTheEngineerWalksOnToThePlotItOpened() =
        runComposeUiTest {
            val left = mutableListOf<TownWalker>()
            val (_, second, third) = BuildingLevels.all
            // Left at the second, when it was the one reached; now the third is open.
            mainClock.autoAdvance = false
            showTown(
                passed = 2,
                mutableListOf(),
                animated = true,
                walker =
                    TownWalker(
                        second.id,
                        second.id,
                    ),
                onWalker = {
                    left +=
                        it
                },
            )
            mainClock.advanceTimeBy(FRAME)
            assertNear(second.id)
            mainClock.advanceTimeBy(WALK)
            assertNear(third.id)
            assertEquals(TownWalker(third.id, third.id), left.last())
        }

    @Test
    fun withNothingPassedSinceTheEngineerStaysWhereTheyWereLeft() =
        runComposeUiTest {
            val (first, _, third) = BuildingLevels.all
            // The clock moves only as the test says, from the first frame.
            mainClock.autoAdvance = false
            showTown(passed = 2, mutableListOf(), animated = true, walker = TownWalker(first.id, third.id))
            mainClock.advanceTimeBy(WALK)
            assertNear(first.id)
        }

    @Test
    fun withLessMotionTheEngineerDoesNotWalkAndThePlotOpensAtOnce() =
        runComposeUiTest {
            val opened = mutableListOf<String>()
            val (first, second, third) = BuildingLevels.all
            mainClock.autoAdvance = false
            showTown(
                passed = 2,
                opened,
                animated = true,
                walker = TownWalker(second.id, second.id),
                reducedMotion = true,
            )
            mainClock.advanceTimeBy(FRAME)
            assertNear(third.id)
            onNodeWithTag(GAME_LEVEL_CARD_TAG + first.id).performClick()
            mainClock.advanceTimeBy(FRAME)
            assertEquals(listOf(first.id), opened)
        }

    /**
     * The engineer stands by the plot of [id]: on the street, just before it, and between its sign and the
     * plot across the road from it.
     */
    private fun ComposeUiTest.assertNear(id: String) {
        val plot = onNodeWithTag(GAME_LEVEL_CARD_TAG + id).fetchSemanticsNode().boundsInRoot
        val engineer = onNodeWithTag(GAME_MAP_ENGINEER_TAG).fetchSemanticsNode().boundsInRoot
        val middle = (engineer.left + engineer.right) / 2
        assertTrue(middle < plot.left && middle > plot.left - 60, "$id: $engineer $plot")
        // Feet on the road, which runs between the plots: below a plot above it, above a plot below it.
        val road = onNodeWithTag(GAME_MAP_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(engineer.bottom > road.top && engineer.bottom < road.bottom, "$id: $engineer $road")
        assertTrue(engineer.bottom > plot.bottom || engineer.bottom < plot.top + 140, "$id: $engineer $plot")
    }

    private fun ComposeUiTest.showTown(
        passed: Int,
        opened: MutableList<String>,
        animated: Boolean = false,
        walker: TownWalker? = null,
        onWalker: (TownWalker) -> Unit = {},
        reducedMotion: Boolean = false,
    ) {
        // Lying down, the first plots stand side by side in view: the animated tests tap them without scrolling.
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(Modifier.requiredSize(1280.dp, 800.dp)) {
                    GameMapScreen(
                        levels = emptyList(),
                        titleOf = { null },
                        starsOf = { 0 },
                        isOpen = { false },
                        onOpen = {},
                        onBack = null,
                        wide = true,
                        buildings =
                            BuildingLevels.all.mapIndexed { index, level ->
                                MapBuilding(
                                    level,
                                    "Building ${level.number}",
                                    if (index <
                                        passed
                                    ) {
                                        2
                                    } else {
                                        0
                                    },
                                    index <= passed,
                                ) {
                                    opened += level.id
                                }
                            },
                        animated = animated,
                        walker = walker,
                        onWalker = onWalker,
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }
    }

    private companion object {
        const val FRAME = 16L
        const val WALK = 3_000L
    }
}
