package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The pure parts of freehand drawing: smoothing, tidying on hold, erasing, history and the view. */
class InkTest {
    private fun p(
        x: Number,
        y: Number,
    ) = InkPoint(x.toFloat(), y.toFloat())

    /** Draws through [points], one every [stepMillis], and returns the builder. */
    private fun drawn(
        points: List<InkPoint>,
        stepMillis: Long = 8,
    ): StrokeBuilder {
        val builder = StrokeBuilder(points.first(), 0)
        points.drop(1).forEachIndexed { index, point -> builder.add(point, (index + 1) * stepMillis) }
        return builder
    }

    /** A hand that means to go straight from [from] to [to] but trembles by [tremble] to either side. */
    private fun shaky(
        from: InkPoint,
        to: InkPoint,
        tremble: Float,
        steps: Int = 60,
    ): List<InkPoint> =
        (0..steps).map { step ->
            val along = step / steps.toFloat()
            val wobble = sin(step * 1.7f) * tremble
            val dx = to.x - from.x
            val dy = to.y - from.y
            val length = from.distanceTo(to)
            p(from.x + dx * along - dy / length * wobble, from.y + dy * along + dx / length * wobble)
        }

    // region smoothing

    @Test
    fun aSlowTremblingHandGivesAStraighterLineThanItDrew() {
        val raw = shaky(p(0, 0), p(300, 0), tremble = 3f, steps = 150)

        // Slow: three canvas units every 30 ms.
        val stroke = drawn(raw, stepMillis = 30).finish()

        val rawWobble = raw.maxOf { abs(it.y) }
        val smoothWobble =
            stroke.points
                .drop(1)
                .dropLast(1)
                .maxOf { abs(it.y) }
        assertTrue(smoothWobble < rawWobble * 0.75f, "Raw $rawWobble, smoothed $smoothWobble")
        assertEquals(p(0, 0), stroke.points.first())
        assertEquals(raw.last(), stroke.points.last(), "The stroke ends exactly where the hand stopped")
    }

    @Test
    fun aFastHandIsFollowedClosely() {
        // A quick corner: fast along x, then fast along y.
        val raw = (0..20).map { p(it * 15, 0) } + (1..20).map { p(300, it * 15) }

        val stroke = drawn(raw, stepMillis = 8).finish()

        val corner = stroke.points.minOf { it.distanceTo(p(300, 0)) }
        assertTrue(corner < 6f, "The corner was rounded off by $corner")
    }

    @Test
    fun aStrokeIsStoredAsFarFewerPointsThanTheHandProduced() {
        val raw = (0..400).map { p(it, 0) } + (1..400).map { p(400, it) }

        val stroke = drawn(raw).finish()

        assertTrue(stroke.points.size <= 6, "${stroke.points.size} points for two straight runs")
        assertTrue(pathLength(stroke.points) > 780f)
    }

    @Test
    fun simplifyingKeepsCornersAndEndsAndDropsWhatLiesOnTheWay() {
        val line = (0..10).map { p(it * 10, 0) }
        assertEquals(listOf(p(0, 0), p(100, 0)), simplified(line, 0.5f))

        val corner = listOf(p(0, 0), p(50, 0.2f), p(100, 0), p(100, 50), p(100, 100))
        assertEquals(listOf(p(0, 0), p(100, 0), p(100, 100)), simplified(corner, 0.5f))
        assertEquals(listOf(p(1, 1)), simplified(listOf(p(1, 1)), 1f))
    }

    @Test
    fun holdingStillAtTheEndIsToldApartFromJustStopping() {
        val builder = drawn((0..30).map { p(it * 5, 0) }, stepMillis = 10)
        assertFalse(builder.isHeld(nowMillis = 310), "The hand has only just arrived")

        // The finger stays, trembling within a fingertip, for half a second.
        builder.add(p(151, 1), 500)
        builder.add(p(149, -1), 700)

        assertTrue(builder.isHeld(nowMillis = 800))
        assertFalse(StrokeBuilder(p(0, 0), 0).isHeld(5_000), "A tap that never moved is not a held stroke")
    }

