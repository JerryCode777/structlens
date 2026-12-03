package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.PlanValidation
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.cross
import io.github.jerrycode777.structlens.core.domain.distance
import io.github.jerrycode777.structlens.core.domain.distanceToSegment
import io.github.jerrycode777.structlens.core.domain.insideOrOn
import io.github.jerrycode777.structlens.core.domain.isSimple
import io.github.jerrycode777.structlens.core.domain.signedArea
import kotlin.math.abs

/*
 * The local tidy: reads a freehand drawing into a plan with plain geometry and no model, for an
 * owner without a provider key. It straightens what is clearly there and refuses the rest: when
 * the ink has no closed outline it says the drawing is unreadable instead of guessing one.
 *
 * Every length below is a share of the longer side of the drawing, so the result does not depend
 * on how large the plan was drawn or where on the canvas. They are drawing tolerances for a finger
 * or a pen, chosen by eye; none of them says anything about a building.
 */

/**
 * What [drawing] shows, as far as geometry can tell: the largest closed loop of ink is the outline,
 * simplified to its corners and squared where it is nearly square; long, nearly straight strokes
 * inside it are interior walls; a gap in the ink of the outline is an opening of unknown kind.
 *
 * Pure and deterministic: the same drawing always gives the same proposal. It never proposes
 * columns or a storey, which ink alone does not show, and the result is still only a proposal for
 * the owner to confirm.
 */
fun tidy(drawing: PlanDrawing): PlanProposal {
    val clean = drawing.normalized()
    val box = clean.normalisedBox() ?: return UNREADABLE
    val paths =
        clean.strokes.map { stroke ->
            val points = stroke.points.map(box::toNormalised)
            when (stroke.tool) {
                PlanStrokeTool.PEN -> InkPath(points, closed = false)
                PlanStrokeTool.LINE -> InkPath(listOf(points.first(), points.last()), closed = false)
                PlanStrokeTool.RECT -> InkPath(rectangle(points.first(), points.last()), closed = true)
            }
        }
    val loop = loops(paths).maxByOrNull { abs(signedArea(it.corners)) } ?: return UNREADABLE
    val outline = loop.corners
    val exterior =
        outline.indices.map {
            ProposedWall(
                outline[it],
                outline[(it + 1) % outline.size],
                WallKind.EXTERIOR,
            )
        }
    val interior =
        paths
            .filterIndexed { index, _ -> index !in loop.used }
            .flatMap(::straightParts)
            .mapNotNull { (a, b) -> interiorWall(a, b, outline) }
            .take(PlanProposal.MAX_WALLS - exterior.size)
    val openings = loop.gaps.mapNotNull { (from, to) -> opening(from, to, outline) }.take(PlanProposal.MAX_OPENINGS)
    val proposal = PlanProposal(outline = outline, walls = exterior + interior, openings = openings)
    return if (proposal.validated() is PlanValidation.Valid) proposal else UNREADABLE
}

private val UNREADABLE = PlanProposal(unreadable = true)

/** One stroke as the line it draws, in normalised coordinates. A rectangle is [closed] by its tool. */
private class InkPath(
    val points: List<PlanPoint>,
    val closed: Boolean,
) {
    val length: Double = points.zipWithNext().sumOf { (a, b) -> distance(a, b) }
}

/** A closed outline found in the ink: its corners, the strokes it is made of and the gaps the ink left in it. */
private class Loop(
    val corners: List<PlanPoint>,
    val used: Set<Int>,
    val gaps: List<Pair<PlanPoint, PlanPoint>>,
)

private fun rectangle(
    a: PlanPoint,
    b: PlanPoint,
): List<PlanPoint> = listOf(a, PlanPoint(b.x, a.y), b, PlanPoint(a.x, b.y))

