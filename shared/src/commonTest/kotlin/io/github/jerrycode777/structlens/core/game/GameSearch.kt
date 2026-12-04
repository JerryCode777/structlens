package io.github.jerrycode777.structlens.core.game

/**
 * Plays a level the way someone who has never seen it might: the plain frame that carries every
 * floor, built from the lightest parts, and every build one move away from it. Nobody play-tests
 * the levels, so the tests let this stand in for a first player.
 */
object GameSearch {
    /** One build of the search with what was done to the plain frame to get it. */
    class Try(
        val move: String,
        val build: GameBuild,
        /** True when the move was only swapping a part for the heavier one of its kind. */
        val isUpgrade: Boolean = false,
    )

    private fun lines(level: GameLevel): List<GridPoint> =
        level.foundations
            .filter { foot -> level.floors.any { foot.x in it.fromX..it.toX } }
            .sortedBy { it.x }

    private fun heights(level: GameLevel): List<Int> =
        level.floors
            .map { it.y }
            .distinct()
            .sorted()

    /**
     * A column on every foundation up to the top floor, cut at each floor, and a beam between
     * neighbouring columns under every floor: of [columns] and [beams], and without the parts the
     * level already gives.
     */
    fun plainFrame(
        level: GameLevel,
        columns: PartType = PartType.LIGHT_COLUMN,
        beams: PartType = PartType.LIGHT_BEAM,
    ): GameBuild {
        val parts = mutableListOf<GamePart>()
        val feet = lines(level)
        for (foot in feet) {
            val stops = listOf(foot.y) + heights(level).filter { it > foot.y }
            for ((low, high) in stops.zipWithNext()) {
                parts += GamePart("c${foot.x}-$low", GridPoint(foot.x, low), GridPoint(foot.x, high), columns)
            }
        }
        for (floor in level.floors) {
            for ((left, right) in feet.zipWithNext()) {
                if (left.x >= floor.fromX && right.x <= floor.toX) {
                    parts +=
                        GamePart(
                            "b${floor.y}-${left.x}",
                            GridPoint(left.x, floor.y),
                            GridPoint(right.x, floor.y),
                            beams,
                        )
                }
            }
        }
        return GameBuild(parts)
    }

    /** The plain frame of the heaviest columns and beams the level offers. */
    fun heaviestFrame(level: GameLevel): GameBuild =
        plainFrame(
            level,
            columns = if (PartType.HEAVY_COLUMN in level.allowed) PartType.HEAVY_COLUMN else PartType.LIGHT_COLUMN,
            beams = if (PartType.HEAVY_BEAM in level.allowed) PartType.HEAVY_BEAM else PartType.LIGHT_BEAM,
        )

    /** Every build one move away from the plain light frame that the level accepts: one brace, one wall, or one heavier part. */
    fun oneMoveFrom(level: GameLevel): List<Try> {
        val frame = plainFrame(level)
        val tries = mutableListOf<Try>()
        val feet = lines(level)
        for ((left, right) in feet.zipWithNext()) {
            val stops = listOf(maxOf(left.y, right.y)) + heights(level).filter { it > maxOf(left.y, right.y) }
            for ((low, high) in stops.zipWithNext()) {
                val rising = GamePart("extra", GridPoint(left.x, low), GridPoint(right.x, high), PartType.BRACE)
                val falling = GamePart("extra", GridPoint(left.x, high), GridPoint(right.x, low), PartType.BRACE)
                val wall = GamePart("extra", GridPoint(left.x, low), GridPoint(right.x, high), PartType.WALL)
                for (extra in listOf(rising, falling, wall)) {
                    if (checkPart(level, frame, extra) == null) {
                        val name = "${extra.type.name.lowercase()} ${extra.a.x},${extra.a.y}-${extra.b.x},${extra.b.y}"
                        tries += Try(name, GameBuild(frame.parts + extra))
                    }
                }
            }
        }
        frame.parts.forEachIndexed { index, part ->
            val heavier =
                when (part.type) {
                    PartType.LIGHT_COLUMN -> PartType.HEAVY_COLUMN
                    PartType.LIGHT_BEAM -> PartType.HEAVY_BEAM
                    else -> null
                }
            if (heavier != null && heavier in level.allowed) {
                val parts = frame.parts.toMutableList().also { it[index] = part.copy(type = heavier) }
                val build = GameBuild(parts)
                if (build.cost <= level.budget) tries += Try("heavier ${part.id}", build, isUpgrade = true)
            }
        }
        return tries
    }

    /**
     * The same level made a little easier: 15% less shaking and wind where something pushes it
     * sideways, or 10% less weight and fewer people where nothing does.
     */
    fun easier(level: GameLevel): GameLevel =
        if (level.shake > 0.0 || level.wind > 0.0) {
            level.copy(shake = level.shake * LESS_SHAKING, wind = level.wind * LESS_SHAKING)
        } else {
            level.copy(floors = level.floors.map { it.scaled(LESS_WEIGHT) })
        }

    /** The same level made harder by [factor]: its shaking and wind where something pushes it sideways, or its weight and people. */
    fun harder(
        level: GameLevel,
        factor: Double,
    ): GameLevel =
        if (level.shake > 0.0 || level.wind > 0.0) {
            level.copy(shake = level.shake * factor, wind = level.wind * factor)
        } else {
            level.copy(floors = level.floors.map { it.scaled(factor) })
        }

    private fun FloorLoad.scaled(factor: Double) =
        copy(weightPerCell = weightPerCell * factor, peoplePerCell = peoplePerCell * factor)

    private const val LESS_SHAKING = 0.85
    private const val LESS_WEIGHT = 0.9
}
