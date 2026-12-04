package io.github.jerrycode777.structlens.core.game

/**
 * The sizes a free site is offered in: its width and height in cells and the heights of its floors,
 * each the whole width of the site. All stay inside [GameLevel.MAX_SIDE]; a full frame of the largest
 * one, with walls, stays inside [GameLevel.MAX_PARTS].
 */
enum class FreeSiteSize(
    val width: Int,
    val height: Int,
    val floorsAt: List<Int>,
) {
    /** Two storeys, three bays of two cells. */
    SMALL(6, 5, listOf(2, 4)),

    /** Three storeys, four bays. */
    MEDIUM(8, 7, listOf(2, 4, 6)),

    /** Four storeys, five bays. */
    LARGE(10, 9, listOf(2, 4, 6, 8)),
    ;

    companion object {
        /** The shaking a free site starts with, as a share of the weight. */
        const val DEFAULT_SHAKE = 0.5
    }
}
