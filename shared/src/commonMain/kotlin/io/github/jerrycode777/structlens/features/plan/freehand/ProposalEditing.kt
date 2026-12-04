package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.PlanValidation
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import kotlin.math.hypot

/** One thing of a proposal the owner can point at. */
sealed interface PlanElement {
    data class Wall(
        val index: Int,
    ) : PlanElement

    data class Opening(
        val index: Int,
    ) : PlanElement

    data class Column(
        val index: Int,
    ) : PlanElement

    /** A flight of stairs: a point that says stairs are there. */
    data class Stairs(
        val index: Int,
    ) : PlanElement

    /** A beam: a straight stretch at the top of the storey, which may run where a wall runs. */
    data class Beam(
        val index: Int,
    ) : PlanElement

    /** A corner of the outline. It can be moved, not removed. */
    data class Corner(
        val index: Int,
    ) : PlanElement
}

/** One end of a wall. */
enum class WallEnd { A, B }

/*
 * The corrections an owner can make to a proposal before confirming it. Each returns the corrected
 * proposal, or null when the result would not be a valid plan (a wall dragged out of the outline,
 * for instance): a correction is applied whole or not at all, and the proposal on screen is always
 * one that could be confirmed.
 */

private fun PlanProposal.ifValid(): PlanProposal? = takeIf { it.validated() is PlanValidation.Valid }

/** Without the wall at [index]. Its openings go with it, and the others keep pointing at their walls. */
fun PlanProposal.withoutWall(index: Int): PlanProposal? {
    if (index !in walls.indices) return null
    return copy(
        walls = walls.filterIndexed { at, _ -> at != index },
        openings =
            openings
                .filter { it.wallIndex != index }
                .map { if (it.wallIndex > index) it.copy(wallIndex = it.wallIndex - 1) else it },
    ).ifValid()
}

fun PlanProposal.withWallKind(
    index: Int,
    kind: WallKind,
): PlanProposal? {
    if (index !in walls.indices) return null
    return copy(walls = walls.mapIndexed { at, wall -> if (at == index) wall.copy(kind = kind) else wall }).ifValid()
}

/** With one end of the wall at [index] moved to [to]. */
fun PlanProposal.withWallEnd(
    index: Int,
    end: WallEnd,
    to: PlanPoint,
): PlanProposal? {
    if (index !in walls.indices) return null
    return copy(
        walls =
            walls.mapIndexed { at, wall ->
                when {
                    at != index -> wall
                    end == WallEnd.A -> wall.copy(a = to)
                    else -> wall.copy(b = to)
                }
            },
    ).ifValid()
}

/**
 * With a new opening of unknown kind in the wall at [wallIndex], centred [around] that share of the
 * wall from its end a and [OPENING_SHARE] of the wall wide. This is how the owner marks a door, a
 * window or an open front that the ink did not show.
 */
fun PlanProposal.withOpening(
    wallIndex: Int,
    around: Double,
): PlanProposal? {
    if (wallIndex !in walls.indices) return null
    val centre = around.coerceIn(OPENING_SHARE / 2 + OPENING_EDGE, 1 - OPENING_SHARE / 2 - OPENING_EDGE)
    val opening =
        ProposedOpening(wallIndex, centre - OPENING_SHARE / 2, centre + OPENING_SHARE / 2, OpeningKind.UNKNOWN)
    return copy(openings = openings + opening).ifValid()
}

/** With the opening at [index] made wider (or narrower, for a negative [by]) on both sides, within its wall. */
fun PlanProposal.withOpeningResized(
    index: Int,
    by: Double,
): PlanProposal? {
    val opening = openings.getOrNull(index) ?: return null
    val from = (opening.from - by).coerceAtLeast(0.0)
    val to = (opening.to + by).coerceAtMost(1.0)
    if (to - from < MIN_OPENING_SHARE) return null
    return copy(
        openings =
            openings.mapIndexed { at, it ->
                if (at ==
                    index
                ) {
                    it.copy(from = from, to = to)
                } else {
                    it
                }
            },
    ).ifValid()
}

