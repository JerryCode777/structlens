package io.github.jerrycode777.structlens.features.building.scene3d

import kotlin.math.cos
import kotlin.math.sin

/*
 * How the layers of the model move: built up when the view opens, lifted apart to look inside, and
 * taken away from the top down to look into one storey. All of it is a lift, a rise and a fade for
 * each layer, worked out here from three numbers so it can be tested without a screen.
 */

/** The level a layer belongs to: its storey, or one above the top storey for the lid and the roof. */
internal fun ModelMesh.levelOf(layer: Int): Int = minOf(layer / 2, spec.storeys)

/** Levels of the model: its storeys, and one more for the lid and the roof. */
internal val ModelMesh.levels: Int get() = spec.storeys + 1

/**
 * Places every layer of the frame.
 *
 * @param build from 0, nothing built, to 1, everything in place: floors drop in and walls rise,
 * storey by storey, the lid and the roof last.
 * @param explode from 0, stacked, to 1, every level lifted clear of the one below.
 * @param visibleLevels how many levels are shown, counted from the ground; a fraction fades the
 * level that is going. The number of [levels] shows everything.
 */
internal fun ModelFrame.place(
    build: Float,
    explode: Float,
    visibleLevels: Float,
) {
    val levels = mesh.levels
    for (index in mesh.layers.indices) {
        val layer = mesh.layers[index]
        val level = mesh.levelOf(index)
        val from = level / levels.toFloat()
        val local = ((build - from) * levels).coerceIn(0f, 1f)
        val shown = (visibleLevels - level).coerceIn(0f, 1f)
        var lifted = level * EXPLODE_GAP * explode + (1f - shown) * CUT_LIFT
        var faded = shown
        var grown = 1f
        if (layer.kind == LayerKind.WALLS) {
            grown = easeOut(((local - WALLS_FROM) / (1f - WALLS_FROM)).coerceIn(0f, 1f))
        } else {
            // A floor comes down a little past its place and settles back: it lands, it does not just stop.
            val dropped = landing(if (level == levels - 1) local else (local / FLOOR_UNTIL).coerceIn(0f, 1f))
            lifted += (1f - dropped) * DROP
            faded *= dropped.coerceAtMost(1f)
        }
        lift[index] = lifted
        rise[index] = grown
        alpha[index] = faded
    }
}

/**
 * The height of the top of what is shown, once everything has settled: the storeys lifted apart by
 * [explode], and only [visibleLevels] levels of them.
 */
internal fun ModelMesh.shownTop(
    explode: Float,
    visibleLevels: Float,
): Float {
    val storeys = minOf(visibleLevels, spec.storeys.toFloat()).coerceAtLeast(1f)
    val walls = ModelMesh.BASE_HEIGHT + storeys * ModelMesh.STOREY_HEIGHT + (storeys - 1f) * EXPLODE_GAP * explode
    val above = (visibleLevels - spec.storeys).coerceIn(0f, 1f)
    return walls + above * (height - floorHeight(spec.storeys) + EXPLODE_GAP * explode)
}

/**
 * The distance from which an upright cylinder of [radius] and [height], seen from [pitch], fills
 * [FIT_FILL] of a free area [width] by [freeHeight] in a picture whose focal length is [focal].
 * A cylinder, not the building itself, so the size does not change while the model turns.
 */
internal fun fitDistance(
    radius: Float,
    height: Float,
    pitch: Float,
    focal: Float,
    width: Float,
    freeHeight: Float,
): Float {
    val upright = height / 2f * cos(pitch) + radius * sin(pitch)
    return radius + focal * maxOf(radius / (width / 2f), upright / (freeHeight / 2f)) / FIT_FILL
}

/** The share of the free area the model fills at zoom 1. */
internal const val FIT_FILL = 0.9f

private fun easeOut(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

/**
 * From 0 to 1 like [easeOut], but going a little past 1 on the way and coming back: at most
 * [LANDING_PAST] of the way too far. Exactly 0 at 0 and exactly 1 at 1.
 */
internal fun landing(x: Float): Float {
    val back = x - 1f
    return 1f + (LANDING_SPRING + 1f) * back * back * back + LANDING_SPRING * back * back
}

/** How springy a landing is: the larger, the farther past its place a floor goes before it settles. */
private const val LANDING_SPRING = 0.9f

/** The farthest [landing] goes past 1, for [LANDING_SPRING]. */
internal const val LANDING_PAST = 0.03f

/** How far each level is lifted above the one below when the model is fully exploded. */
internal const val EXPLODE_GAP = 2.1f
private const val CUT_LIFT = 2.4f
private const val DROP = 1.8f
private const val WALLS_FROM = 0.3f
private const val FLOOR_UNTIL = 0.4f
