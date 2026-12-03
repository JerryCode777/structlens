package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The ground plan of the model: polygons cut into convex pieces, and walls given thickness without overlapping. */
class WallGeometryTest {
    private fun near(
        expected: Float,
        actual: Float,
        tolerance: Float = 1e-3f,
    ) = assertTrue(abs(expected - actual) < tolerance, "expected $expected but was $actual")

    private val square = listOf(P2(0f, 0f), P2(4f, 0f), P2(4f, 4f), P2(0f, 4f))
    private val lShape = listOf(P2(0f, 0f), P2(6f, 0f), P2(6f, 2f), P2(2f, 2f), P2(2f, 5f), P2(0f, 5f))

    private fun ring(outline: List<P2>) =
        outline.indices.map { WallLine(outline[it], outline[(it + 1) % outline.size], exterior = true) }

    // Polygons

    @Test
    fun aRectangleIsOneConvexPiece() {
        assertEquals(listOf(listOf(0, 1, 2, 3)), convexPieces(square).map { it.sorted() })
    }

    @Test
    fun anLIsCutIntoConvexPiecesThatCoverItExactly() {
        val pieces = convexPieces(lShape)

        assertTrue(pieces.size >= 2)
        pieces.forEach { piece -> assertTrue(isConvex(piece.map { lShape[it] }), "piece $piece is not convex") }
        near(signedArea(lShape), pieces.sumOf { piece -> signedArea(piece.map { lShape[it] }).toDouble() }.toFloat())
    }

    @Test
    fun aPolygonDrawnTheOtherWayRoundIsTurnedPositive() {
        assertTrue(signedArea(positive(square.reversed())) > 0f)
    }

    @Test
    fun growingASquareMovesEverySideOutByTheDistance() {
        val grown = grown(square, 0.5f)

        near(25f, signedArea(grown))
        near(-0.5f, grown.minOf { it.x })
        near(4.5f, grown.maxOf { it.z })
    }

    // Walls

    @Test
    fun fourWallsOfARoomMeetAtMitredCornersWithoutOverlapping() {
        val pieces = wallPieces(ring(square), exteriorHalf = 0.1f, interiorHalf = 0.05f, snap = 0.1f)

        assertEquals(4, pieces.size)
        pieces.forEach { assertTrue(isConvex(it.footprint)) }
        // The ring between the square grown and shrunk by half a wall: 4.2² − 3.8².
        near(4.2f * 4.2f - 3.8f * 3.8f, pieces.sumOf { signedArea(it.footprint).toDouble() }.toFloat())
        // Mitred corners are joins: no end of any wall shows a face.
        assertTrue(pieces.all { EdgeKind.CAP !in it.edges })
    }

    @Test
    fun aWallThatMeetsNothingShowsBothItsEnds() {
        val piece = wallPieces(listOf(WallLine(P2(0f, 0f), P2(3f, 0f), true)), 0.1f, 0.05f, 0.1f).single()

        assertEquals(2, piece.edges.count { it == EdgeKind.CAP })
        near(3f * 0.2f, signedArea(piece.footprint))
    }

    @Test
    fun aWallIsCutWhereAnotherOneEndsOnIt() {
        val partition = WallLine(P2(2f, 0f), P2(2f, 4f), exterior = false)

        val pieces = wallPieces(ring(square) + partition, 0.1f, 0.05f, 0.1f)

        // The two walls it touches are cut in two each; the partition itself is one piece.
        assertEquals(7, pieces.size)
        assertEquals(1, pieces.count { !it.exterior })
        pieces.forEach { assertTrue(isConvex(it.footprint)) }
        // Nothing overlaps: the ring plus the partition between the two inside faces.
        near(
            4.2f * 4.2f - 3.8f * 3.8f + 3.8f * 0.1f,
            pieces.sumOf { signedArea(it.footprint).toDouble() }.toFloat(),
            2e-2f,
        )
    }

    @Test
    fun twoWallsThatCrossAreBothCutAtTheCrossing() {
        val walls =
            listOf(
                WallLine(P2(0f, 2f), P2(4f, 2f), exterior = false),
                WallLine(P2(2f, 0f), P2(2f, 4f), exterior = false),
            )

        val pieces = wallPieces(walls, 0.1f, 0.05f, 0.1f)

        assertEquals(4, pieces.size)
        near(2 * 4f * 0.1f - 0.1f * 0.1f, pieces.sumOf { signedArea(it.footprint).toDouble() }.toFloat())
    }

    @Test
    fun theSameWallDrawnTwiceIsOneWall() {
        val wall = WallLine(P2(0f, 0f), P2(3f, 0f), true)

        assertEquals(1, wallPieces(listOf(wall, wall), 0.1f, 0.05f, 0.1f).size)
    }

    // Openings

    @Test
    fun anOpeningCutsItsWallIntoWallOpeningWall() {
        val wall = WallLine(P2(0f, 0f), P2(4f, 0f), true, listOf(WallGap(1f, 2f, OpeningStyle.WINDOW)))

        val sections = wallPieces(listOf(wall), 0.1f, 0.05f, 0.1f).single().sections

        assertEquals(listOf(null, OpeningStyle.WINDOW, null), sections.map { it.opening })
        near(1f, sections[1].from.x)
        near(2f, sections[1].to.x)
        // The three stretches together are the wall, no more and no less.
        near(4f * 0.2f, sections.sumOf { signedArea(it.footprint).toDouble() }.toFloat())
        assertEquals(listOf(EdgeKind.SIDE, EdgeKind.CUT, EdgeKind.SIDE, EdgeKind.CUT), sections[1].edges)
    }

    @Test
    fun anOpeningIsKeptClearOfTheEndsOfItsWall() {
        val wall = WallLine(P2(0f, 0f), P2(4f, 0f), true, listOf(WallGap(0f, 4f, OpeningStyle.WIDE)))

        val sections =
            wallPieces(
                ring(square).drop(1) + wall,
                0.1f,
                0.05f,
                0.1f,
            ).first { it.sections.size > 1 }.sections

        assertEquals(listOf(null, OpeningStyle.WIDE, null), sections.map { it.opening })
        assertTrue(sections[1].from.x >= 0.1f + JAMB - 1e-3f, "the opening starts at ${sections[1].from.x}")
        assertTrue(sections[1].to.x <= 3.9f - JAMB + 1e-3f)
    }

    @Test
    fun anOpeningTooNarrowToCutIsLeftAsWall() {
        val wall = WallLine(P2(0f, 0f), P2(4f, 0f), true, listOf(WallGap(1f, 1f + MIN_OPENING / 2f, OpeningStyle.DOOR)))

        assertEquals(1, wallPieces(listOf(wall), 0.1f, 0.05f, 0.1f).single().sections.size)
    }

    @Test
    fun anOpeningStaysInThePartOfItsWallItWasDrawnOn() {
        // The partition cuts the back wall at x = 2; the window lies beyond it, between 2.5 and 3.5.
        val back = WallLine(P2(0f, 0f), P2(4f, 0f), true, listOf(WallGap(2.5f, 3.5f, OpeningStyle.WINDOW)))
        val partition = WallLine(P2(2f, 0f), P2(2f, 3f), exterior = false)

        val pieces = wallPieces(listOf(back, partition), 0.1f, 0.05f, 0.1f).filter { it.exterior }

        val withWindow = pieces.single { piece -> piece.sections.any { it.opening != null } }
        near(2.5f, withWindow.sections[1].from.x)
        near(3.5f, withWindow.sections[1].to.x)
    }
}