/** How far along the wall at [index] the point nearest to [point] is: 0 at its end a, 1 at b. */
fun PlanProposal.shareAlongWall(
    index: Int,
    point: PlanPoint,
): Double {
    val wall = walls.getOrNull(index) ?: return MIDDLE
    val dx = wall.b.x - wall.a.x
    val dy = wall.b.y - wall.a.y
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared == 0.0) return MIDDLE
    return (((point.x - wall.a.x) * dx + (point.y - wall.a.y) * dy) / lengthSquared).coerceIn(0.0, 1.0)
}

fun PlanProposal.withoutOpening(index: Int): PlanProposal? {
    if (index !in openings.indices) return null
    return copy(openings = openings.filterIndexed { at, _ -> at != index }).ifValid()
}

fun PlanProposal.withOpeningKind(
    index: Int,
    kind: OpeningKind,
): PlanProposal? {
    if (index !in openings.indices) return null
    return copy(
        openings =
            openings.mapIndexed { at, opening ->
                if (at ==
                    index
                ) {
                    opening.copy(kind = kind)
                } else {
                    opening
                }
            },
    ).ifValid()
}

/** With a new wall from [a] to [b]. It is an inside wall until the owner says otherwise. */
fun PlanProposal.withWall(
    a: PlanPoint,
    b: PlanPoint,
    kind: WallKind = WallKind.INTERIOR,
): PlanProposal? = copy(walls = walls + ProposedWall(a, b, kind)).ifValid()

/** With a new beam from [a] to [b]. It may run along a wall: that is a wall with a beam on top. */
fun PlanProposal.withBeam(
    a: PlanPoint,
    b: PlanPoint,
): PlanProposal? = copy(beams = beams + ProposedBeam(a, b)).ifValid()

/** Without the beam at [index]. Nothing else of the plan depends on a beam. */
fun PlanProposal.withoutBeam(index: Int): PlanProposal? {
    if (index !in beams.indices) return null
    return copy(beams = beams.filterIndexed { at, _ -> at != index }).ifValid()
}

/** With one end of the beam at [index] moved to [to]. */
fun PlanProposal.withBeamEnd(
    index: Int,
    end: WallEnd,
    to: PlanPoint,
): PlanProposal? {
    if (index !in beams.indices) return null
    return copy(
        beams =
            beams.mapIndexed { at, beam ->
                when {
                    at != index -> beam
                    end == WallEnd.A -> beam.copy(a = to)
                    else -> beam.copy(b = to)
                }
            },
    ).ifValid()
}

/** The end of the beam at [index] that is within [reach] of [point], or null. */
fun PlanProposal.beamEndAt(
    index: Int,
    point: PlanPoint,
    reach: Double,
): WallEnd? {
    val beam = beams.getOrNull(index) ?: return null
    val toA = distance(point, beam.a)
    val toB = distance(point, beam.b)
    return when {
        toA <= reach && toA <= toB -> WallEnd.A
        toB <= reach -> WallEnd.B
        else -> null
    }
}

/** With a new column at [at]. */
fun PlanProposal.withColumn(at: PlanPoint): PlanProposal? = copy(columns = columns + at).ifValid()

/** With a flight of stairs at [at]. */
fun PlanProposal.withStairs(at: PlanPoint): PlanProposal? = copy(stairs = stairs + at).ifValid()

/** Without the flight of stairs at [index]. */
fun PlanProposal.withoutStairs(index: Int): PlanProposal? {
    if (index !in stairs.indices) return null
    return copy(stairs = stairs.filterIndexed { at, _ -> at != index }).ifValid()
}

/**
 * With the corner of the outline at [index] moved to [to]. The ends of walls that stood on that
 * corner move with it, so the walls along the two sides stay on the outline.
 */
fun PlanProposal.withOutlineCorner(
    index: Int,
    to: PlanPoint,
): PlanProposal? {
    val from = outline.getOrNull(index) ?: return null
    return copy(
        outline = outline.mapIndexed { at, corner -> if (at == index) to else corner },
        walls =
            walls.map { wall ->
                wall.copy(
                    a =
                        if (wall.a ==
                            from
                        ) {
                            to
                        } else {
                            wall.a
                        },
                    b = if (wall.b == from) to else wall.b,
                )
            },
    ).ifValid()
}

/** The corner of the outline within [reach] of [point], the nearest one, or null. */
fun PlanProposal.outlineCornerAt(
    point: PlanPoint,
    reach: Double,
): Int? =
    outline
        .withIndex()
        .filter { (_, corner) -> distance(point, corner) <= reach }
        .minByOrNull { (_, corner) -> distance(point, corner) }
        ?.index

