package io.github.jerrycode777.structlens.core.location

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min

/** A place on the map, in degrees. Used only to draw and to tap; a building's position is never stored. */
data class GeoPoint(
    val longitude: Double,
    val latitude: Double,
)

/** The simplified outline of one department: a single closed ring. */
class DepartmentOutline(
    val department: PeruDepartment,
    val ring: List<GeoPoint>,
) {
    /** True when [point] is inside the ring. Even-odd rule; a point exactly on the border may go either way. */
    operator fun contains(point: GeoPoint): Boolean {
        var inside = false
        var previous = ring.last()
        for (current in ring) {
            val crosses = (current.latitude > point.latitude) != (previous.latitude > point.latitude)
            if (crosses) {
                val along = (point.latitude - current.latitude) / (previous.latitude - current.latitude)
                val edgeLongitude = current.longitude + along * (previous.longitude - current.longitude)
                if (point.longitude < edgeLongitude) inside = !inside
            }
            previous = current
        }
        return inside
    }

    /** Distance in degrees from [point] to the nearest edge of the ring. */
    fun distanceTo(point: GeoPoint): Double {
        var nearest = Double.MAX_VALUE
        var previous = ring.last()
        for (current in ring) {
            nearest = min(nearest, distanceToSegment(point, previous, current))
            previous = current
        }
        return nearest
    }
}

/**
 * The map of Peru the location picker draws: one outline per department, and the pure functions
 * that say which department a point belongs to. No network, no tiles, no map library.
 */
object PeruMap {
    /** Outlines in the order of [PeruDivisions.departments]. */
    val outlines: List<DepartmentOutline> by lazy {
        PeruDivisions.departments.map { department ->
            val ring =
                PERU_OUTLINE_DATA
                    .getValue(department.code)
                    .split(' ')
                    .map { pair ->
                        val (longitude, latitude) = pair.split(',')
                        GeoPoint(longitude.toInt() / HUNDREDTHS, latitude.toInt() / HUNDREDTHS)
                    }
            DepartmentOutline(department, ring)
        }
    }

    /** Where each department's name goes, by department code. Worked out once. */
    val labelSpots: Map<String, LabelSpot> by lazy { outlines.associate { it.department.code to it.labelSpot() } }

    val west: Double by lazy { outlines.minOf { outline -> outline.ring.minOf { it.longitude } } }
    val east: Double by lazy { outlines.maxOf { outline -> outline.ring.maxOf { it.longitude } } }
    val south: Double by lazy { outlines.minOf { outline -> outline.ring.minOf { it.latitude } } }
    val north: Double by lazy { outlines.maxOf { outline -> outline.ring.maxOf { it.latitude } } }

    /** The department whose outline contains [point], or null when the point is outside all of them. */
    fun departmentAt(point: GeoPoint): PeruDepartment? = outlines.firstOrNull { point in it }?.department

    /**
     * The department a tap at [point] means: the one that contains it or, when the tap landed just
     * outside the country (on the sea next to the coast, say), the one whose border is nearest
     * within [toleranceDegrees]. Null when the tap is farther away than that.
     */
    fun departmentNear(
        point: GeoPoint,
        toleranceDegrees: Double,
    ): PeruDepartment? =
        departmentAt(point)
            ?: outlines
                .map { it to it.distanceTo(point) }
                .filter { (_, distance) -> distance <= toleranceDegrees }
                .minByOrNull { (_, distance) -> distance }
                ?.first
                ?.department

    private const val HUNDREDTHS = 100.0
}

/**
 * Fits the map of Peru into a drawing area of [width] by [height], centred and without distortion.
 * Longitudes are narrowed by the cosine of the country's middle latitude, which is all the
 * projection a map of this size needs. Positions are in the units of the drawing area, with y
 * growing downwards.
 */
class PeruMapProjection(
    width: Float,
    height: Float,
    padding: Float = 0f,
) {
    private val scale = min((width - 2 * padding) / MAP_WIDTH, (height - 2 * padding) / MAP_HEIGHT)
    private val left = (width - MAP_WIDTH * scale) / 2
    private val top = (height - MAP_HEIGHT * scale) / 2

    /** How many units of the drawing area one degree of latitude takes. */
    val unitsPerDegree: Float
        get() = scale

    fun x(point: GeoPoint): Float = left + ((point.longitude - PeruMap.west) * LONGITUDE_FACTOR).toFloat() * scale

    fun y(point: GeoPoint): Float = top + (PeruMap.north - point.latitude).toFloat() * scale

    /** How many units of the drawing area one degree of longitude takes: fewer than a degree of latitude. */
    val unitsPerDegreeOfLongitude: Float
        get() = scale * LONGITUDE_FACTOR.toFloat()

    /** The place drawn at ([x], [y]). */
    fun pointAt(
        x: Float,
        y: Float,
    ): GeoPoint =
        GeoPoint(
            longitude = PeruMap.west + (x - left) / scale / LONGITUDE_FACTOR,
            latitude = PeruMap.north - (y - top) / scale,
        )

    companion object {
        private val LONGITUDE_FACTOR = cos((PeruMap.north + PeruMap.south) / 2 * PI / 180)
        private val MAP_WIDTH = ((PeruMap.east - PeruMap.west) * LONGITUDE_FACTOR).toFloat()
        private val MAP_HEIGHT = (PeruMap.north - PeruMap.south).toFloat()

        /** Width divided by height of the map: the shape of the area it fills exactly. */
        val ASPECT_RATIO: Float = MAP_WIDTH / MAP_HEIGHT
    }
}

private fun distanceToSegment(
    point: GeoPoint,
    start: GeoPoint,
    end: GeoPoint,
): Double {
    val dx = end.longitude - start.longitude
    val dy = end.latitude - start.latitude
    val lengthSquared = dx * dx + dy * dy
    val along =
        if (lengthSquared == 0.0) {
            0.0
        } else {
            (((point.longitude - start.longitude) * dx + (point.latitude - start.latitude) * dy) / lengthSquared)
                .coerceIn(0.0, 1.0)
        }
    return hypot(point.longitude - (start.longitude + along * dx), point.latitude - (start.latitude + along * dy))
}
