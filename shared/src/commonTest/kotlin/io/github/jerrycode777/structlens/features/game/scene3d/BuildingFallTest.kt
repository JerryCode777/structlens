package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.StoreyLoad
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A building that could not stand comes down in 3D: every frame falls as the frame view lets it, and nothing twice. */
@OptIn(ExperimentalTestApi::class)
class BuildingFallTest {
    /** Two rooms whose line between them is too light: a column goes, and the building with it. */
    private val rooms = BuildingLevels.byId("two-rooms")!!
    private val plain = BuildingFixtures.frame(rooms)
    private val fell = simulateBuilding(rooms, plain)

    /** One bay with a very heavy floor on light beams: the beams break and the floor falls, the columns stand. */
    private val grid = BuildingGrid(listOf(0, 4), listOf(0, 2), listOf(3))
    private val heavy =
        BuildingLevel(
            id = "heavy-floor",
            number = 99,
            grid = grid,
            foundations = listOf(PlanNode(0, 0), PlanNode(1, 0), PlanNode(0, 1), PlanNode(1, 1)),
            loads = listOf(StoreyLoad(1, dead = 30.0, people = 2.0)),
            allowed = PartType.entries.toSet(),
            budget = 10_000,
            stars = StarRule(thriftyCost = 10_000, calmUse = 0.9),
        )
    private val weak =
        BuildingBuild(
            listOf(
                BuildingPart.Column("c00", PlanNode(0, 0), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c10", PlanNode(1, 0), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c01", PlanNode(0, 1), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c11", PlanNode(1, 1), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Beam("front", FrameLine(Axis.X, 0), 0, 1, PartType.LIGHT_BEAM),
                BuildingPart.Beam("back", FrameLine(Axis.X, 1), 0, 1, PartType.LIGHT_BEAM),
                BuildingPart.Slab("slab", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            ),
        )
    private val floorFell = simulateBuilding(heavy, weak)

    private fun GameScene.bars(id: String) = solids.filter { it.partId == id }

    private fun GameSolid.lowest(): Float =
        when (this) {
            is GameSolid.Bar -> minOf(a.y, b.y)
            is GameSolid.Panel -> corners.minOf { it.y }
            is GameSolid.Block -> y0
        }

    private fun GameSolid.highest(): Float =
        when (this) {
            is GameSolid.Bar -> maxOf(a.y, b.y)
            is GameSolid.Panel -> corners.maxOf { it.y }
            is GameSolid.Block -> y1
        }

    @Test
    fun theFixturesAreWhatTheTestsAssume() {
        assertTrue(fell.collapse != null && fell.collapse != CollapseKind.FLOOR_FELL, "${fell.collapse}")
        assertEquals(CollapseKind.FLOOR_FELL, floorFell.collapse)
    }

    @Test
    fun aBuildingThatStandsDoesNotFall() {
        assertNull(
            BuildingFall.make(
                rooms,
                BuildingFixtures.twoRoomsThatStand(rooms),
                simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms)),
            ),
        )
        assertNull(BuildingFall.make(rooms, plain, null))
        assertEquals(RunOutcome.STANDS, simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms)).outcome)
    }

    @Test
    fun itComesDownTheSameWayEveryTimeAndStopsWithinItsTime() {
        val one = assertNotNull(BuildingFall.make(rooms, plain, fell))
        val two = assertNotNull(BuildingFall.make(rooms, plain, fell))
        repeat(45) {
            one.step()
            two.step()
        }
        assertEquals(one.scene(), two.scene())
        one.settle()
        assertTrue(one.finished)
        assertTrue(one.steps <= BuildingFall.MOST_STEPS, "${one.steps}")
        val stopped = one.steps
        one.step()
        assertEquals(stopped, one.steps, "A finished fall takes no more steps")
    }

    @Test
    fun everyPartIsDrawnOnceAndEverythingEndsOnOrAboveTheGround() {
        val fall = assertNotNull(BuildingFall.make(rooms, plain, fell))
        val broken = fell.breaks.map { it.partId }.toSet()

        fun check(scene: GameScene) {
            for (part in plain.parts) {
                val drawn = scene.bars(part.id)
                if (part.id in broken) {
                    assertTrue(drawn.isNotEmpty(), "${part.id} is drawn, in pieces")
                } else if (part !is BuildingPart.Wall) {
                    assertEquals(1, drawn.size, "${part.id} is drawn once, not once for each frame it stands in")
                }
            }
        }
        check(fall.scene())
        fall.settle()
        // A bar may snap in two where it lands; every part is still there.
        val end = fall.scene()
        assertTrue(plain.parts.filter { it !is BuildingPart.Wall }.all { end.bars(it.id).isNotEmpty() })
        assertTrue(
            end.solids
                .filter {
                    it.kind != SolidKind.GROUND
                }.all { it.lowest() > -0.6f },
            "Nothing sinks into the ground",
        )
        // It came down: what stood two storeys up lies low.
        val top = rooms.grid.heightOf(1).toFloat()
        assertTrue(
            end.solids.filter { it.kind == SolidKind.BEAM }.all { it.highest() < top * 0.75f },
            "The beams lie low",
        )
    }

    @Test
    fun aFloorWhoseBeamBrokeDropsOnThatSideAndWhatHeldStillStands() {
        val fall = assertNotNull(BuildingFall.make(heavy, weak, floorFell))
        val broke = floorFell.breaks.map { it.partId }.toSet()
        // The fixture: one of the two beams under the floor broke, and the other held.
        assertEquals(1, broke.intersect(setOf("front", "back")).size)
        val atStart = fall.scene().bars("slab").single()
        assertTrue(atStart.lowest() > 2f, "The floor starts up on its beams")
        fall.settle()
        val end = fall.scene()
        val slab = end.bars("slab").single()
        // The floor came down on the side of the broken beam, and hangs from the one that held.
        assertTrue(slab.lowest() < 0.5f, "Down on the ground on one side: $slab")
        assertTrue(slab.highest() > 2f, "Still on the beam that held: $slab")
        // The columns did not break, so they stand where the test left them.
        for (id in listOf("c00", "c10", "c01", "c11")) {
            assertTrue(end.bars(id).single().highest() > 2.5f, "$id still stands")
        }
    }

    @Test
    fun aPanelWhoseCornersAreOffOnePlaneIsDrawnFlatAndSortedLikeAnyOther() {
        // The corners a slab had in a fall, each pair from another frame: not on one plane.
        val bent =
            GameSolid.Panel(
                "slab",
                SolidKind.SLAB,
                listOf(
                    P3(-2.678f, 1.216f, 0f),
                    P3(1.133f, 0.066f, 0f),
                    P3(1.240f, 0.475f, -4f),
                    P3(-2.719f, 0.894f, -4f),
                ),
                0.2f,
            )
        var built = false
        val worker =
            Thread(
                null,
                { built = buildGameMesh(GameScene(listOf(bent))).polygons == 6 },
                "mesh",
                8L * 1024 * 1024,
            )
        worker.start()
        worker.join()
        assertTrue(built, "Before, the depth sort cut by a face that was not flat, and never finished")
    }

    @Test
    fun theViewSaysTheFallIsOnlyForShowAndSaysNothingWhenItStood() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            var shown by mutableStateOf(fell)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(800.dp, 600.dp)) {
                        GameBuilding3D(
                            level = rooms,
                            build = plain,
                            selectedPartId = null,
                            onSelect = {},
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                            run = shown,
                            reducedMotion = true,
                        )
                    }
                }
            }
            onNodeWithTag(GAME_3D_FALL_NOTE_TAG).assertExists()
            shown = simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms))
            waitForIdle()
            onNodeWithTag(GAME_3D_FALL_NOTE_TAG).assertDoesNotExist()
        }
}