fun PlanProposal.withoutColumn(index: Int): PlanProposal? {
    if (index !in columns.indices) return null
    return copy(columns = columns.filterIndexed { at, _ -> at != index }).ifValid()
}

/** Where the opening at [index] starts and ends, as points of the plan, or null when it has no wall. */
fun PlanProposal.openingEnds(index: Int): Pair<PlanPoint, PlanPoint>? {
    val opening = openings.getOrNull(index) ?: return null
    val wall = walls.getOrNull(opening.wallIndex) ?: return null

    fun along(share: Double) =
        PlanPoint(
            wall.a.x + (wall.b.x - wall.a.x) * share,
            wall.a.y + (wall.b.y - wall.a.y) * share,
        )
    return along(opening.from) to along(opening.to)
}

/**
 * What of the proposal is at [point], within [reach] (both in the plan's 0 to 1 box). A column
 * comes first, then stairs, then an opening, then a wall or a beam: the smaller thing wins where
 * they overlap.
 *
 * A beam often runs along a wall, and then both are at the same place. The nearer one is taken; when
 * that one is [current], what is already selected, the other is taken instead, so tapping the same
 * place again goes from the wall to the beam on it and back.
 */
fun PlanProposal.elementAt(
    point: PlanPoint,
    reach: Double,
    current: PlanElement? = null,
): PlanElement? {
    columns
        .withIndex()
        .filter { (_, column) -> distance(point, column) <= reach }
        .minByOrNull { (_, column) -> distance(point, column) }
        ?.let { return PlanElement.Column(it.index) }
    stairs
        .withIndex()
        .filter { (_, flight) -> distance(point, flight) <= reach }
        .minByOrNull { (_, flight) -> distance(point, flight) }
        ?.let { return PlanElement.Stairs(it.index) }
    openings.indices
        .mapNotNull { index -> openingEnds(index)?.let { (from, to) -> index to distanceToSegment(point, from, to) } }
        .filter { (_, away) -> away <= reach }
        .minByOrNull { (_, away) -> away }
        ?.let { return PlanElement.Opening(it.first) }
    val wall =
        walls
            .withIndex()
            .map { (index, wall) -> index to distanceToSegment(point, wall.a, wall.b) }
            .filter { (_, away) -> away <= reach }
            .minByOrNull { (_, away) -> away }
    val beam =
        beams
            .withIndex()
            .map { (index, beam) -> index to distanceToSegment(point, beam.a, beam.b) }
            .filter { (_, away) -> away <= reach }
            .minByOrNull { (_, away) -> away }
    val onWall = wall?.let { PlanElement.Wall(it.first) }
    val onBeam = beam?.let { PlanElement.Beam(it.first) }
    return when {
        onWall == null -> onBeam

        onBeam == null -> onWall

        current == onWall -> onBeam

        current == onBeam -> onWall

        // A wall first where both are equally near: it is what most taps are aimed at.
        checkNotNull(beam).second < checkNotNull(wall).second -> onBeam

        else -> onWall
    }
}

/** The end of the wall at [index] that is within [reach] of [point], or null. */
fun PlanProposal.wallEndAt(
    index: Int,
    point: PlanPoint,
    reach: Double,
): WallEnd? {
    val wall = walls.getOrNull(index) ?: return null
    val toA = distance(point, wall.a)
    val toB = distance(point, wall.b)
    return when {
        toA <= reach && toA <= toB -> WallEnd.A
        toB <= reach -> WallEnd.B
        else -> null
    }
}

/**
 * [point] moved onto what it is aimed at, when that is within [reach]: first a corner of the outline
 * or an end of another wall, otherwise the nearest place on a side of the outline or on another
 * wall. So a dragged wall end meets a corner or a wall instead of stopping just short of it. With
 * [toColumns] a column counts among the places to land on, which is where the end of a beam goes.
 */
