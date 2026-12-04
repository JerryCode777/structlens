package io.github.jerrycode777.structlens.core.domain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * Plane geometry for plans, on normalised points: the longer side of the drawing runs from 0 to 1. Everything here is exact
 * arithmetic on doubles with one small tolerance, so a point that a model or a finger put a hair
 * outside a line is still on it.
 */

/** How far a point may be from a line and still count as on it, in normalised units. */
internal const val PLAN_TOLERANCE = 0.02

internal fun distance(
    a: PlanPoint,
    b: PlanPoint,
): Double = hypot(b.x - a.x, b.y - a.y)

/** Twice the signed area of the triangle a, b, c: positive when c is to the left of a→b with y upwards. */
internal fun cross(
    a: PlanPoint,
    b: PlanPoint,
    c: PlanPoint,
): Double = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

/** The signed area of a polygon given by its corners in order. */
internal fun signedArea(polygon: List<PlanPoint>): Double {
    var twice = 0.0
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        twice += a.x * b.y - b.x * a.y
    }
    return twice / 2
}

/** The distance from [point] to the segment [a]–[b]. */
internal fun distanceToSegment(
    point: PlanPoint,
    a: PlanPoint,
    b: PlanPoint,
): Double {
    val lengthSquared = (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)
    if (lengthSquared == 0.0) return distance(point, a)
    val along = (((point.x - a.x) * (b.x - a.x) + (point.y - a.y) * (b.y - a.y)) / lengthSquared).coerceIn(0.0, 1.0)
    return distance(point, PlanPoint(a.x + along * (b.x - a.x), a.y + along * (b.y - a.y)))
}

/** True when the segments a–b and c–d cross at a point inside both of them. Touching ends do not count. */
internal fun segmentsCross(
    a: PlanPoint,
    b: PlanPoint,
    c: PlanPoint,
    d: PlanPoint,
): Boolean {
    val d1 = cross(c, d, a)
    val d2 = cross(c, d, b)
    val d3 = cross(a, b, c)
    val d4 = cross(a, b, d)
    return d1 * d2 < 0 && d3 * d4 < 0
}

/** True when [point] is inside [polygon] or within [tolerance] of one of its sides. */
internal fun insideOrOn(
    point: PlanPoint,
    polygon: List<PlanPoint>,
    tolerance: Double = PLAN_TOLERANCE,
): Boolean {
    var inside = false
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        if (distanceToSegment(point, a, b) <= tolerance) return true
        if ((a.y > point.y) != (b.y > point.y)) {
            val xAtY = a.x + (point.y - a.y) / (b.y - a.y) * (b.x - a.x)
            if (point.x < xAtY) inside = !inside
        }
    }
    return inside
}

/** True when no two sides of [polygon] cross and no two of its corners are the same place. */
internal fun isSimple(polygon: List<PlanPoint>): Boolean {
    val count = polygon.size
    for (first in 0 until count) {
        for (second in first + 1 until count) {
            if (distance(polygon[first], polygon[second]) < SAME_PLACE) return false
            val adjacent = second == first + 1 || (first == 0 && second == count - 1)
            if (adjacent) continue
            val a = polygon[first]
            val b = polygon[(first + 1) % count]
            val c = polygon[second]
            val d = polygon[(second + 1) % count]
            if (segmentsCross(a, b, c, d)) return false
        }
    }
    return true
}

private fun PlanPoint.isNormalised(): Boolean =
    x.isFinite() && y.isFinite() && min(x, y) >= -RANGE_SLACK && max(x, y) <= 1 + RANGE_SLACK

