package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Where the model is looked at from: a camera that orbits [targetX], [targetY], [targetZ] at
 * [distance], turned by [yaw] around the vertical axis and raised by [pitch], both in radians.
 * At yaw 0 it stands in the street and looks at the front.
 */
internal data class CameraPose(
    val yaw: Float = DEFAULT_YAW,
    val pitch: Float = DEFAULT_PITCH,
    val distance: Float,
    val targetX: Float = 0f,
    val targetY: Float = 0f,
    val targetZ: Float = 0f,
) {
    companion object {
        /** The front and the right side both in view, seen from above the eaves. */
        const val DEFAULT_YAW = 0.66f
        const val DEFAULT_PITCH = 0.42f

        /** Never from below the ground, and never straight down, where storeys cannot be told apart. */
        const val MIN_PITCH = 0.06f
        const val MAX_PITCH = 1.45f

        /** The opening angle of the picture from top to bottom, in radians: narrow, so the building stays an object. */
        const val FIELD_OF_VIEW = 0.6f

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

/**
 * A [CameraPose] worked out for one picture size: where the eye is, which way is right, up and
 * forward, and how a point lands on the picture. One instance is reused for every frame.
 */
internal class Viewpoint {
    var eyeX = 0f
        private set
    var eyeY = 0f
        private set
    var eyeZ = 0f
        private set
    private var rightX = 1f
    private var rightZ = 0f
    private var upX = 0f
    private var upY = 1f
    private var upZ = 0f
    private var forwardX = 0f
    private var forwardY = 0f
    private var forwardZ = -1f
    private var centreX = 0f
    private var centreY = 0f

    /** Pixels per unit at a distance of one unit. */
    var focal = 1f
        private set

    /**
     * Places the eye. [middle] is how far down the picture what the camera looks at lands: half
     * the height unless part of the picture is covered and the model is to sit in the rest.
     */
    fun set(
        pose: CameraPose,
        width: Float,
        height: Float,
        middle: Float = height / 2f,
    ) = set(pose.yaw, pose.pitch, pose.distance, pose.targetX, pose.targetY, pose.targetZ, width, height, middle)

    /** The same, from plain numbers, for a frame that must not make an object. */
    fun set(
        yaw: Float,
        pitch: Float,
        distance: Float,
        targetX: Float,
        targetY: Float,
        targetZ: Float,
        width: Float,
        height: Float,
        middle: Float,
    ) {
        val sinYaw = sin(yaw)
        val cosYaw = cos(yaw)
        val sinPitch = sin(pitch)
        val cosPitch = cos(pitch)
        eyeX = targetX + distance * sinYaw * cosPitch
        eyeY = targetY + distance * sinPitch
        eyeZ = targetZ + distance * cosYaw * cosPitch
        forwardX = -sinYaw * cosPitch
        forwardY = -sinPitch
        forwardZ = -cosYaw * cosPitch
        rightX = cosYaw
        rightZ = -sinYaw
        upX = -sinYaw * sinPitch
        upY = cosPitch
        upZ = -cosYaw * sinPitch
        centreX = width / 2f
        centreY = middle
        focal = height / 2f / tan(CameraPose.FIELD_OF_VIEW / 2f)
    }

    /** How far in front of the eye the point is; not positive for a point beside or behind it. */
    fun depth(
        x: Float,
        y: Float,
        z: Float,
    ): Float = (x - eyeX) * forwardX + (y - eyeY) * forwardY + (z - eyeZ) * forwardZ

    /** Where the point lands across the picture. Only for a point in front of the eye. */
    fun screenX(
        x: Float,
        y: Float,
        z: Float,
    ): Float = centreX + focal * ((x - eyeX) * rightX + (z - eyeZ) * rightZ) / depth(x, y, z)

    /** Where the point lands down the picture. Only for a point in front of the eye. */
    fun screenY(
        x: Float,
        y: Float,
        z: Float,
    ): Float = centreY - focal * ((x - eyeX) * upX + (y - eyeY) * upY + (z - eyeZ) * upZ) / depth(x, y, z)

    /**
     * The direction from the eye through the point ([x], [y]) of the picture, written into [out].
     * It advances one unit of depth for each step, so a point at eye + t × direction has depth t.
     */
    fun ray(
        x: Float,
        y: Float,
        out: FloatArray,
    ) {
        val across = (x - centreX) / focal
        val up = (centreY - y) / focal
        out[0] = forwardX + across * rightX + up * upX
        out[1] = forwardY + up * upY
        out[2] = forwardZ + across * rightZ + up * upZ
    }

    /**
     * Projects the [count] points of [points], three numbers each, into [out], two numbers each,
     * after cutting the polygon they make at [NEAR] in front of the eye, so a polygon that reaches
     * behind the eye is still drawn right. Returns the number of points written; 0 when the whole
     * polygon is behind the eye. [out] needs room for one point more than [count].
     */
    fun projectClipped(
        points: FloatArray,
        count: Int,
        out: FloatArray,
    ): Int {
        var written = 0
        for (index in 0 until count) {
            val next = (index + 1) % count
            val ax = points[3 * index]
            val ay = points[3 * index + 1]
            val az = points[3 * index + 2]
            val bx = points[3 * next]
            val by = points[3 * next + 1]
            val bz = points[3 * next + 2]
            val da = depth(ax, ay, az) - NEAR
            val db = depth(bx, by, bz) - NEAR
            if (da >= 0f) {
                out[2 * written] = screenX(ax, ay, az)
                out[2 * written + 1] = screenY(ax, ay, az)
                written++
            }
            if ((da > 0f && db < 0f) || (da < 0f && db > 0f)) {
                val along = da / (da - db)
                val x = ax + along * (bx - ax)
                val y = ay + along * (by - ay)
                val z = az + along * (bz - az)
                out[2 * written] = screenX(x, y, z)
                out[2 * written + 1] = screenY(x, y, z)
                written++
            }
        }
        return written
    }

    companion object {
        /** Nothing nearer to the eye than this is drawn. */
        const val NEAR = 0.3f
    }
}
