package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.windFlutter
import io.github.jerrycode777.structlens.features.game.windGust
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The wind in the 3D view while a wind step of a test plays: streaks drifting through the site along
 * it, the tree's crown leaning and the flag flapping with its gusts. Decoration only: it is drawn from
 * the clock, not from the test, and changes no result.
 */

/**
 * The wind as the view draws it: along [axis], [share] of the level's wind (the test's own share at
 * this step, from 0 to 1, as the frame draws it), [seconds] into it. [still] draws it without motion,
 * for those who asked for less: the streaks stand where they start and nothing flaps.
 */
internal data class Wind3D(
    val axis: Axis,
    val share: Float = 1f,
    val seconds: Float = 0f,
    val still: Boolean = false,
) {
    /** How strongly it blows now, from 0 to 1: the step's share, made to come in gusts. */
    val strength: Float
        get() {
            val share = share.coerceIn(0f, 1f)
            return if (still) share else share * (GUST_FLOOR + (1f - GUST_FLOOR) * windGust(seconds))
        }

    /** How a flag or the crown flaps now, from -1 to 1. */
    val flutter: Float get() = if (still) 0f else share.coerceIn(0f, 1f) * windFlutter(seconds)

    /** Where it blows to, level, in the view's coordinates: plan X to the right, plan Y away from the front. */
    val towardsX: Float get() = if (axis == Axis.X) 1f else 0f
    val towardsZ: Float get() = if (axis == Axis.X) 0f else -1f
}

/** One streak of wind, from its tail [a] to its head [b], drawn [alpha] strong. */
internal data class Streak(
    val a: P3,
    val b: P3,
    val alpha: Float,
)

/**
 * The streaks of [wind] through [scene] now: each runs along the wind at its own height and offset,
 * across the whole site and out again, faded in and out at the ends of its run. Pure: the same wind at
 * the same moment gives the same streaks.
 */
internal fun windStreaks(
    scene: GameScene,
    wind: Wind3D,
): List<Streak> {
    val points = scene.framed.ifEmpty { listOf(P3(0f, 0f, 0f)) }
    val alongX = wind.axis == Axis.X
    // Along the wind and across it, on the level, in the view's coordinates.
    val along = points.map { if (alongX) it.x else -it.z }
    val across = points.map { if (alongX) it.z else it.x }
    val start = along.min() - STREAK_RUN_OUT
    val run = along.max() + STREAK_RUN_OUT - start
    val acrossLow = across.min() - STREAK_SIDE
    val acrossSpan = across.max() + STREAK_SIDE - acrossLow
    val top = points.maxOf { it.y } + STREAK_ABOVE
    val strength = wind.strength
    val length = STREAK_LENGTH * (STREAK_SHORTEST + strength)
    return (0 until STREAKS).map { index ->
        val share = ((index * STREAK_SPEED_SPREAD + noise(index, 0)) % 1f)
        val speed = STREAK_SPEED * (1f - STREAK_SPEED_VARIES / 2 + STREAK_SPEED_VARIES * share)
        val travelled = noise(index, 1) * run + wind.seconds * speed
        val at = travelled - floor(travelled / run) * run
        val head = start + at
        val side = acrossLow + noise(index, 2) * acrossSpan
        val high = STREAK_LOWEST + noise(index, 3) * (top - STREAK_LOWEST)
        val fade = sin(at / run * PI.toFloat())

        fun point(a: Float) = if (alongX) P3(a, high, side) else P3(side, high, -a)
        Streak(point(head - length), point(head), fade * (strength * STREAK_GAIN).coerceAtMost(1f))
    }
}

/**
 * Where a corner ([x], [y], [z]) of the scenery stands in [wind]: the tree's crown leans along the wind
 * the more the higher it is and shivers with the gusts; the flag swings across the wind, the more the
 * farther from its pole at ([poleX], [poleZ]), and droops in a lull. Anything else does not move.
 */
