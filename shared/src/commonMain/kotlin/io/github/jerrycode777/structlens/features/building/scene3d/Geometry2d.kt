package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.abs
import kotlin.math.hypot

/*
 * Plane geometry of the model's ground plan, in world units: x runs along the front of the
 * building, z points out of the front towards the street. No Compose and no domain types, so it can
 * be tested on its own.
 *
 * A polygon is "positive" when its signed area in (x, z) is positive. Every outline and footprint
 * the mesh builder works with is positive; faces that look up are emitted in the opposite order.
 */

/** A point of the ground plan, in world units. */
internal data class P2(
    val x: Float,
    val z: Float,
) {
    operator fun plus(other: P2) = P2(x + other.x, z + other.z)

    operator fun minus(other: P2) = P2(x - other.x, z - other.z)

    operator fun times(factor: Float) = P2(x * factor, z * factor)

    val length: Float get() = hypot(x, z)

    fun normalized(): P2 = length.let { if (it == 0f) this else P2(x / it, z / it) }

    /** This direction turned a quarter turn towards positive area. */
    fun perp(): P2 = P2(-z, x)

    infix fun dot(other: P2): Float = x * other.x + z * other.z

    infix fun cross(other: P2): Float = x * other.z - z * other.x
}

/** The signed area of [polygon]; positive polygons are the convention of this package. */
internal fun signedArea(polygon: List<P2>): Float {
    var twice = 0f
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        twice += a.x * b.z - b.x * a.z
    }
    return twice / 2f
}

/** [polygon] with positive area: unchanged, or reversed. */
internal fun positive(polygon: List<P2>): List<P2> = if (signedArea(polygon) < 0f) polygon.reversed() else polygon

/** True when a positive [polygon] has no inward corner. Corners that are almost straight are allowed. */
internal fun isConvex(polygon: List<P2>): Boolean {
    if (polygon.size < 3) return false
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        val c = polygon[(index + 2) % polygon.size]
        if ((b - a) cross (c - b) < -CONVEX_SLACK) return false
    }
    return true
}

/** True when [point] is strictly inside [polygon]. */
internal fun inside(
    point: P2,
    polygon: List<P2>,
): Boolean {
    var inside = false
    for (index in polygon.indices) {
        val a = polygon[index]
        val b = polygon[(index + 1) % polygon.size]
        if ((a.z > point.z) != (b.z > point.z) && point.x < a.x + (point.z - a.z) / (b.z - a.z) * (b.x - a.x)) {
            inside = !inside
        }
    }
    return inside
}

/** [polygon] without corners that repeat the one before or lie on a straight line between their neighbours. */
internal fun simplified(polygon: List<P2>): List<P2> {
    val distinct =
        polygon.filterIndexed { index, point ->
            (point - polygon[(index + 1) % polygon.size]).length >
                SAME_POINT
        }
    if (distinct.size < 3) return distinct
    return distinct.filterIndexed { index, point ->
        val before = distinct[(index + distinct.size - 1) % distinct.size]
        val after = distinct[(index + 1) % distinct.size]
        abs((point - before).normalized() cross (after - point).normalized()) > STRAIGHT_SINE
    }
}

/**
 * A positive [polygon] grown outwards by [distance], with mitred corners. A corner so sharp that its
 * mitre would reach far is cut short. Returns [polygon] itself when it cannot be grown.
 */
internal fun grown(
    polygon: List<P2>,
    distance: Float,
): List<P2> {
    if (polygon.size < 3 || distance == 0f) return polygon
    val count = polygon.size
    val result = ArrayList<P2>(count)
    for (index in 0 until count) {
        val before = polygon[(index + count - 1) % count]
        val corner = polygon[index]
        val after = polygon[(index + 1) % count]
        val into = (corner - before).normalized()
        val out = (after - corner).normalized()
        // The outward side of a positive polygon is to the right of its direction of travel.
        val normalIn = P2(into.z, -into.x)
        val normalOut = P2(out.z, -out.x)
        val sum = normalIn + normalOut
        val scale = 1f + (normalIn dot normalOut)
        if (scale < MITRE_MIN) {
            result += corner + normalIn * distance
            result += corner + normalOut * distance
        } else {
            result += corner + sum * (distance / scale)
        }
    }
    return if (signedArea(result) > 0f) result else polygon
}

