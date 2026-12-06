package io.github.jerrycode777.structlens.core.game

/**
 * The campaign: every level of the game, a whole building seen in plan, in elevation and in 3D, in
 * the order they are played. The first ones are one bay deep, so a first player meets the plan, the
 * frames and the 3D view with almost nothing in them; depth and both directions of push come later.
 * Bays are square, long (twice as deep as wide, so the slab spans one way) or too wide for the thin
 * slab, so which beams carry a floor, and which slab reaches, are part of the lessons.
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
    private val BOTH_SLABS = setOf(SlabType.THIN_SLAB, SlabType.THICK_SLAB)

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
            // 4. Three long rooms side by side, each twice as deep as it is wide: the slabs span the short way,
            //    onto the beams on lines A to D, and the beams across the front and the back carry nothing.
            BuildingLevel(
                id = "long-rooms",
                number = 4,
                grid = BuildingGrid(xs = listOf(0, 3, 6, 9), ys = listOf(0, 6), storeys = listOf(3)),
                foundations = nodes(4, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 0.5, people = 0.5)),
                allowed = FRAME,
                slabs = THIN,
                budget = 1_300,
                stars = StarRule(thriftyCost = 1_260, calmUse = 0.85),
            ),
            // 5. A small room and a big one: the thin slab cannot reach across the big one, the thick one can,
            //    and it is heavy, so the beams and the columns around the big room carry it.
            BuildingLevel(
                id = "big-room",
                number = 5,
                grid = BuildingGrid(xs = listOf(0, 3, 8), ys = listOf(0, 5), storeys = listOf(3)),
                foundations = nodes(3, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 0.5, people = 0.5)),
                allowed = FRAME,
                slabs = BOTH_SLABS,
                budget = 1_100,
                stars = StarRule(thriftyCost = 1_060, calmUse = 0.8),
            ),
            // 6. The wind along X: a brace in each frame along it, front and back.
            BuildingLevel(
                id = "first-shake",
                number = 6,
                grid = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 4), storeys = listOf(3)),
                foundations = nodes(2, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 1.0, people = 0.5)),
                allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.BRACE),
                slabs = THIN,
                budget = 420,
                wind = 16.0,
                stars = StarRule(thriftyCost = 390, calmUse = 0.9),
            ),
            // 7. Stiffness: the plain frame does not break in the wind, but it sways too far.
            BuildingLevel(
                id = "too-much-sway",
                number = 7,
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
            // 8. A long shed with the wind on its long face: the frames across it, 6 cells deep, are too long
            //    for a brace, so they stand the wind by their own strength, the end ones as much as the middle.
            BuildingLevel(
                id = "long-shed",
                number = 8,
                grid = BuildingGrid(xs = listOf(0, 3, 6, 9, 12), ys = listOf(0, 6), storeys = listOf(3)),
                foundations = nodes(5, 2),
                loads = listOf(StoreyLoad(level = 1, dead = 0.5, people = 0.5)),
                allowed = BRACED,
                slabs = THIN,
                budget = 1_800,
                wind = 4.0,
                windAlong = listOf(Axis.Y),
                stars = StarRule(thriftyCost = 1_780, calmUse = 0.85),
            ),
            // 9. A soft storey: walls stiffen the storeys above, and the open one below takes all the movement.
            BuildingLevel(
                id = "soft-storey",
                number = 9,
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
            // 10. A heavy top: a full tank on half the roof is pushed as hard as it is heavy, through both storeys.
            BuildingLevel(
                id = "heavy-top",
                number = 10,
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
            // 11. A tall first storey: its longer columns bend more, and the bus door keeps one bay open.
            BuildingLevel(
                id = "tall-first-storey",
                number = 11,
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
            // 12. A narrow tower in the wind from both sides: it bends as a whole, so it needs a brace in every
            //     storey both ways, and the columns at its foot are pulled and squashed the most.
            BuildingLevel(
                id = "narrow-tower",
                number = 12,
                grid = BuildingGrid(xs = listOf(0, 3), ys = listOf(0, 3), storeys = listOf(3, 3, 3, 3)),
                foundations = nodes(2, 2),
                loads = (1..4).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                allowed = BRACED,
                slabs = THIN,
                budget = 1_850,
                wind = 2.0,
                windAlong = listOf(Axis.X, Axis.Y),
                swayLimit = 0.42,
                stars = StarRule(thriftyCost = 1_800, calmUse = 0.6),
            ),
            // 13. The first wall: a wall in a bay is far stiffer than the frame around it.
            BuildingLevel(
                id = "first-wall",
                number = 13,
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
            // 14. A wall must reach the ground: one that stops above the open shop fronts leaves them alone.
            BuildingLevel(
                id = "walls-to-the-ground",
                number = 14,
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
            // 15. Walls and frame together: a hall open from the ground to the roof, a tank above it, walls at both ends.
            BuildingLevel(
                id = "walls-and-frame",
                number = 15,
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
            // 16. A tower in the wind from two sides: a wall along X does nothing against a push along Y, and
            //     the columns beside the walls carry what the walls turn into a push down.
            BuildingLevel(
                id = "wind-from-two-sides",
                number = 16,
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
            // 17. A corner shop: no wall in its shop front, so the walls stand at the back and the sides, and the
            //     building is told it would twist. The game does not simulate the twist: it only says so.
            BuildingLevel(
                id = "corner-shop",
                number = 17,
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
            // 18. Row houses, shop fronts all along the street: the slabs span front to back onto the party
            //     lines, the push along Y goes into walls at both ends, and the push along X into the back.
            BuildingLevel(
                id = "row-houses",
                number = 18,
                grid = BuildingGrid(xs = listOf(0, 2, 4, 6, 8), ys = listOf(0, 4), storeys = listOf(3, 3)),
                foundations = nodes(5, 2),
                loads = (1..2).map { StoreyLoad(level = it, dead = 0.5, people = 0.5) },
                keepOpen = (0..3).map { OpenBay(X1, it, 0) },
                allowed = WALLED,
                slabs = THIN,
                budget = 2_100,
                shake = 0.3,
                shakeAlong = listOf(Axis.X, Axis.Y),
                stars = StarRule(thriftyCost = 2_050, calmUse = 0.9),
            ),
            // 19. The last one: four storeys shaken both ways, everything allowed, not enough money for
            //     the heaviest parts everywhere.
            BuildingLevel(
                id = "four-storeys",
                number = 19,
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
     * The training building the tutorial is played on, before level 1: one bay twice as wide as it is
     * deep, one storey, its slab carried front to back, on four heavy columns. A test meets its weight,
     * the people, the wind against its long side (along Y) and an earthquake shaking it side to side
     * (along X), and each in turn breaks the build the one before it fixed: light beams all round break
     * when the people come in; with heavy beams front and back, the wind breaks a side beam; with a brace
     * in each side frame, the earthquake breaks a front beam; with a wall in the front and back frames
     * too, it stands. It is not one of [all]: it has no number on the map and opens nothing.
     */
    val training: BuildingLevel =
        BuildingLevel(
            id = TRAINING_ID,
            number = 0,
            grid = BuildingGrid(xs = listOf(0, 4), ys = listOf(0, 2), storeys = listOf(3)),
            foundations = nodes(2, 2),
            loads = listOf(StoreyLoad(level = 1, dead = 13.0, people = 6.5)),
            allowed =
                setOf(
                    PartType.HEAVY_COLUMN,
                    PartType.LIGHT_BEAM,
                    PartType.HEAVY_BEAM,
                    PartType.BRACE,
                    PartType.WALL,
                ),
            slabs = THIN,
            budget = 900,
            wind = 15.0,
            windAlong = listOf(Axis.Y),
            shake = 0.8,
            shakeAlong = listOf(Axis.X),
            stars = StarRule(thriftyCost = 750, calmUse = 0.85),
        )

    const val FREE_SITE_ID = "sandbox"

    /**
     * The free building site set up as [spec] (normalized first): a building without a lesson, every
     * node a foundation, every part and slab allowed, as good as no budget, and no stars
     * ([BuildingLevel.scored] is false). Every floor carries what its use puts on it; the people come in
     * when [FreeSiteSpec.people] is on; the wind and the shaking blow and shake as the spec says, zero
     * for none. The weight is always there. A change of the spec is a change of the level, so a build is
     * simply tested again; a part that no longer fits the grid is the screen's to drop.
     */
    fun freeSite(spec: FreeSiteSpec): BuildingLevel {
        val s = spec.normalized()
        val grid = s.grid
        return BuildingLevel(
            id = FREE_SITE_ID,
            number = 0,
            grid = grid,
            foundations = nodes(grid.xs.size, grid.ys.size),
            loads =
                (1..grid.levels).map {
                    StoreyLoad(level = it, dead = s.use.dead, people = if (s.people) s.use.people else 0.0)
                },
            allowed = PartType.entries.toSet(),
            slabs = SlabType.entries.toSet(),
            budget = FREE_SITE_BUDGET,
            wind = s.wind,
            windAlong = s.windAlong,
            shake = s.shake,
            shakeAlong = s.shakeAlong,
            stars = StarRule(thriftyCost = 0, calmUse = 0.0),
            scored = false,
        )
    }

    /**
     * The free site at [size], one of three ready set-ups of square bays three cells long and storeys
     * three cells high, for a home: the same as [freeSite] of the matching [FreeSiteSpec].
     */
    fun freeSite(
        size: FreeSiteSize,
        shake: Double = FREE_DEFAULT_SHAKE,
        people: Boolean = true,
        wind: Double = 0.0,
        windAlong: List<Axis> = listOf(Axis.X),
        shakeAlong: List<Axis> = listOf(Axis.X, Axis.Y),
    ): BuildingLevel =
        freeSite(
            FreeSiteSpec(
                baysAlongX = size.grid.xs.size - 1,
                baysAlongY = size.grid.ys.size - 1,
                spanAlongX = FREE_SIZE_SPAN,
                spanAlongY = FREE_SIZE_SPAN,
                storeys = size.grid.levels,
                storeyHeight = FREE_SIZE_SPAN,
                use = FreeSiteUse.HOME,
                people = people,
                wind = wind,
                windAlong = windAlong,
                shake = shake,
                shakeAlong = shakeAlong,
            ),
        )

    /** The shaking a free building may be tested with, as a share of the weight. */
    val FREE_SHAKE: ClosedFloatingPointRange<Double> = 0.0..1.0

    /** The wind a free building may be tested with, as a force for each square cell of the face it meets. */
    val FREE_WIND: ClosedFloatingPointRange<Double> = 0.0..20.0

    /** The shaking a free building starts with. */
    const val FREE_DEFAULT_SHAKE = 0.2

    private const val FREE_SITE_BUDGET = 100_000

    /** The bay length and storey height of every [FreeSiteSize]. */
    private const val FREE_SIZE_SPAN = 3

    /** Every node of a plan [columns] lines by [rows] lines, as foundations. */
    private fun nodes(
        columns: Int,
        rows: Int,
    ): List<PlanNode> = (0 until columns).flatMap { i -> (0 until rows).map { j -> PlanNode(i, j) } }
}