internal fun swayed(
    kind: SolidKind,
    x: Float,
    y: Float,
    z: Float,
    wind: Wind3D,
    poleX: Float = 0f,
    poleZ: Float = 0f,
): P3 =
    when (kind) {
        SolidKind.CROWN -> {
            val lean = (CROWN_LEAN * wind.strength + CROWN_SHIVER * wind.flutter) * (y / CROWN_TOP).coerceIn(0f, 1f)
            P3(x + wind.towardsX * lean, y, z + wind.towardsZ * lean)
        }

        SolidKind.FLAG -> {
            val dx = x - poleX
            val dz = z - poleZ
            val out = (sqrt(dx * dx + dz * dz) / FLAG_OUT).coerceIn(0f, 1f)
            // Across the wind, level: the flag's flap.
            val swing = FLAG_SWING * wind.flutter * out
            val droop = FLAG_DROOP * (1f - wind.strength) * out
            P3(x - wind.towardsZ * swing, y - droop, z + wind.towardsX * swing)
        }

        else -> {
            P3(x, y, z)
        }
    }

/**
 * Draws the streaks of [wind] through [scene]: with [behind], only those farther from the eye than the
 * middle of the building, which the building then covers; without, the rest, over it.
 */
internal fun DrawScope.drawStreaks(
    viewpoint: Viewpoint,
    scene: GameScene,
    wind: Wind3D,
    behind: Boolean,
    ink: Color,
) {
    val middle = viewpoint.depth(scene.centre.x, scene.centre.y, scene.centre.z)
    val width = STREAK_WIDTH * density
    for (streak in windStreaks(scene, wind)) {
        val depthA = viewpoint.depth(streak.a.x, streak.a.y, streak.a.z)
        val depthB = viewpoint.depth(streak.b.x, streak.b.y, streak.b.z)
        if (depthA <= 0f || depthB <= 0f) continue
        if (((depthA + depthB) / 2 > middle) != behind) continue
        val from =
            Offset(
                viewpoint.screenX(streak.a.x, streak.a.y, streak.a.z),
                viewpoint.screenY(streak.a.x, streak.a.y, streak.a.z),
            )
        val to =
            Offset(
                viewpoint.screenX(streak.b.x, streak.b.y, streak.b.z),
                viewpoint.screenY(streak.b.x, streak.b.y, streak.b.z),
            )
        // A faint dark edge first, so the streak shows on a pale sky as well as on the grass.
        drawLine(
            ink,
            from,
            to,
            width + STREAK_EDGE * density * 2,
            StrokeCap.Round,
            alpha =
                streak.alpha * STREAK_EDGE_ALPHA,
        )
        drawLine(STREAK, from, to, width, StrokeCap.Round, alpha = streak.alpha * STREAK_ALPHA)
    }
}

/** A number from 0 to 1 for streak [index] and [salt]: scattered, and the same every time. */
private fun noise(
    index: Int,
    salt: Int,
): Float {
    val v = sin((index * NOISE_A + salt * NOISE_B).toFloat()) * NOISE_C
    return v - floor(v)
}

/** The least of the step's share the wind keeps between its gusts. */
private const val GUST_FLOOR = 0.65f
private const val STREAKS = 30
private const val STREAK_SPEED = 4.5f
private const val STREAK_SPEED_VARIES = 0.5f
private const val STREAK_SPEED_SPREAD = 0.37f
private const val STREAK_LENGTH = 1.3f
private const val STREAK_SHORTEST = 0.4f
private const val STREAK_RUN_OUT = 3f
private const val STREAK_SIDE = 1.5f
private const val STREAK_ABOVE = 0.8f
private const val STREAK_LOWEST = 0.3f

/** How much stronger than the wind a streak is drawn: a light wind still shows. */
private const val STREAK_GAIN = 2.5f
private const val STREAK_ALPHA = 0.9f
private const val STREAK_WIDTH = 2.4f
private const val STREAK_EDGE = 1.2f
private const val STREAK_EDGE_ALPHA = 0.18f
private val STREAK = Color.White
private const val NOISE_A = 12.9898
private const val NOISE_B = 78.233
private const val NOISE_C = 43_758.547f

/** How far the top of the crown leans in the strongest wind, and how much it shivers. */
private const val CROWN_LEAN = 0.35f
private const val CROWN_SHIVER = 0.08f

/** About the height of the top of the crown. */
private const val CROWN_TOP = 3.8f

/** About how far the flag reaches from its pole. */
private const val FLAG_OUT = 0.9f
private const val FLAG_SWING = 0.28f
private const val FLAG_DROOP = 0.35f
