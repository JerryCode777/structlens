package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The pairs of lines drawn close together and side by side in a sketch, each given as the line that
 * runs between the two. [strokes] are the strokes in the drawing's normalised box, already thinned
 * to the points that carry their shape.
 *
 * Owners draw a wall with its thickness, a beam between two columns, and a wall with a beam on top
 * all in this way, so what a pair is cannot be told from the drawing. This only finds them, so that
 * a model reading the drawing knows they are there and asks. It is simple geometry and a hint: it
 * can miss a pair drawn with a shaky hand and it can find one where two rooms happen to have walls
 * close together. Nothing is decided from it.
 */
internal fun doubleLinesOf(strokes: List<List<PlanPoint>>): List<PlanSegment> {
    val stretches =
        strokes
            .flatMap { points -> points.zipWithNext() }
            .filter { (a, b) -> hypot(b.x - a.x, b.y - a.y) >= DOUBLE_LINE_MIN_LENGTH }
            .take(MAX_STRETCHES)
    val used = BooleanArray(stretches.size)
    val found = mutableListOf<PlanSegment>()
    for (first in stretches.indices) {
        if (used[first]) continue
        val (a, b) = stretches[first]
        val length = hypot(b.x - a.x, b.y - a.y)
        val ux = (b.x - a.x) / length
        val uy = (b.y - a.y) / length
        var best: Triple<Int, PlanSegment, Double>? = null
        for (second in first + 1 until stretches.size) {
            if (used[second]) continue
            val (c, d) = stretches[second]
            val other = hypot(d.x - c.x, d.y - c.y)
            // Side by side: nearly the same direction, whichever way each was drawn.
            val turn = abs(ux * (d.y - c.y) - uy * (d.x - c.x)) / other
            if (turn > MAX_TURN) continue
            // How far the second runs from the line of the first, at its two ends.
            val offsetC = -(c.x - a.x) * uy + (c.y - a.y) * ux
            val offsetD = -(d.x - a.x) * uy + (d.y - a.y) * ux
            val offset = (offsetC + offsetD) / 2
            if (abs(offset) !in DOUBLE_LINE_GAP) continue
            // The part of the first that the second runs beside.
            val alongC = (c.x - a.x) * ux + (c.y - a.y) * uy
            val alongD = (d.x - a.x) * ux + (d.y - a.y) * uy
            val from = max(0.0, min(alongC, alongD))
            val to = min(length, max(alongC, alongD))
            val shared = to - from
            if (shared < MIN_SHARED * min(length, other)) continue
            if (best != null && abs(offset) >= best.third) continue
            // The line between the two: the shared part of the first, moved half the gap towards the second.
            val shiftX = -uy * offset / 2
            val shiftY = ux * offset / 2
            val middle =
                PlanSegment(
                    PlanPoint(a.x + ux * from + shiftX, a.y + uy * from + shiftY),
                    PlanPoint(a.x + ux * to + shiftX, a.y + uy * to + shiftY),
                )
            best = Triple(second, middle, abs(offset))
        }
        if (best != null) {
            used[first] = true
            used[best.first] = true
            found += best.second
            if (found.size == MAX_DOUBLE_LINES) break
        }
    }
    return found
}

/** A stretch shorter than this is the side of a small mark, such as the box of a column, not a line of the plan. */
private const val DOUBLE_LINE_MIN_LENGTH = 0.08

/**
 * How far apart the two lines of a pair run, as a fraction of the drawing. Closer than the lower end
 * is one line gone over twice; farther than the upper end is two walls of a narrow room.
 */
private val DOUBLE_LINE_GAP = 0.008..0.06

/** The sine of the largest angle between two lines that still run side by side: about twelve degrees. */
private const val MAX_TURN = 0.2

/** The two lines must run beside each other for most of the shorter one. */
private const val MIN_SHARED = 0.6

/** Most stretches looked at, and most pairs told: a hint does not need more. */
private const val MAX_STRETCHES = 400
private const val MAX_DOUBLE_LINES = 40
