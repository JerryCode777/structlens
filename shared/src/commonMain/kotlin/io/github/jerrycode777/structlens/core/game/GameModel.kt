package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/*
 * The building game: a fictional building drawn as an elevation on a grid, which the player gives a
 * structure and a test then loads until it holds or falls.
 *
 * Everything here is a game. Its buildings are the made-up ones of its levels, never a home that is
 * being assessed, and nothing in this package knows what an assessment is. Every stiffness, strength,
 * weight and cost is a GAME VALUE in game units, chosen so that the levels play well: none is a
 * property of a real material, none comes from a building code, and a structure that passes a level
 * says nothing about a real design.
 */

/** The sentence every screen of the game carries. */
object GameNotice {
    const val ENGLISH = "A game with simplified physics. It says nothing about a real building."
    const val SPANISH = "Un juego con física simplificada. No dice nada sobre un edificio real."
}

/** A point of the grid: [x] cells to the right, [y] cells up from the lowest ground. It is also the id of a joint. */
@Serializable
data class GridPoint(
    val x: Int,
    val y: Int,
)

/** What a part is, which decides its shape on the grid and how it works. The look is the screen's. */
@Serializable
enum class PartKind {
    /** Upright, joined rigidly at its ends: it carries weight down and bends when the building is pushed. */
    COLUMN,

    /** Level, joined rigidly at its ends: it carries a floor and bends. */
    BEAM,

    /** Slanted and pinned at its ends: it only pulls or pushes along itself. */
    BRACE,

    /**
     * A wall filling the rectangle between two opposite corners. It works as two crossed struts
     * from corner to corner, each pulling or pushing along itself: a simple stand-in for a panel
     * that resists being pushed out of square, and nothing finer than that. How braces and walls
     * work is described, and can be changed, in `WallsAndBraces.kt`.
     */
    WALL,
}

/**
 * The parts a player can build with. Every number is a game value in game units (a length of one
 * cell, a force of one unit): see the note at the top of this file.
 */
@Serializable
enum class PartType(
    val kind: PartKind,
    /** How hard it is to stretch or shorten: force for a change of length equal to its length. */
    val axialStiffness: Double,
    /** How hard it is to bend. It also decides when a pushed part buckles. Zero for a wall's struts. */
    val bendingStiffness: Double,
    /** The pull or push along itself that breaks it. */
    val axialStrength: Double,
    /** The bending that breaks it. Unused for parts that do not bend. */
    val bendingStrength: Double,
    /** The force across itself that breaks it. Unused for parts that do not bend. */
    val shearStrength: Double,
    /** Its price for each cell of length, or for each square cell of a wall. */
    val costPerUnit: Int,
    /** The longest it can be built, in cells; for a wall, its longest side. */
    val maxLength: Int,
) {
    LIGHT_COLUMN(PartKind.COLUMN, 4_000.0, 220.0, 150.0, 45.0, 40.0, 10, 4),
    HEAVY_COLUMN(PartKind.COLUMN, 9_000.0, 700.0, 380.0, 110.0, 110.0, 22, 4),
    LIGHT_BEAM(PartKind.BEAM, 3_000.0, 260.0, 120.0, 30.0, 70.0, 10, 6),
    HEAVY_BEAM(PartKind.BEAM, 6_000.0, 800.0, 260.0, 80.0, 160.0, 22, 6),
    BRACE(PartKind.BRACE, 4_000.0, 150.0, 90.0, 0.0, 0.0, 6, 6),
    WALL(PartKind.WALL, 15_000.0, 0.0, 130.0, 0.0, 0.0, 7, 4),
}

/**
 * One part of a structure, from [a] to [b]. Its [id] is given by whoever adds it, never changes and
 * is what a test's timeline refers to. A column is upright, a beam level, a brace slanted; for a
 * wall, [a] and [b] are opposite corners of its rectangle.
 */
@Serializable
data class GamePart(
    val id: String,
    val a: GridPoint,
    val b: GridPoint,
    val type: PartType,
) {
    /** Its length in cells; for a wall, the length of its diagonal. */
    val length: Double get() = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())

    /** What it costs: its length, or the area of a wall, at the price of its type, rounded up. */
    val cost: Int
        get() =
            if (type.kind == PartKind.WALL) {
                type.costPerUnit * abs(b.x - a.x) * abs(b.y - a.y)
            } else {
                ceil(type.costPerUnit * length - COST_SLACK).toInt()
            }

    private companion object {
        const val COST_SLACK = 1e-9
    }
}

