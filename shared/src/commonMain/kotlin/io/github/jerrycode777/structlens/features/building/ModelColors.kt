package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.WallFinish
import io.github.jerrycode777.structlens.features.building.scene3d.LayerMesh
import io.github.jerrycode777.structlens.features.building.scene3d.ModelMesh
import io.github.jerrycode777.structlens.features.building.scene3d.Surface
import kotlin.math.sqrt

/*
 * The colours of the 3D model. Everything here works on plain 0xAARRGGBB numbers, so a frame can
 * be coloured without making an object for each polygon.
 *
 * The look is that of a small architectural model: flat faces lit by one sun, warm materials,
 * cool shade. Light and dark are two designs: by day the model stands on pale stone under a pale
 * sky, by night on slate under a deep blue one, with its windows lit.
 */

/** The colours of the scene around the model and of everything that is not a material. */
internal class ModelScenery(
    val dark: Boolean,
) {
    val skyTop = if (dark) 0xFF0A1730.toInt() else 0xFFCFE0F5.toInt()
    val skyHorizon = if (dark) 0xFF1B2F55.toInt() else 0xFFF7F3EC.toInt()
    val skyBottom = if (dark) 0xFF0E1C36.toInt() else 0xFFE9EEF5.toInt()
    val ground = if (dark) 0xFF24344F.toInt() else 0xFFEDE8DE.toInt()
    val groundRim = if (dark) 0xFF18243B.toInt() else 0xFFCFC8BA.toInt()
    val groundEdge = if (dark) 0xFF3A4D70.toInt() else 0xFFFFFFFF.toInt()
    val grid = if (dark) 0x30A9C0EA else 0x24384A6B
    val shadow = if (dark) 0x1F000000 else 0x131B2A4A

    /** The dark line where the walls meet the ground. */
    val contact = if (dark) 0x30000000 else 0x1E1B2A4A

    /** The strip in front of the side the owner marked as facing the street, and its kerb. */
    val street = if (dark) 0xFF1A2740.toInt() else 0xFFDAD4C8.toInt()
    val kerb = if (dark) 0xFF4A5E84.toInt() else 0xFFFFFFFF.toInt()
    val ghostFill = if (dark) 0xFF9DB6E8.toInt() else 0xFF6F8FC7.toInt()
    val ghostEdge = if (dark) 0xFFA9BCE0.toInt() else 0xFF5F7CAE.toInt()
    val structure = if (dark) 0xFF8FB0FF.toInt() else 0xFF2456D6.toInt()
    val marker = if (dark) 0xFFD5DEEC.toInt() else 0xFF0B1B33.toInt()

    /** How much of its own colour a material keeps: a little less by night. */
    val exposure = if (dark) 0.88f else 1f
    val shade = if (dark) 0xFF0B1630.toInt() else 0xFF3E4C78.toInt()
}

/**
 * The colour of every polygon of a mesh, worked out once: as the model is normally drawn, and as
 * it is drawn when only the structure is shown. The frame blends the two.
 */