    // endregion

    // region tidying on hold

    @Test
    fun aRoughlyStraightStrokeBecomesALineBetweenItsEnds() {
        val stroke = InkStroke(shaky(p(10, 20), p(310, 140), tremble = 6f))

        val line = assertNotNull(snapped(stroke))

        assertEquals(InkTool.LINE, line.tool)
        assertEquals(stroke.points.first(), line.points.first())
        assertEquals(2, line.points.size)
    }

    @Test
    fun aLineThatIsNearlyLevelOrUprightIsMadeExactlySo() {
        assertEquals(listOf(p(0, 50), p(300, 50)), straightLine(p(0, 50), p(300, 62)).points)
        assertEquals(listOf(p(80, 0), p(80, 300)), straightLine(p(80, 0), p(98, 300)).points)
        // Right to left and bottom to top are level and upright too.
        assertEquals(listOf(p(300, 50), p(0, 50)), straightLine(p(300, 50), p(0, 40)).points)
        // A clear diagonal stays a diagonal.
        assertEquals(listOf(p(0, 0), p(300, 120)), straightLine(p(0, 0), p(300, 120)).points)
    }

    @Test
    fun aRoughBoxBecomesARectangleAndARoughLBecomesAClosedShapeWithItsCorners() {
        val box =
            shaky(p(0, 0), p(200, 0), 4f, 30) + shaky(p(200, 0), p(200, 120), 4f, 20) +
                shaky(p(200, 120), p(0, 120), 4f, 30) + shaky(p(0, 120), p(4, 6), 4f, 20)
        val rectangle = assertNotNull(snapped(InkStroke(box)))
        assertEquals(InkTool.RECT, rectangle.tool)
        assertEquals(4, rectangle.points.size)
        assertTrue(rectangle.isClosed)
        assertTrue(abs(rectangle.points[2].x - 200f) < 8f && abs(rectangle.points[2].y - 120f) < 8f)

        val corners = listOf(p(0, 0), p(300, 0), p(300, 120), p(160, 120), p(160, 260), p(0, 260), p(3, 5))
        val lShape = corners.zipWithNext().flatMap { (a, b) -> shaky(a, b, 3f, 25) }
        val closed = assertNotNull(snapped(InkStroke(lShape)))
        assertEquals(InkTool.PEN, closed.tool)
        assertTrue(closed.isClosed)
        assertEquals(7, closed.points.size, "Six corners and the return to the first: ${closed.points}")
        // The inward corner of the L survived the tidying.
        assertTrue(closed.points.any { it.distanceTo(p(160, 120)) < 12f })
    }

    @Test
    fun aStrokeThatIsNeitherStraightNorClosedIsLeftAsItWasDrawn() {
        val wave = (0..60).map { p(it * 5, sin(it / 6f) * 60) }
        assertNull(snapped(InkStroke(wave)))
        val hook = (0..20).map { p(it * 10, 0) } + (1..10).map { p(200, it * 10) }
        assertNull(snapped(InkStroke(hook)))
        assertNull(snapped(InkStroke(listOf(p(0, 0), p(5, 0)))), "Too short to mean anything")
        assertNull(snapped(straightLine(p(0, 0), p(100, 0))), "Only a pen stroke is tidied")
    }

    @Test
    fun theRectangleToolGivesFourCornersWhicheverWayItIsDragged() {
        val expected = listOf(p(10, 20), p(110, 20), p(110, 80), p(10, 80))

        assertEquals(expected, rectangle(p(10, 20), p(110, 80)).points)
        assertEquals(expected, rectangle(p(110, 80), p(10, 20)).points)
        assertEquals(expected + expected.first(), rectangle(p(110, 20), p(10, 80)).outline)
    }

    // endregion

    // region eraser and history

