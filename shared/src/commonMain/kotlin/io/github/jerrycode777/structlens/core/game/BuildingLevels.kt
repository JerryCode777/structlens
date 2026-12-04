package io.github.jerrycode777.structlens.core.game

/**
 * The levels that are whole buildings, seen in plan, in elevation and in 3D. They come after the
 * elevation levels, numbered on from them. Every number is a game value, chosen so that each level
 * shows its lesson (see `BuildingLevelsTest`).
 */
object BuildingLevels {
    private val FRAME = setOf(PartType.LIGHT_COLUMN, PartType.HEAVY_COLUMN, PartType.LIGHT_BEAM, PartType.HEAVY_BEAM)
    private val WALLED = FRAME + PartType.WALL

    private val X1 = FrameLine(Axis.X, 0)

    val all: List<BuildingLevel> =
        listOf(
            // 13. Two rooms side by side: the columns and the beam on line B, between them, carry a share of both.
            BuildingLevel(
                id = "two-rooms",
                number = 13,
                grid = BuildingGrid(xs = listOf(0, 4, 8), ys = listOf(0, 4), storeys = listOf(3)),
                foundations = nodes(3, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 3.0, people = 2.0)),
                allowed = FRAME,
                slabs = setOf(SlabType.THIN_SLAB),
                budget = 900,
                stars = StarRule(thriftyCost = 680, calmUse = 0.75),
            ),
            // 14. A tower in the wind from two sides: a wall along X does nothing against a push along Y, and
            //     the columns beside the walls carry what the walls turn into a push down.
            BuildingLevel(
                id = "wind-from-two-sides",
                number = 14,
                grid = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 4), storeys = listOf(3, 3, 3)),
                foundations = nodes(2, 2),
                loads = (1..3).map { StoreyLoad(level = it, dead = 2.0, people = 1.0) },
                allowed = WALLED,
                slabs = setOf(SlabType.THIN_SLAB),
                budget = 2_500,
                wind = 2.5,
                windAlong = listOf(Axis.X, Axis.Y),
                swayLimit = 0.1,
                stars = StarRule(thriftyCost = 2_200, calmUse = 0.7),
            ),
            // 15. A corner shop: no wall in its shop front, so the walls stand at the back and the sides, and the
            //     building is told it would twist. The game does not simulate the twist: it only says so.
            BuildingLevel(
                id = "corner-shop",
                number = 15,
                grid = BuildingGrid(xs = listOf(0, 4, 8), ys = listOf(0, 4), storeys = listOf(3, 3)),
                foundations = nodes(3, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 2.0, people = 1.5) },
                keepOpen = listOf(OpenBay(X1, 0, 0), OpenBay(X1, 1, 0)),
                allowed = WALLED,
                slabs = setOf(SlabType.THIN_SLAB),
                budget = 2_300,
                shake = 0.12,
                shakeAlong = listOf(Axis.X, Axis.Y),
                stars = StarRule(thriftyCost = 2_050, calmUse = 0.82),
            ),
        )

    fun byId(id: String): BuildingLevel? = all.firstOrNull { it.id == id }

    /** Every node of a plan [columns] lines by [rows] lines, as foundations. */
    private fun nodes(
        columns: Int,
        rows: Int,
    ): List<PlanNode> = (0 until columns).flatMap { i -> (0 until rows).map { j -> PlanNode(i, j) } }
}