internal class ModelColors(
    mesh: ModelMesh,
    scenery: ModelScenery,
    appearance: BuildingAppearance?,
) {
    /** For each layer, the fill of each polygon. */
    val fill: Array<IntArray>
    val edge: Array<IntArray>
    val structureFill: Array<IntArray>
    val structureEdge: Array<IntArray>

    /** For each layer, whether the lines of the material are drawn on it. */
    val courses: BooleanArray

    /** The colour of the walls of the storey the plan shows, unlit, for the legend. */
    val walls: Int =
        (mesh.spec.planStorey + 1).let { storey ->
            appearance?.wallColourOf(storey)?.rgb
                ?: wallColour(mesh.spec.material, appearance?.wallFinishOf(storey)?.finish)
        }

    init {
        val material = mesh.spec.material
        fill = Array(mesh.layers.size) { IntArray(mesh.layers[it].polyCount) }
        edge = Array(mesh.layers.size) { IntArray(mesh.layers[it].polyCount) }
        structureFill = Array(mesh.layers.size) { IntArray(mesh.layers[it].polyCount) }
        structureEdge = Array(mesh.layers.size) { IntArray(mesh.layers[it].polyCount) }
        courses = BooleanArray(mesh.layers.size)
        mesh.layers.forEachIndexed { index, layer ->
            // Storeys of an appearance are counted from 1 at the ground.
            val storey = layer.storey + 1
            val finish = appearance?.wallFinishOf(storey)?.finish
            courses[index] = finish == null || finish == WallFinish.EXPOSED_BRICK
            val walls = appearance?.wallColourOf(storey)?.rgb ?: wallColour(material, finish)
            for (poly in 0 until layer.polyCount) {
                colour(layer, poly, index, mesh, scenery, appearance, walls)
            }
        }
    }

    private fun colour(
        layer: LayerMesh,
        poly: Int,
        index: Int,
        mesh: ModelMesh,
        scenery: ModelScenery,
        appearance: BuildingAppearance?,
        walls: Int,
    ) {
        val surface = layer.surface[poly]
        val material = mesh.spec.material
        val light =
            lightOn(layer.normal[3 * poly], layer.normal[3 * poly + 1], layer.normal[3 * poly + 2]) * layer.shade[poly]
        val base =
            when (surface) {
                Surface.BASE -> BASE

                Surface.WALL -> walls

                Surface.PARTITION -> mix(walls, PLASTER, PARTITION_PLASTER)

                Surface.COLUMN -> columnColour(material)

                Surface.SLAB -> SLAB

                Surface.FLOOR -> FLOOR

                // A roof nobody gave a colour to has none of its own: the neutral of a slab, never tiles.
                Surface.ROOF -> appearance?.roofColour?.rgb ?: NEUTRAL_ROOF_COLOUR

                Surface.GLASS -> if (scenery.dark) GLASS_LIT else GLASS

                Surface.DOOR -> appearance?.doorColour?.rgb ?: DOOR

                // The frame of a window or a door takes the colour chosen for window frames.
                Surface.FRAME -> appearance?.windowFrameColour?.rgb ?: FRAME

                Surface.GHOST_WALL -> appearance?.wallColourOf(layer.storey + 1)?.rgb ?: scenery.ghostFill

                Surface.GHOST_ROOF -> appearance?.roofColour?.rgb ?: scenery.ghostFill

                Surface.GHOST_SLAB, Surface.UNKNOWN_OPENING -> scenery.ghostFill
            }
        val alpha =
            when (surface) {
                Surface.GLASS -> if (scenery.dark) GLASS_LIT_ALPHA else GLASS_ALPHA
                Surface.GHOST_WALL -> GHOST_WALL_ALPHA
                Surface.GHOST_SLAB -> GHOST_SLAB_ALPHA
                Surface.GHOST_ROOF -> GHOST_ROOF_ALPHA
                Surface.UNKNOWN_OPENING -> GHOST_SLAB_ALPHA
                else -> 1f
            }
        // Pieces of the same wall differ a little, as courses and boards do; the same piece is always
        // the same, so nothing flickers. A colour somebody chose is still that colour.
        val varied =
            if (surface == Surface.WALL || surface == Surface.PARTITION || surface == Surface.ROOF) {
                val step = ((poly * 7 + index * 3) % VARIATION_STEPS) - VARIATION_STEPS / 2
                scale(base, 1f + step * PIECE_VARIATION / (VARIATION_STEPS / 2))
            } else {
                base
            }
        // Glass keeps its own brightness, a little brighter where it faces the sky or the sun: it is
        // the sky in it by day, or the lamp behind it by night.
        val lit =
            if (surface == Surface.GLASS) {
                scale(base, GLASS_BASE_LIGHT + (1f - GLASS_BASE_LIGHT) * (light - AMBIENT).coerceIn(0f, 1f) * 2f)
            } else {
                lit(varied, light, scenery)
            }
        fill[index][poly] = withAlpha(lit, alpha)
        edge[index][poly] =
            when {
                surface.isGhost -> withAlpha(scenery.ghostEdge, GHOST_EDGE_ALPHA)
                surface == Surface.GLASS -> withAlpha(appearance?.windowFrameColour?.rgb ?: FRAME, 1f)
                else -> withAlpha(scale(lit, EDGE_DARKEN), EDGE_ALPHA)
            }
        val carries =
            surface == Surface.COLUMN ||
                (mesh.spec.wallBearing && (surface == Surface.WALL || surface == Surface.PARTITION))
        val quiet =
            when (surface) {
                Surface.GLASS, Surface.DOOR -> {
                    0f
                }

                Surface.WALL, Surface.PARTITION -> {
                    QUIET_WALL_ALPHA
                }

                Surface.GHOST_WALL, Surface.GHOST_ROOF, Surface.GHOST_SLAB, Surface.UNKNOWN_OPENING -> {
                    alpha *
                        QUIET_GHOST
                }

                else -> {
                    QUIET_FLOOR_ALPHA
                }
            }
        structureFill[index][poly] =
            if (carries) withAlpha(lit(scenery.structure, light, scenery), 1f) else withAlpha(lit, quiet)
        structureEdge[index][poly] =
            when {
                carries -> withAlpha(scale(lit(scenery.structure, light, scenery), EDGE_DARKEN), 1f)
                quiet == 0f -> 0
                surface.isGhost -> withAlpha(scenery.ghostEdge, GHOST_EDGE_ALPHA * QUIET_GHOST)
                else -> withAlpha(scale(lit, EDGE_DARKEN), QUIET_EDGE_ALPHA)
            }
    }

    private companion object {
        const val BASE = 0xC2BCB0
        const val SLAB = 0xCFCBC3
        const val FLOOR = 0xE6DFD0
        const val GLASS = 0xA9D2F0
        const val GLASS_LIT = 0xFFD88A
        const val DOOR = 0x7E5538
        const val FRAME = 0xFFFFFF
        const val PLASTER = 0xF3EEE5
        const val PARTITION_PLASTER = 0.72f
        const val GLASS_ALPHA = 0.62f
        const val GLASS_BASE_LIGHT = 0.86f
        const val GLASS_LIT_ALPHA = 0.85f
        const val GHOST_WALL_ALPHA = 0.13f
        const val GHOST_SLAB_ALPHA = 0.2f
        const val GHOST_ROOF_ALPHA = 0.22f
        const val GHOST_EDGE_ALPHA = 0.9f
        const val EDGE_DARKEN = 0.58f
        const val EDGE_ALPHA = 0.85f
        const val QUIET_WALL_ALPHA = 0.14f
        const val QUIET_FLOOR_ALPHA = 0.2f
        const val QUIET_EDGE_ALPHA = 0.45f
        const val QUIET_GHOST = 0.6f
    }
}

