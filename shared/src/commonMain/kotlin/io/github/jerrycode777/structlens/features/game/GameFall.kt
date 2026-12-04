package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.RunStep
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * The fall of a structure that could not stand. THIS IS DECORATION. The test of the game ends at
 * the last state it really solved; what happens after "it cannot stand" is not worked out by
 * anything, and this file only makes it look like a fall. It decides no result and no star.
 *
 * What falls: the parts as bars that keep their length, hinged where they met; a part that broke
 * as several loose pieces; every stretch of floor as a slab of its own; whatever heavy thing stood
 * on the structure. They drop, land on the ground or on what already lies there, slide to a stop
 * and stay: the ground is a profile of heights that every piece that comes to rest raises, so
 * what lands later lies on what landed first.
 *
 * What holds: when the test ended because a floor or a load fell and only beams had broken, the
 * rest of the structure stood, and it is left standing here; only what the broken beams carried
 * comes down. In every other case nothing holds, not even the feet of the structure.
 *
 * It is deterministic: the same level, build and last step always fall the same way, so a test can
 * say where things end up. Its state is plain arrays, stepped at a fixed rate, with nothing
 * allocated while it runs.
 */

/** What a falling body is drawn as. */
enum class FallBodyKind {
    /** A whole part, or one edge of a wall. */
    PART,

    /** One of the pieces of a part that broke. */
    PIECE,

    /** One cell of a floor. */
    SLAB,

    /** Something heavy that stood on the structure. It is one point, not a bar. */
    LOAD,
}

/** One body of the fall: a bar between two points, or a single point for a [FallBodyKind.LOAD]. */
class FallBody(
    val kind: FallBodyKind,
    /** The part it is, or was a piece of; null for a slab and a load. */
    val partId: String?,
    val from: Int,
    val to: Int,
    internal val length: Float,
    /** How much it raises the ground where it comes to rest, in cells. */
    internal val thickness: Float,
    /** True for the inner bars of a wall, which keep it in shape and are not drawn. */
    val hidden: Boolean = false,
) {
    /** True once it lies still and has become part of the ground. */
    var settled = false
        internal set
    internal var stillFor = 0
}

/**
 * The falling structure, in cells with y up and the ground at zero. Make one with [fallOf] and
 * call [step] at [FALL_STEP_SECONDS] until [finished].
 */