/** Every closed loop the ink makes: a rectangle, one stroke that comes back to its start, or strokes joined end to end. */
private fun loops(paths: List<InkPath>): List<Loop> {
    val found = mutableListOf<Loop>()

    fun add(
        points: List<PlanPoint>,
        used: Set<Int>,
        gaps: List<Pair<PlanPoint, PlanPoint>>,
    ) {
        val corners = corners(points) ?: return
        found += Loop(corners, used, gaps.filter { (from, to) -> distance(from, to) >= MIN_GAP })
    }
    paths.forEachIndexed { index, path ->
        val gap = distance(path.points.first(), path.points.last())
        when {
            path.closed -> {
                add(path.points, setOf(index), emptyList())
            }

            path.points.size > 2 && gap <= MAX_GAP && gap < path.length * GAP_OF_LENGTH -> {
                add(path.points, setOf(index), listOf(path.points.last() to path.points.first()))
            }
        }
    }
    // Strokes joined end to end, tried from each of the longest ones.
    val open = paths.indices.filter { !paths[it].closed }
    for (start in open.sortedByDescending { paths[it].length }.take(CHAIN_STARTS)) {
        chain(paths, open, start)?.let { (points, used, gaps) -> add(points, used, gaps) }
    }
    return found
}

/** The strokes that join end to end from [start] back to where it began, or null when they do not close. */
private fun chain(
    paths: List<InkPath>,
    open: List<Int>,
    start: Int,
): Triple<List<PlanPoint>, Set<Int>, List<Pair<PlanPoint, PlanPoint>>>? {
    val points = paths[start].points.toMutableList()
    val used = mutableSetOf(start)
    val gaps = mutableListOf<Pair<PlanPoint, PlanPoint>>()
    while (true) {
        val end = points.last()
        if (used.size > 1 && distance(end, points.first()) <= JOIN) break
        // The nearest end of a stroke not yet used; the earliest stroke wins a tie.
        val next =
            open
                .filter { it !in used }
                .flatMap { index ->
                    listOf(
                        Triple(index, false, distance(end, paths[index].points.first())),
                        Triple(index, true, distance(end, paths[index].points.last())),
                    )
                }.minWithOrNull(compareBy({ it.third }, { it.first }, { it.second }))
        if (next == null || next.third > JOIN) {
            // Nothing continues the line: it closes only if what is left open is a gap, not a missing side.
            if (used.size > 1 && distance(end, points.first()) <= MAX_GAP) break
            return null
        }
        val (index, reversed, _) = next
        val joined = if (reversed) paths[index].points.reversed() else paths[index].points
        gaps += end to joined.first()
        points += joined
        used += index
    }
    gaps += points.last() to points.first()
    return Triple(points, used, gaps)
}

/**
 * The corners of the closed line through [points]: simplified, with corners drawn round merged
 * into one, nearly straight corners removed and nearly level or upright sides made exactly so.
 * Null when what is left is not a simple shape with an area, as with a scribble.
 */
private fun corners(points: List<PlanPoint>): List<PlanPoint>? {
    if (points.size < MIN_CORNERS) return null
    // Start from the point farthest from the middle, which is a corner, so that it is never simplified away.
    val middle = PlanPoint(points.sumOf { it.x } / points.size, points.sumOf { it.y } / points.size)
    val first = points.indices.maxBy { distance(points[it], middle) }
    val turned = points.drop(first) + points.take(first)
    var shape = simplified(turned + turned.first()).dropLast(1)
    repeat(CLEANING_PASSES) { shape = withoutStraightCorners(merged(shape)) }
    if (shape.size < MIN_CORNERS) return null
    shape = withoutStraightCorners(squared(shape))
    val ok = shape.size >= MIN_CORNERS && abs(signedArea(shape)) >= MIN_LOOP_AREA && isSimple(shape)
    return shape.takeIf { ok }
}

/** Ramer–Douglas–Peucker: keeps the points an open line cannot do without, within [SIMPLIFY]. */
private fun simplified(line: List<PlanPoint>): List<PlanPoint> {
    if (line.size <= 2) return line
    val keep = BooleanArray(line.size)
    keep[0] = true
    keep[line.lastIndex] = true
    val spans = ArrayDeque(listOf(0 to line.lastIndex))
    while (spans.isNotEmpty()) {
        val (from, to) = spans.removeFirst()
        if (to - from < 2) continue
        val farthest = (from + 1 until to).maxBy { distanceToSegment(line[it], line[from], line[to]) }
        if (distanceToSegment(line[farthest], line[from], line[to]) > SIMPLIFY) {
            keep[farthest] = true
            spans += from to farthest
            spans += farthest to to
        }
    }
    return line.filterIndexed { index, _ -> keep[index] }
}