/** The neutral colour of a wall of [material] with [finish]; a wall nobody described is the white of a card model. */
internal fun wallColour(
    material: ConstructionMaterial,
    finish: WallFinish?,
): Int {
    if (finish == WallFinish.EXPOSED_BRICK) return BRICK
    if (finish != null) return PLASTERED
    return when (material) {
        ConstructionMaterial.CONFINED_MASONRY, ConstructionMaterial.UNREINFORCED_MASONRY -> BRICK
        ConstructionMaterial.REINFORCED_CONCRETE -> 0xD8D4CB
        ConstructionMaterial.ADOBE -> 0xD9B17E
        ConstructionMaterial.TIMBER -> 0xC79A63
        ConstructionMaterial.STEEL -> 0x9DAEC2
        ConstructionMaterial.UNKNOWN -> 0xECE8E1
    }
}

private fun columnColour(material: ConstructionMaterial): Int =
    when (material) {
        ConstructionMaterial.TIMBER -> 0x8F6238
        ConstructionMaterial.STEEL -> 0x5F6F84
        else -> 0xB9B5AD
    }

/** The colour of a roof nobody gave a colour to: the neutral of a slab. */
internal const val NEUTRAL_ROOF_COLOUR = 0xCFCBC3

private const val BRICK = 0xCB7A5B
private const val PLASTERED = 0xEFE8DC

