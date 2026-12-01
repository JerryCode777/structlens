package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.round

private val POINT_FIELDS = setOf("x", "y")
private val BOX_FIELDS = setOf("left", "top", "right", "bottom")

/** A box thinner than this in either direction marks nothing; a point says the same thing honestly. */
internal const val MIN_BOX_SIDE = 0.01

/**
 * Reads where in the photo the model says something is: a point (`x`, `y`) or a box (`left`, `top`,
 * `right`, `bottom`), every value from 0 to 1 of the image the model was sent. Nothing is repaired:
 * a location that is malformed, outside the image or degenerate is refused.
 */
internal fun photoRegion(location: JsonObject): PhotoRegion {
    val unknown = location.keys.firstOrNull { it !in POINT_FIELDS && it !in BOX_FIELDS }
    if (unknown != null) reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown field in 'location'.")

    fun fraction(name: String): Double {
        val element = location.getValue(name)
        val value =
            (element as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
                ?: reject(ToolRejection.INVALID_VALUE, "'$name' must be a number.")
        if (value !in 0.0..1.0) reject(ToolRejection.OUT_OF_RANGE, "'$name' must be from 0 to 1.")
        return round(value * PRECISION) / PRECISION
    }
    return when (location.keys) {
        POINT_FIELDS -> {
            PhotoRegion.point(fraction("x"), fraction("y"))
        }

        BOX_FIELDS -> {
            val region = PhotoRegion(fraction("left"), fraction("top"), fraction("right"), fraction("bottom"))
            if (region.right - region.left < MIN_BOX_SIDE || region.bottom - region.top < MIN_BOX_SIDE) {
                reject(
                    ToolRejection.INVALID_VALUE,
                    "The box is empty or inverted: right must be greater than left and bottom greater than top.",
                )
            }
            region
        }

        else -> {
            reject(
                ToolRejection.INVALID_VALUE,
                "'location' is either x and y, or left, top, right and bottom. Leave it out when you cannot point.",
            )
        }
    }
}

private const val PRECISION = 10_000.0
