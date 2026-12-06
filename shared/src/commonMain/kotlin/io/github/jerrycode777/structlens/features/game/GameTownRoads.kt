package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.input.key.Key

/*
 * The roads of the town and how the engineer walks them. The main road runs past the chapters and the
 * levels; at its start a crossroads, where a side street branches off to the player's own neighbourhood:
 * their real home and the free site. The engineer walks along a road, and between the two roads always
 * through the crossroads, never across the grass.
 */

/** A way the engineer can be walked from where they stand: along the main road, or along the side street. */
internal enum class TownWay {
    /** Along the main road, on to the next level. */
    MAIN_FORWARD,

    /** Along the main road, back towards the crossroads. */
    MAIN_BACK,

    /** From the crossroads into the side street, and on along it. */
    SIDE_IN,

    /** Along the side street, back towards the crossroads. */
    SIDE_OUT,
}

/**
 * The roads of the town as stops, each the index of a slot of the map: [main] along the main road in
 * order, [side] along the side street from the crossroads, and the [crossroads] where they meet, null when
 * there is no side street. The [signs] are walked past but never stopped at.
 */
internal class TownRoads(
    private val main: List<Int>,
    private val side: List<Int>,
    private val crossroads: Int?,
    private val signs: Set<Int> = emptySet(),
) {
    /** Whether the stop at [index] is on the side street. */
    fun onSideStreet(index: Int): Boolean = index in side

    /**
     * The stops walked past from [from] to [to], both included, in order: along one road, or back to the
     * crossroads and out along the other.
     */
    fun route(
        from: Int,
        to: Int,
    ): List<Int> {
        val there = fromStart(from)
        val back = fromStart(to)
        val shared = there.zip(back).takeWhile { (a, b) -> a == b }.size
        if (shared == 0) return listOf(from, to).distinct()
        return there.drop(shared - 1).reversed() + back.drop(shared)
    }

    /** The next stop from [from] the [way] given, past any signs; null when there is none that way. */
    fun next(
        from: Int,
        way: TownWay,
    ): Int? {
        val road = if (way == TownWay.MAIN_FORWARD || way == TownWay.MAIN_BACK) main else side
        val at =
            if (crossroads != null && from == crossroads) {
                -1
            } else {
                road.indexOf(from).takeIf { it >= 0 } ?: return null
            }
        return if (way == TownWay.MAIN_FORWARD || way == TownWay.SIDE_IN) {
            road.drop(at + 1).firstOrNull { it !in signs }
        } else {
            road.take(at.coerceAtLeast(0)).lastOrNull { it !in signs } ?: crossroads?.takeIf { at >= 0 }
        }
    }

    /** The stops from the start of the roads to [index]: from the crossroads, when there is one. */
    private fun fromStart(index: Int): List<Int> {
        if (crossroads != null && index == crossroads) return listOf(index)
        val head = listOfNotNull(crossroads)
        val onSide = side.indexOf(index)
        if (onSide >= 0) return head + side.take(onSide + 1)
        val onMain = main.indexOf(index)
        if (onMain >= 0) return head + main.take(onMain + 1)
        return emptyList()
    }
}

/**
 * The way an arrow key walks the engineer: by where it points on the screen. Along a street that [lying]
 * runs to the right, right and left walk the main road and down and up the side street below it; up a
 * road that climbs, up and down walk the main road and right and left the side street beside it.
 */
internal fun townWayOf(
    key: Key,
    lying: Boolean,
): TownWay? =
    when (key) {
        Key.DirectionRight -> if (lying) TownWay.MAIN_FORWARD else TownWay.SIDE_IN
        Key.DirectionLeft -> if (lying) TownWay.MAIN_BACK else TownWay.SIDE_OUT
        Key.DirectionDown -> if (lying) TownWay.SIDE_IN else TownWay.MAIN_BACK
        Key.DirectionUp -> if (lying) TownWay.SIDE_OUT else TownWay.MAIN_FORWARD
        else -> null
    }

/** Where the arrow of [this] way points on the screen, in degrees clockwise from the right. */
internal fun TownWay.degrees(lying: Boolean): Float =
    when (this) {
        TownWay.MAIN_FORWARD -> if (lying) ARROW_RIGHT else ARROW_UP
        TownWay.MAIN_BACK -> if (lying) ARROW_LEFT else ARROW_DOWN
        TownWay.SIDE_IN -> if (lying) ARROW_DOWN else ARROW_RIGHT
        TownWay.SIDE_OUT -> if (lying) ARROW_UP else ARROW_LEFT
    }

internal const val ARROW_RIGHT = 0f
internal const val ARROW_DOWN = 90f
internal const val ARROW_LEFT = 180f
internal const val ARROW_UP = 270f
