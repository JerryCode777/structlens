package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.Serializable

/** Why a part cannot be built, or a change cannot be made (see [checkBuildingEdit]). */
@Serializable
enum class EditRefusal {
    /** An end lies outside the grid. */
    OUTSIDE_THE_GRID,

    /** The level does not offer this type of part. */
    TYPE_NOT_ALLOWED,

    /** A column that is not upright, a beam that is not level, a brace or a wall that is not slanted. */
    WRONG_SHAPE,

    /** Longer than its type can be built. */
    TOO_LONG,

    /** An end touches the ground where there is no foundation. */
    NO_FOUNDATION,

    /** It lies along a part that is already there, or covers a wall that is. */
    OVERLAPS_ANOTHER,

    /** A brace or a wall where the level keeps the space open. */
    IN_AN_OPEN_AREA,

    /** Another part already has this id. */
    ID_TAKEN,

    /** With it the build would cost more than the budget. */
    OVER_BUDGET,

    /** The level and the build together would have more parts than a test takes. */
    TOO_MANY_PARTS,

    /** There is no part with that id to remove. */
    NOT_FOUND,

    /** The part belongs to the level and cannot be removed. */
    GIVEN_BY_THE_LEVEL,
}
