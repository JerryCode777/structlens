package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanValidation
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
 * comes first, then an opening, then a wall: the smaller thing wins where they overlap.
 */
fun PlanProposal.elementAt(
    point: PlanPoint,
    reach: Double,
): PlanElement? {
    columns
        .withIndex()
        .filter { (_, column) -> distance(point, column) <= reach }
        .minByOrNull { (_, column) -> distance(point, column) }
        ?.let { return PlanElement.Column(it.index) }
    openings.indices
        .mapNotNull { index -> openingEnds(index)?.let { (from, to) -> index to distanceToSegment(point, from, to) } }
        .filter { (_, away) -> away <= reach }
        .minByOrNull { (_, away) -> away }
        ?.let { return PlanElement.Opening(it.first) }
    return walls
        .withIndex()
        .map { (index, wall) -> index to distanceToSegment(point, wall.a, wall.b) }
        .filter { (_, away) -> away <= reach }
        .minByOrNull { (_, away) -> away }
        ?.let { PlanElement.Wall(it.first) }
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
 * [point] moved onto a corner of the outline or an end of another wall when one is within [reach],
 * so a dragged wall end meets what it is aimed at instead of stopping just short of it.
 */
fun PlanProposal.snappedTo(
    point: PlanPoint,
    reach: Double,
    exceptWall: Int,
): PlanPoint {
    val targets = outline + walls.filterIndexed { index, _ -> index != exceptWall }.flatMap { listOf(it.a, it.b) }
    return targets.filter { distance(point, it) <= reach }.minByOrNull { distance(point, it) } ?: point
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
