package io.github.jerrycode777.structlens.core.game

/**
 * The levels of the game, in the order they are played. Each is a made-up building that teaches one
 * idea about giving a building its structure; none is a real building, and every weight, push and
 * budget in them is a game value chosen so that the idea shows.
 */
object GameLevels {
    private val FRAME = setOf(PartType.LIGHT_COLUMN, PartType.HEAVY_COLUMN, PartType.LIGHT_BEAM, PartType.HEAVY_BEAM)
    private val BRACED = FRAME + PartType.BRACE
    private val WALLED = FRAME + PartType.WALL

    /** Every level, by its number. */
    val all: List<GameLevel> =
        listOf(
            // 1. A beam on two columns: a long beam bends too much; a column in the middle, or a deeper beam.
            GameLevel(
                id = "first-beam",
                number = 1,
                width = 4,
                height = 3,
                foundations = ground(0, 2, 4),
                floors = listOf(FloorLoad(y = 2, fromX = 0, toX = 4, weightPerCell = 21.0, peoplePerCell = 9.0)),
                allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.HEAVY_BEAM),
                budget = 130,
                stars = StarRule(thriftyCost = 100, calmUse = 0.5),
            ),
            // 2. Two storeys: the columns below carry both floors.
            GameLevel(
                id = "two-storeys",
                number = 2,
                width = 4,
                height = 5,
                foundations = ground(0, 2, 4),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 4, weightPerCell = 36.4, peoplePerCell = 15.6),
                        FloorLoad(y = 4, fromX = 0, toX = 4, weightPerCell = 36.4, peoplePerCell = 15.6),
                    ),
                allowed = FRAME,
                budget = 280,
                stars = StarRule(thriftyCost = 230, calmUse = 0.82),
            ),
            // 3. The wind: a frame that carries its weight is pushed sideways, from one side.
            GameLevel(
                id = "first-shake",
                number = 3,
                width = 3,
                height = 3,
                foundations = ground(0, 3),
                floors = listOf(FloorLoad(y = 2, fromX = 0, toX = 3, weightPerCell = 11.2, peoplePerCell = 4.8)),
                allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM, PartType.BRACE),
                budget = 130,
                wind = 50.0,
                stars = StarRule(thriftyCost = 100, calmUse = 0.92),
            ),
            // 4. Stiffness: under the wind it does not break, but it sways too far.
            GameLevel(
                id = "too-much-sway",
                number = 4,
                width = 6,
                height = 5,
                foundations = ground(0, 3, 6),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 6, weightPerCell = 5.6, peoplePerCell = 2.4),
                        FloorLoad(y = 4, fromX = 0, toX = 6, weightPerCell = 5.6, peoplePerCell = 2.4),
                    ),
                allowed = BRACED,
                budget = 340,
                wind = 11.0,
                swayLimit = 0.06,
                stars = StarRule(thriftyCost = 330, calmUse = 0.47),
            ),
            // 5. A soft storey: the storeys above are stiff, and the open one below takes all the movement.
            GameLevel(
                id = "soft-storey",
                number = 5,
                width = 6,
                height = 7,
                foundations = ground(0, 2, 4, 6),
                given =
                    listOf(
                        GamePart("upper-wall-1", GridPoint(0, 2), GridPoint(2, 4), PartType.WALL),
                        GamePart("upper-wall-2", GridPoint(4, 2), GridPoint(6, 4), PartType.WALL),
                        GamePart("upper-wall-3", GridPoint(0, 4), GridPoint(2, 6), PartType.WALL),
                        GamePart("upper-wall-4", GridPoint(4, 4), GridPoint(6, 6), PartType.WALL),
                    ),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 6, weightPerCell = 5.6, peoplePerCell = 2.4),
                        FloorLoad(y = 4, fromX = 0, toX = 6, weightPerCell = 5.6, peoplePerCell = 2.4),
                        FloorLoad(y = 6, fromX = 0, toX = 6, weightPerCell = 5.6, peoplePerCell = 2.4),
                    ),
                // The shop front: the two bays on the left stay open.
                keepOpen = listOf(GridArea(GridPoint(0, 0), GridPoint(4, 2))),
                allowed = BRACED + PartType.WALL - PartType.HEAVY_COLUMN,
                budget = 700,
                shake = 0.65,
                stars = StarRule(thriftyCost = 685, calmUse = 0.79),
            ),
            // 6. A heavy top: a tank on the roof is pushed as hard as it is heavy.
            GameLevel(
                id = "heavy-top",
                number = 6,
                width = 4,
                height = 5,
                foundations = ground(0, 2, 4),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 4, weightPerCell = 5.6, peoplePerCell = 2.4),
                        FloorLoad(y = 4, fromX = 0, toX = 4, weightPerCell = 5.6, peoplePerCell = 2.4),
                    ),
                pointLoads = listOf(PointLoad(GridPoint(2, 4), 60.0)),
                allowed = BRACED,
                budget = 310,
                shake = 0.65,
                stars = StarRule(thriftyCost = 305, calmUse = 0.76),
            ),
            // 7. A tall first storey: longer columns bend more and buckle sooner.
            GameLevel(
                id = "tall-first-storey",
                number = 7,
                width = 4,
                height = 6,
                foundations = ground(0, 2, 4),
                floors =
                    listOf(
                        FloorLoad(y = 3, fromX = 0, toX = 4, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 5, fromX = 0, toX = 4, weightPerCell = 7.0, peoplePerCell = 3.0),
                    ),
                keepOpen = listOf(GridArea(GridPoint(0, 0), GridPoint(2, 3))),
                allowed = BRACED,
                budget = 300,
                shake = 0.85,
                stars = StarRule(thriftyCost = 295, calmUse = 0.76),
            ),
            // 8. A short column: on stepped ground the shortest column is the stiffest and takes most of the push.
            GameLevel(
                id = "short-column",
                number = 8,
                width = 6,
                height = 4,
                foundations = listOf(GridPoint(0, 0), GridPoint(3, 0), GridPoint(6, 2)),
                floors = listOf(FloorLoad(y = 3, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0)),
                allowed = BRACED,
                budget = 230,
                shake = 1.0,
                stars = StarRule(thriftyCost = 220, calmUse = 0.57),
            ),
            // 9. The first wall: a wall in a bay is far stiffer than the frame around it.
            GameLevel(
                id = "first-wall",
                number = 9,
                width = 6,
                height = 5,
                foundations = ground(0, 2, 4, 6),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 6, weightPerCell = 8.4, peoplePerCell = 3.6),
                        FloorLoad(y = 4, fromX = 0, toX = 6, weightPerCell = 8.4, peoplePerCell = 3.6),
                    ),
                allowed = WALLED - PartType.HEAVY_COLUMN,
                budget = 360,
                shake = 0.85,
                wind = 1.0,
                stars = StarRule(thriftyCost = 340, calmUse = 0.75),
            ),
            // 10. A wall must reach the ground: one that stops above an open storey leaves that storey alone.
            GameLevel(
                id = "walls-to-the-ground",
                number = 10,
                width = 6,
                height = 7,
                foundations = ground(0, 2, 4, 6),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 4, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 6, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                    ),
                keepOpen = listOf(GridArea(GridPoint(2, 0), GridPoint(6, 2))),
                allowed = WALLED - PartType.HEAVY_COLUMN,
                budget = 520,
                shake = 0.55,
                wind = 1.0,
                stars = StarRule(thriftyCost = 505, calmUse = 0.83),
            ),
            // 11. Walls and frame together: a hall open from the ground to the roof, walls at both ends, a frame for the weight.
            GameLevel(
                id = "walls-and-frame",
                number = 11,
                width = 8,
                height = 7,
                foundations = ground(0, 2, 4, 6, 8),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 8, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 4, fromX = 0, toX = 8, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 6, fromX = 0, toX = 8, weightPerCell = 7.0, peoplePerCell = 3.0),
                    ),
                pointLoads = listOf(PointLoad(GridPoint(4, 6), 50.0)),
                keepOpen = listOf(GridArea(GridPoint(2, 0), GridPoint(6, 6))),
                allowed = WALLED,
                budget = 780,
                shake = 0.5,
                wind = 0.5,
                stars = StarRule(thriftyCost = 760, calmUse = 0.9),
            ),
            // 12. The last one: four storeys, everything allowed, little money.
            GameLevel(
                id = "four-storeys",
                number = 12,
                width = 6,
                height = 9,
                foundations = ground(0, 2, 4, 6),
                floors =
                    listOf(
                        FloorLoad(y = 2, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 4, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 6, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                        FloorLoad(y = 8, fromX = 0, toX = 6, weightPerCell = 7.0, peoplePerCell = 3.0),
                    ),
                keepOpen = listOf(GridArea(GridPoint(2, 0), GridPoint(4, 2))),
                allowed = PartType.entries.toSet(),
                budget = 720,
                shake = 0.47,
                wind = 1.0,
                stars = StarRule(thriftyCost = 700, calmUse = 0.87),
            ),
        )

    /** The level with [id], or null when there is none. */
    fun byId(id: String): GameLevel? = all.firstOrNull { it.id == id }

    /**
     * The training site the tutorial is played on, before level 1. One bay two cells wide with a
     * heavy floor: two columns and a beam is the obvious first build, and under the weight alone its
     * beam breaks and the floor falls. One more column, under the middle of the beam, makes it
     * stand. It is not one of [all]: it has no number on the map and opens nothing.
     */
    val training: GameLevel =
        GameLevel(
            id = TRAINING_ID,
            number = 0,
            width = 2,
            height = 3,
            foundations = ground(0, 1, 2),
            floors = listOf(FloorLoad(y = 2, fromX = 0, toX = 2, weightPerCell = 56.0, peoplePerCell = 24.0)),
            allowed = setOf(PartType.LIGHT_COLUMN, PartType.LIGHT_BEAM),
            budget = 100,
            stars = StarRule(thriftyCost = 80, calmUse = 0.8),
        )

    const val TRAINING_ID = "training"

    /**
     * A level without a lesson, to build freely in: the whole grid may be built on, every part is
     * allowed, there is as good as no budget, and a test there gives no stars ([GameLevel.scored] is
     * false). Prefer [freeSite], which offers the sizes a screen should show.
     */
    fun sandbox(
        width: Int = 8,
        height: Int = 9,
        floorsAt: List<Int> = listOf(2, 4, 6),
        shake: Double = 0.5,
        people: Boolean = true,
        wind: Double = 0.0,
    ): GameLevel =
        GameLevel(
            id = SANDBOX_ID,
            number = 0,
            width = width,
            height = height,
            foundations = (0..width).map { GridPoint(it, 0) },
            floors =
                floorsAt.map {
                    FloorLoad(
                        y = it,
                        fromX = 0,
                        toX = width,
                        weightPerCell = 7.0,
                        peoplePerCell = if (people) 3.0 else 0.0,
                    )
                },
            allowed = PartType.entries.toSet(),
            budget = SANDBOX_BUDGET,
            shake = shake,
            wind = wind,
            stars = StarRule(thriftyCost = 0, calmUse = 0.0),
            scored = false,
        )

    /**
     * The free site at [size]. Each phase of the test can be switched: [people] come in or not, the
     * [wind] blows (clamped to [FREE_WIND]; zero for none) and the ground shakes up to [shake] (clamped
     * to [FREE_SHAKE]; zero for none). The dead load is always there. A change of any of them is a
     * change of the level, so a build is simply tested again on the level with the new values. No stars.
     */
    fun freeSite(
        size: FreeSiteSize,
        shake: Double = FreeSiteSize.DEFAULT_SHAKE,
        people: Boolean = true,
        wind: Double = 0.0,
    ): GameLevel =
        sandbox(
            width = size.width,
            height = size.height,
            floorsAt = size.floorsAt,
            shake = if (shake.isFinite()) shake.coerceIn(FREE_SHAKE) else FreeSiteSize.DEFAULT_SHAKE,
            people = people,
            wind = if (wind.isFinite()) wind.coerceIn(FREE_WIND) else 0.0,
        )

    /** The shaking a free site may be tested with, as a share of the weight. */
    val FREE_SHAKE: ClosedFloatingPointRange<Double> = 0.0..1.5

    /** The wind a free site may be tested with, as a force for each cell of the building's height. */
    val FREE_WIND: ClosedFloatingPointRange<Double> = 0.0..30.0

    const val SANDBOX_ID = "sandbox"
    private const val SANDBOX_BUDGET = 100_000

    private fun ground(vararg xs: Int): List<GridPoint> = xs.map { GridPoint(it, 0) }
}
