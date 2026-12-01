package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.assessment.PlanSketches.block
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallAcross
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallDown
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallsAround
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanReadingTest {
    private val rectangle = PlanSketch(block(1..6, 2..5), wallsAround(1..6, 2..5), cellSizeMetres = 1.0)

    /** 6 x 6 with the top-right 3 x 2 corner missing. */
    private val lShape = PlanSketch(block(0..5, 0..5) - block(3..5, 0..1))

    /** 6 x 4 with a 2 x 2 bite out of the middle of the top side. */
    private val uShape = PlanSketch(block(0..5, 0..3) - block(2..3, 0..1))

    @Test
    fun anEmptySketchReadsAsNothing() {
        val reading = readPlan(PlanSketch())

        assertEquals(PlanShape.EMPTY, reading.shape)
        assertEquals(0, reading.cellCount)
        assertNull(reading.wallBalance)
        assertNull(reading.areaSquareMetres)
        assertTrue(reading.gaps.isEmpty())
        assertNull(reading.wallQuantities)
    }

    @Test
    fun aWalledRectangleIsMeasuredInSquaresAndMetres() {
        val reading = readPlan(rectangle)

        assertEquals(PlanShape.RECTANGLE, reading.shape)
        assertEquals(1, reading.pieces)
        assertEquals(24, reading.cellCount)
        assertEquals(PlanLength(6, 6.0), reading.widthAlongFront)
        assertEquals(PlanLength(4, 4.0), reading.depthFrontToBack)
        assertEquals(24.0, reading.areaSquareMetres)
        assertEquals(0, reading.inwardCorners)
        assertTrue(reading.notches.isEmpty())
        assertEquals(PlanLength(12, 12.0), reading.wallsAlongFront)
        assertEquals(PlanLength(8, 8.0), reading.wallsFrontToBack)
        assertEquals(8.0 / 12.0, reading.wallBalance)
        assertEquals(0.0, assertNotNull(reading.offsetOfWallsAlongFront), 1e-9)
        assertEquals(0.0, assertNotNull(reading.offsetOfWallsFrontToBack), 1e-9)
        assertEquals(PlanLength(20, 20.0), reading.outline)
        assertEquals(reading.outline, reading.outlineWithWall)
        assertTrue(reading.gaps.isEmpty())
        assertEquals(PlanWallQuantities(24.0, 12.0, 8.0), reading.wallQuantities)
    }

    @Test
    fun theSizeOfASquareScalesLengthsAndAreas() {
        val reading = readPlan(rectangle.copy(cellSizeMetres = 1.5))

        assertEquals(9.0, reading.widthAlongFront.metres)
        assertEquals(54.0, reading.areaSquareMetres)
        assertEquals(18.0, reading.wallsAlongFront.metres)

        val unknown = readPlan(rectangle.copy(cellSizeMetres = null))
        assertNull(unknown.areaSquareMetres)
        assertNull(unknown.wallsAlongFront.metres)
        assertEquals(12, unknown.wallsAlongFront.cells)
        assertNull(unknown.wallQuantities)
        assertEquals(setOf(PlanGap.CELL_SIZE_UNKNOWN), unknown.gaps)
        assertNull(readPlan(rectangle.copy(cellSizeMetres = 0.73)).areaSquareMetres)
    }

    @Test
    fun turningTheFrontSwapsTheTwoDirections() {
        val sideways = readPlan(rectangle.copy(front = PlanSide.LEFT))

        assertEquals(4, sideways.widthAlongFront.cells)
        assertEquals(6, sideways.depthFrontToBack.cells)
        assertEquals(8, sideways.wallsAlongFront.cells)
        assertEquals(12, sideways.wallsFrontToBack.cells)
        assertEquals(readPlan(rectangle), readPlan(rectangle.copy(front = PlanSide.TOP)))
    }

    @Test
    fun anLShapeHasOneInwardCornerAndOneMissingCorner() {
        val reading = readPlan(lShape)

        assertEquals(PlanShape.L_SHAPE, reading.shape)
        assertEquals(30, reading.cellCount)
        assertEquals(1, reading.inwardCorners)
        val notch = reading.notches.single()
        assertEquals(3, notch.columns)
        assertEquals(2, notch.rows)
        assertEquals(0.5, notch.widthShare)
        assertEquals(2.0 / 6.0, notch.heightShare)
        assertEquals(2, notch.sidesTouched)
        assertTrue(notch.isRectangle)
        assertEquals(setOf(PlanGap.NO_WALLS, PlanGap.CELL_SIZE_UNKNOWN), reading.gaps)

        // With the front on the left, the notch is measured the other way round.
        val turned = readPlan(lShape.copy(front = PlanSide.LEFT)).notches.single()
        assertEquals(2, turned.columns)
        assertEquals(0.5, turned.heightShare)
    }

    @Test
    fun aUShapeHasTwoInwardCornersAndABiteOutOfOneSide() {
        val reading = readPlan(uShape)

        assertEquals(PlanShape.U_SHAPE, reading.shape)
        assertEquals(2, reading.inwardCorners)
        assertEquals(1, reading.notches.single().sidesTouched)
    }

    @Test
    fun otherOutlinesAreNamedByWhatTheyAre() {
        val courtyard = PlanSketch(block(0..4, 0..4) - block(2..2, 2..2))
        assertEquals(PlanShape.WITH_COURTYARD, readPlan(courtyard).shape)
        assertEquals(4, readPlan(courtyard).inwardCorners)

        val cross = PlanSketch(block(2..3, 0..5) + block(0..5, 2..3))
        assertEquals(PlanShape.WITH_INWARD_CORNERS, readPlan(cross).shape)
        assertEquals(4, readPlan(cross).notches.size)
        assertEquals(4, readPlan(cross).inwardCorners)

        // A stepped corner is one missing part that is not a rectangle.
        val stepped = PlanSketch(block(0..3, 0..3) - block(2..3, 0..0) - block(3..3, 1..1))
        assertEquals(PlanShape.WITH_INWARD_CORNERS, readPlan(stepped).shape)
    }

    @Test
    fun squaresThatDoNotTouchSideBySideAreSeparatePieces() {
        val apart = readPlan(PlanSketch(block(0..1, 0..1) + block(4..5, 0..1)))
        assertEquals(PlanShape.IN_SEVERAL_PARTS, apart.shape)
        assertEquals(2, apart.pieces)
        assertTrue(PlanGap.NOT_ONE_PIECE in apart.gaps)

        val cornerToCorner = readPlan(PlanSketch(setOf(PlanCell(0, 0), PlanCell(1, 1))))
        assertEquals(2, cornerToCorner.pieces)
    }

    @Test
    fun wallsOnOneSideOnlyAreSeenAsOffCentre() {
        // 6 x 4 with walls on the back (top) and on both sides, and an open front.
        val openFront =
            PlanSketch(block(0..5, 0..3), wallAcross(0, 0..5) + wallDown(0, 0..3) + wallDown(6, 0..3), 1.0)

        val reading = readPlan(openFront)

        assertEquals(6, reading.wallsAlongFront.cells)
        assertEquals(8, reading.wallsFrontToBack.cells)
        // The only wall along the front is on the back edge: half the depth away from the middle.
        assertEquals(0.5, assertNotNull(reading.offsetOfWallsAlongFront), 1e-9)
        assertEquals(0.0, assertNotNull(reading.offsetOfWallsFrontToBack), 1e-9)
        assertEquals(setOf(PlanGap.OUTLINE_NOT_CLOSED), reading.gaps)
        assertEquals(20, reading.outline.cells)
        assertEquals(14, reading.outlineWithWall.cells)
    }

    @Test
    fun aDirectionWithoutWallsHasNoPositionAndABalanceOfZero() {
        val reading = readPlan(PlanSketch(block(0..3, 0..3), wallAcross(0, 0..3)))

        assertEquals(0.0, reading.wallBalance)
        assertNull(reading.offsetOfWallsFrontToBack)
        assertNotNull(reading.offsetOfWallsAlongFront)
    }

    @Test
    fun whatCannotBeDrawnIsDroppedBeforeReading() {
        val messy =
            PlanSketch(
                cells = block(0..1, 0..1) + PlanCell(-1, 0) + PlanCell(0, PlanSketch.GRID_SIZE),
                walls = wallAcross(0, 0..1) + PlanWall(7, 7, WallDirection.VERTICAL),
                cellSizeMetres = 3.0,
            )

        val clean = messy.normalized()

        assertEquals(block(0..1, 0..1), clean.cells)
        assertEquals(wallAcross(0, 0..1), clean.walls)
        assertNull(clean.cellSizeMetres)
        assertEquals(readPlan(clean), readPlan(messy))
        assertEquals(clean, clean.normalized())
    }

    @Test
    fun theFootprintIsGivenAsRunsOfSquaresRowByRow() {
        assertEquals(
            listOf(
                FootprintRun(row = 0, firstColumn = 0, length = 2),
                FootprintRun(row = 0, firstColumn = 4, length = 2),
                FootprintRun(row = 1, firstColumn = 0, length = 6),
            ),
            (PlanSketch(block(0..5, 0..1) - block(2..3, 0..0))).footprintRuns(),
        )
        assertTrue(PlanSketch().footprintRuns().isEmpty())
    }
}
