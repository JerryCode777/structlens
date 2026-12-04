package io.github.jerrycode777.structlens.core.game

/**
 * The sizes a free site is offered in. For an elevation: its width and height in cells and the
 * heights of its floors, each the whole width of the site, all inside [GameLevel.MAX_SIDE], a full
 * frame of the largest one with walls inside [GameLevel.MAX_PARTS]. For a whole building: its [grid]
 * of bays three cells square, a full frame of the largest one with a wall in every bay inside
 * [BuildingLevel.MAX_PARTS] (see [BuildingLevels.freeSite]).
 */
enum class FreeSiteSize(
    val width: Int,
    val height: Int,
    val floorsAt: List<Int>,
    val grid: BuildingGrid,
) {
    /** Two storeys, three bays of two cells; a building two bays by one, two storeys. */
    SMALL(6, 5, listOf(2, 4), BuildingGrid(listOf(0, 3, 6), listOf(0, 3), listOf(3, 3))),

    /** Three storeys, four bays; a building three bays by two, three storeys. */
    MEDIUM(8, 7, listOf(2, 4, 6), BuildingGrid(listOf(0, 3, 6, 9), listOf(0, 3, 6), listOf(3, 3, 3))),

    /** Four storeys, five bays; a building four bays by two, four storeys. */
    LARGE(10, 9, listOf(2, 4, 6, 8), BuildingGrid(listOf(0, 3, 6, 9, 12), listOf(0, 3, 6), listOf(3, 3, 3, 3))),
    ;

    companion object {
        /** The shaking a free site starts with, as a share of the weight. */
        const val DEFAULT_SHAKE = 0.5
    }
}