    private val wall = straightLine(p(0, 0), p(200, 0))
    private val room = rectangle(p(50, 50), p(150, 150))
    private val drawing = InkDrawing(listOf(wall, room), listOf(InkLabel("kitchen", p(100, 100))), front = p(100, 300))

    @Test
    fun theEraserRemovesWholeStrokesItTouchesAndNothingElse() {
        assertEquals(drawing.copy(strokes = listOf(room)), erased(drawing, p(120, 6), radius = 10f))
        // The closing side of the rectangle counts, although it is not stored as a point pair.
        assertEquals(drawing.copy(strokes = listOf(wall)), erased(drawing, p(50, 100), radius = 10f))
        assertEquals(drawing.copy(labels = emptyList()), erased(drawing, p(104, 96), radius = 10f))
        assertEquals(drawing.copy(front = null), erased(drawing, p(100, 310), radius = 10f))
        assertEquals(drawing, erased(drawing, p(400, 400), radius = 10f))
        // Inside the room, away from its sides and its label, nothing is touched.
        assertEquals(drawing, erased(drawing, p(75, 75), radius = 10f))
    }

    @Test
    fun undoAndRedoWalkBackAndForwardOneActionAtATime() {
        val history = InkHistory()
        val empty = InkDrawing()
        val one = InkDrawing(listOf(wall))
        val two = InkDrawing(listOf(wall, room))
        assertFalse(history.canUndo)
        assertNull(history.undo(empty))

        history.record(empty)
        history.record(one)

        assertEquals(one, history.undo(two))
        assertEquals(empty, history.undo(one))
        assertFalse(history.canUndo)
        assertEquals(one, history.redo(empty))
        assertEquals(two, history.redo(one))
        assertFalse(history.canRedo)
    }

    @Test
    fun aNewActionAfterGoingBackDropsWhatWasAheadAndOldStepsAreForgotten() {
        val history = InkHistory(limit = 3)
        val states = (0..5).map { count -> InkDrawing(List(count) { wall }) }
        history.record(states[0])
        history.record(states[1])
        assertEquals(states[1], history.undo(states[2]))

        history.record(states[1])
        assertFalse(history.canRedo, "Drawing something new forgets the undone stroke")

        history.record(states[3])
        history.record(states[4])
        // Only the last three steps are kept.
        assertEquals(states[4], history.undo(states[5]))
        assertEquals(states[3], history.undo(states[4]))
        assertEquals(states[1], history.undo(states[3]))
        assertFalse(history.canUndo)
    }

    // endregion

    // region view

    @Test
    fun zoomingKeepsThePointUnderTheFingersAndPanningMovesEverythingAlike() {
        val view = CanvasView().pannedBy(40f, -30f)
        val place = p(120, 80)
        val on = view.toScreen(place)

        val zoomed = view.zoomedBy(2.5f, on.x, on.y)

        assertEquals(on.x, zoomed.toScreen(place).x, 0.01f)
        assertEquals(on.y, zoomed.toScreen(place).y, 0.01f)
        val back = zoomed.toCanvas(on.x, on.y)
        assertEquals(place.x, back.x, 0.01f)
        assertEquals(place.y, back.y, 0.01f)
        assertEquals(CanvasView.MAX_ZOOM, view.zoomedBy(100f, 0f, 0f).scale)
        assertEquals(CanvasView.MIN_ZOOM, view.zoomedBy(0.001f, 0f, 0f).scale)
        // On a dense screen the natural size is that many pixels per unit, and the limits follow it.
        assertEquals(CanvasView.MAX_ZOOM * 3f, CanvasView(scale = 3f).zoomedBy(100f, 0f, 0f, unit = 3f).scale)
        // No edges: the canvas can be moved as far as wanted.
        assertEquals(-99_960f, view.pannedBy(-100_000f, 0f).offsetX)
    }

