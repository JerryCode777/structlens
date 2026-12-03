package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.abs
import kotlin.math.atan2

/*
 * Turns the walls of a plan, which are lines, into pieces with thickness that meet cleanly: walls
 * are cut where another wall touches or crosses them, and where pieces meet their ends are mitred,
 * so no two pieces overlap. Overlapping solids are what a painter's algorithm cannot draw.
 */

/** How an opening is drawn. [UNKNOWN] is a gap that nothing identifies and is drawn as not known. */
internal enum class OpeningStyle { DOOR, WINDOW, WIDE, UNKNOWN }

/** A wall of the plan as a line: from [a] to [b], with its openings measured from [a] in world units. */
internal data class WallLine(
    val a: P2,
    val b: P2,
    val exterior: Boolean,
    val openings: List<WallGap> = emptyList(),
)

/** An opening from [from] to [to] along its wall, in world units from the wall's first end. */
internal data class WallGap(
    val from: Float,
    val to: Float,
    val style: OpeningStyle,
)

/** What an edge of a wall section's footprint is, which decides the face raised from it. */
internal enum class EdgeKind {
    /** A long side of the wall: a face from floor to ceiling, minus the openings. */
    SIDE,

    /** The free end of a wall that meets nothing. */
    CAP,

    /** Where the piece meets another piece. Nothing is raised from it: it is inside the walls. */
    JOIN,

    /** Where two sections of the same piece meet: the side of an opening, where only one of them is solid. */
    CUT,
}

/** A stretch of a wall piece that is the same from end to end: solid wall, or one opening. */
internal class WallSection(
    /** Null for solid wall. */
    val opening: OpeningStyle?,
    /** The outline of the stretch on the floor, positive. */
    val footprint: List<P2>,
    /** What the edge from corner i to corner i + 1 is. */
    val edges: List<EdgeKind>,
    /**
     * For each edge, whether the wall turns a corner where the edge starts, so a line is drawn there.
     * Null where the edge starts at a cut: a line is then drawn only beside an opening.
     */
    val creaseAtStart: List<Boolean?>,
    /** The same for where the edge ends. */
    val creaseAtEnd: List<Boolean?>,
    /** The two ends of the stretch on the wall's centre line. */
    val from: P2,
    val to: P2,
)

/** One wall between two meeting points, with thickness. */
internal class WallPiece(
    val a: P2,
    val b: P2,
    val half: Float,
    val exterior: Boolean,
    /** The index of the wall of the plan this piece is a part of. */
    val wall: Int,
    /** The outline of the whole piece on the floor, positive and convex. */
    val footprint: List<P2>,
    /** What the edge from corner i to corner i + 1 of [footprint] is. */
    val edges: List<EdgeKind>,
    val sections: List<WallSection>,
)

private class Segment(
    val a: P2,
    val b: P2,
    val line: WallLine,
    val wall: Int,
) {
    val length = (b - a).length
    val direction = (b - a).normalized()
    val cuts = ArrayList<Float>()

    fun along(point: P2): Float = (point - a) dot direction

    fun away(point: P2): Float = abs((point - a) cross direction)
}

private class PieceEnd(
    val piece: Int,
    val atA: Boolean,
    val direction: P2,
    val half: Float,
) {
    var left = P2(0f, 0f)
    var right = P2(0f, 0f)
    var leftStraight = false
    var rightStraight = false
    var meets = 1
    val angle = atan2(direction.z, direction.x)
}

private class RawPiece(
    val a: Int,
    val b: Int,
    val segment: Segment,
    val from: Float,
    val to: Float,
)

/**
 * The pieces of [walls]. Ends closer than [snap] are the same meeting point; a wall is cut where
 * the end of another lies on it and where another crosses it.
 */
