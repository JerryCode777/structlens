package io.github.jerrycode777.structlens.features.game

import kotlin.math.PI
import kotlin.math.sin

/*
 * How the wind is seen while a wind step of a test plays: decoration only, the same in every view. It
 * blows towards the positive end of the step's axis, as the engine pushes: along X to the right, along
 * Y away from the front. Nothing here is measured; it only shows that the wind is blowing, even on a
 * building that hardly moves.
 */

/** How long one gust takes, from calm to strong and back. */
internal const val WIND_GUST_SECONDS = 1.8f

/** How long one flap of a flag or a crown takes. */
internal const val WIND_FLUTTER_SECONDS = 0.25f

/** How strongly the wind blows, from 0 to 1, [seconds] into the wind: a steady breeze with gusts on top. */
internal fun windGust(seconds: Float): Float {
    val turn = 2 * PI.toFloat()
    val slow = sin(seconds / WIND_GUST_SECONDS * turn) * HALF + HALF
    // A second, shorter wave, so the gusts do not come like a clock.
    val quick = sin(seconds / WIND_GUST_SECONDS * GUST_RATIO * turn + 1f) * HALF + HALF
    val gust = slow * SLOW_SHARE + quick * (1f - SLOW_SHARE)
    return (BREEZE + (1f - BREEZE) * gust * gust).coerceIn(0f, 1f)
}

/** How a flag or a crown flaps, from -1 to 1, [seconds] into the wind: faster than the gusts, as large as they are. */
internal fun windFlutter(seconds: Float): Float =
    sin(seconds / WIND_FLUTTER_SECONDS * 2 * PI.toFloat()) * windGust(seconds)

private const val HALF = 0.5f
private const val BREEZE = 0.35f
private const val SLOW_SHARE = 0.7f
private const val GUST_RATIO = 2.7f
