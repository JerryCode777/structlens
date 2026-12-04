package io.github.jerrycode777.structlens.core.game

/**
 * The campaign: every level of the game, a whole building seen in plan, in elevation and in 3D, in
 * the order they are played. The first ones are one bay deep, so a first player meets the plan, the
 * frames and the 3D view with almost nothing in them; depth and both directions of push come later.
 * Every number is a game value, chosen so that each level shows its lesson (see `BuildingLevelsTest`).
 *
 * Most keep the id of the elevation level that taught the same lesson before, so the stars a player
 * earned there carry over. The elevation level "short-column" has no building version: the building
 * model puts every foundation on level ground, and a stepped site would be a new kind of foundation,
 * not a new level.
 */
object BuildingLevels {
    private val FRAME = setOf(PartType.LIGHT_COLUMN, PartType.HEAVY_COLUMN, PartType.LIGHT_BEAM, PartType.HEAVY_BEAM)
    private val BRACED = FRAME + PartType.BRACE
    private val WALLED = FRAME + PartType.WALL
    private val THIN = setOf(SlabType.THIN_SLAB)

    private val X1 = FrameLine(Axis.X, 0)
    private val X2 = FrameLine(Axis.X, 1)

    /** Every level, by its number. */
    val all: List<BuildingLevel> =
        listOf(
            // 1. One room, its slab carried front to back: the two long beams at its sides carry it all.
            BuildingLevel(
                id = "first-beam",
                number = 1,
                grid = BuildingGrid(xs = listOf(0, 3), ys = listOf(0, 6), storeys = listOf(3)),
                foundations = nodes(2, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 2.4, people = 1.6)),
                allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.HEAVY_BEAM),
                slabs = THIN,
                budget = 520,
                stars = StarRule(thriftyCost = 500, calmUse = 0.85),
            ),
            // 2. Three floors on one bay: the columns of the ground storey carry every floor above them.
            BuildingLevel(
                id = "two-storeys",
                number = 2,
                grid = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 4), storeys = listOf(3, 3, 3)),
                foundations = nodes(2, 2),
                loads = (1..3).map { StoreyLoad(level = it, dead = 3.3, people = 2.2) },
                allowed = FRAME,
                slabs = THIN,
                budget = 1_250,
                stars = StarRule(thriftyCost = 1_150, calmUse = 0.9),
            ),
            // 3. Two rooms side by side: the columns and the beam on line B, between them, carry a share of both.
            BuildingLevel(
                id = "two-rooms",
                number = 3,
                grid = BuildingGrid(xs = listOf(0, 4, 8), ys = listOf(0, 4), storeys = listOf(3)),
                foundations = nodes(3, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 3.0, people = 2.0)),
                allowed = FRAME,
                slabs = THIN,
                budget = 900,
                stars = StarRule(thriftyCost = 680, calmUse = 0.75),
            ),
            // 4. The wind along X: a brace in each frame along it, front and back.
            BuildingLevel(
                id = "first-shake",
                number = 4,
                grid = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 4), storeys = listOf(3)),
                foundations = nodes(2, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 1.0, people = 0.5)),
                allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.BRACE),
                slabs = THIN,
                budget = 420,
                wind = 16.0,
                stars = StarRule(thriftyCost = 390, calmUse = 0.9),
            ),
            // 5. Stiffness: the plain frame does not break in the wind, but it sways too far.
            BuildingLevel(
                id = "too-much-sway",
                number = 5,
                grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3)),
                foundations = nodes(3, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                allowed = BRACED,
                slabs = THIN,
                budget = 1_200,
                wind = 4.0,
                swayLimit = 0.09,
                stars = StarRule(thriftyCost = 1_100, calmUse = 0.6),
            ),
            // 6. A soft storey: walls stiffen the storeys above, and the open one below takes all the movement.
            BuildingLevel(
                id = "soft-storey",
                number = 6,
                grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3, 3)),
                foundations = nodes(3, 2),
                given =
                    listOf(X1, X2).flatMap { line ->
                        (0..1).flatMap { bay ->
                            (1..2).map { storey ->
                                BuildingPart.Wall("upper-wall-${lineLabel(line)}-$bay-$storey", line, bay, storey)
                            }
                        }
                    },
                loads = (1..3).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                // The bakery's shop front, at the front on the left.
                keepOpen = listOf(OpenBay(X1, 0, 0)),
                allowed = BRACED - PartType.HEAVY_COLUMN,
                slabs = THIN,
                budget = 1_500,
                shake = 0.2,
                shakeAlong = listOf(Axis.X),
                stars = StarRule(thriftyCost = 1_420, calmUse = 0.85),
            ),
            // 7. A heavy top: a full tank on half the roof is pushed as hard as it is heavy, through both storeys.
            BuildingLevel(
                id = "heavy-top",
                number = 7,
                grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3)),
                foundations = nodes(3, 2),
                loads =
                    (1..2).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) } +
                        StoreyLoad(level = 2, dead = 8.0, bays = listOf(PlanBay(1, 0))),
                allowed = BRACED,
                slabs = THIN,
                budget = 1_200,
                shake = 0.3,
                shakeAlong = listOf(Axis.X),
                stars = StarRule(thriftyCost = 1_100, calmUse = 0.7),
            ),
            // 8. A tall first storey: its longer columns bend more, and the bus door keeps one bay open.
            BuildingLevel(
                id = "tall-first-storey",
                number = 8,
                grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(4, 3)),
                foundations = nodes(3, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                keepOpen = listOf(OpenBay(X1, 0, 0)),
                allowed = BRACED,
                slabs = THIN,
                budget = 1_400,
                shake = 0.35,
                shakeAlong = listOf(Axis.X),
                stars = StarRule(thriftyCost = 1_330, calmUse = 0.85),
            ),
            // 9. The first wall: a wall in a bay is far stiffer than the frame around it.
            BuildingLevel(
                id = "first-wall",
                number = 9,
                grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3)),
                foundations = nodes(3, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                allowed = WALLED - PartType.HEAVY_COLUMN,
                slabs = THIN,
                budget = 1_250,
                shake = 0.5,
                shakeAlong = listOf(Axis.X),
                stars = StarRule(thriftyCost = 1_150, calmUse = 0.85),
            ),
            // 10. A wall must reach the ground: one that stops above the open shop fronts leaves them alone.
            BuildingLevel(
                id = "walls-to-the-ground",
                number = 10,
                grid = BuildingGrid(xs = listOf(0, 3, 6, 9), ys = listOf(0, 3), storeys = listOf(3, 3)),
                foundations = nodes(4, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                keepOpen = listOf(OpenBay(X1, 0, 0), OpenBay(X1, 1, 0)),
                allowed = WALLED - PartType.HEAVY_COLUMN,
                slabs = THIN,
                budget = 1_600,
                shake = 0.4,
                shakeAlong = listOf(Axis.X),
                stars = StarRule(thriftyCost = 1_500, calmUse = 0.88),
            ),
            // 11. Walls and frame together: a hall open from the ground to the roof, a tank above it, walls at both ends.
            BuildingLevel(
                id = "walls-and-frame",
                number = 11,
                grid = BuildingGrid(xs = listOf(0, 3, 6, 9), ys = listOf(0, 3), storeys = listOf(3, 3, 3)),
                foundations = nodes(4, 2),
                loads =
                    (1..3).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) } +
                        StoreyLoad(level = 3, dead = 14.0, bays = listOf(PlanBay(1, 0))),
                keepOpen = (0..2).flatMap { storey -> listOf(OpenBay(X1, 1, storey), OpenBay(X2, 1, storey)) },
                allowed = WALLED,
                slabs = THIN,
                budget = 3_500,
                shake = 0.3,
                shakeAlong = listOf(Axis.X),
                stars = StarRule(thriftyCost = 3_300, calmUse = 0.85),
            ),
            // 12. A tower in the wind from two sides: a wall along X does nothing against a push along Y, and
            //     the columns beside the walls carry what the walls turn into a push down.
            BuildingLevel(
                id = "wind-from-two-sides",
                number = 12,
                grid = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 4), storeys = listOf(3, 3, 3)),
                foundations = nodes(2, 2),
                loads = (1..3).map { StoreyLoad(level = it, dead = 2.0, people = 1.0) },
                allowed = WALLED,
                slabs = THIN,
                budget = 2_500,
                wind = 2.5,
                windAlong = listOf(Axis.X, Axis.Y),
                swayLimit = 0.1,
                stars = StarRule(thriftyCost = 2_200, calmUse = 0.7),
            ),
            // 13. A corner shop: no wall in its shop front, so the walls stand at the back and the sides, and the
            //     building is told it would twist. The game does not simulate the twist: it only says so.
            BuildingLevel(
                id = "corner-shop",
                number = 13,
                grid = BuildingGrid(xs = listOf(0, 4, 8), ys = listOf(0, 4), storeys = listOf(3, 3)),
                foundations = nodes(3, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 2.0, people = 1.5) },
                keepOpen = listOf(OpenBay(X1, 0, 0), OpenBay(X1, 1, 0)),
                allowed = WALLED,
                slabs = THIN,
                budget = 2_100,
                shake = 0.12,
                shakeAlong = listOf(Axis.X, Axis.Y),
                stars = StarRule(thriftyCost = 2_050, calmUse = 0.82),
            ),
            // 14. The last one: four storeys shaken both ways, everything allowed, not enough money for
            //     the heaviest parts everywhere.
            BuildingLevel(
                id = "four-storeys",
                number = 14,
                grid = BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 3), storeys = listOf(3, 3, 3, 3)),
                foundations = nodes(3, 2),
                loads = (1..4).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                // The gate to the courtyard.
                keepOpen = listOf(OpenBay(X1, 0, 0)),
                allowed = PartType.entries.toSet(),
                slabs = THIN,
                budget = 3_400,
                shake = 0.2,
                shakeAlong = listOf(Axis.X, Axis.Y),
                stars = StarRule(thriftyCost = 3_260, calmUse = 0.85),
            ),
        )

    /** The level with [id], or null when there is none. */
    fun byId(id: String): BuildingLevel? = all.firstOrNull { it.id == id }

    const val TRAINING_ID = "training"

    /**
     * The training building the tutorial is played on, before level 1: one bay, one storey, its slab
     * carried front to back. Light columns and beams all round are the obvious first build, and under
     * the weight alone the two long beams break. Heavy beams there make it stand. It is not one of
     * [all]: it has no number on the map and opens nothing.
     */
    val training: BuildingLevel =
        BuildingLevel(
            id = TRAINING_ID,
            number = 0,
            grid = BuildingGrid(xs = listOf(0, 6), ys = listOf(0, 3), storeys = listOf(3)),
            foundations = nodes(2, 2),
            loads = listOf(StoreyLoad(level = 1, dead = 2.4, people = 1.6)),
            allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.HEAVY_BEAM),
            slabs = THIN,
            budget = 600,
            stars = StarRule(thriftyCost = 500, calmUse = 0.85),
        )

    const val FREE_SITE_ID = "sandbox"

    /**
     * The free site at [size]: a building without a lesson, every node a foundation, every part and
     * slab allowed, as good as no budget, and no stars ([BuildingLevel.scored] is false). Each phase of
     * the test can be switched: [people] come in or not; the [wind] blows (clamped to [FREE_WIND]; zero
     * for none) along [windAlong]; the ground shakes up to [shake] (clamped to [FREE_SHAKE]; zero for
     * none) along [shakeAlong]. The weight is always there. A change of any of them is a change of the
     * level, so a build is simply tested again.
     */
    fun freeSite(
        size: FreeSiteSize,
        shake: Double = FREE_DEFAULT_SHAKE,
        people: Boolean = true,
        wind: Double = 0.0,
        windAlong: List<Axis> = listOf(Axis.X),
        shakeAlong: List<Axis> = listOf(Axis.X, Axis.Y),
    ): BuildingLevel {
        val grid = size.grid
        return BuildingLevel(
            id = FREE_SITE_ID,
            number = 0,
            grid = grid,
            foundations = nodes(grid.xs.size, grid.ys.size),
            loads = (1..grid.levels).map { StoreyLoad(level = it, dead = 0.5, people = if (people) 0.5 else 0.0) },
            allowed = PartType.entries.toSet(),
            slabs = SlabType.entries.toSet(),
            budget = FREE_SITE_BUDGET,
            wind = if (wind.isFinite()) wind.coerceIn(FREE_WIND) else 0.0,
            windAlong = windAlong.distinct().ifEmpty { listOf(Axis.X) },
            shake = if (shake.isFinite()) shake.coerceIn(FREE_SHAKE) else FREE_DEFAULT_SHAKE,
            shakeAlong = shakeAlong.distinct().ifEmpty { listOf(Axis.X) },
            stars = StarRule(thriftyCost = 0, calmUse = 0.0),
            scored = false,
        )
    }

    /** The shaking a free building may be tested with, as a share of the weight. */
    val FREE_SHAKE: ClosedFloatingPointRange<Double> = 0.0..1.0

    /** The wind a free building may be tested with, as a force for each square cell of the face it meets. */
    val FREE_WIND: ClosedFloatingPointRange<Double> = 0.0..20.0

    /** The shaking a free building starts with. */
    const val FREE_DEFAULT_SHAKE = 0.2

    private const val FREE_SITE_BUDGET = 100_000

    /** Every node of a plan [columns] lines by [rows] lines, as foundations. */
    private fun nodes(
        columns: Int,
        rows: Int,
    ): List<PlanNode> = (0 until columns).flatMap { i -> (0 until rows).map { j -> PlanNode(i, j) } }
}
