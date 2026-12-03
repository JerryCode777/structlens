package io.github.jerrycode777.structlens.features.plan.freehand

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

/**
 * What a hand-drawn stroke is tidied into when the owner holds still at its end: a straight line,
 * a rectangle or a closed shape. Returns null when the stroke looks like none of them, and the
 * stroke then stays as it was drawn. Nothing is tidied without that hold.
 */
fun snapped(stroke: InkStroke): InkStroke? {
    val points = stroke.points
    if (stroke.tool != InkTool.PEN || points.size < 2) return null
    val start = points.first()
    val end = points.last()
    val chord = start.distanceTo(end)
    // Measured on the stroke without its tremble, so a shaky hand does not count as a long way round.
    val length = pathLength(simplified(points, maxOf(TREMBLE, chord * TREMBLE_SHARE)))
    if (length < MIN_SNAP_LENGTH) return null

    // Never far from the straight way between its ends, and never turning back along it: a line.
    val deviation = points.maxOf { distanceToSegment(it, start, end) }
    if (chord >= MIN_SNAP_LENGTH && deviation <= chord * STRAIGHT_DEVIATION_SHARE &&
        length <= chord * STRAIGHT_DETOUR
    ) {
        return straightLine(start, end)
    }
    // Ends that come back together: a closed shape.
    if (chord <= length * CLOSED_GAP_SHARE) return rectangleOf(points) ?: closedShape(points)
    return null
}

/** The line from [start] to [end], made exactly level or upright when it is within a few degrees of it. */
fun straightLine(
    start: InkPoint,
    end: InkPoint,
): InkStroke {
    val degrees = abs(atan2(end.y - start.y, end.x - start.x) * DEGREES_PER_RADIAN)
    val fromLevel = min(degrees, STRAIGHT_ANGLE - degrees)
    val fromUpright = abs(degrees - RIGHT_ANGLE)
    val squared =
        when {
            fromLevel <= AXIS_SNAP_DEGREES -> InkPoint(end.x, start.y)
            fromUpright <= AXIS_SNAP_DEGREES -> InkPoint(start.x, end.y)
            else -> end
        }
    return InkStroke(listOf(start, squared), InkTool.LINE)
}

/** The rectangle with opposite corners [a] and [b], corners in order from the top left. */
fun rectangle(
    a: InkPoint,
    b: InkPoint,
): InkStroke {
    val left = min(a.x, b.x)
    val right = max(a.x, b.x)
    val top = min(a.y, b.y)
    val bottom = max(a.y, b.y)
    return InkStroke(
        listOf(InkPoint(left, top), InkPoint(right, top), InkPoint(right, bottom), InkPoint(left, bottom)),
        InkTool.RECT,
    )
}

/** The bounding rectangle of [points] when the stroke runs along it all the way round, else null. */
private fun rectangleOf(points: List<InkPoint>): InkStroke? {
    val left = points.minOf { it.x }
    val right = points.maxOf { it.x }
    val top = points.minOf { it.y }
    val bottom = points.maxOf { it.y }
    val side = min(right - left, bottom - top)
    if (side < MIN_RECT_SIDE) return null
    // How far each point is from the nearest side of the box, on average.
    val offBox =
        points.sumOf { point ->
            minOf(point.x - left, right - point.x, point.y - top, bottom - point.y).toDouble()
        } / points.size
    if (offBox > side * RECT_OFF_BOX_SHARE) return null
    // An L or a triangle hugs part of its box too; a rectangle comes close to all four corners.
    val corners = listOf(InkPoint(left, top), InkPoint(right, top), InkPoint(right, bottom), InkPoint(left, bottom))
    val reach = side * RECT_CORNER_SHARE
    if (corners.any { corner -> points.none { it.distanceTo(corner) <= reach } }) return null
    return rectangle(InkPoint(left, top), InkPoint(right, bottom))
}

/** The stroke with its corners kept, the wobble between them removed, and its end joined to its start. */
private fun closedShape(points: List<InkPoint>): InkStroke {
    val size = max(points.maxOf { it.x } - points.minOf { it.x }, points.maxOf { it.y } - points.minOf { it.y })
    val corners = simplified(points, size * CLOSED_SIMPLIFY_SHARE).toMutableList()
    if (corners.size > 2 && corners.last().distanceTo(corners.first()) <= size * CLOSED_JOIN_SHARE) {
        corners.removeAt(corners.lastIndex)
    }
    return InkStroke(corners + corners.first(), InkTool.PEN)
}

private const val MIN_SNAP_LENGTH = 24f
private const val TREMBLE = 8f
private const val TREMBLE_SHARE = 0.05f
private const val STRAIGHT_DETOUR = 1.1f
private const val STRAIGHT_DEVIATION_SHARE = 0.08f
private const val CLOSED_GAP_SHARE = 0.15f
private const val AXIS_SNAP_DEGREES = 7.0
private const val MIN_RECT_SIDE = 16f
private const val RECT_OFF_BOX_SHARE = 0.08f
private const val RECT_CORNER_SHARE = 0.25f
private const val CLOSED_SIMPLIFY_SHARE = 0.05f
private const val CLOSED_JOIN_SHARE = 0.15f
private const val DEGREES_PER_RADIAN = 180.0 / kotlin.math.PI
private const val STRAIGHT_ANGLE = 180.0
private const val RIGHT_ANGLE = 90.0