internal fun wallPieces(
    walls: List<WallLine>,
    exteriorHalf: Float,
    interiorHalf: Float,
    snap: Float,
): List<WallPiece> {
    val segments =
        walls.mapIndexedNotNull { index, wall -> Segment(wall.a, wall.b, wall, index).takeIf { it.length > 2 * snap } }
    val nodes = ArrayList<P2>()

    fun nodeAt(point: P2): Int {
        val found = nodes.indexOfFirst { (it - point).length <= snap }
        if (found >= 0) return found
        nodes += point
        return nodes.lastIndex
    }
    segments.forEach {
        nodeAt(it.a)
        nodeAt(it.b)
    }
    // Where two walls cross in the middle of both, both are cut there.
    for (first in segments.indices) {
        for (second in first + 1 until segments.size) {
            val s = segments[first]
            val t = segments[second]
            val denominator = s.direction cross t.direction
            if (abs(denominator) < PARALLEL_SINE) continue
            val alongS = ((t.a - s.a) cross t.direction) / denominator
            val alongT = ((t.a - s.a) cross s.direction) / denominator
            if (alongS > snap && alongS < s.length - snap && alongT > snap && alongT < t.length - snap) {
                nodeAt(s.a + s.direction * alongS)
            }
        }
    }
    val raw = ArrayList<RawPiece>()
    val seen = HashSet<Long>()
    for (segment in segments) {
        val stops =
            nodes.indices
                .filter { segment.away(nodes[it]) <= snap && segment.along(nodes[it]) in -snap..segment.length + snap }
                .sortedBy { segment.along(nodes[it]) }
        for (index in 0 until stops.size - 1) {
            val a = stops[index]
            val b = stops[index + 1]
            if (a == b) continue
            val key = minOf(a, b).toLong() * KEY_BASE + maxOf(a, b)
            // The same stretch drawn twice is one wall.
            if (!seen.add(key)) continue
            raw += RawPiece(a, b, segment, segment.along(nodes[a]), segment.along(nodes[b]))
        }
    }
    val ends = ArrayList<PieceEnd>()
    val endsAt = HashMap<Int, MutableList<PieceEnd>>()
    raw.forEachIndexed { index, piece ->
        val direction = (nodes[piece.b] - nodes[piece.a]).normalized()
        val half = if (piece.segment.line.exterior) exteriorHalf else interiorHalf
        val atA = PieceEnd(index, true, direction, half)
        val atB = PieceEnd(index, false, direction * -1f, half)
        ends += atA
        ends += atB
        endsAt.getOrPut(piece.a) { ArrayList() } += atA
        endsAt.getOrPut(piece.b) { ArrayList() } += atB
    }
    endsAt.forEach { (node, meeting) -> join(nodes[node], meeting.sortedBy { it.angle }) }
    return raw.mapIndexed { index, piece ->
        buildPiece(nodes[piece.a], nodes[piece.b], piece, ends[2 * index], ends[2 * index + 1])
    }
}

/** Finds where the sides of the pieces that meet at [node] end. [meeting] is sorted by angle. */
private fun join(
    node: P2,
    meeting: List<PieceEnd>,
) {
    val count = meeting.size
    for (index in 0 until count) {
        val end = meeting[index]
        val next = meeting[(index + 1) % count]
        end.meets = count
        val squareLeft = node + end.direction.perp() * end.half
        val squareRight = node - next.direction.perp() * next.half
        if (count == 1) {
            end.left = squareLeft
            end.right = node - end.direction.perp() * end.half
            return
        }
        val sine = end.direction cross next.direction
        if (abs(sine) < STRAIGHT_JOIN_SINE) {
            // Straight on, or folded back on itself: the sides end square.
            val straight = (end.direction dot next.direction) < 0f
            end.left = squareLeft
            next.right = squareRight
            end.leftStraight = straight
            next.rightStraight = straight
            continue
        }
        val along = ((squareRight - squareLeft) cross next.direction) / sine
        val corner = squareLeft + end.direction * along
        if ((corner - node).length > MITRE_LIMIT * maxOf(end.half, next.half)) {
            end.left = squareLeft
            next.right = squareRight
        } else {
            end.left = corner
            next.right = corner
        }
    }
}