/** Corners closer than [MERGE] to the one before become one, at their middle: a corner drawn round is one corner. */
private fun merged(shape: List<PlanPoint>): List<PlanPoint> {
    val result = mutableListOf<PlanPoint>()
    for (point in shape) {
        val last = result.lastOrNull()
        if (last != null && distance(last, point) < MERGE) {
            result[result.lastIndex] = PlanPoint((last.x + point.x) / 2, (last.y + point.y) / 2)
        } else {
            result += point
        }
    }
    if (result.size > 1 && distance(result.first(), result.last()) < MERGE) {
        val a = result.removeAt(result.lastIndex)
        result[0] = PlanPoint((a.x + result[0].x) / 2, (a.y + result[0].y) / 2)
    }
    return result
}

/** Without the corners where the line goes almost straight on. */
private fun withoutStraightCorners(shape: List<PlanPoint>): List<PlanPoint> {
    if (shape.size <= MIN_CORNERS) return shape
    return shape.filterIndexed { index, corner ->
        val before = shape[(index + shape.size - 1) % shape.size]
        val after = shape[(index + 1) % shape.size]
        val lengths = distance(before, corner) * distance(corner, after)
        val forward = (corner.x - before.x) * (after.x - corner.x) + (corner.y - before.y) * (after.y - corner.y)
        lengths > 0.0 && !(forward > 0 && abs(cross(before, corner, after)) / lengths < STRAIGHT_SINE)
    }
}

private enum class Lie { LEVEL, UPRIGHT, SLANTED }

private fun lieOf(
    a: PlanPoint,
    b: PlanPoint,
): Lie {
    val dx = abs(b.x - a.x)
    val dy = abs(b.y - a.y)
    return when {
        dy <= dx * SQUARE_SLOPE -> Lie.LEVEL
        dx <= dy * SQUARE_SLOPE -> Lie.UPRIGHT
        else -> Lie.SLANTED
    }
}

/** Sides that are nearly level or upright made exactly so; a slanted side is left as drawn. */
private fun squared(shape: List<PlanPoint>): List<PlanPoint> {
    val count = shape.size

    fun side(index: Int) = shape[(index + count) % count] to shape[(index + 1 + count) % count]
    return shape.indices.map { index ->
        val sides = listOf(side(index - 1), side(index))
        val level = sides.firstOrNull { (a, b) -> lieOf(a, b) == Lie.LEVEL }
        val upright = sides.firstOrNull { (a, b) -> lieOf(a, b) == Lie.UPRIGHT }
        PlanPoint(
            x = upright?.let { (a, b) -> (a.x + b.x) / 2 } ?: shape[index].x,
            y = level?.let { (a, b) -> (a.y + b.y) / 2 } ?: shape[index].y,
        )
    }
}

/** The straight pieces of a stroke that could be walls: the sides of a rectangle, or a stroke that runs nearly straight. */
private fun straightParts(path: InkPath): List<Pair<PlanPoint, PlanPoint>> {
    if (path.closed) return path.points.indices.map { path.points[it] to path.points[(it + 1) % path.points.size] }
    val chord = distance(path.points.first(), path.points.last())
    val straight = chord >= MIN_WALL && chord >= path.length * STRAIGHTNESS
    return if (straight) listOf(path.points.first() to path.points.last()) else emptyList()
}

/**
 * The wall from [a] to [b] inside [outline], squared like the outline and with an end that almost
 * reaches a side of the outline brought onto it. Null when it does not stay inside, or when it only
 * goes over a side of the outline again.
 */
