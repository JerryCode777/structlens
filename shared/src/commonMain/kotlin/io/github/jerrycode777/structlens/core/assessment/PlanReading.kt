package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanWall
import io.github.jerrycode777.structlens.core.domain.WallDirection
import kotlin.math.abs

/** A length measured on the sketch: always in squares, and in metres when the square size is known. */
data class PlanLength(
    val cells: Int,
    val metres: Double?,
)

/** The overall outline of the drawn plan. */
enum class PlanShape {
    /** Nothing was drawn. */
    EMPTY,

    /** The squares do not form one piece, so the outline cannot be read as one building. */
    IN_SEVERAL_PARTS,

    /** A full rectangle: no part of its bounding box is missing. */
    RECTANGLE,

    /** A rectangle with one corner missing. */
    L_SHAPE,

    /** A rectangle with one rectangular bite out of one side. */
    U_SHAPE,

    /** A plan around an open space that touches none of its sides. */
    WITH_COURTYARD,

    /** Any other outline with corners that point inwards. */
    WITH_INWARD_CORNERS,
}

/**
 * A part of the bounding box that is not building: a missing corner, a bite out of a side or a
 * courtyard. Its size is given in squares and as a share of the bounding box in each direction of
 * the drawing. These are plain measurements; they are not compared with any building code here.
 */
data class PlanNotch(
    val columns: Int,
    val rows: Int,
    val cellCount: Int,
    /** [columns] divided by the width of the bounding box. */
    val widthShare: Double,
    /** [rows] divided by the height of the bounding box. */
    val heightShare: Double,
    /** How many sides of the bounding box it touches: 2 for a missing corner, 1 for a bite, 0 for a courtyard. */
    val sidesTouched: Int,
    val isRectangle: Boolean,
)

/** What is still missing for the sketch to be read fully. */
enum class PlanGap {
    /** The building is drawn but no wall is. */
    NO_WALLS,

    /** The squares form more than one piece. */
    NOT_ONE_PIECE,

    /** Some of the outline has no wall drawn on it: open sides, or walls not drawn yet. */
    OUTLINE_NOT_CLOSED,

    /** The size of one square is unknown, so there are no metres. */
    CELL_SIZE_UNKNOWN,
}

/**
 * Everything Kotlin reads from a [PlanSketch]. Pure geometry on a grid: counts, lengths, shares and
 * positions. It holds no judgement; [PlanSketchRule] decides what is worth a professional's look.
 *
 * "Along the front" means parallel to the side of the drawing marked as the front; "front to back"
 * is the other direction.
 */
data class PlanReading(
    val shape: PlanShape,
    val cellCount: Int,
    /** Number of separate pieces the squares form; 1 for a normal plan, 0 when empty. */
    val pieces: Int,
    /** Size of the bounding box along the front and from front to back. */
    val widthAlongFront: PlanLength,
    val depthFrontToBack: PlanLength,
    val areaSquareMetres: Double?,
    /** Corners of the outline that point inwards. A rectangle has none. */
    val inwardCorners: Int,
    /** The parts of the bounding box that are not building, largest first. */
    val notches: List<PlanNotch>,
    /** Total length of the walls that run parallel to the front. */
    val wallsAlongFront: PlanLength,
    /** Total length of the walls that run from front to back. */
    val wallsFrontToBack: PlanLength,
    /**
     * The shorter of the two wall totals divided by the longer: 1 when both directions have the
     * same length of wall, 0 when one has none. Null when no wall is drawn.
     */
    val wallBalance: Double?,
    /**
     * How far the walls parallel to the front sit from the middle of the plan, measured from front
     * to back as a share of the depth: 0 when they are balanced around the middle, 0.5 when all of
     * them are on one edge. The middle is the centre of the drawn squares, and each wall segment
     * counts the same. Null when there is no wall in that direction.
     */
    val offsetOfWallsAlongFront: Double?,
    /** The same for the walls that run front to back, measured along the front as a share of the width. */
    val offsetOfWallsFrontToBack: Double?,
    /** Length of the outline, and how much of it has a wall drawn on it. */
    val outline: PlanLength,
    val outlineWithWall: PlanLength,
    val gaps: Set<PlanGap>,
    /**
     * For each side of the building, the share of the outline facing that way that has no wall
     * drawn on it. Empty while no wall is drawn at all: nothing is then known about open sides.
     */
    val openShare: Map<PlanFacing, Double> = emptyMap(),
) {
    /** The largest part of the bounding box that is not building, or null for a rectangle. */
    val largestNotch: PlanNotch? get() = notches.firstOrNull()

    /**
     * What a later check of wall density would need from the sketch: the plan area and the length
     * of wall in each direction, in metres, or null while the square size is unknown. Nothing here
     * computes or judges a density.
     */
    val wallQuantities: PlanWallQuantities?
        get() {
            val area = areaSquareMetres ?: return null
            val along = wallsAlongFront.metres ?: return null
            val across = wallsFrontToBack.metres ?: return null
            return PlanWallQuantities(area, along, across)
        }
}