class FallSimulation internal constructor(
    val x: FloatArray,
    val y: FloatArray,
    private val previousX: FloatArray,
    private val previousY: FloatArray,
    private val pinned: BooleanArray,
    val bodies: List<FallBody>,
    /** Which point each joint of the grid became. */
    val pointOf: Map<GridPoint, Int>,
    private val leftEdge: Float,
    bins: Int,
) {
    /** The height of the ground and of what lies on it, in strips [BIN] cells wide from [leftEdge]. */
    private val ground = FloatArray(bins)

    var steps = 0
        private set

    /** True once everything that fell lies still, or the fall has gone on long enough. */
    var finished = false
        private set

    /** Where things hit the ground during the last step, and how hard: at most [MOST_IMPACTS], for the dust. */
    val impactX = FloatArray(MOST_IMPACTS)
    val impactY = FloatArray(MOST_IMPACTS)
    val impactSpeed = FloatArray(MOST_IMPACTS)
    var impacts = 0
        private set

    /** The height of the ground, with what has come to rest on it, under [atX]. */
    fun groundAt(atX: Float): Float = ground[binOf(atX)]

    fun step() {
        impacts = 0
        if (finished) return
        for (i in x.indices) {
            if (pinned[i]) continue
            val vx = (x[i] - previousX[i]) * DRAG
            val vy = (y[i] - previousY[i]) * DRAG
            previousX[i] = x[i]
            previousY[i] = y[i]
            x[i] += vx
            y[i] += vy - GRAVITY * FALL_STEP_SECONDS * FALL_STEP_SECONDS
        }
        repeat(RELAXATIONS) { pass ->
            for (body in bodies) if (body.from != body.to) keepLength(body)
            for (i in x.indices) land(i, record = pass == 0)
        }
        var moving = false
        for (body in bodies) {
            if (body.settled || (pinned[body.from] && pinned[body.to])) continue
            if (isStill(body)) {
                body.stillFor++
                if (body.stillFor >= STILL_STEPS) settle(body) else moving = true
            } else {
                body.stillFor = 0
                moving = true
            }
        }
        steps++
        if (!moving || steps >= MOST_STEPS) finished = true
    }

    private fun binOf(atX: Float): Int = ((atX - leftEdge) / BIN).toInt().coerceIn(0, ground.size - 1)

    /** Puts a point that went into the ground back on it, where it slides to a stop and does not bounce. */
    private fun land(
        i: Int,
        record: Boolean,
    ) {
        if (pinned[i]) return
        val floor = ground[binOf(x[i])]
        if (y[i] >= floor) return
        val speed = previousY[i] - y[i]
        if (record && speed > IMPACT_SPEED && impacts < MOST_IMPACTS) {
            impactX[impacts] = x[i]
            impactY[impacts] = floor
            impactSpeed[impacts] = speed
            impacts++
        }
        y[i] = floor
        previousX[i] = x[i] - (x[i] - previousX[i]) * GROUND_SLIDE
        previousY[i] = floor
    }

    private fun isStill(body: FallBody): Boolean = isStill(body.from) && isStill(body.to)

    private fun isStill(i: Int): Boolean {
        if (pinned[i]) return true
        val moved = abs(x[i] - previousX[i]) + abs(y[i] - previousY[i])
        return moved < STILL_MOVE && y[i] - ground[binOf(x[i])] < RESTING_GAP
    }

    /** A body that lies still stays where it is from now on, and what lands on it later lies higher. */
    private fun settle(body: FallBody) {
        body.settled = true
        pinned[body.from] = true
        pinned[body.to] = true
        previousX[body.from] = x[body.from]
        previousY[body.from] = y[body.from]
        previousX[body.to] = x[body.to]
        previousY[body.to] = y[body.to]
        if (body.hidden) return
        // Only what lies flat is something a later piece can lie on; a bar on end or aslant adds nothing.
        if (abs(y[body.to] - y[body.from]) > FLAT_ENOUGH) return
        val first = binOf(min(x[body.from], x[body.to]))
        val last = binOf(max(x[body.from], x[body.to]))
        val top = (y[body.from] + y[body.to]) / 2f + body.thickness
        // The ground under it rises to its top, and by no more than a body is thick: a pile grows a layer at a time.
        for (bin in first..last) {
            val raised = min(top, ground[bin] + body.thickness).coerceAtMost(MOST_PILE)
            if (ground[bin] < raised) ground[bin] = raised
        }
    }

    private fun keepLength(body: FallBody) {
        val a = body.from
        val b = body.to
        val aMoves = !pinned[a]
        val bMoves = !pinned[b]
        if (!aMoves && !bMoves) return
        val dx = x[b] - x[a]
        val dy = y[b] - y[a]
        val distance = sqrt(dx * dx + dy * dy)
        if (distance < TINY) return
        val off = (distance - body.length) / distance
        val share = if (aMoves && bMoves) HALF else 1f
        if (aMoves) {
            x[a] += dx * off * share
            y[a] += dy * off * share
        }
        if (bMoves) {
            x[b] -= dx * off * share
            y[b] -= dy * off * share
        }
    }

    companion object {
        /** The width of a strip of the ground's profile, in cells. */
        const val BIN = 0.25f
        const val MOST_IMPACTS = 8
        private const val GRAVITY = 26f
        private const val DRAG = 0.992f

        /** How much of its sideways movement a point keeps on the ground: enough to slide flat, not to skate. */
        private const val GROUND_SLIDE = 0.55f
        private const val RELAXATIONS = 6
        private const val HALF = 0.5f
        private const val TINY = 1e-5f
        private const val IMPACT_SPEED = 0.05f
        private const val STILL_MOVE = 0.004f
        private const val RESTING_GAP = 0.03f
        private const val STILL_STEPS = 14
        private const val FLAT_ENOUGH = 0.25f
        private const val MOST_PILE = 1.6f

        /** The longest a fall lasts: six seconds. */
        private const val MOST_STEPS = 360
    }
}

/** The fixed rate the fall is stepped at. */
const val FALL_STEP_SECONDS = 1f / 60f

/**
 * The fall of [parts] of [level] from where the last solved step [last] left them, with the parts
 * in [brokenIds] already broken, after a collapse of [kind].
 */
