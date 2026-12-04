package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.hypot
import kotlin.math.round

/**
 * A freehand drawing as numbers a model can read: every stroke as a short list of points in the
 * drawing's normalised box (0 to 1, origin top left, y downwards), which are the coordinates a plan
 * proposal answers in. Returns null when nothing is drawn.
 *
 * Strokes are thinned to the points that carry their shape, a rectangle is given as its four
 * corners, and the whole brief is capped, so a long drawing session does not become a long request.
 * The owner's stamps (door, window, column, stairs) and measure lines are included as data, a measure
 * line with the metres the owner typed on it, if any. [outlineGuess], when given, is the app's own
 * geometric guess of the outline, marked as fallible. Pairs of lines drawn side by side are pointed
 * out in the same way (see [doubleLinesOf]), because what such a pair is has to be asked. The owner's words are included as data with their place; the instructions say they are not
 * instructions, and the only thing a model can do with them is answer through the closed tool.
 */
fun PlanDrawing.briefForModel(outlineGuess: List<PlanPoint>? = null): JsonObject? {
    val box = normalisedBox() ?: return null

    fun number(value: Double) = JsonPrimitive(round(value * BRIEF_PRECISION) / BRIEF_PRECISION)

    fun pair(point: PlanPoint) = JsonArray(listOf(number(point.x), number(point.y)))
    var budget = MAX_BRIEF_POINTS
    val told = mutableListOf<List<PlanPoint>>()
    return buildJsonObject {
        put("coordinates", "Each point is [x, y] from 0 to 1 over the drawing; 0,0 is the top left; y grows downwards.")
        putJsonArray("strokes") {
            for (stroke in strokes) {
                val points =
                    stroke
                        .shape()
                        .map(box::toNormalised)
                        .let { thinned(it, BRIEF_TOLERANCE) }
                        .take(budget)
                if (points.size < 2) continue
                budget -= points.size
                told += points
                add(
                    buildJsonObject {
                        put("tool", stroke.tool.name)
                        put("points", JsonArray(points.map(::pair)))
                    },
                )
                if (budget < 2) break
            }
        }
        putJsonArray("words") {
            labels.forEach { label ->
                add(
                    buildJsonObject {
                        put("text", label.text)
                        put("at", pair(box.toNormalised(label.at)))
                    },
                )
            }
        }
        putJsonArray("stamps") {
            symbols.forEach { symbol ->
                add(
                    buildJsonObject {
                        put("kind", symbol.kind.name)
                        put("at", pair(box.toNormalised(symbol.at)))
                    },
                )
            }
        }
        putJsonArray("measure_lines") {
            dimensions.forEach { line ->
                add(
                    buildJsonObject {
                        put("from", pair(box.toNormalised(line.a)))
                        put("to", pair(box.toNormalised(line.b)))
                        // The owner's own number for that distance; a line drawn without one says nothing.
                        line.metres?.let { put("metres_typed_by_owner", JsonPrimitive(it)) }
                    },
                )
            }
        }
        frontMarker?.let { put("street_side_mark", pair(box.toNormalised(it))) }
        val doubles = doubleLinesOf(told)
        if (doubles.isNotEmpty()) {
            putJsonObject("double_lines") {
                put(
                    "note",
                    "Pairs of lines drawn close together and side by side, found by simple geometry, each " +
                        "given as the line between the two. It may miss some or be wrong: the drawing " +
                        "decides. A pair like this can be a wall drawn with its thickness, a beam, or a wall " +
                        "with a beam on top. Only the owner knows which: ask once with answers DOUBLE_LINES, " +
                        "unless that was already asked.",
                )
                put("pairs", JsonArray(doubles.map { JsonArray(listOf(pair(it.a), pair(it.b))) }))
            }
        }
        if (!outlineGuess.isNullOrEmpty()) {
            putJsonObject("outline_guess") {
                put(
                    "note",
                    "A rough guess of the outline made by simple geometry. It may be wrong: the drawing decides.",
                )
                put("points", JsonArray(outlineGuess.map(::pair)))
            }
        }
    }
}

/** The points that draw the stroke: a rectangle as its four corners and back to the first. */
private fun PlanStroke.shape(): List<PlanPoint> {
    if (tool != PlanStrokeTool.RECT || points.size < 2) return points
    val a = points.first()
    val b = points.last()
    return listOf(a, PlanPoint(b.x, a.y), b, PlanPoint(a.x, b.y), a)
}

/** [points] without the ones within [tolerance] of the line through their neighbours. */
private fun thinned(
    points: List<PlanPoint>,
    tolerance: Double,
): List<PlanPoint> {
    if (points.size < 3) return points
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true
    val pending = ArrayDeque(listOf(0 to points.lastIndex))
    while (pending.isNotEmpty()) {
        val (from, to) = pending.removeLast()
        var farthest = -1
        var distance = tolerance
        for (index in from + 1 until to) {
            val candidate = distanceToSegment(points[index], points[from], points[to])
            if (candidate > distance) {
                farthest = index
                distance = candidate
            }
        }
        if (farthest != -1) {
            keep[farthest] = true
            pending += from to farthest
            pending += farthest to to
        }
    }
    return points.filterIndexed { index, _ -> keep[index] }
}

private fun distanceToSegment(
    point: PlanPoint,
    start: PlanPoint,
    end: PlanPoint,
): Double {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val lengthSquared = dx * dx + dy * dy
    val along =
        if (lengthSquared ==
            0.0
        ) {
            0.0
        } else {
            (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared).coerceIn(0.0, 1.0)
        }
    return hypot(point.x - (start.x + along * dx), point.y - (start.y + along * dy))
}

/** Three decimals: a thousandth of the drawing. */
private const val BRIEF_PRECISION = 1000.0

/** A point within half a hundredth of the drawing from the line through its neighbours adds nothing. */
private const val BRIEF_TOLERANCE = 0.005

/** Most points a brief carries in all. */
private const val MAX_BRIEF_POINTS = 3000
