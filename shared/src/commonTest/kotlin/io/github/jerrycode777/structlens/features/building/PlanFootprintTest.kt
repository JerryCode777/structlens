package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The sketch takes its outline from the plan the owner drew, when that plan is one building. */
class PlanFootprintTest {
    private fun cells(vararg rows: String): Set<PlanCell> =
        rows.flatMapIndexedTo(mutableSetOf()) { row, line ->
            line.mapIndexedNotNull { column, mark -> PlanCell(column, row).takeIf { mark == '#' } }
        }

    /** The footprint as rows of text, back row first and the front row last, so a test reads like a plan. */
    private fun Footprint.drawn(): List<String> =
        (minZ..maxZ).map { z -> (minX..maxX).joinToString("") { x -> if (FootprintCell(x, z) in this) "#" else "." } }

    @Test
    fun withoutAPlanOrWithAPlanInPiecesThePlaceholderStays() {
        val inPieces = PlanSketch(cells("#..#", "#..#"))

        assertNull(footprintOf(null))
        assertNull(footprintOf(PlanSketch()))
        assertNull(footprintOf(inPieces))
        assertEquals(Footprint.Default, footprintFor(BuildingAssessment(id = "a1", title = "T")))
        assertEquals(Footprint.Default, footprintFor(BuildingAssessment(id = "a1", title = "T", planSketch = inPieces)))
    }

    @Test
    fun anEllAUAndACourtyardKeepTheirShape() {
        val ell = listOf("#..", "#..", "###")
        val u = listOf("#.#", "#.#", "###")
        val courtyard = listOf("####", "#..#", "#..#", "####")

        for (shape in listOf(ell, u, courtyard)) {
            // The front is the bottom of the drawing by default, which is the front row of the footprint.
            assertEquals(shape, footprintOf(PlanSketch(cells(*shape.toTypedArray())))?.drawn())
        }
    }

    @Test
    fun whereThePlanWasDrawnOnTheGridDoesNotMatter() {
        val atTheCorner = PlanSketch(cells("##", "#."))
        val elsewhere = PlanSketch(cells("......", "......", "...##.", "...#.."))

        assertEquals(footprintOf(atTheCorner)?.drawn(), footprintOf(elsewhere)?.drawn())
    }

    @Test
    fun thePlanIsTurnedSoThatItsFrontIsTheFrontOfTheSketch() {
        val plan = cells("#..", "###")

        fun drawn(front: PlanSide) = footprintOf(PlanSketch(plan, front = front))?.drawn()

        assertEquals(listOf("#..", "###"), drawn(PlanSide.BOTTOM))
        // Turned half round: what was at the top is now the front row.
        assertEquals(listOf("###", "..#"), drawn(PlanSide.TOP))
        // The right side of the drawing comes to the front, without mirroring: seen from the street
        // on the right, the single square of that side is on the viewer's left.
        assertEquals(listOf("##", "#.", "#."), drawn(PlanSide.RIGHT))
        // From the left, the two squares of that side are the front row.
        assertEquals(listOf(".#", ".#", "##"), drawn(PlanSide.LEFT))
        for (front in PlanSide.entries) {
            assertEquals(plan.size, footprintOf(PlanSketch(plan, front = front))?.cells?.size)
        }
    }

    @Test
    fun aLargePlanIsDrawnCoarserAndNeverBeyondWhatAFrameCanAfford() {
        val full = PlanSketch((0 until 12).flatMapTo(mutableSetOf()) { row -> (0 until 12).map { PlanCell(it, row) } })
        val bigEll =
            PlanSketch(
                (0 until 12).flatMapTo(mutableSetOf()) { row ->
                    (0 until 12).filter { column -> row >= 6 || column < 6 }.map { PlanCell(it, row) }
                },
            )

        val square = footprintOf(full)!!
        assertEquals(36, square.cells.size)
        assertTrue(square.cells.size <= Footprint.MAX_CELLS)
        // Twelve squares become six blocks: the L is still an L.
        assertEquals(listOf("###...", "###...", "###...", "######", "######", "######"), footprintOf(bigEll)?.drawn())
        assertEquals(
            listOf("####", "####", "####", "####"),
            footprintOf(PlanSketch(cells(*Array(8) { "########" })))?.drawn(),
        )
    }

    @Test
    fun theSceneAndTheMeshFollowThePlan() {
        val engine = StructuralRuleEngine()
        val planned =
            BuildingAssessment(
                id = "a1",
                title = "Planned",
                profile = BuildingProfile(storeys = 2),
                planSketch = PlanSketch(cells("#.#", "#.#", "###")),
            )

        val scene = buildingSceneOf(planned, engine.evaluate(planned))

        assertEquals(listOf("#.#", "#.#", "###"), scene.footprint.drawn())
        // A U of seven squares has an outline of sixteen square sides.
        assertEquals(16 * 2, SceneMesh.of(scene).faces.count { it.surface == Surface.WALL })
        assertEquals(scene.pins.size, SceneMesh.of(scene).anchors.size)
        // A given footprint still wins over the plan.
        assertEquals(Footprint.Default, buildingSceneOf(planned, engine.evaluate(planned), Footprint.Default).footprint)
    }
}