/** Plan area of the typical floor and length of wall in each direction, as drawn by the owner. */
data class PlanWallQuantities(
    val planAreaSquareMetres: Double,
    val wallMetresAlongFront: Double,
    val wallMetresFrontToBack: Double,
)

/** Reads [sketch]. Deterministic: the same sketch always gives the same reading. */
fun readPlan(sketch: PlanSketch): PlanReading {
    val plan = sketch.normalized()
    val cells = plan.cells
    val size = plan.cellSizeMetres
    val frontIsHorizontal = plan.front == PlanSide.TOP || plan.front == PlanSide.BOTTOM

    fun length(cellCount: Int) = PlanLength(cellCount, size?.let { cellCount * it })
    if (cells.isEmpty()) {
        val none = length(0)
        return PlanReading(
            PlanShape.EMPTY,
            0,
            0,
            none,
            none,
            null,
            0,
            emptyList(),
            none,
            none,
            null,
            null,
            null,
            none,
            none,
            emptySet(),
        )
    }

    val minColumn = cells.minOf { it.column }
    val minRow = cells.minOf { it.row }
    val boxColumns = cells.maxOf { it.column } - minColumn + 1
    val boxRows = cells.maxOf { it.row } - minRow + 1
    val pieces = components(cells).size
    val box =
        (minColumn until minColumn + boxColumns).flatMapTo(mutableSetOf()) { column ->
            (minRow until minRow + boxRows).map { row -> PlanCell(column, row) }
        }
    val notches =
        components(box - cells)
            .map { notch(it, minColumn, minRow, boxColumns, boxRows) }
            .sortedWith(compareByDescending<PlanNotch> { it.cellCount }.thenByDescending { it.columns })
    val inwardCorners = inwardCorners(cells)

    val horizontal = plan.walls.filter { it.direction == WallDirection.HORIZONTAL }
    val vertical = plan.walls.filter { it.direction == WallDirection.VERTICAL }
    // The middle of the building: the average position of the centres of its squares.
    val centreX = cells.sumOf { it.column + 0.5 } / cells.size
    val centreY = cells.sumOf { it.row + 0.5 } / cells.size
    val horizontalOffset =
        horizontal.takeIf { it.isNotEmpty() }?.let {
            abs(it.sumOf { w -> w.row } / it.size.toDouble() - centreY) /
                boxRows
        }
    val verticalOffset =
        vertical.takeIf { it.isNotEmpty() }?.let {
            abs(it.sumOf { w -> w.column } / it.size.toDouble() - centreX) /
                boxColumns
        }

    val outline = outlineEdges(cells)
    val walled = outline.count { it in plan.walls }
    val shorter = minOf(horizontal.size, vertical.size)
    val longer = maxOf(horizontal.size, vertical.size)
    val gaps =
        setOfNotNull(
            PlanGap.NO_WALLS.takeIf { plan.walls.isEmpty() },
            PlanGap.NOT_ONE_PIECE.takeIf { pieces > 1 },
            PlanGap.OUTLINE_NOT_CLOSED.takeIf { plan.walls.isNotEmpty() && walled < outline.size },
            PlanGap.CELL_SIZE_UNKNOWN.takeIf { size == null },
        )
    return PlanReading(
        shape = shapeOf(pieces, notches),
        cellCount = cells.size,
        pieces = pieces,
        widthAlongFront = length(if (frontIsHorizontal) boxColumns else boxRows),
        depthFrontToBack = length(if (frontIsHorizontal) boxRows else boxColumns),
        areaSquareMetres = size?.let { cells.size * it * it },
        inwardCorners = inwardCorners,
        notches = if (frontIsHorizontal) notches else notches.map { it.turned() },
        wallsAlongFront = length(if (frontIsHorizontal) horizontal.size else vertical.size),
        wallsFrontToBack = length(if (frontIsHorizontal) vertical.size else horizontal.size),
        wallBalance = if (longer == 0) null else shorter.toDouble() / longer,
        offsetOfWallsAlongFront = if (frontIsHorizontal) horizontalOffset else verticalOffset,
        offsetOfWallsFrontToBack = if (frontIsHorizontal) verticalOffset else horizontalOffset,
        outline = length(outline.size),
        outlineWithWall = length(walled),
        gaps = gaps,
        openShare = if (plan.walls.isEmpty()) emptyMap() else openShare(outline, cells, plan.walls, plan.front),
    )
}

