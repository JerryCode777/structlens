package io.github.jerrycode777.structlens.core.game

/**
 * The sizes a free site is offered in: the [grid] of a whole building, its bays three cells square,
 * a full frame of the largest one with a wall in every bay inside [BuildingLevel.MAX_PARTS] (see
 * [BuildingLevels.freeSite]).
 */
enum class FreeSiteSize(
    val grid: BuildingGrid,
) {
    /** A building two bays by one, two storeys. */
    SMALL(BuildingGrid(listOf(0, 3, 6), listOf(0, 3), listOf(3, 3))),

    /** A building three bays by two, three storeys. */
    MEDIUM(BuildingGrid(listOf(0, 3, 6, 9), listOf(0, 3, 6), listOf(3, 3, 3))),

    /** A building four bays by two, four storeys. */
    LARGE(BuildingGrid(listOf(0, 3, 6, 9, 12), listOf(0, 3, 6), listOf(3, 3, 3, 3))),
}