private fun interiorWall(
    a: PlanPoint,
    b: PlanPoint,
    outline: List<PlanPoint>,
): ProposedWall? {
    val (from, to) =
        when (lieOf(a, b)) {
            Lie.LEVEL -> ((a.y + b.y) / 2).let { PlanPoint(a.x, it) to PlanPoint(b.x, it) }
            Lie.UPRIGHT -> ((a.x + b.x) / 2).let { PlanPoint(it, a.y) to PlanPoint(it, b.y) }
            Lie.SLANTED -> a to b
        }
    val wall = ProposedWall(snappedTo(outline, from, to), snappedTo(outline, to, from), WallKind.INTERIOR)
    val sides = outline.indices.map { outline[it] to outline[(it + 1) % outline.size] }
    val redrawsASide =
        sides.any { (p, q) ->
            distanceToSegment(wall.a, p, q) <= ON_A_SIDE &&
                distanceToSegment(wall.b, p, q) <= ON_A_SIDE
        }
    val inside = insideOrOn(wall.a, outline) && insideOrOn(wall.b, outline)
    return wall.takeIf { !redrawsASide && inside && distance(wall.a, wall.b) >= MIN_WALL }
}

/** [end] moved along its own wall onto the side of [outline] it almost reaches, or unchanged. */
private fun snappedTo(
    outline: List<PlanPoint>,
    end: PlanPoint,
    other: PlanPoint,
): PlanPoint {
    for (index in outline.indices) {
        val p = outline[index]
        val q = outline[(index + 1) % outline.size]
        if (distanceToSegment(end, p, q) > SNAP) continue
        // Where the line of the wall meets the line of this side.
        val denominator = (other.x - end.x) * (q.y - p.y) - (other.y - end.y) * (q.x - p.x)
        if (abs(denominator) < PARALLEL) continue
        val along = ((p.x - end.x) * (q.y - p.y) - (p.y - end.y) * (q.x - p.x)) / denominator
        val meeting = PlanPoint(end.x + along * (other.x - end.x), end.y + along * (other.y - end.y))
        if (distance(meeting, end) <= SNAP * 2 && distanceToSegment(meeting, p, q) <= ON_A_SIDE) return meeting
    }
    return end
}

/** The gap the ink left between [from] and [to] as an opening in the side of the outline it lies on, if it lies on one. */
private fun opening(
    from: PlanPoint,
    to: PlanPoint,
    outline: List<PlanPoint>,
): ProposedOpening? {
    for (index in outline.indices) {
        val a = outline[index]
        val b = outline[(index + 1) % outline.size]
        if (distanceToSegment(from, a, b) > GAP_ON_SIDE || distanceToSegment(to, a, b) > GAP_ON_SIDE) continue
        val length = distance(a, b)

        fun along(point: PlanPoint) =
            (((point.x - a.x) * (b.x - a.x) + (point.y - a.y) * (b.y - a.y)) / (length * length)).coerceIn(0.0, 1.0)
        val start = minOf(along(from), along(to))
        val end = maxOf(along(from), along(to))
        if ((end - start) * length >= MIN_GAP / 2) return ProposedOpening(index, start, end, OpeningKind.UNKNOWN)
    }
    return null
}

private const val MIN_CORNERS = 3

/** A loop smaller than this share of the drawing's square is a doodle, not an outline. */
private const val MIN_LOOP_AREA = 0.02

/** How far a point may be from a straight line and still be on it. */
private const val SIMPLIFY = 0.03

/** Corners nearer than this are one corner. */
private const val MERGE = 0.07

/** The sine of the largest turn that still counts as going straight on. */
private const val STRAIGHT_SINE = 0.3

/** A side that rises or falls less than this for each unit it runs is level; the same sideways for upright. */
private const val SQUARE_SLOPE = 0.27
private const val CLEANING_PASSES = 3

/** Ends of two strokes nearer than this are joined. */
private const val JOIN = 0.08

/** A gap in an outline shorter than this is the hand not quite closing the line, not an opening. */
private const val MIN_GAP = 0.05

/** A gap in an outline longer than this is a missing side, and the outline is not closed. */
private const val MAX_GAP = 0.3

/** One stroke is a loop only when the gap between its ends is under this share of its own length. */
private const val GAP_OF_LENGTH = 0.25
private const val CHAIN_STARTS = 8

/** The shortest stroke that can be a wall. */
private const val MIN_WALL = 0.1

/** A stroke is straight when its ends are at least this share of its length apart. */
private const val STRAIGHTNESS = 0.85

/** An end of a wall this near a side of the outline is brought onto it. */
private const val SNAP = 0.06
private const val ON_A_SIDE = 0.03
private const val GAP_ON_SIDE = 0.08
private const val PARALLEL = 1e-9