/** Every reason [proposal] is not a valid plan; empty when it is one. */
internal fun planFailuresOf(proposal: PlanProposal): List<PlanFailure> {
    val failures = mutableListOf<PlanFailure>()

    fun fail(
        kind: PlanFailureKind,
        index: Int? = null,
    ) {
        failures += PlanFailure(kind, index)
    }
    with(proposal) {
        val hasContent =
            outline.isNotEmpty() || walls.isNotEmpty() || openings.isNotEmpty() || columns.isNotEmpty() ||
                stairs.isNotEmpty() || beams.isNotEmpty()
        if (unreadable) {
            if (hasContent || storey != null) fail(PlanFailureKind.UNREADABLE_WITH_CONTENT)
            return failures
        }
        if (outline.size > PlanProposal.MAX_OUTLINE_POINTS || walls.size > PlanProposal.MAX_WALLS ||
            openings.size > PlanProposal.MAX_OPENINGS || columns.size > PlanProposal.MAX_COLUMNS ||
            stairs.size > PlanProposal.MAX_STAIRS || beams.size > PlanProposal.MAX_BEAMS
        ) {
            // Nothing else is looked at: checking an oversized proposal is work a refusal does not need.
            fail(PlanFailureKind.TOO_MANY_ITEMS)
            return failures
        }
        val points =
            outline + walls.flatMap { listOf(it.a, it.b) } + columns + stairs + beams.flatMap { listOf(it.a, it.b) }
        if (points.any { !it.isNormalised() }) {
            fail(PlanFailureKind.POINT_OUT_OF_RANGE)
            return failures
        }
        val closed = outline.size >= MIN_CORNERS && abs(signedArea(outline)) >= MIN_AREA
        if (!closed) fail(PlanFailureKind.OUTLINE_NOT_CLOSED)
        val simple = closed && isSimple(outline)
        if (closed && !simple) fail(PlanFailureKind.OUTLINE_CROSSES_ITSELF)
        walls.forEachIndexed { index, wall ->
            if (distance(wall.a, wall.b) < SAME_PLACE) {
                fail(PlanFailureKind.WALL_WITHOUT_LENGTH, index)
            } else if (simple && !liesWithin(wall.a, wall.b, outline)) {
                fail(PlanFailureKind.WALL_OUTSIDE_OUTLINE, index)
            }
        }
        beams.forEachIndexed { index, beam ->
            if (distance(beam.a, beam.b) < SAME_PLACE) {
                fail(PlanFailureKind.BEAM_WITHOUT_LENGTH, index)
            } else if (simple && !liesWithin(beam.a, beam.b, outline)) {
                fail(PlanFailureKind.BEAM_OUTSIDE_OUTLINE, index)
            }
        }
        if (simple) {
            columns.forEachIndexed { index, column ->
                if (!insideOrOn(column, outline)) fail(PlanFailureKind.COLUMN_OUTSIDE_OUTLINE, index)
            }
            stairs.forEachIndexed { index, flight ->
                if (!insideOrOn(flight, outline)) fail(PlanFailureKind.STAIRS_OUTSIDE_OUTLINE, index)
            }
        }
        openings.forEachIndexed { index, opening ->
            if (opening.wallIndex !in walls.indices) {
                fail(PlanFailureKind.OPENING_WITHOUT_WALL, index)
            } else if (!(opening.from.isFinite() && opening.to.isFinite()) ||
                opening.from < 0.0 || opening.to > 1.0 || opening.from >= opening.to
            ) {
                fail(PlanFailureKind.OPENING_OUT_OF_ITS_WALL, index)
            }
        }
        if (storey != null && storey !in BuildingProfile.STOREYS_RANGE) fail(PlanFailureKind.STOREY_OUT_OF_RANGE)
    }
    return failures
}

/** True when the stretch from [a] to [b] stays inside [outline] or on it: its ends and the points between them, sampled. */
private fun liesWithin(
    a: PlanPoint,
    b: PlanPoint,
    outline: List<PlanPoint>,
): Boolean =
    (0..WALL_SAMPLES).all { step ->
        val along = step / WALL_SAMPLES.toDouble()
        insideOrOn(PlanPoint(a.x + along * (b.x - a.x), a.y + along * (b.y - a.y)), outline)
    }

private const val MIN_CORNERS = 3

/** The smallest share of the bounding box an outline may enclose and still be an outline rather than a line. */
private const val MIN_AREA = 0.01

/** Two points closer than this are the same place. */
private const val SAME_PLACE = 1e-6

/** How far outside 0..1 a coordinate may be, for rounding. */
private const val RANGE_SLACK = 1e-9
private const val WALL_SAMPLES = 8