fun PlanProposal.snappedTo(
    point: PlanPoint,
    reach: Double,
    exceptWall: Int = NO_WALL,
    toColumns: Boolean = false,
): PlanPoint {
    val others = walls.filterIndexed { index, _ -> index != exceptWall }
    val ends = (if (toColumns) columns else emptyList()) + outline + others.flatMap { listOf(it.a, it.b) }
    ends.filter { distance(point, it) <= reach }.minByOrNull { distance(point, it) }?.let { return it }
    val sides =
        (if (outline.size >= 2) (outline + outline.first()).zipWithNext() else emptyList()) +
            others.map { it.a to it.b }
    return sides
        .map { (from, to) -> nearestOn(point, from, to) }
        .filter { distance(point, it) <= reach }
        .minByOrNull { distance(point, it) } ?: point
}

/** The place on the segment from [start] to [end] that is nearest to [point]. */
private fun nearestOn(
    point: PlanPoint,
    start: PlanPoint,
    end: PlanPoint,
): PlanPoint {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared == 0.0) return start
    val along = (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared).coerceIn(0.0, 1.0)
    return PlanPoint(start.x + along * dx, start.y + along * dy)
}

private fun distance(
    a: PlanPoint,
    b: PlanPoint,
): Double = hypot(a.x - b.x, a.y - b.y)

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

/** A new opening takes this share of its wall. */
const val OPENING_SHARE = 0.24

/** One step of making an opening wider or narrower, on each side. */
const val OPENING_STEP = 0.06
private const val OPENING_EDGE = 0.02
private const val MIN_OPENING_SHARE = 0.06
private const val MIDDLE = 0.5
private const val NO_WALL = -1

/**
 * This interview after the owner's edit turned the proposal [before] into [after]. Every edit but
 * one leaves the walls where they were in the list (a new wall goes to the end, a moved or changed
 * wall keeps its place); removing a wall moves the ones after it down. A question about the removed
 * wall is then about no wall, and the rest follow their walls, so a length the owner gave is never
 * declared for a wall it was not about.
 */
fun PlanInterview.afterEdit(
    before: PlanProposal,
    after: PlanProposal,
): PlanInterview {
    if (after.walls.size >= before.walls.size) return this
    val removed =
        before.walls.indices.firstOrNull { after.walls.getOrNull(it) != before.walls[it] } ?: before.walls.lastIndex
    return copy(
        exchanges =
            exchanges.map { exchange ->
                val index = exchange.question.wallIndex ?: return@map exchange
                val moved =
                    when {
                        index < removed -> index
                        index == removed -> null
                        else -> index - 1
                    }
                exchange.copy(question = exchange.question.copy(wallIndex = moved))
            },
    )
}

/** A stamp of the drawing that the proposal does not show, at [at] in the plan's coordinates. */
data class MissingStamp(
    val kind: PlanSymbolKind,
    val at: PlanPoint,
)

/**
 * The stairs and column stamps of [drawing] that this proposal shows nothing for: no flight of
 * stairs, or no column, within [STAMP_NEAR] of where the owner put the stamp. They are only pointed
 * out. A stamp is the owner's mark on the drawing, the plan is what the owner confirms, and nothing
 * moves from one to the other without the owner saying so.
 */
fun PlanProposal.stampsNotShown(drawing: PlanDrawing): List<MissingStamp> {
    val box = drawing.normalisedBox() ?: return emptyList()
    return drawing.symbols.mapNotNull { symbol ->
        val shown =
            when (symbol.kind) {
                PlanSymbolKind.STAIRS -> stairs
                PlanSymbolKind.COLUMN -> columns
                PlanSymbolKind.DOOR, PlanSymbolKind.WINDOW -> return@mapNotNull null
            }
        val at = box.toNormalised(symbol.at)
        MissingStamp(symbol.kind, at).takeIf { shown.none { distance(it, at) <= STAMP_NEAR } }
    }
}

/**
 * With a flight of stairs or a column for each of [stamps], or null when the plan would not be valid
 * with them, as for a stamp outside the building. All of them or none.
 */
fun PlanProposal.withStamps(stamps: List<MissingStamp>): PlanProposal? =
    copy(
        stairs = stairs + stamps.filter { it.kind == PlanSymbolKind.STAIRS }.map { it.at },
        columns = columns + stamps.filter { it.kind == PlanSymbolKind.COLUMN }.map { it.at },
    ).ifValid()

/** How close, in plan units, something in the plan must be to a stamp to be what the stamp marks. */
const val STAMP_NEAR = 0.08
