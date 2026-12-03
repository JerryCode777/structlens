package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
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

    // From a confirmed freehand plan

    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val drawnEll =
        PlanProposal(outline = listOf(p(0.0, 0.0), p(0.5, 0.0), p(0.5, 0.5), p(1.0, 0.5), p(1.0, 1.0), p(0.0, 1.0)))

    @Test
    fun theSketchTakesTheShapeOfTheConfirmedPlan() {
        val ell = ConfirmedPlan(drawnEll, PlanProposer.LOCAL_TIDY)

        assertEquals(
            listOf("###...", "###...", "###...", "######", "######", "######"),
            footprintOfConfirmed(ell)?.drawn(),
        )
        // Twice as wide as deep stays twice as wide as deep.
        val wide =
            ConfirmedPlan(
                PlanProposal(outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))),
                PlanProposer.LOCAL_TIDY,
            )
        assertEquals(listOf("######", "######", "######"), footprintOfConfirmed(wide)?.drawn())
        // Drawn small in a corner of the canvas, it is the same building.
        val small =
            ConfirmedPlan(
                PlanProposal(
                    outline =
                        drawnEll.outline.map {
                            p(0.1 + it.x / 4, 0.2 + it.y / 4)
                        },
                ),
                PlanProposer.AI_INFERENCE,
            )
        assertEquals(footprintOfConfirmed(ell)?.drawn(), footprintOfConfirmed(small)?.drawn())
    }

    @Test
    fun theMarkedFrontOfAConfirmedPlanIsTheFrontOfTheSketchLikeOnTheGrid() {
        val gridEll = cells("#.", "##")
        for ((side, mark) in listOf(
            PlanSide.BOTTOM to p(0.5, 1.2),
            PlanSide.TOP to p(0.5, -0.2),
            PlanSide.LEFT to p(-0.2, 0.5),
            PlanSide.RIGHT to p(1.2, 0.5),
        )) {
            val fromGrid = footprintOf(PlanSketch(gridEll, front = side))?.drawn().orEmpty()
            val fromDrawing =
                footprintOfConfirmed(
                    ConfirmedPlan(drawnEll, PlanProposer.LOCAL_TIDY, front = mark),
                )?.drawn().orEmpty()
            // The same picture, three times finer.
            assertEquals(
                fromGrid.flatMap { row ->
                    List(3) { row.map { "$it".repeat(3) }.joinToString("") }
                },
                fromDrawing,
                side.name,
            )
        }
    }

    @Test
    fun theConfirmedPlanComesBeforeTheGridAndAnUnusableOneIsIgnored() {
        val grid = PlanSketch(cells("##", "##"))
        val ell = ConfirmedPlan(drawnEll, PlanProposer.OWNER_EDIT)
        val broken = ConfirmedPlan(PlanProposal(outline = drawnEll.outline.take(2)), PlanProposer.AI_INFERENCE)
        val base = BuildingAssessment(id = "a1", title = "T", planSketch = grid)

        assertEquals(footprintOfConfirmed(ell), footprintFor(base.copy(confirmedPlan = ell)))
        assertEquals(footprintOf(grid), footprintFor(base.copy(confirmedPlan = broken)))
        assertNull(footprintOfConfirmed(broken))
        assertNull(footprintOfConfirmed(null))
        assertEquals(
            Footprint.Default,
            footprintFor(BuildingAssessment(id = "a1", title = "T", confirmedPlan = broken)),
        )
    }

    @Test
    fun openingsOfAPlanAddNothingToTheSketchOnlyADeclarationDoes() {
        val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
        val front = ProposedWall(p(0.0, 0.5), p(1.0, 0.5), WallKind.EXTERIOR)
        val openFront =
            ConfirmedPlan(
                PlanProposal(
                    outline,
                    listOf(front),
                    listOf(ProposedOpening(0, 0.0, 1.0, OpeningKind.WIDE_OPENING)),
                    storey = 1,
                ),
                PlanProposer.AI_INFERENCE,
                front = p(0.5, 0.6),
            )
        val drawn = BuildingAssessment(id = "a1", title = "T", confirmedPlan = openFront)
        val engine = StructuralRuleEngine()

        val scene = buildingSceneOf(drawn, engine.evaluate(drawn))
        // A plan is a shape on the ground: no storeys, no frame and no open ground floor come from it.
        assertTrue(SceneFeature.OPEN_GROUND_FLOOR !in scene.features)
        assertNull(scene.storeys)
        assertEquals(
            buildingSceneOf(
                drawn.copy(confirmedPlan = null),
                engine.evaluate(drawn.copy(confirmedPlan = null)),
            ).features,
            scene.features,
        )

        val declared = drawn.copy(profile = BuildingProfile(storeys = 2, hasOpenGroundFloor = Answer.YES))
        assertTrue(SceneFeature.OPEN_GROUND_FLOOR in buildingSceneOf(declared, engine.evaluate(declared)).features)
    }
}