    @Test
    fun fittingShowsTheWholeDrawingCentredWithoutBlowingUpATinyOne() {
        val bounds = assertNotNull(drawing.bounds())
        assertEquals(InkBounds(0f, 0f, 200f, 300f), bounds)

        val view = CanvasView.fitting(bounds, width = 800f, height = 600f, margin = 40f)

        val topLeft = view.toScreen(p(bounds.left, bounds.top))
        val bottomRight = view.toScreen(p(bounds.right, bounds.bottom))
        assertTrue(topLeft.x >= 40f && topLeft.y >= 40f && bottomRight.x <= 760f && bottomRight.y <= 560f)
        assertEquals(400f, (topLeft.x + bottomRight.x) / 2, 0.01f)

        val dot = InkBounds(0f, 0f, 2f, 2f)
        assertEquals(2f, CanvasView.fitting(dot, 800f, 600f, 40f).scale)
        assertNull(InkDrawing().bounds())
        assertTrue(InkDrawing().isEmpty)
    }

    @Test
    fun aLabelIsOneShortLine() {
        assertEquals("street side", InkLabel.textOf("  street\n side "))
        assertNull(InkLabel.textOf("   "))
        assertEquals(InkLabel.MAX_LENGTH, assertNotNull(InkLabel.textOf("x".repeat(90))).length)
    }

    // endregion

    // region Picking up, moving, copying

    private val twoLinesAndAWord =
        InkDrawing(
            strokes =
                listOf(
                    straightLine(InkPoint(0f, 0f), InkPoint(100f, 0f)),
                    straightLine(InkPoint(50f, -50f), InkPoint(50f, 50f)),
                ),
            labels = listOf(InkLabel("kitchen", InkPoint(200f, 200f))),
        )

    @Test
    fun aTapPicksUpTheStrokeOnTopAndAWordBeforeAStroke() {
        // Where the two lines cross, the one drawn last is on top.
        assertEquals(InkTarget.Stroke(1), twoLinesAndAWord.targetAt(InkPoint(50f, 2f), 10f))
        assertEquals(InkTarget.Stroke(0), twoLinesAndAWord.targetAt(InkPoint(10f, 3f), 10f))
        assertEquals(InkTarget.Word(0), twoLinesAndAWord.targetAt(InkPoint(205f, 198f), 10f))
        assertNull(twoLinesAndAWord.targetAt(InkPoint(300f, -300f), 10f))
    }

    @Test
    fun movingCopyingAndRemovingTouchOnlyTheirTarget() {
        val by = InkPoint(10f, 20f)

        val moved = twoLinesAndAWord.moved(InkTarget.Stroke(0), by)
        assertEquals(listOf(InkPoint(10f, 20f), InkPoint(110f, 20f)), moved.strokes[0].points)
        assertEquals(twoLinesAndAWord.strokes[1], moved.strokes[1])
        assertEquals(InkPoint(210f, 220f), twoLinesAndAWord.moved(InkTarget.Word(0), by).labels[0].at)

        val (copied, copy) = assertNotNull(twoLinesAndAWord.duplicated(InkTarget.Stroke(1), by))
        assertEquals(InkTarget.Stroke(2), copy)
        assertEquals(twoLinesAndAWord.strokes, copied.strokes.take(2))
        assertEquals(twoLinesAndAWord.strokes[1].points.map { it + by }, copied.strokes[2].points)

        assertEquals(listOf(twoLinesAndAWord.strokes[1]), twoLinesAndAWord.without(InkTarget.Stroke(0)).strokes)
        assertTrue(twoLinesAndAWord.without(InkTarget.Word(0)).labels.isEmpty())

        // A target that is no longer there changes nothing.
        assertEquals(twoLinesAndAWord, twoLinesAndAWord.moved(InkTarget.Stroke(9), by))
        assertNull(twoLinesAndAWord.duplicated(InkTarget.Word(4), by))
    }

