package io.github.jerrycode777.structlens.features.plan

import io.github.jerrycode777.structlens.core.assessment.PlanSketches.block
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallAcross
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallDown
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How a finger stroke is read, in grid units so the numbers are easy to follow. */
class GridStrokeTest {
    private val geometry = PlanGridGeometry(side = 1000f)
    private val building = PlanSketch(block(0..5, 0..3))

    /** A point given in squares from the top-left corner of the grid. */
    private fun at(
        column: Float,
        row: Float,
    ): Pair<Float, Float> = geometry.margin + column * geometry.cell to geometry.margin + row * geometry.cell

    private fun stroke(
        tool: PlanTool,
        start: PlanSketch,
        vararg points: Pair<Float, Float>,
        in_: PlanGridGeometry = geometry,
    ): PlanSketch {
        val stroke = GridStroke(in_, tool, start)
        stroke.down(points.first().first, points.first().second)
        points.drop(1).forEach { (x, y) -> stroke.move(x, y) }
        stroke.up()
        return stroke.sketch
    }

    private fun walls(
        start: PlanSketch,
        vararg points: Pair<Float, Float>,
    ) = stroke(PlanTool.WALLS, start, *points).walls

    // region walls

    @Test
    fun aDragThatWandersAroundALineStaysOnThatLine() {
        // Aimed at the line under row 3 (grid line 4), up to 0.4 of a square off it.
        val drawn = walls(building, at(0.3f, 3.7f), at(2f, 4.35f), at(4f, 3.6f), at(5.7f, 4.2f))

        assertEquals(wallAcross(4, 0..5), drawn)
    }

    @Test
    fun theLineIsTheNearestOneToWhereTheFingerWentDown() {
        assertEquals(wallAcross(2, 1..3), walls(building, at(1.5f, 2.45f), at(3.5f, 2.9f)))
        assertEquals(wallAcross(3, 1..3), walls(building, at(1.5f, 2.55f), at(3.5f, 2.1f)))
        assertEquals(wallDown(2, 0..2), walls(building, at(2.4f, 0.5f), at(1.8f, 2.5f)))
    }

    @Test
    fun draggingBackShortensTheWall() {
        val stroke = GridStroke(geometry, PlanTool.WALLS, building)
        val (x, y) = at(0.5f, 0f)
        stroke.down(x, y)
        at(5.5f, 0.1f).let { (mx, my) -> stroke.move(mx, my) }
        assertEquals(wallAcross(0, 0..5), stroke.sketch.walls)

        at(2.5f, -0.2f).let { (mx, my) -> stroke.move(mx, my) }
        stroke.up()

        assertEquals(wallAcross(0, 0..2), stroke.sketch.walls)
    }

    @Test
    fun aTapSetsOneSquareOfWallOnTheNearestEdgeAndASecondTapTakesItAway() {
        val once = stroke(PlanTool.WALLS, building, at(2.5f, 0.2f))
        assertEquals(setOf(PlanWall(2, 0, WallDirection.HORIZONTAL)), once.walls)

        // A finger that trembles a little is still a tap.
        val trembling = stroke(PlanTool.WALLS, building, at(0.15f, 1.5f), at(0.2f, 1.6f), at(0.1f, 1.45f))
        assertEquals(setOf(PlanWall(0, 1, WallDirection.VERTICAL)), trembling.walls)

        assertTrue(stroke(PlanTool.WALLS, once, at(2.4f, -0.1f)).walls.isEmpty())
    }

    @Test
    fun aDragThatStartsOnAWallErasesAlongTheLine() {
        val walled = building.copy(walls = wallAcross(0, 0..5))

        assertEquals(wallAcross(0, 4..5), walls(walled, at(0.5f, 0.1f), at(3.5f, -0.3f)))
        // Starting where there is no wall draws, even if the drag then passes over existing wall.
        val partly = building.copy(walls = wallAcross(0, 3..5))
        assertEquals(wallAcross(0, 0..5), walls(partly, at(0.5f, 0f), at(4.5f, 0f)))
    }

    @Test
    fun wallsAreOnlyDrawnWhereTheLineTouchesTheBuilding() {
        // The building is 6 squares wide; the drag runs on to the tenth square.
        assertEquals(wallAcross(4, 0..5), walls(building, at(0.5f, 4f), at(9.5f, 4f)))
        // A line two squares below the building touches nothing.
        assertTrue(walls(building, at(0.5f, 6f), at(5.5f, 6f)).isEmpty())
        assertTrue(walls(building, at(8.5f, 8.2f)).isEmpty())
    }

    // endregion

    // region squares

    @Test
    fun aFastDragFillsTheSquaresBetweenTwoPoints() {
        val drawn = stroke(PlanTool.ROOMS, PlanSketch(), at(0.5f, 0.5f), at(7.5f, 0.5f))

        assertEquals(block(0..7, 0..0), drawn.cells)
    }

    @Test
    fun aStrokeThatStartsOnAFilledSquareErasesAndTakesOrphanWallsWithIt() {
        val walled = PlanSketch(block(0..3, 0..0), wallAcross(0, 0..3))

        val erased = stroke(PlanTool.ROOMS, walled, at(2.5f, 0.5f), at(3.5f, 0.5f), at(5.5f, 0.5f))

        assertEquals(block(0..1, 0..0), erased.cells)
        assertEquals(wallAcross(0, 0..1), erased.walls)
    }

    @Test
    fun aStrokeOutsideTheGridChangesNothing() {
        assertEquals(building, stroke(PlanTool.ROOMS, building, -5f to -5f))
        assertEquals(building, stroke(PlanTool.WALLS, building, -500f to 200f, -500f to 800f))
    }

    // endregion

    @Test
    fun inAZoomedViewTheSameGesturesWorkOnTheSquaresShown() {
        val zoomed = PlanGridGeometry(side = 1000f, window = GridWindow(6, 6, GridWindow.ZOOMED_SIZE))
        val corner = PlanSketch(block(8..11, 8..11))
        val (startX, startY) = zoomed.centreOf(PlanCell(8, 8))
        val (endX, endY) = zoomed.centreOf(PlanCell(11, 8))

        // Along the top edge of the block, half a square below it.
        val drawn = stroke(PlanTool.WALLS, corner, startX to startY - zoomed.cell * 0.1f, endX to endY, in_ = zoomed)

        assertEquals(wallAcross(8, 8..11), drawn.walls)
    }
}