/** How much light a face with this unit normal gets from the sun and the sky: about 0.5 in shade, a little over 1 on top. */
internal fun lightOn(
    nx: Float,
    ny: Float,
    nz: Float,
): Float {
    val sun = (nx * SUN_X + ny * SUN_Y + nz * SUN_Z).coerceAtLeast(0f)
    // A little light comes back from the ground on the side away from the sun, so the two dark sides differ.
    val bounce = nx.coerceAtLeast(0f) * BOUNCE
    return AMBIENT + SUN * sun + SKY * ny.coerceAtLeast(0f) + bounce
}

/** [rgb] under [light]: darker, and cooler the darker it gets, as shade is outdoors. */
private fun lit(
    rgb: Int,
    light: Float,
    scenery: ModelScenery,
): Int {
    val level = (light * scenery.exposure).coerceIn(0f, 1.05f)
    return mix(scale(rgb, level), scenery.shade, ((1f - level) * SHADE_TINT).coerceIn(0f, 1f))
}

internal fun scale(
    rgb: Int,
    factor: Float,
): Int {
    val r = ((rgb shr 16 and 0xFF) * factor).toInt().coerceIn(0, 255)
    val g = ((rgb shr 8 and 0xFF) * factor).toInt().coerceIn(0, 255)
    val b = ((rgb and 0xFF) * factor).toInt().coerceIn(0, 255)
    return (r shl 16) or (g shl 8) or b
}

/** [from] moved towards [to] by [amount], channel by channel, alpha included. */
internal fun mix(
    from: Int,
    to: Int,
    amount: Float,
): Int {
    val a = (from ushr 24) + (((to ushr 24) - (from ushr 24)) * amount).toInt()
    val r = (from shr 16 and 0xFF) + (((to shr 16 and 0xFF) - (from shr 16 and 0xFF)) * amount).toInt()
    val g = (from shr 8 and 0xFF) + (((to shr 8 and 0xFF) - (from shr 8 and 0xFF)) * amount).toInt()
    val b = (from and 0xFF) + (((to and 0xFF) - (from and 0xFF)) * amount).toInt()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

internal fun withAlpha(
    rgb: Int,
    alpha: Float,
): Int = ((alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or (rgb and 0xFFFFFF)

/** [argb] with its alpha multiplied by [factor]. */
internal fun faded(
    argb: Int,
    factor: Float,
): Int = (((argb ushr 24) * factor.coerceIn(0f, 1f)).toInt() shl 24) or (argb and 0xFFFFFF)

private val SUN_LENGTH = sqrt(0.35f * 0.35f + 0.8f * 0.8f + 0.6f * 0.6f)

/** The direction the light comes from: the front left, and above. Fixed to the world, so shading changes as the model turns. */
internal val SUN_X = -0.35f / SUN_LENGTH
internal val SUN_Y = 0.8f / SUN_LENGTH
internal val SUN_Z = 0.6f / SUN_LENGTH

// Three tones a box can be told apart by: the top and the sunlit side bright, the side the light
// comes back to from the ground in between, the far side clearly in shade.
internal const val AMBIENT = 0.5f
private const val SUN = 0.5f
private const val SKY = 0.08f
private const val BOUNCE = 0.12f
private const val SHADE_TINT = 0.46f

/** How much the pieces of a wall differ from each other, so a wall is not one flat sheet of colour. */
private const val PIECE_VARIATION = 0.035f
private const val VARIATION_STEPS = 5