/** What the player built in a level: their own parts, without the ones the level gives. */
@Serializable
data class GameBuild(
    val parts: List<GamePart> = emptyList(),
) {
    /** What it costs in all. The parts a level gives cost nothing. */
    val cost: Int get() = parts.sumOf { it.cost }
}

/**
 * A floor the structure must carry, at height [y] from [fromX] to [toX]. [weightPerCell] is what is
 * always there, for each cell of its length: the floor itself, its furniture and finishes (the dead
 * load of the test). [peoplePerCell] is what comes in during the test: the people (the live load).
 */
@Serializable
data class FloorLoad(
    val y: Int,
    val fromX: Int,
    val toX: Int,
    val weightPerCell: Double,
    val peoplePerCell: Double = 0.0,
)

/** Something heavy standing at one point, such as a water tank. The structure must have a joint there. */
@Serializable
data class PointLoad(
    val at: GridPoint,
    val weight: Double,
)

/** A rectangle of the grid, from its lower left corner to its upper right one. */
@Serializable
data class GridArea(
    val lowerLeft: GridPoint,
    val upperRight: GridPoint,
)

/** How the building meets the ground. */
@Serializable
enum class Footing {
    /** Held against moving and against turning. */
    FIXED,

    /** Held against moving, free to turn. */
    PINNED,
}

/** How a level gives its second and third star, once the structure stands. */
@Serializable
data class StarRule(
    /** One star more for a structure that costs this or less. */
    val thriftyCost: Int,
    /** One star more when no part was ever used beyond this share of its strength, and none broke. */
    val calmUse: Double,
)

/**
 * One level: a fictional building to be given a structure. The grid is [width] cells by [height]
 * cells; a cell is [GameLevel.CELL] world units on each side.
 */
@Serializable
data class GameLevel(
    val id: String,
    /** Its place in the game, from 1. */
    val number: Int,
    val width: Int,
    val height: Int,
    /** The points of the ground a structure may stand on. */
    val foundations: List<GridPoint>,
    val footing: Footing = Footing.FIXED,
    /** Parts that are already there. They cost nothing and cannot be removed, and they can break. */
    val given: List<GamePart> = emptyList(),
    val floors: List<FloorLoad> = emptyList(),
    val pointLoads: List<PointLoad> = emptyList(),
    /** Where no brace and no wall may go: a shop front, a garage, a hall. */
    val keepOpen: List<GridArea> = emptyList(),
    val allowed: Set<PartType>,
    val budget: Int,
    /**
     * How hard the ground shakes at the end of the test: the sideways push as a share of every
     * weight, applied where that weight is. Zero for a level that only tests carrying the weight.
     */
    val shake: Double = 0.0,
    /** In how many equal steps the shaking grows to [shake]. Each step pushes one way, then the other. */
    val shakeSteps: Int = DEFAULT_SHAKE_STEPS,
    /** In how many equal steps the people come in, when a floor has any (see [FloorLoad.peoplePerCell]). */
    val liveSteps: Int = DEFAULT_LIVE_STEPS,
    /**
     * How hard the wind blows at the end of the test: the sideways force for each cell of height of
     * the building's side, from the left only. Zero for a level without wind.
     */
    val wind: Double = 0.0,
    /** In how many equal steps the wind grows to [wind]. */
    val windSteps: Int = DEFAULT_WIND_STEPS,
    /** The most any joint may move sideways, in cells, or null when the level sets no such limit. */
    val swayLimit: Double? = null,
    val stars: StarRule,
    /** False for a site to build freely on: a test there gives no stars, whatever stands. */
    val scored: Boolean = true,
) {
    companion object {
        /** The side of a cell in world units. Movements in a test's timeline are in these units. */
        const val CELL = 1.0

        const val DEFAULT_SHAKE_STEPS = 5
        const val DEFAULT_LIVE_STEPS = 2
        const val DEFAULT_WIND_STEPS = 4

        /** The widest and the tallest a level may be, in cells. */
        const val MAX_SIDE = 12

        /** Most parts a level and a build may have together. */
        const val MAX_PARTS = 120

        /** Most steps the shaking may grow in. */
        const val MAX_SHAKE_STEPS = 10
    }
}
