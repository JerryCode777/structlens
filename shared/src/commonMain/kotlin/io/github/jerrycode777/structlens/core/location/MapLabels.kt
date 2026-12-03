package io.github.jerrycode777.structlens.core.location

import kotlin.math.max
import kotlin.math.min

/** Where the name of a department goes, and how much room there is for it. */
class LabelSpot(
    /** The place inside the department that is farthest from its border. */
    val anchor: GeoPoint,
    /** Distance in degrees from [anchor] to the nearest border: half the height a label can take. */
    val clearance: Double,
    /** How far the department reaches west and east of [anchor] along its latitude, in degrees of longitude. */
    val reachWest: Double,
    val reachEast: Double,
)

/** How a department is named on the map at the current size. */
enum class MapLabel {
    /** The whole name. */
    FULL,

    /** The three letters of its code. */
    SHORT,

    /** No room: the name is left out. The list still has it. */
    NONE,
}

/**
 * The spot for the name of this department. Found by trying a grid of places inside the outline and
 * keeping the one farthest from the border, so the name sits in the widest part and not on a
 * border, even in a department shaped like an L.
 */
fun DepartmentOutline.labelSpot(): LabelSpot {
    val west = ring.minOf { it.longitude }
    val east = ring.maxOf { it.longitude }
    val south = ring.minOf { it.latitude }
    val north = ring.maxOf { it.latitude }
    var best = GeoPoint((west + east) / 2, (south + north) / 2)
    var bestClearance = -1.0
    for (row in 1 until LABEL_GRID) {
        for (column in 1 until LABEL_GRID) {
            val candidate =
                GeoPoint(west + (east - west) * column / LABEL_GRID, south + (north - south) * row / LABEL_GRID)
            if (candidate !in this) continue
            val clearance = distanceTo(candidate)
            if (clearance > bestClearance) {
                best = candidate
                bestClearance = clearance
            }
        }
    }
    val (reachWest, reachEast) = reachAlongLatitude(best)
    return LabelSpot(best, max(bestClearance, 0.0), reachWest, reachEast)
}

/** How far the outline goes west and east of [point] before the first border, along the latitude of [point]. */
private fun DepartmentOutline.reachAlongLatitude(point: GeoPoint): Pair<Double, Double> {
    var west = Double.MAX_VALUE
    var east = Double.MAX_VALUE
    var previous = ring.last()
    for (current in ring) {
        val crosses = (current.latitude > point.latitude) != (previous.latitude > point.latitude)
        if (crosses) {
            val along = (point.latitude - current.latitude) / (previous.latitude - current.latitude)
            val crossing = current.longitude + along * (previous.longitude - current.longitude)
            if (crossing <= point.longitude) west = min(west, point.longitude - crossing)
            if (crossing >= point.longitude) east = min(east, crossing - point.longitude)
        }
        previous = current
    }
    return (if (west == Double.MAX_VALUE) 0.0 else west) to (if (east == Double.MAX_VALUE) 0.0 else east)
}

/**
 * Chooses how to name a department that has [roomWidth] by [roomHeight] for its name, all in the
 * same units: the whole name if it fits, its code if only that fits, nothing otherwise. Below
 * [minimumHeight] of room nothing is written at all, so a sliver never gets a cramped label.
 */
fun chooseMapLabel(
    roomWidth: Float,
    roomHeight: Float,
    fullWidth: Float,
    shortWidth: Float,
    textHeight: Float,
    minimumHeight: Float = textHeight,
): MapLabel =
    when {
        roomHeight < minimumHeight || roomHeight < textHeight -> MapLabel.NONE
        fullWidth <= roomWidth -> MapLabel.FULL
        shortWidth <= roomWidth -> MapLabel.SHORT
        else -> MapLabel.NONE
    }

private const val LABEL_GRID = 16