/**
 * Cuts a positive simple [polygon] into convex pieces: ears are clipped off one by one and each
 * triangle is then merged with its neighbour while the result stays convex. Each piece is a list of
 * indices into [polygon], positive like it. Empty when the polygon cannot be cut.
 */
internal fun convexPieces(polygon: List<P2>): List<List<Int>> {
    val count = polygon.size
    if (count < 3) return emptyList()
    val remaining = (0 until count).toMutableList()
    val triangles = ArrayList<List<Int>>()
    var guard = count * count
    while (remaining.size > 3 && guard-- > 0) {
        var clipped = false
        for (position in remaining.indices) {
            val before = remaining[(position + remaining.size - 1) % remaining.size]
            val ear = remaining[position]
            val after = remaining[(position + 1) % remaining.size]
            val a = polygon[before]
            val b = polygon[ear]
            val c = polygon[after]
            if ((b - a) cross (c - b) <= 0f) continue
            val blocked =
                remaining.any { other ->
                    other != before && other != ear && other != after && inTriangle(polygon[other], a, b, c)
                }
            if (blocked) continue
            triangles += listOf(before, ear, after)
            remaining.removeAt(position)
            clipped = true
            break
        }
        // A polygon that is not simple has no ear to give: what is left is dropped.
        if (!clipped) break
    }
    if (remaining.size == 3) triangles += remaining.toList()
    return mergeConvex(polygon, triangles)
}

private fun inTriangle(
    point: P2,
    a: P2,
    b: P2,
    c: P2,
): Boolean {
    val d1 = (b - a) cross (point - a)
    val d2 = (c - b) cross (point - b)
    val d3 = (a - c) cross (point - c)
    return d1 >= -TRIANGLE_SLACK && d2 >= -TRIANGLE_SLACK && d3 >= -TRIANGLE_SLACK
}

/** Joins pieces that share an edge while the joined piece is still convex, so a rectangle ends as one piece. */
private fun mergeConvex(
    polygon: List<P2>,
    pieces: List<List<Int>>,
): List<List<Int>> {
    val merged = pieces.toMutableList()
    var changed = true
    while (changed) {
        changed = false
        search@ for (first in merged.indices) {
            for (second in first + 1 until merged.size) {
                val joined = joined(merged[first], merged[second]) ?: continue
                if (!isConvex(joined.map { polygon[it] })) continue
                merged[first] = joined
                merged.removeAt(second)
                changed = true
                break@search
            }
        }
    }
    return merged
}

/** The two pieces as one, when [first] has an edge a→b and [second] the edge b→a; null otherwise. */
private fun joined(
    first: List<Int>,
    second: List<Int>,
): List<Int>? {
    for (i in first.indices) {
        val a = first[i]
        val b = first[(i + 1) % first.size]
        for (j in second.indices) {
            if (second[j] != b || second[(j + 1) % second.size] != a) continue
            val result = ArrayList<Int>(first.size + second.size - 2)
            // All of the first piece ending at a, then the second piece from after a round to before b.
            for (step in 0 until first.size) result += first[(i + 1 + step) % first.size]
            for (step in 2 until second.size) result += second[(j + step) % second.size]
            return result
        }
    }
    return null
}

private const val CONVEX_SLACK = 1e-4f
private const val SAME_POINT = 1e-4f
private const val STRAIGHT_SINE = 1e-3f
private const val MITRE_MIN = 0.3f
private const val TRIANGLE_SLACK = 1e-6f