fun fallOf(
    level: GameLevel,
    parts: List<GamePart>,
    last: RunStep?,
    brokenIds: Set<String>,
    kind: CollapseKind?,
    /** How much larger than solved the movements of [last] are shown, so the fall starts from what is on screen. */
    exaggeration: Float = 1f,
): FallSimulation {
    // The structure stays up only when the test ended because something it carried fell AND nothing but
    // beams broke: a floor that went through its beam leaves the frame standing. With a column, a brace
    // or a wall gone, a building left hanging in the air would be the stranger picture, so it comes down.
    val onlyBeamsBroke = parts.none { it.id in brokenIds && it.type.kind != PartKind.BEAM }
    val carriedFell = kind == CollapseKind.FLOOR_FELL || kind == CollapseKind.LOAD_FELL
    val structureFalls = !(carriedFell && onlyBeamsBroke)
    val shift = last?.shifts.orEmpty().associateBy { it.at }
    val build = FallBuilder(level, structureFalls, seedOf(parts))

    fun moved(joint: GridPoint): Pair<Float, Float> {
        val own = shift[joint]
        if (own != null) return own.dx.toFloat() * exaggeration to own.dy.toFloat() * exaggeration
        // A point along a beam moves as the beam does between its ends.
        for (part in parts) {
            if (part.type.kind != PartKind.BEAM || part.a.y != joint.y) continue
            if (joint.x !in min(part.a.x, part.b.x)..max(part.a.x, part.b.x)) continue
            val a = shift[part.a] ?: continue
            val b = shift[part.b] ?: continue
            val t = (joint.x - part.a.x).toFloat() / (part.b.x - part.a.x)
            return ((a.dx + (b.dx - a.dx) * t) * exaggeration).toFloat() to
                ((a.dy + (b.dy - a.dy) * t) * exaggeration).toFloat()
        }
        return 0f to 0f
    }
    for (joint in parts.flatMap { it.shownCorners() }.distinct()) {
        val (dx, dy) = moved(joint)
        build.joint(joint, joint.x + dx, joint.y + dy)
    }
    for (part in parts) build.part(part, broken = part.id in brokenIds)
    for (floor in level.floors) {
        for (cell in floor.fromX until floor.toX) {
            val beam =
                parts.firstOrNull {
                    it.type.kind == PartKind.BEAM && it.a.y == floor.y &&
                        min(it.a.x, it.b.x) <= cell && max(it.a.x, it.b.x) >= cell + 1
                }
            val (leftX, leftY) = moved(GridPoint(cell, floor.y))
            val (rightX, rightY) = moved(GridPoint(cell + 1, floor.y))
            build.slab(
                cell + leftX,
                floor.y + leftY,
                cell + 1 + rightX,
                floor.y + rightY,
                falls = structureFalls || beam == null || beam.id in brokenIds,
            )
        }
    }
    for (load in level.pointLoads) {
        val (dx, dy) = moved(load.at)
        build.load(load.at.x + dx, load.at.y + dy, falls = structureFalls || kind == CollapseKind.LOAD_FELL)
    }
    // The lean the test ended with is carried on as the first movement of the fall.
    val lean = shift.values.sumOf { it.dx }
    val side = if (lean != 0.0) (if (lean < 0) -1f else 1f) else (if (seedOf(parts) % 2 == 0) 1f else -1f)
    return build.done(side * FIRST_PUSH * (if (kind == CollapseKind.OVERWHELMED) WHOLE_PUSH else 1f))
}

