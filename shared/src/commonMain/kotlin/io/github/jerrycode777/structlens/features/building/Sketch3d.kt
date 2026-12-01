package io.github.jerrycode777.structlens.features.building

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The small 3D layer behind the building sketch: vectors, a camera that orbits, and an orthographic
 * projection. It has no Compose in it, so the geometry can be tested on its own.
 *
 * World axes: x runs along the front of the building (to the right when facing it), y is up, and
 * z points out of the front, towards someone standing in the street. One storey is one unit high.
 */

/** A point or a direction in world units. */
internal data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float,
) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)

    operator fun times(factor: Float) = Vec3(x * factor, y * factor, z * factor)

    infix fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    val length: Float
        get() = sqrt(this dot this)

    fun normalized(): Vec3 = length.let { if (it == 0f) this else this * (1f / it) }

    companion object {
        val UP = Vec3(0f, 1f, 0f)
        val FRONT = Vec3(0f, 0f, 1f)
        val BACK = Vec3(0f, 0f, -1f)
        val RIGHT = Vec3(1f, 0f, 0f)
        val LEFT = Vec3(-1f, 0f, 0f)
    }
}

/** A point after the camera: where it lands on the view plane and how near it is. Larger [depth] is nearer. */
internal data class ViewPoint(
    val x: Float,
    val y: Float,
    val depth: Float,
)

/**
 * Where the sketch is looked at from. [yaw] turns the building around its vertical axis and
 * [pitch] tilts the view down onto it, both in radians; [zoom] scales it.
 */
internal data class SketchCamera(
    val yaw: Float = DEFAULT_YAW,
    val pitch: Float = DEFAULT_PITCH,
    val zoom: Float = 1f,
) {
    private val sinYaw = sin(yaw)
    private val cosYaw = cos(yaw)
    private val sinPitch = sin(pitch)
    private val cosPitch = cos(pitch)

    /** [point] in view space: x to the right, y up, depth towards the viewer. No scaling yet. */
    fun view(point: Vec3): ViewPoint {
        val x = point.x * cosYaw + point.z * sinYaw
        val z = -point.x * sinYaw + point.z * cosYaw
        return ViewPoint(x = x, y = point.y * cosPitch - z * sinPitch, depth = point.y * sinPitch + z * cosPitch)
    }

    /** How much a surface with this [normal] faces the viewer: positive when it is turned towards them. */
    fun facing(normal: Vec3): Float = view(normal).depth

    /** The same camera with yaw, pitch and zoom kept inside what the sketch allows. */
    fun clamped(): SketchCamera =
        copy(pitch = pitch.coerceIn(MIN_PITCH, MAX_PITCH), zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))

    companion object {
        /** The front and the right side both in view, seen a little from above. */
        const val DEFAULT_YAW = -0.62f
        const val DEFAULT_PITCH = 0.47f

        /** Never from below the ground, and never straight down, where storeys cannot be told apart. */
        const val MIN_PITCH = 0.14f
        const val MAX_PITCH = 1.15f
        const val MIN_ZOOM = 0.7f
        const val MAX_ZOOM = 2.6f

        /** How far to the side of a surface the camera stops when it turns to show it. */
        const val FACING_OFFSET = 0.42f

        /**
         * The yaw at which a surface with this [normal] is shown: turned towards the viewer and a
         * little to one side so the building still reads as a volume. Null for a surface that faces
         * up or down, which every yaw shows equally.
         */
        fun yawShowing(normal: Vec3): Float? {
            if (normal.x == 0f && normal.z == 0f) return null
            return atan2(-normal.x, normal.z) - FACING_OFFSET
        }

        /** [target] moved by whole turns so that it is the nearest equivalent angle to [from]. */
        fun nearestTurn(
            from: Float,
            target: Float,
        ): Float {
            val turn = (2 * PI).toFloat()
            var delta = (target - from) % turn
            if (delta > turn / 2) delta -= turn
            if (delta < -turn / 2) delta += turn
            return from + delta
        }
    }
}
