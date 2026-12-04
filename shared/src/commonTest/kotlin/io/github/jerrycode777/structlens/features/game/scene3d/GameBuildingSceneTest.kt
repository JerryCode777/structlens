package io.github.jerrycode777.structlens.features.game.scene3d

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BreakMode
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.BuildingRunStep
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.GridNode
import io.github.jerrycode777.structlens.core.game.NodeShift
import io.github.jerrycode777.structlens.core.game.PartBreak
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.StoreyLoad
import io.github.jerrycode777.structlens.core.game.positionOf
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.building.BuildingPlayback
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The 3D scene of a building of the game, made from its grid and its parts. */
class GameBuildingSceneTest {
    // Two bays along X (3 and 3 cells), one along Y (3 cells), one storey of 3.
    private val grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3))
    private val x0 = FrameLine(Axis.X, 0)
    private val level =
        BuildingLevel(
            id = "test-3d",
            number = 13,
            grid = grid,
            foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
            given = listOf(BuildingPart.Column("given", PlanNode(0, 0), 0, PartType.HEAVY_COLUMN)),
            loads = listOf(StoreyLoad(level = 1, dead = 4.0, people = 2.0)),
            allowed = PartType.entries.toSet(),
            budget = 5_000,
            stars = StarRule(thriftyCost = 1_000, calmUse = 0.6),
        )
    private val build =
        BuildingBuild(
            listOf(
                BuildingPart.Column("c-right", PlanNode(2, 0), 0, PartType.LIGHT_COLUMN),
                BuildingPart.Beam("beam", x0, 0, 1, PartType.LIGHT_BEAM),
                BuildingPart.Wall("wall", x0, 1, 0),
                BuildingPart.Brace("brace", FrameLine(Axis.Y, 2), 0, 0),
                BuildingPart.Slab("slab", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            ),
        )

    @Test
    fun everyPartBecomesOneSolidWhereItsNodesAreWithTheFrontOfTheBuildingTowardsTheViewer() {
        val scene = buildingScene(level, build)
        val byId = scene.solids.filter { it.partId != null }.associateBy { it.partId }

        assertEquals(setOf("given", "c-right", "beam", "wall", "brace", "slab"), byId.keys)
        assertTrue(byId.getValue("given").given)
        val column = byId.getValue("c-right") as GameSolid.Bar
        // Plan x stays x, height becomes y, and plan y runs away from the viewer.
        assertEquals(P3(6f, 0f, -0f), column.a)
        assertEquals(P3(6f, 3f, -0f), column.b)
        val wall = byId.getValue("wall") as GameSolid.Panel
        assertEquals(listOf(P3(3f, 0f, -0f), P3(6f, 0f, -0f), P3(6f, 3f, -0f), P3(3f, 0f + 3f, -0f)), wall.corners)
        val slab = byId.getValue("slab") as GameSolid.Panel
        // At its floor, raised to lie on the beams rather than through them.
        assertTrue(slab.corners.all { it.y > 3f && it.y < 3.5f }, "${slab.corners}")
        assertTrue(slab.corners.any { it.z == -3f }, "The back of the slab is away from the viewer")
        // A storey that carries weight has its furniture, on the slab.
        val furniture = scene.solids.filter { it.kind == SolidKind.FURNITURE }
        assertTrue(furniture.isNotEmpty())
        assertTrue(furniture.all { (it as GameSolid.Block).y0 > 3f })
        // The mesh carries every part, each face of it tied to its part.
        val mesh = buildGameMesh(scene)
        val view = Viewpoint().also { place(it, scene, GameCamera(yaw = 0f, pitch = 0.2f), 800f, 600f) }
        val at = P3(6f, 1.5f, 0f)
        assertEquals("c-right", pick(mesh, view, view.screenX(at.x, at.y, at.z), view.screenY(at.x, at.y, at.z)))
    }

    @Test
    fun aRunWithoutStepsLeavesTheBuildingAsBuiltAndNothingColoured() {
        // The engine only checks builds in this slice: nothing has moved and nothing is used.
        val run = simulateBuilding(level, build)
        assertEquals(RunOutcome.NOT_READY, run.outcome)
        assertEquals(buildingScene(level, build), buildingScene(level, build, run, exaggeration = 20f))
        assertTrue(usesOf(run).isEmpty())
    }

    @Test
    fun afterATestEveryNodeStandsWhereItEndedItsMovementEnlargedAndEachPartKeepsItsHighestUse() {
        // A made-up run: the top of the right column moved half a cell along X and a little down.
        val head = GridNode(2, 0, 1)
        val run =
            BuildingRun(
                levelId = level.id,
                outcome = RunOutcome.COLLAPSES,
                steps =
                    listOf(
                        BuildingRunStep(
                            0,
                            0,
                            RunPhase.DEAD,
                            shifts = emptyList(),
                            use =
                                mapOf(
                                    "beam" to 0.4,
                                    "slab" to 0.9,
                                ),
                        ),
                        BuildingRunStep(
                            1,
                            1,
                            RunPhase.LIVE,
                            shifts = listOf(NodeShift(head, dx = 0.05, dy = 0.0, dz = -0.01)),
                            use = mapOf("beam" to 1.2, "slab" to 0.5),
                        ),
                    ),
                breaks = listOf(PartBreak("beam", BreakMode.BENDING, 1)),
            )
        val scene = buildingScene(level, build, run, exaggeration = 10f)
        val column = scene.solids.first { it.partId == "c-right" } as GameSolid.Bar
        assertEquals(6.5f, column.b.x, 1e-4f)
        assertEquals(2.9f, column.b.y, 1e-4f)
        assertEquals(P3(6f, 0f, -0f), column.a, "A node the run does not move stays where it was built")
        assertEquals(mapOf("beam" to 1.2f, "slab" to 0.9f), usesOf(run))
    }

    @Test
    fun aRealTestMovesTheBuildingAndLeavesSlabsWithoutAShareOfStrength() {
        // A frame of four heavy columns and two heavy beams under a slab, pushed by the wind along X and Y.
        val one = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 2), storeys = listOf(3))
        val windy =
            level.copy(
                id = "windy",
                grid = one,
                given = emptyList(),
                foundations = one.xs.indices.flatMap { i -> one.ys.indices.map { j -> PlanNode(i, j) } },
                wind = 1.0,
                windAlong = listOf(Axis.X, Axis.Y),
            )
        val frame =
            BuildingBuild(
                one.xs.indices.flatMap { i ->
                    one.ys.indices.map { j -> BuildingPart.Column("c$i$j", PlanNode(i, j), 0, PartType.HEAVY_COLUMN) }
                } +
                    listOf(0, 1).map { BuildingPart.Beam("b$it", FrameLine(Axis.X, it), 0, 1, PartType.HEAVY_BEAM) } +
                    BuildingPart.Slab("slab", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            )
        val run = simulateBuilding(windy, frame)
        assertEquals(RunOutcome.STANDS, run.outcome)

        val built = buildingScene(windy, frame)
        val tested = buildingScene(windy, frame, run, exaggeration = 50f)
        val head = { scene: GameScene -> (scene.solids.first { it.partId == "c10" } as GameSolid.Bar).b }
        assertTrue(head(built) != head(tested), "The top of a column moved with the test: ${head(tested)}")
        // Slabs are not analysed: no share of strength, so they keep their own colour.
        val uses = usesOf(run)
        assertTrue("slab" !in uses)
        assertTrue(uses.keys.any { it.startsWith("c") })
    }

    @Test
    fun theMovementIsDrawnAsMuchLargerAsTheFrameDrawsItAndNotAtAllWithoutATest() {
        assertEquals(1, buildingExaggeration(null))
        val rooms = BuildingLevels.byId("two-rooms")!!
        val run = simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms))
        // The frame and the 3D view of one test say the same factor.
        assertEquals(BuildingPlayback(run).exaggeration, buildingExaggeration(run))
        assertTrue(buildingExaggeration(run) > 1, "A standing building moves too little to see unscaled")
    }

    @Test
    fun theShopFrontTheClientKeepsOpenIsGlassThatBelongsToNoPartAndIsTappedThrough() {
        val shop = BuildingLevels.byId("corner-shop")!!
        val scene = buildingScene(shop, BuildingBuild())
        val panes = scene.solids.filter { it.kind == SolidKind.GLASS }
        assertEquals(shop.keepOpen.size, panes.size)
        assertTrue(panes.all { it.partId == null })
        // Each pane stands in its bay of the front, clear of the ground and below the floor above.
        val front = shop.grid.positionOf(GridNode(0, 0, 0))
        for (pane in panes.map { it as GameSolid.Panel }) {
            assertTrue(pane.corners.all { abs(it.z + front.y.toFloat()) < 1e-3f }, "On the front line: ${pane.corners}")
            assertTrue(pane.corners.minOf { it.y } > 0f && pane.corners.maxOf { it.y } < shop.grid.storeys[0].toFloat())
        }
        // A tap on the middle of the glass finds nothing behind it here, not the glass.
        val mesh = buildGameMesh(scene)
        val view = Viewpoint().also { place(it, scene, GameCamera(yaw = 0f, pitch = 0.2f), 800f, 600f) }
        val pane = panes.first() as GameSolid.Panel
        val mx =
            pane.corners
                .map { it.x }
                .average()
                .toFloat()
        val my =
            pane.corners
                .map { it.y }
                .average()
                .toFloat()
        val mz =
            pane.corners
                .map { it.z }
                .average()
                .toFloat()
        assertEquals(null, pick(mesh, view, view.screenX(mx, my, mz), view.screenY(mx, my, mz)))
        // Levels with nothing kept open have no glass.
        assertTrue(
            BuildingLevels.all.filter { it.keepOpen.isEmpty() }.none { level ->
                buildingScene(level, BuildingBuild()).solids.any {
                    it.kind ==
                        SolidKind.GLASS
                }
            },
        )
    }

    @Test
    fun furnitureStandsOnlyOnTheBaysALoadNames() {
        val top = BuildingLevels.byId("heavy-top")!!
        val tank = top.loads.single { it.bays != null }
        // Every slab of the frame, but only the tank on one bay of the roof.
        val build = BuildingFixtures.frame(top)
        val roof = build.parts.filterIsInstance<BuildingPart.Slab>().filter { it.level == tank.level }
        assertTrue(roof.size > tank.bays!!.size, "The roof has a bay with no tank on it")
        val scene = buildingScene(top.copy(loads = listOf(tank)), build)
        val crates = scene.solids.filter { it.kind == SolidKind.FURNITURE }.size
        assertEquals(tank.bays!!.size * 2, crates)
    }
}
