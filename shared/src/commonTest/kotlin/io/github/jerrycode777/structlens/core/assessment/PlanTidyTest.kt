package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.PlanValidation
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The local tidy: what it straightens, what it refuses, and that size and place on the canvas do not matter. */
class PlanTidyTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    /**
     * A line drawn by hand through [corners]: a point every few units, each a little off the
     * straight line, the same way every time the test runs.
     */
    private fun byHand(
        vararg corners: PlanPoint,
        wobble: Double = 2.5,
        step: Double = 6.0,
    ): PlanStroke {
        val points = mutableListOf<PlanPoint>()
        var count = 0
        corners.toList().zipWithNext().forEach { (a, b) ->
            val length = hypot(b.x - a.x, b.y - a.y)
            val steps = maxOf(1, (length / step).toInt())
            for (i in 0 until steps) {
                val t = i / steps.toDouble()
                val off = wobble * (sin(count * 0.9) + sin(count * 0.37)) / 2
                count++
                // Off to the side of the line being drawn.
                points +=
                    p(
                        a.x + t * (b.x - a.x) - off * (b.y - a.y) / length,
                        a.y + t * (b.y - a.y) + off * (b.x - a.x) / length,
                    )
            }
        }
        points += corners.last()
        return PlanStroke(points)
    }

    private fun line(
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ) = PlanStroke(listOf(p(x1, y1), p(x2, y2)), PlanStrokeTool.LINE)

    private val rectangle = byHand(p(100.0, 100.0), p(300.0, 100.0), p(300.0, 220.0), p(100.0, 220.0), p(101.0, 102.0))
    private val lShape =
        byHand(
            p(100.0, 100.0),
            p(200.0, 100.0),
            p(200.0, 200.0),
            p(300.0, 200.0),
            p(300.0, 300.0),
            p(100.0, 300.0),
            p(100.0, 103.0),
        )

    private fun isSquare(proposal: PlanProposal) =
        proposal.outline.indices.all { index ->
            val a = proposal.outline[index]
            val b = proposal.outline[(index + 1) % proposal.outline.size]
            a.x == b.x || a.y == b.y
        }

    private fun assertNear(
        expected: PlanProposal,
        actual: PlanProposal,
        what: String,
    ) {
        fun near(
            a: PlanPoint,
            b: PlanPoint,
        ) = abs(a.x - b.x) < 1e-6 && abs(a.y - b.y) < 1e-6
        assertEquals(expected.unreadable, actual.unreadable, what)
        assertEquals(expected.outline.size, actual.outline.size, what)
        assertTrue(expected.outline.zip(actual.outline).all { (a, b) -> near(a, b) }, "$what: ${actual.outline}")
        assertEquals(expected.walls.map { it.kind }, actual.walls.map { it.kind }, what)
        assertTrue(expected.walls.zip(actual.walls).all { (a, b) -> near(a.a, b.a) && near(a.b, b.b) }, what)
        assertEquals(
            expected.openings.map { it.wallIndex to it.kind },
            actual.openings.map { it.wallIndex to it.kind },
            what,
        )
        assertTrue(
            expected.openings.zip(actual.openings).all { (a, b) ->
                abs(a.from - b.from) < 1e-6 &&
                    abs(a.to - b.to) < 1e-6
            },
            what,
        )
    }

    @Test
    fun aWobblyRectangleTidiesToFourSquareCorners() {
        val proposal = tidy(PlanDrawing(listOf(rectangle)))

        assertIs<PlanValidation.Valid>(proposal.validated())
        assertEquals(4, proposal.outline.size, proposal.outline.toString())
        assertTrue(isSquare(proposal), proposal.outline.toString())
        // Two hundred by a hundred and twenty: the shape is kept, near enough.
        val width = proposal.outline.maxOf { it.x } - proposal.outline.minOf { it.x }
        val height = proposal.outline.maxOf { it.y } - proposal.outline.minOf { it.y }
        assertTrue(abs(width - 1.0) < 0.05 && abs(height - 0.6) < 0.05, "$width by $height")
        // The ink of the outline is its walls, one for each side, and nothing else is proposed.
        assertEquals(List(4) { WallKind.EXTERIOR }, proposal.walls.map { it.kind })
        assertEquals(emptyList(), proposal.openings)
        assertEquals(emptyList(), proposal.columns)
        assertNull(proposal.storey)
    }

    @Test
    fun aWobblyLTidiesToSixCornersWithOneOfThemInwards() {
        val proposal = tidy(PlanDrawing(listOf(lShape)))

        assertIs<PlanValidation.Valid>(proposal.validated())
        assertEquals(6, proposal.outline.size, proposal.outline.toString())
        assertTrue(isSquare(proposal), proposal.outline.toString())
        val plan = assertNotNull(confirmedPlanOf(PlanDrawing(listOf(lShape)), proposal, PlanProposer.LOCAL_TIDY))
        val measures = assertNotNull(readConfirmedPlan(plan)).measures
        assertEquals(1, measures.inwardCorners)
        val missing = measures.missingParts.first()
        assertTrue(abs(missing.widthShare - 0.5) < 0.05 && abs(missing.depthShare - 0.5) < 0.05, "$missing")
        assertEquals(PlanFacing.entries.associateWith { 0.0 }, measures.openShare)
    }

    @Test
    fun sizeAndPlaceOnTheCanvasDoNotChangeTheResult() {
        for (drawing in listOf(
            PlanDrawing(listOf(rectangle)),
            PlanDrawing(listOf(lShape, line(105.0, 250.0, 295.0, 252.0))),
        )) {
            val original = tidy(drawing)
            for ((scale, dx, dy) in listOf(
                Triple(1.0, 500.0, -300.0),
                Triple(0.2, 0.0, 0.0),
                Triple(7.5, -4000.0, 1200.0),
            )) {
                val moved =
                    drawing.copy(
                        strokes =
                            drawing.strokes.map { s ->
                                s.copy(
                                    points =
                                        s.points.map {
                                            p(
                                                it.x * scale + dx,
                                                it.y * scale + dy,
                                            )
                                        },
                                )
                            },
                    )
                assertNear(original, tidy(moved), "scale $scale, moved by $dx, $dy")
            }
        }
    }

    @Test
    fun theSameDrawingAlwaysGivesTheSameProposalAndLabelsDoNotChangeIt() {
        val drawing = PlanDrawing(listOf(lShape))

        assertEquals(tidy(drawing), tidy(drawing))
        assertEquals(
            tidy(drawing),
            tidy(drawing.copy(labels = listOf(PlanLabel("kitchen", p(150.0, 150.0))), frontMarker = p(200.0, 320.0))),
        )
    }

    @Test
    fun aRectangleToolWithAStraightLineInsideIsAnOutlineWithOneInteriorWall() {
        val outline = PlanStroke(listOf(p(0.0, 0.0), p(400.0, 300.0)), PlanStrokeTool.RECT)
        // Drawn a little short of both walls and not quite upright.
        val partition = byHand(p(198.0, 8.0), p(203.0, 291.0))
        val proposal = tidy(PlanDrawing(listOf(outline, partition)))

        assertEquals(listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.75), p(0.0, 0.75)), proposal.outline)
        val inside = proposal.walls.single { it.kind == WallKind.INTERIOR }
        // Made upright, and brought onto the two walls it almost reached.
        assertEquals(inside.a.x, inside.b.x)
        assertTrue(abs(inside.a.x - 0.5) < 0.02)
        assertEquals(setOf(0.0, 0.75), setOf(inside.a.y, inside.b.y))
        assertIs<PlanValidation.Valid>(proposal.validated())
    }

    @Test
    fun strokesThatAreNotWallsAreLeftOut() {
        val outline = PlanStroke(listOf(p(0.0, 0.0), p(400.0, 300.0)), PlanStrokeTool.RECT)
        val proposal =
            tidy(
                PlanDrawing(
                    listOf(
                        outline,
                        // A tick, a curl, a line going over the top wall again, and one outside the building.
                        line(100.0, 100.0, 110.0, 105.0),
                        byHand(p(200.0, 100.0), p(260.0, 160.0), p(200.0, 220.0), p(150.0, 160.0)),
                        line(20.0, 2.0, 380.0, 3.0),
                    ),
                ),
            )

        assertEquals(4, proposal.outline.size)
        assertEquals(List(4) { WallKind.EXTERIOR }, proposal.walls.map { it.kind })
    }

    @Test
    fun fourSeparateLinesThatMeetAreAnOutline() {
        val proposal =
            tidy(
                PlanDrawing(
                    listOf(
                        line(100.0, 100.0, 300.0, 102.0),
                        // Drawn in any order and direction, with ends that do not quite touch.
                        line(102.0, 221.0, 99.0, 104.0),
                        line(301.0, 99.0, 299.0, 219.0),
                        line(296.0, 222.0, 104.0, 218.0),
                    ),
                ),
            )

        assertIs<PlanValidation.Valid>(proposal.validated())
        assertEquals(4, proposal.outline.size, proposal.outline.toString())
        assertTrue(isSquare(proposal))
        assertEquals(emptyList(), proposal.openings)
    }

    @Test
    fun aGapLeftInTheOutlineIsAnOpeningOfUnknownKindOnThatSide() {
        // Starts and ends on the bottom side, leaving a gap of thirty units out of two hundred.
        val withDoor =
            byHand(p(190.0, 220.0), p(300.0, 220.0), p(300.0, 100.0), p(100.0, 100.0), p(100.0, 220.0), p(160.0, 220.0))
        val proposal = tidy(PlanDrawing(listOf(withDoor)))

        assertIs<PlanValidation.Valid>(proposal.validated())
        assertEquals(4, proposal.outline.size, proposal.outline.toString())
        val opening = proposal.openings.single()
        assertEquals(OpeningKind.UNKNOWN, opening.kind)
        val wall = proposal.walls[opening.wallIndex]
        // On the bottom side, and about thirty of its two hundred units long.
        assertEquals(wall.a.y, wall.b.y)
        assertTrue(wall.a.y > 0.5)
        assertTrue(abs((opening.to - opening.from) - 0.15) < 0.04, "${opening.from}..${opening.to}")
    }

    @Test
    fun withoutAClosedOutlineTheDrawingIsUnreadableNotGuessed() {
        val unreadable = PlanProposal(unreadable = true)
        val zigzag = PlanStroke(List(40) { p(it * 10.0, if (it % 2 == 0) 0.0 else 80.0) })
        val figureEight = byHand(p(0.0, 0.0), p(200.0, 200.0), p(200.0, 0.0), p(0.0, 200.0), p(1.0, 2.0))
        val threeSides = byHand(p(100.0, 220.0), p(100.0, 100.0), p(300.0, 100.0), p(300.0, 220.0))
        val dot = PlanStroke(listOf(p(5.0, 5.0), p(5.0, 5.0)))

        for ((name, drawing) in listOf(
            "nothing" to PlanDrawing(),
            "a dot" to PlanDrawing(listOf(dot)),
            "one line" to PlanDrawing(listOf(line(0.0, 0.0, 200.0, 10.0))),
            "a zigzag" to PlanDrawing(listOf(zigzag)),
            "a figure of eight" to PlanDrawing(listOf(figureEight)),
            "three sides of a room" to PlanDrawing(listOf(threeSides)),
            "two lines that cross" to PlanDrawing(listOf(line(0.0, 0.0, 200.0, 200.0), line(0.0, 200.0, 200.0, 0.0))),
            "labels only" to PlanDrawing(labels = listOf(PlanLabel("house", p(1.0, 1.0)))),
        )) {
            assertEquals(unreadable, tidy(drawing), name)
        }
        // And an unreadable proposal cannot be confirmed as a plan.
        assertNull(
            confirmedPlanOf(PlanDrawing(listOf(zigzag)), tidy(PlanDrawing(listOf(zigzag))), PlanProposer.LOCAL_TIDY),
        )
    }

    @Test
    fun theLargestLoopIsTheOutlineAndASmallerOneInsideIsARoom() {
        val house = PlanStroke(listOf(p(0.0, 0.0), p(400.0, 300.0)), PlanStrokeTool.RECT)
        val room = PlanStroke(listOf(p(250.0, 150.0), p(400.0, 300.0)), PlanStrokeTool.RECT)
        val proposal = tidy(PlanDrawing(listOf(room, house)))

        assertEquals(listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.75), p(0.0, 0.75)), proposal.outline)
        // Two sides of the room lie on the outline and are not walls again; the other two are inside.
        assertEquals(2, proposal.walls.count { it.kind == WallKind.INTERIOR })
        assertIs<PlanValidation.Valid>(proposal.validated())
    }
}