private fun buildPiece(
    a: P2,
    b: P2,
    raw: RawPiece,
    endA: PieceEnd,
    endB: PieceEnd,
): WallPiece {
    val line = raw.segment.line
    val half = endA.half
    val direction = (b - a).normalized()
    val normal = direction.perp()
    val length = (b - a).length
    var shaped = PieceShape(endA, endB, a, b)
    if (!isConvex(shaped.footprint) || signedArea(shaped.footprint) <= 0f) {
        // A meeting too awkward to mitre: the piece is a plain rectangle and shows its own ends.
        shaped = PieceShape.square(a, b, normal * half)
    }
    val footprint = shaped.footprint
    // Openings stay clear of the ends, where the piece is shaped by the walls it meets.
    val clearFrom = footprint.filter { ((it - a) dot direction) < length / 2f }.maxOf { (it - a) dot direction } + JAMB
    val clearTo = footprint.filter { ((it - a) dot direction) >= length / 2f }.minOf { (it - a) dot direction } - JAMB
    val gaps =
        line.openings
            .map { gap ->
                WallGap(
                    (gap.from - raw.from).coerceAtLeast(clearFrom),
                    (gap.to - raw.from).coerceAtMost(clearTo),
                    gap.style,
                )
            }.filter { it.to - it.from >= MIN_OPENING }
            .sortedBy { it.from }
            .fold(ArrayList<WallGap>()) { kept, gap ->
                kept.apply { if (isEmpty() || gap.from >= last().to + JAMB) add(gap) }
            }
    val bounds = ArrayList<Triple<Float, Float, OpeningStyle?>>()
    var at = 0f
    for (gap in gaps) {
        bounds += Triple(at, gap.from, null)
        bounds += Triple(gap.from, gap.to, gap.style)
        at = gap.to
    }
    bounds += Triple(at, length, null)
    val sections =
        bounds.mapIndexed { index, (from, to, style) ->
            val first = index == 0
            val last = index == bounds.lastIndex
            val outline = SectionOutline()
            // Along the right side, across the far end, back along the left side, across the near end.
            outline.add(
                if (first) shaped.rightA else a + direction * from - normal * half,
                EdgeKind.SIDE,
                if (first) shaped.creaseRightA else null,
                if (last) shaped.creaseLeftB else null,
            )
            if (last) {
                outline.add(shaped.leftB, shaped.kindB)
                if (shaped.pointB) outline.add(b, shaped.kindB)
            } else {
                outline.add(a + direction * to - normal * half, EdgeKind.CUT)
            }
            outline.add(
                if (last) shaped.rightB else a + direction * to + normal * half,
                EdgeKind.SIDE,
                if (last) shaped.creaseRightB else null,
                if (first) shaped.creaseLeftA else null,
            )
            if (first) {
                outline.add(shaped.leftA, shaped.kindA)
                if (shaped.pointA) outline.add(a, shaped.kindA)
            } else {
                outline.add(a + direction * from + normal * half, EdgeKind.CUT)
            }
            WallSection(
                opening = style,
                footprint = outline.points,
                edges = outline.kinds,
                creaseAtStart = outline.startCreases,
                creaseAtEnd = outline.endCreases,
                from = if (first) a else a + direction * from,
                to = if (last) b else a + direction * to,
            )
        }
    return WallPiece(a, b, half, line.exterior, raw.segment.wall, footprint, shaped.edges, sections)
}

/** The corners of a section as they are collected, with what each edge is. */
private class SectionOutline {
    val points = ArrayList<P2>()
    val kinds = ArrayList<EdgeKind>()
    val startCreases = ArrayList<Boolean?>()
    val endCreases = ArrayList<Boolean?>()

    fun add(
        point: P2,
        kind: EdgeKind,
        creaseAtStart: Boolean? = true,
        creaseAtEnd: Boolean? = true,
    ) {
        points += point
        kinds += kind
        startCreases += creaseAtStart
        endCreases += creaseAtEnd
    }
}

/** The outline of a whole piece: where its four sides end, and whether its ends come to a point. */
private class PieceShape(
    val rightA: P2,
    val leftB: P2,
    val rightB: P2,
    val leftA: P2,
    val pointA: Boolean,
    val pointB: Boolean,
    val kindA: EdgeKind,
    val kindB: EdgeKind,
    val creaseRightA: Boolean,
    val creaseLeftB: Boolean,
    val creaseRightB: Boolean,
    val creaseLeftA: Boolean,
    a: P2,
    b: P2,
) {
    constructor(endA: PieceEnd, endB: PieceEnd, a: P2, b: P2) : this(
        rightA = endA.right,
        leftB = endB.left,
        rightB = endB.right,
        leftA = endA.left,
        pointA = endA.meets >= 3,
        pointB = endB.meets >= 3,
        kindA = if (endA.meets >= 2) EdgeKind.JOIN else EdgeKind.CAP,
        kindB = if (endB.meets >= 2) EdgeKind.JOIN else EdgeKind.CAP,
        creaseRightA = !endA.rightStraight,
        creaseLeftB = !endB.leftStraight,
        creaseRightB = !endB.rightStraight,
        creaseLeftA = !endA.leftStraight,
        a = a,
        b = b,
    )

    val footprint: List<P2> = listOfNotNull(rightA, leftB, b.takeIf { pointB }, rightB, leftA, a.takeIf { pointA })
    val edges: List<EdgeKind> =
        listOfNotNull(EdgeKind.SIDE, kindB, kindB.takeIf { pointB }, EdgeKind.SIDE, kindA, kindA.takeIf { pointA })

    companion object {
        fun square(
            a: P2,
            b: P2,
            side: P2,
        ) = PieceShape(
            a - side,
            b - side,
            b + side,
            a + side,
            pointA = false,
            pointB = false,
            kindA = EdgeKind.CAP,
            kindB = EdgeKind.CAP,
            creaseRightA = true,
            creaseLeftB = true,
            creaseRightB = true,
            creaseLeftA = true,
            a = a,
            b = b,
        )
    }
}

private const val PARALLEL_SINE = 0.05f
private const val STRAIGHT_JOIN_SINE = 0.05f
private const val MITRE_LIMIT = 3.5f
private const val KEY_BASE = 100_000L

/** Solid wall kept between an opening and the end of its piece, or the next opening. */
internal const val JAMB = 0.12f

/** An opening narrower than this, once it is kept clear of the ends of its piece, is not cut. */
internal const val MIN_OPENING = 0.3f
