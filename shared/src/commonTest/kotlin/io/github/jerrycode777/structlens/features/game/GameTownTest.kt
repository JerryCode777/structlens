package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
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
            val plot = onNodeWithTag(GAME_LEVEL_CARD_TAG + reached).fetchSemanticsNode().boundsInRoot
            val engineer = onNodeWithTag(GAME_MAP_ENGINEER_TAG).fetchSemanticsNode().boundsInRoot
            // Beside it, on the left, feet on its ground.
            assertTrue(engineer.right > plot.left - 4 && engineer.left < plot.left, "$engineer $plot")
            assertTrue(engineer.bottom > plot.top && engineer.bottom < plot.bottom, "$engineer $plot")
            onNodeWithTag(GAME_LEVEL_CARD_TAG + reached).performClick()
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all[1].id).performScrollTo().performClick()
            // A locked lot opens nothing.
            onNodeWithTag(GAME_LEVEL_CARD_TAG + BuildingLevels.all[5].id).performScrollTo().performClick()
            assertEquals(listOf(reached, BuildingLevels.all[1].id), opened)
        }

    private fun ComposeUiTest.showTown(
        passed: Int,
        opened: MutableList<String>,
    ) {
        setContentIn(AppLanguage.ENGLISH) {
            StructLensTheme {
                Box(Modifier.requiredSize(800.dp, 1000.dp)) {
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
                        animated = false,
                    )
                }
            }
        }
    }
}
