package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StarRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElevationEditingTest {
    // Lines across at 0, 3, 6; front to back at 0, 4; two storeys of 3.
    private val grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 4), storeys = listOf(3, 3))
    private val front = FrameLine(Axis.X, 0)
    private val side = FrameLine(Axis.Y, 2)
    private val level =
        BuildingLevel(
            id = "frame-test",
            number = 0,
            grid = grid,
            foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
            allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.WALL, PartType.BRACE),
            budget = 3_000,
            stars = StarRule(thriftyCost = 1_000, calmUse = 0.6),
        )

    @Test
    fun aTapOnTheFrameMeansAnUprightAFloorOrAPanelForThePartInHand() {
        val column = BuildingTool.Column(PartType.LIGHT_COLUMN)
        assertEquals(FrameTarget.Column(1, 1), grid.frameTargetAt(front, 3.2f, 4.5f, column))
        assertEquals(
            FrameTarget.Beam(0, 1),
            grid.frameTargetAt(front, 1.5f, 3.2f, BuildingTool.Beam(PartType.LIGHT_BEAM)),
        )
        assertEquals(FrameTarget.Panel(1, 0, rising = true), grid.frameTargetAt(front, 3.6f, 0.4f, BuildingTool.Brace))
        // Near the upper left of a panel, the falling diagonal is the nearer one.
        assertEquals(FrameTarget.Panel(1, 0, rising = false), grid.frameTargetAt(front, 3.6f, 2.6f, BuildingTool.Brace))
        assertNull(
            grid.frameTargetAt(front, 1.5f, 1.5f, BuildingTool.Slab(SlabType.THIN_SLAB)),
            "A slab is not laid in a frame",
        )
        assertNull(grid.frameTargetAt(front, 1.5f, 7.5f, column), "Above the roof there is nothing")
    }

    @Test
    fun aPartMadeInAFrameHasTheIdThePlanGivesTheSamePlace() {
        // The upright at the far end of the side line Y2, which is node (2, 1) in plan.
        val inFrame = framePartFor(grid, side, BuildingTool.Column(PartType.LIGHT_COLUMN), FrameTarget.Column(1, 0))
        val inPlan = partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(2, 1)), 0)
        assertEquals(inPlan, inFrame)
        val beam = framePartFor(grid, front, BuildingTool.Beam(PartType.LIGHT_BEAM), FrameTarget.Beam(1, 2))
        assertEquals(beamsBetween(PlanNode(1, 0), PlanNode(2, 0), 2, PartType.LIGHT_BEAM).single(), beam)
        val brace =
            framePartFor(
                grid,
                front,
                BuildingTool.Brace,
                FrameTarget.Panel(0, 1, rising = false),
            ) as BuildingPart.Brace
        assertEquals("r-X0-0-1", brace.id)
        assertEquals(false, brace.rising)
    }

    @Test
    fun theFrameLightsOnlyThePlacesCoreLetsItBuild() {
        val columns = framePlacesFor(level, BuildingBuild(), front, BuildingTool.Column(PartType.LIGHT_COLUMN))
        assertEquals(6, columns.size, "Three uprights through two storeys")
        assertTrue(framePlacesFor(level, BuildingBuild(), front, BuildingTool.Slab(SlabType.THIN_SLAB)).isEmpty())
        assertEquals(
            4,
            framePlacesFor(level, BuildingBuild(), front, BuildingTool.Brace).size,
            "Two bays through two storeys",
        )
    }

    @Test
    fun aPartChosenInOneViewTellsTheOtherWhereToLook() {
        val slab = BuildingPart.Slab(slabId(PlanBay(0, 0), 2), PlanBay(0, 0), 2, SlabType.THIN_SLAB)
        // A slab of the second floor shows on the first storey's plan's ceiling, in a frame of an edge that carries it.
        val (storey, line) = whereToShow(grid, slab, FrameLine(Axis.Y, 2))
        assertEquals(1, storey)
        assertTrue(line != FrameLine(Axis.Y, 2), "Y2 is not an edge of the first bay")
        val column = partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(0, 0)), 0)!!
        assertEquals(0 to front, whereToShow(grid, column, front), "The frame stays when it shows the part")
    }

    @Test
    fun aTapFindsThePartAlreadyOnTheFrame() {
        val parts =
            listOf(
                partFor(BuildingTool.Column(PartType.LIGHT_COLUMN), PlanTarget.Node(PlanNode(0, 0)), 0)!!,
                BuildingPart.Wall(wallId(front, 1, 0), front, 1, 0),
            )
        assertEquals("c-0-0-0", framePartAt(grid, parts, front, FrameTarget.Column(0, 0))?.id)
        assertEquals("w-X0-1-0", framePartAt(grid, parts, front, FrameTarget.Panel(1, 0))?.id)
        assertNull(framePartAt(grid, parts, side, FrameTarget.Column(0, 0)), "Node (0, 0) is not on Y2")
    }
}