/** The share of the outline facing each way that has no wall, with the sides named from [front]. */
private fun openShare(
    outline: List<PlanWall>,
    cells: Set<PlanCell>,
    walls: Set<PlanWall>,
    front: PlanSide,
): Map<PlanFacing, Double> =
    outline
        .groupBy { edge -> edge.sideOf(cells).facing(front) }
        .mapValues { (_, edges) -> edges.count { it !in walls }.toDouble() / edges.size }

/** The side of the drawing an edge of the outline faces: the side its building is not on. */
private fun PlanWall.sideOf(cells: Set<PlanCell>): PlanSide =
    when (direction) {
        WallDirection.HORIZONTAL -> if (PlanCell(column, row) in cells) PlanSide.TOP else PlanSide.BOTTOM
        WallDirection.VERTICAL -> if (PlanCell(column, row) in cells) PlanSide.LEFT else PlanSide.RIGHT
    }

/** A side of the drawing as a side of the building, once the drawing is turned so that [front] is the front. */
internal fun PlanSide.facing(front: PlanSide): PlanFacing {
    val sides = listOf(PlanSide.BOTTOM, PlanSide.LEFT, PlanSide.TOP, PlanSide.RIGHT)
    val facings = listOf(PlanFacing.FRONT, PlanFacing.LEFT, PlanFacing.BACK, PlanFacing.RIGHT)
    return facings[(sides.indexOf(this) - sides.indexOf(front) + sides.size) % sides.size]
}

/**
 * The building as rows of squares: for each row of the drawing, the unbroken runs of squares that
 * are inside. Meant for drawing the building's base from the sketch.
 */
fun PlanSketch.footprintRuns(): List<FootprintRun> =
    normalized()
        .cells
        .groupBy { it.row }
        .entries
        .sortedBy { it.key }
        .flatMap { (row, inRow) ->
            val columns = inRow.map { it.column }.sorted()
            val runs = mutableListOf<FootprintRun>()
            var start = columns.first()
            var previous = start
            for (column in columns.drop(1)) {
                if (column != previous + 1) {
                    runs += FootprintRun(row, start, previous - start + 1)
                    start = column
                }
                previous = column
            }
            runs + FootprintRun(row, start, previous - start + 1)
        }

