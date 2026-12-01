package io.github.jerrycode777.structlens.features.building

/** One square of the grid a footprint is drawn on. [x] counts along the front, [z] from back to front. */
data class FootprintCell(
    val x: Int,
    val z: Int,
)

/**
 * The outline of the building on the ground, as cells of a square grid. The sketch raises every
 * storey from it. Until a floor plan is known this is [Default], a plain rectangle that claims
 * nothing about the real shape; a plan drawn by the owner can replace it without any other change.
 */
data class Footprint(
    val cells: Set<FootprintCell>,
) {
    init {
        require(cells.isNotEmpty()) { "A footprint has at least one cell" }
        require(cells.size <= MAX_CELLS) { "A footprint has at most $MAX_CELLS cells" }
    }

    operator fun contains(cell: FootprintCell): Boolean = cell in cells

    val minX: Int get() = cells.minOf { it.x }
    val maxX: Int get() = cells.maxOf { it.x }
    val minZ: Int get() = cells.minOf { it.z }
    val maxZ: Int get() = cells.maxOf { it.z }

    companion object {
        /** Keeps the number of faces, and so the cost of a frame, bounded. */
        const val MAX_CELLS = 36

        fun rectangle(
            width: Int,
            depth: Int,
        ): Footprint =
            Footprint(
                (0 until width).flatMapTo(mutableSetOf()) { x -> (0 until depth).map { z -> FootprintCell(x, z) } },
            )

        /** Three cells wide and two deep: a placeholder, not a measurement. */
        val Default: Footprint = rectangle(width = 3, depth = 2)
    }
}
