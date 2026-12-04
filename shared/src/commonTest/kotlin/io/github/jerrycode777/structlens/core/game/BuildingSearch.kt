package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame

/**
 * A small search over the builds a first player might try in a building level, as [GameSearch] does
 * for the elevation levels: the plain light frame, every build one move away from it, and the frame of
 * the heaviest columns and beams.
 */
internal object BuildingSearch {
    /** One build tried, with what it is. */
    class Try(
        val name: String,
        val build: BuildingBuild,
    )

    /** The plain frame a first player builds: a light column on every node, a light beam on every bay of every line, a slab where the level loads. */
    fun plainFrame(level: BuildingLevel): BuildingBuild = frame(level)

    /** The same frame of the heaviest columns and beams the level offers. */
    fun heaviestFrame(level: BuildingLevel): BuildingBuild =
        frame(
            level,
            column = if (PartType.HEAVY_COLUMN in level.allowed) PartType.HEAVY_COLUMN else PartType.LIGHT_COLUMN,
            beam = if (PartType.HEAVY_BEAM in level.allowed) PartType.HEAVY_BEAM else PartType.LIGHT_BEAM,
        )

    /**
     * Every build one move from the plain frame that the level accepts: one part made heavier, one
     * wall in any bay of any line and storey, or one brace either way across it.
     */
    fun oneMoveFrom(level: BuildingLevel): List<Try> {
        val plain = plainFrame(level)
        val tries = mutableListOf<Try>()
        val grid = level.grid
        for (line in grid.lines) {
            for (bay in 0 until grid.baysOn(line)) {
                for (storey in grid.storeys.indices) {
                    val place = "${lineLabel(line)}/$bay/$storey"
                    val extras =
                        listOf(
                            BuildingPart.Wall("extra", line, bay, storey),
                            BuildingPart.Brace("extra", line, bay, storey, rising = true),
                            BuildingPart.Brace("extra", line, bay, storey, rising = false),
                        )
                    for (extra in extras) {
                        if (checkBuildingPart(level, plain, extra) == null) {
                            val kind = if (extra is BuildingPart.Wall) "wall" else "brace"
                            tries += Try("$kind $place", plain.copy(parts = plain.parts + extra))
                        }
                    }
                }
            }
        }
        plain.parts.forEachIndexed { index, part ->
            val heavier =
                when (part) {
                    is BuildingPart.Column -> {
                        part.copy(type = PartType.HEAVY_COLUMN).takeIf {
                            PartType.HEAVY_COLUMN in
                                level.allowed
                        }
                    }

                    is BuildingPart.Beam -> {
                        part.copy(type = PartType.HEAVY_BEAM).takeIf {
                            PartType.HEAVY_BEAM in
                                level.allowed
                        }
                    }

                    is BuildingPart.Slab -> {
                        part.copy(type = SlabType.THICK_SLAB).takeIf {
                            SlabType.THICK_SLAB in
                                level.slabs
                        }
                    }

                    else -> {
                        null
                    }
                }
            if (heavier != null) {
                val build = plain.copy(parts = plain.parts.toMutableList().also { it[index] = heavier })
                if (build.costIn(grid) <= level.budget) tries += Try("heavier ${part.id}", build)
            }
        }
        return tries
    }
}