/** Gathers the points and bodies of a fall. */
private class FallBuilder(
    private val level: GameLevel,
    private val structureFalls: Boolean,
    seed: Int,
) {
    private val xs = ArrayList<Float>()
    private val ys = ArrayList<Float>()
    private val pins = ArrayList<Boolean>()
    private val kickX = ArrayList<Float>()
    private val kickY = ArrayList<Float>()
    private val bodies = ArrayList<FallBody>()
    private val pointOf = HashMap<GridPoint, Int>()
    private var state = seed

    private fun point(
        x: Float,
        y: Float,
        pinned: Boolean,
        kicked: Boolean = false,
    ): Int {
        xs += x
        ys += y
        pins += pinned
        // A loose piece leaves with a small push of its own, drawn from a fixed sequence.
        kickX += if (kicked) (random() - HALF) * PIECE_KICK else 0f
        kickY += if (kicked) random() * PIECE_KICK * HALF else 0f
        return xs.size - 1
    }

    fun joint(
        at: GridPoint,
        x: Float,
        y: Float,
    ) {
        pointOf[at] = point(x, y, pinned = !structureFalls)
    }

    private fun bar(
        kind: FallBodyKind,
        partId: String?,
        a: Int,
        b: Int,
        thickness: Float,
        hidden: Boolean = false,
    ) {
        val dx = xs[b] - xs[a]
        val dy = ys[b] - ys[a]
        bodies += FallBody(kind, partId, a, b, sqrt(dx * dx + dy * dy), thickness, hidden)
    }

    fun part(
        part: GamePart,
        broken: Boolean,
    ) {
        val a = pointOf.getValue(part.a)
        val b = pointOf.getValue(part.b)
        val thickness = thicknessOf(part.type)
        when {
            part.type.kind == PartKind.WALL -> {
                val c = pointOf.getValue(GridPoint(part.b.x, part.a.y))
                val d = pointOf.getValue(GridPoint(part.a.x, part.b.y))
                if (broken) {
                    // A broken wall comes apart into its four edges, each a loose bar.
                    for ((from, to) in listOf(a to c, c to b, b to d, d to a)) pieces(part.id, from, to, PANEL_EDGE, 2)
                } else {
                    for ((from, to) in listOf(
                        a to c,
                        c to b,
                        b to d,
                        d to a,
                    )) {
                        bar(FallBodyKind.PART, part.id, from, to, PANEL_EDGE)
                    }
                    bar(FallBodyKind.PART, part.id, a, b, 0f, hidden = true)
                    bar(FallBodyKind.PART, part.id, c, d, 0f, hidden = true)
                }
            }

            broken -> {
                pieces(
                    part.id,
                    a,
                    b,
                    thickness,
                    (part.length / PIECE_LENGTH).roundToInt().coerceIn(LEAST_PIECES, MOST_PIECES),
                )
            }

            else -> {
                bar(FallBodyKind.PART, part.id, a, b, thickness)
            }
        }
    }

    /** The bar from [a] to [b] as [count] pieces with small gaps: the end ones still hang from their joints. */
    private fun pieces(
        partId: String,
        a: Int,
        b: Int,
        thickness: Float,
        count: Int,
    ) {
        for (i in 0 until count) {
            val start = i / count.toFloat() + if (i == 0) 0f else PIECE_GAP
            val end = (i + 1) / count.toFloat() - if (i == count - 1) 0f else PIECE_GAP
            val from =
                if (i ==
                    0
                ) {
                    a
                } else {
                    point(along(a, b, start, true), along(a, b, start, false), false, kicked = true)
                }
            val to =
                if (i ==
                    count - 1
                ) {
                    b
                } else {
                    point(along(a, b, end, true), along(a, b, end, false), false, kicked = true)
                }
            bar(FallBodyKind.PIECE, partId, from, to, thickness)
        }
    }

    private fun along(
        a: Int,
        b: Int,
        t: Float,
        horizontal: Boolean,
    ): Float = if (horizontal) xs[a] + (xs[b] - xs[a]) * t else ys[a] + (ys[b] - ys[a]) * t

    fun slab(
        leftX: Float,
        leftY: Float,
        rightX: Float,
        rightY: Float,
        falls: Boolean,
    ) {
        // A slab is a little shorter than its cell, so that neighbours fall as slabs and not as one sheet.
        val inset = (rightX - leftX) * SLAB_GAP
        val a = point(leftX + inset, leftY + SLAB_LIFT, !falls)
        val b = point(rightX - inset, rightY + SLAB_LIFT, !falls)
        bar(FallBodyKind.SLAB, null, a, b, SLAB_THICKNESS)
    }

    fun load(
        x: Float,
        y: Float,
        falls: Boolean,
    ) {
        val at = point(x, y + SLAB_LIFT, !falls)
        bodies += FallBody(FallBodyKind.LOAD, null, at, at, 0f, LOAD_THICKNESS)
    }

    fun done(push: Float): FallSimulation {
        val x = xs.toFloatArray()
        val y = ys.toFloatArray()
        val tall = level.height.coerceAtLeast(1)
        val previousX = FloatArray(x.size) { i -> if (pins[i]) x[i] else x[i] - push * (y[i] / tall) - kickX[i] }
        val previousY = FloatArray(y.size) { i -> if (pins[i]) y[i] else y[i] - kickY[i] }
        val bins = ((level.width + 2 * GROUND_MARGIN) / FallSimulation.BIN).toInt() + 1
        return FallSimulation(x, y, previousX, previousY, pins.toBooleanArray(), bodies, pointOf, -GROUND_MARGIN, bins)
    }

    /** The next number between 0 and 1 of a fixed sequence. */
    private fun random(): Float {
        state = state * LCG_A + LCG_C
        return ((state ushr LCG_SHIFT) and LCG_MASK) / (LCG_MASK + 1).toFloat()
    }
}

/** A number fixed by the parts of a build, so that what is drawn from it is the same for the same build. */
private fun seedOf(parts: List<GamePart>): Int {
    var mix = SEED
    for (part in parts) {
        mix = mix * MULTIPLIER + part.a.x * 3 + part.a.y * 5 + part.b.x * 7 + part.b.y * 11 + part.type.ordinal
    }
    return mix and Int.MAX_VALUE
}

private const val FIRST_PUSH = 0.035f
private const val WHOLE_PUSH = 3f
private const val SEED = 17
private const val MULTIPLIER = 31
private const val HALF = 0.5f
private const val PIECE_KICK = 0.05f
private const val PIECE_LENGTH = 0.8
private const val LEAST_PIECES = 3
private const val MOST_PIECES = 5
private const val PIECE_GAP = 0.03f
private const val PANEL_EDGE = 0.05f
private const val SLAB_GAP = 0.04f
private const val SLAB_LIFT = 0.1f
private const val SLAB_THICKNESS = 0.2f
private const val LOAD_THICKNESS = 0.5f
private const val GROUND_MARGIN = 6f
private const val LCG_A = 1_103_515_245
private const val LCG_C = 12_345
private const val LCG_SHIFT = 8
private const val LCG_MASK = 0xFFFF