    @Test
    fun stampsAndMeasureLinesArePickedUpMovedAndErasedLikeInk() {
        val drawing =
            InkDrawing(
                strokes = listOf(straightLine(InkPoint(0f, 0f), InkPoint(100f, 0f))),
                symbols = listOf(InkSymbol(PlanSymbolKind.DOOR, InkPoint(50f, 0f))),
                measures = listOf(InkMeasure(InkPoint(0f, 40f), InkPoint(100f, 40f), 4.5)),
            )
        val by = InkPoint(5f, 5f)

        // A stamp sitting on a wall is picked up before the wall under it.
        assertEquals(InkTarget.Symbol(0), drawing.targetAt(InkPoint(52f, 1f), 10f))
        assertEquals(InkTarget.Measure(0), drawing.targetAt(InkPoint(30f, 42f), 10f))
        assertEquals(InkPoint(55f, 5f), drawing.moved(InkTarget.Symbol(0), by).symbols[0].at)
        val movedLine = drawing.moved(InkTarget.Measure(0), by).measures[0]
        assertEquals(InkMeasure(InkPoint(5f, 45f), InkPoint(105f, 45f), 4.5), movedLine)
        assertEquals(2, assertNotNull(drawing.duplicated(InkTarget.Measure(0), by)).first.measures.size)
        assertTrue(drawing.without(InkTarget.Symbol(0)).symbols.isEmpty())

        val erased = erased(drawing, InkPoint(50f, 40f), 6f)
        assertTrue(erased.measures.isEmpty())
        assertEquals(1, erased.symbols.size)

        // Either alone is a drawing: it is not an empty page, and it is inside the bounds.
        assertFalse(InkDrawing(symbols = drawing.symbols).isEmpty)
        assertEquals(40f, assertNotNull(drawing.bounds()).bottom)
    }

    @Test
    fun aLengthIsWrittenWithoutNeedlessDecimals() {
        assertEquals("4", metresText(4.0))
        assertEquals("4.5", metresText(4.5))
        assertEquals("4.25", metresText(4.25))
        assertEquals("12.05", metresText(12.049))
    }

    @Test
    fun theExampleOfTheEmptyBoardIsDrawnLineByLine() {
        assertTrue(ghostDrawnSoFar(0f).isEmpty())
        assertEquals(GHOST_LINES, ghostDrawnSoFar(1f))
        // Part of the way, the lines under way stop short and the later ones have not begun.
        val half = ghostDrawnSoFar(0.5f)
        assertEquals(1, half.size)
        assertTrue(pathLength(half.single()) < pathLength(GHOST_LINES.first()))
    }

    @Test
    fun theWheelZoomsByTheSizeOfItsTurnAndNotAtAllSideways() {
        // Away from the hand is in, towards it is out, and the two undo each other.
        val notchIn = assertNotNull(wheelZoomFactor(-1f))
        val notchOut = assertNotNull(wheelZoomFactor(1f))
        assertTrue(notchIn > 1f)
        assertEquals(1f, notchIn * notchOut, 0.001f)
        // The small slides of a trackpad add up to what one notch does, and no more.
        val slide = assertNotNull(wheelZoomFactor(-0.1f))
        assertEquals(notchIn, slide.pow(10), 0.001f)
        // However fast the wheel is spun, one event does not cross the whole range.
        assertEquals(assertNotNull(wheelZoomFactor(-3f)), assertNotNull(wheelZoomFactor(-80f)), 0.001f)
        // Two fingers moved only sideways send no vertical part: that is not a zoom.
        assertNull(wheelZoomFactor(0f))
    }

    @Test
    fun theMagnificationIsToldInPercentOfTheNaturalSize() {
        assertEquals(100, CanvasView().zoomPercent())
        assertEquals(100, CanvasView(scale = 3f).zoomPercent(unit = 3f))
        assertEquals(250, CanvasView(scale = 2.5f).zoomPercent())
        assertEquals(25, CanvasView().zoomedBy(0.001f, 0f, 0f).zoomPercent())
    }

    // endregion
}