/** [length] squares of building in [row], starting at [firstColumn]. */
data class FootprintRun(
    val row: Int,
    val firstColumn: Int,
    val length: Int,
)

private fun PlanNotch.turned() =
    copy(columns = rows, rows = columns, widthShare = heightShare, heightShare = widthShare)

private fun shapeOf(
    pieces: Int,
    notches: List<PlanNotch>,
): PlanShape {
    val only = notches.singleOrNull()
    return when {
        pieces > 1 -> PlanShape.IN_SEVERAL_PARTS
        notches.isEmpty() -> PlanShape.RECTANGLE
        only != null && only.sidesTouched == 0 -> PlanShape.WITH_COURTYARD
        only != null && only.isRectangle && only.sidesTouched == 2 -> PlanShape.L_SHAPE
        only != null && only.isRectangle && only.sidesTouched == 1 -> PlanShape.U_SHAPE
        else -> PlanShape.WITH_INWARD_CORNERS
    }
}

private fun notch(
    cells: Set<PlanCell>,
    minColumn: Int,
    minRow: Int,
    boxColumns: Int,
    boxRows: Int,
): PlanNotch {
    val left = cells.minOf { it.column }
    val right = cells.maxOf { it.column }
    val top = cells.minOf { it.row }
    val bottom = cells.maxOf { it.row }
    val columns = right - left + 1
    val rows = bottom - top + 1
    val sides =
        listOf(left == minColumn, right == minColumn + boxColumns - 1, top == minRow, bottom == minRow + boxRows - 1)
    return PlanNotch(
        columns = columns,
        rows = rows,
        cellCount = cells.size,
        widthShare = columns.toDouble() / boxColumns,
        heightShare = rows.toDouble() / boxRows,
        sidesTouched = sides.count { it },
        isRectangle = cells.size == columns * rows,
    )
}

/** Groups of squares joined side by side; squares that only touch at a corner are separate. */
private fun components(cells: Set<PlanCell>): List<Set<PlanCell>> {
    val remaining = cells.toMutableSet()
    val groups = mutableListOf<Set<PlanCell>>()
    while (remaining.isNotEmpty()) {
        val group = mutableSetOf<PlanCell>()
        val queue = ArrayDeque(listOf(remaining.first()))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            if (!remaining.remove(cell)) continue
            group += cell
            queue +=
                listOf(
                    PlanCell(cell.column - 1, cell.row),
                    PlanCell(cell.column + 1, cell.row),
                    PlanCell(cell.column, cell.row - 1),
                    PlanCell(cell.column, cell.row + 1),
                ).filter { it in remaining }
        }
        groups += group
    }
    return groups
}

/** Grid points where exactly three of the four squares around them are building. */
private fun inwardCorners(cells: Set<PlanCell>): Int {
    val points = cells.flatMapTo(mutableSetOf()) { listOf(it, PlanCell(it.column + 1, it.row + 1)) }
    return points.count { point ->
        val around =
            listOf(
                PlanCell(point.column - 1, point.row - 1),
                PlanCell(point.column, point.row - 1),
                PlanCell(point.column - 1, point.row),
                PlanCell(point.column, point.row),
            )
        around.count { it in cells } == INWARD_CORNER_SQUARES
    }
}

private const val INWARD_CORNER_SQUARES = 3

/** The edges that have building on exactly one side. */
private fun outlineEdges(cells: Set<PlanCell>): List<PlanWall> =
    cells
        .flatMap { cell ->
            listOf(
                PlanWall(cell.column, cell.row, WallDirection.HORIZONTAL),
                PlanWall(cell.column, cell.row + 1, WallDirection.HORIZONTAL),
                PlanWall(cell.column, cell.row, WallDirection.VERTICAL),
                PlanWall(cell.column + 1, cell.row, WallDirection.VERTICAL),
            )
        }.distinct()
        .filter { edge -> edge.neighbours.count { it in cells } == 1 }
