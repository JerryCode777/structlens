package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.RunStep
import kotlin.math.sqrt

/*
 * The fall of a structure that could not stand. THIS IS DECORATION. The test of the game ends at
 * the last state it really solved; what happens after "it cannot stand" is not worked out by
 * anything, and this file only makes it look like a fall: joints as points, parts as sticks that
 * keep their length, gravity and a ground. It decides no result and no star.
 *
 * It is deterministic: the same level, build and last step always fall the same way, so a test can
 * say where things end up. Its state is plain arrays, stepped at a fixed rate, with nothing
 * allocated while it runs.
 */

/** One stick of the fall: the part it shows, and between which two points. */
class FallStick(
    val partId: String,
    val from: Int,
    val to: Int,
    /** True for a piece of a part that broke: it hangs from one joint and is free at its other end. */
    val broken: Boolean,
    internal val length: Float,
)

/**
 * The falling structure, in cells with y up and the ground at zero. Make one with [fallOf] and
 * call [step] at [FALL_STEP_SECONDS].
 */
class FallSimulation internal constructor(
    val x: FloatArray,
    val y: FloatArray,
    private val previousX: FloatArray,
    private val previousY: FloatArray,
    private val pinned: BooleanArray,
    val sticks: List<FallStick>,
    /** Which point each joint of the grid became. */
    val pointOf: Map<GridPoint, Int>,
) {
    var steps = 0
        private set

    /** How fast the fastest point still moves, in cells a step: near zero once everything lies still. */
    var unrest = 0f
        private set

    fun step() {
        var fastest = 0f
        for (i in x.indices) {
            if (pinned[i]) continue
            val vx = (x[i] - previousX[i]) * DRAG
            val vy = (y[i] - previousY[i]) * DRAG
            previousX[i] = x[i]
            previousY[i] = y[i]
            x[i] += vx
            y[i] += vy - GRAVITY * FALL_STEP_SECONDS * FALL_STEP_SECONDS
        }
        repeat(RELAXATIONS) {
            for (stick in sticks) keepLength(stick)
            for (i in x.indices) {
                if (y[i] < 0f && !pinned[i]) {
                    y[i] = 0f
                    // On the ground a point slides to a stop and does not bounce back up.
                    previousX[i] = x[i] - (x[i] - previousX[i]) * GROUND_SLIDE
                    previousY[i] = 0f
                }
            }
        }
        for (i in x.indices) {
            val moved =
                sqrt((x[i] - previousX[i]) * (x[i] - previousX[i]) + (y[i] - previousY[i]) * (y[i] - previousY[i]))
            if (moved > fastest) fastest = moved
        }
        unrest = fastest
        steps++
    }

    private fun keepLength(stick: FallStick) {
        val a = stick.from
        val b = stick.to
        val dx = x[b] - x[a]
        val dy = y[b] - y[a]
        val distance = sqrt(dx * dx + dy * dy)
        if (distance < TINY) return
        val off = (distance - stick.length) / distance
        val aMoves = !pinned[a]
        val bMoves = !pinned[b]
        if (!aMoves && !bMoves) return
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

    private companion object {
        const val GRAVITY = 26f
        const val DRAG = 0.992f
        const val GROUND_SLIDE = 0.35f
        const val RELAXATIONS = 5
        const val HALF = 0.5f
        const val TINY = 1e-5f
    }
}

/** The fixed rate the fall is stepped at. */
const val FALL_STEP_SECONDS = 1f / 60f

/**
 * The fall of [parts] of [level] from where the last solved step [last] left them, with the parts
 * in [brokenIds] already broken in two. Foundations hold the feet that stand on them, as hinges;
 * every other joint is free. Where the test found the structure already leaning, it goes on that
 * way; where it was upright, the side it falls to comes from the build itself, never from chance.
 */
fun fallOf(
    level: GameLevel,
    parts: List<GamePart>,
    last: RunStep?,
    brokenIds: Set<String>,
    /** How much larger than solved the movements of [last] are shown, so the fall starts from what is on screen. */
    exaggeration: Float = 1f,
    /** True when the structure was overwhelmed all at once: then nothing holds, not even its feet. */
    wholly: Boolean = false,
): FallSimulation {
    val shift = last?.shifts.orEmpty().associateBy { it.at }
    val joints = parts.flatMap { it.fallCorners() }.distinct()
    val xs = ArrayList<Float>()
    val ys = ArrayList<Float>()
    val pins = ArrayList<Boolean>()
    val pointOf = HashMap<GridPoint, Int>()
    for (joint in joints) {
        pointOf[joint] = xs.size
        xs += joint.x + (shift[joint]?.dx ?: 0.0).toFloat() * exaggeration
        ys += joint.y + (shift[joint]?.dy ?: 0.0).toFloat() * exaggeration
        pins += !wholly && joint.y == 0 && joint in level.foundations
    }
    val sticks = ArrayList<FallStick>()

    fun stick(
        id: String,
        a: Int,
        b: Int,
        broken: Boolean,
    ) {
        val dx = xs[b] - xs[a]
        val dy = ys[b] - ys[a]
        sticks += FallStick(id, a, b, broken, sqrt(dx * dx + dy * dy))
    }
    for (part in parts) {
        val a = pointOf.getValue(part.a)
        val b = pointOf.getValue(part.b)
        when {
            part.id in brokenIds -> {
                // Two pieces that meet nowhere: each hangs from its joint with a free end of its own.
                for (end in listOf(a, b)) {
                    val other = if (end == a) b else a
                    xs += xs[end] + (xs[other] - xs[end]) * BROKEN_PIECE
                    ys += ys[end] + (ys[other] - ys[end]) * BROKEN_PIECE
                    pins += false
                    stick(part.id, end, xs.size - 1, broken = true)
                }
            }

            part.type.kind == PartKind.WALL -> {
                val c = pointOf.getValue(GridPoint(part.a.x, part.b.y))
                val d = pointOf.getValue(GridPoint(part.b.x, part.a.y))
                // A wall falls as a panel: its edges and its two diagonals keep it in one piece.
                for ((from, to) in listOf(
                    a to c,
                    c to b,
                    b to d,
                    d to a,
                    a to b,
                    c to d,
                )) {
                    stick(part.id, from, to, false)
                }
            }

            else -> {
                stick(part.id, a, b, broken = false)
            }
        }
    }
    val x = xs.toFloatArray()
    val y = ys.toFloatArray()
    // The lean the test ended with, carried on as the first movement of the fall.
    val lean = shift.values.sumOf { it.dx }
    val side = if (lean != 0.0) lean.toFloat() else sideOf(parts)
    val push = (if (side < 0f) -1f else 1f) * FIRST_PUSH * (if (wholly) WHOLE_PUSH else 1f)
    val previousX =
        FloatArray(x.size) { i ->
            if (pins[i]) {
                x[i]
            } else {
                x[i] -
                    push * (y[i] / (level.height.coerceAtLeast(1)))
            }
        }
    return FallSimulation(x, y, previousX, y.copyOf(), pins.toBooleanArray(), sticks, pointOf)
}

/** The side a structure with no lean falls to: fixed by its parts, so the same build always falls the same way. */
private fun sideOf(parts: List<GamePart>): Float {
    var mix = SEED
    for (part in parts) {
        mix = mix * MULTIPLIER + part.a.x * 3 + part.a.y * 5 + part.b.x * 7 + part.b.y * 11 + part.type.ordinal
    }
    return if (mix % 2 == 0) 1f else -1f
}

private fun GamePart.fallCorners(): List<GridPoint> =
    if (type.kind == PartKind.WALL) listOf(a, b, GridPoint(a.x, b.y), GridPoint(b.x, a.y)) else listOf(a, b)

private const val BROKEN_PIECE = 0.46f
private const val FIRST_PUSH = 0.035f
private const val WHOLE_PUSH = 3f
private const val SEED = 17
private const val MULTIPLIER = 31
