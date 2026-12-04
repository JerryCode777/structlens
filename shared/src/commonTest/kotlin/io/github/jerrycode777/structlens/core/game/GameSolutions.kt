package io.github.jerrycode777.structlens.core.game

/** A level played three ways: what a first try looks like, a first build that passes, and one that takes every star. */
class Played(
    /** The obvious first try, which must not pass. */
    val naive: GameBuild,
    /** A build that stands without taking every star: from level 4 on, the cheapest kind of answer. */
    val solution: GameBuild,
    /** A build that earns three stars. In the first three levels it is the one move the level teaches. */
    val best: GameBuild,
)

/**
 * Stored builds for every level of the game, so that each is proven to be failable, solvable and
 * winnable with three stars. Most start from the plain light frame of the level (see
 * [GameSearch.plainFrame]) and add what the level's lesson is about.
 */
object GameSolutions {
    private fun level(id: String) = GameLevels.all.first { it.id == id }

    private fun plain(id: String) = GameSearch.plainFrame(level(id))

    /** This build with [more] added to it. */
    private fun GameBuild.with(more: BuildWriter.() -> Unit): GameBuild =
        GameBuild(parts + buildOf(more).parts.map { it.copy(id = "x-${it.id}") })

    /** This build with every light beam swapped for a heavy one. */
    private fun GameBuild.heavyBeams() =
        GameBuild(parts.map { if (it.type == PartType.LIGHT_BEAM) it.copy(type = PartType.HEAVY_BEAM) else it })

    /** This build with the light columns that end at or below [height] swapped for heavy ones. */
    private fun GameBuild.heavyColumnsUpTo(height: Int) =
        GameBuild(
            parts.map {
                if (it.type == PartType.LIGHT_COLUMN && maxOf(it.a.y, it.b.y) <= height) {
                    it.copy(type = PartType.HEAVY_COLUMN)
                } else {
                    it
                }
            },
        )

    /** This build with the part [id] swapped for [type]. */
    private fun GameBuild.swapping(
        id: String,
        type: PartType,
    ) = GameBuild(parts.map { if (it.id == id) it.copy(type = type) else it })

    /** Both diagonals of the bay from ([left], [low]) to ([right], [high]). */
    private fun BuildWriter.cross(
        left: Int,
        low: Int,
        right: Int,
        high: Int,
    ) {
        brace(left, low, right, high)
        brace(left, high, right, low)
    }

    val byLevel: Map<String, Played> =
        mapOf(
            "first-beam" to
                Played(
                    naive =
                        buildOf {
                            column(0, 0, 2)
                            column(4, 0, 2)
                            beam(2, 0, 4)
                        },
                    // The other answer: no column in the middle, a deeper beam instead. It costs more.
                    solution =
                        buildOf {
                            column(0, 0, 2)
                            column(4, 0, 2)
                            beam(2, 0, 4, heavy = true)
                        },
                    best = plain("first-beam"),
                ),
            "two-storeys" to
                Played(
                    naive = plain("two-storeys"),
                    solution = plain("two-storeys").heavyColumnsUpTo(2),
                    best = plain("two-storeys").swapping("c2-0", PartType.HEAVY_COLUMN),
                ),
            "first-shake" to
                Played(
                    naive = plain("first-shake"),
                    solution = plain("first-shake").with { cross(0, 0, 3, 2) },
                    best = plain("first-shake").with { brace(0, 0, 3, 2) },
                ),
            "too-much-sway" to
                Played(
                    naive = plain("too-much-sway"),
                    solution =
                        plain("too-much-sway").with {
                            brace(0, 0, 3, 2)
                            cross(3, 2, 6, 4)
                        },
                    best =
                        plain("too-much-sway").with {
                            brace(0, 0, 3, 2)
                            brace(0, 2, 3, 4)
                            cross(3, 0, 6, 2)
                        },
                ),
            "soft-storey" to
                Played(
                    naive = plain("soft-storey"),
                    solution = plain("soft-storey").with { wall(4, 0, 6, 2) },
                    best =
                        plain("soft-storey").heavyBeams().with {
                            wall(4, 0, 6, 2)
                            brace(2, 2, 4, 4)
                        },
                ),
            "heavy-top" to
                Played(
                    naive = plain("heavy-top"),
                    solution =
                        plain("heavy-top").with {
                            brace(0, 0, 2, 2)
                            brace(2, 0, 4, 2)
                            brace(2, 2, 4, 4)
                        },
                    best =
                        plain("heavy-top").with {
                            cross(0, 0, 2, 2)
                            cross(2, 0, 4, 2)
                            cross(2, 2, 4, 4)
                        },
                ),
            "tall-first-storey" to
                Played(
                    naive = plain("tall-first-storey"),
                    solution = plain("tall-first-storey").with { cross(2, 0, 4, 3) },
                    best =
                        plain("tall-first-storey").with {
                            cross(2, 0, 4, 3)
                            brace(0, 3, 2, 5)
                        },
                ),
            "short-column" to
                Played(
                    naive = plain("short-column"),
                    solution = plain("short-column").swapping("c6-2", PartType.HEAVY_COLUMN),
                    best =
                        plain("short-column").with {
                            cross(0, 0, 3, 3)
                            cross(3, 2, 6, 3)
                        },
                ),
            "first-wall" to
                Played(
                    naive = plain("first-wall"),
                    solution = plain("first-wall").with { wall(2, 0, 4, 2) },
                    best =
                        plain("first-wall").with {
                            wall(2, 0, 4, 2)
                            wall(2, 2, 4, 4)
                        },
                ),
            "walls-to-the-ground" to
                Played(
                    // Walls where the ground floor may not be closed, so they stop above it.
                    naive =
                        plain("walls-to-the-ground").with {
                            wall(2, 2, 4, 4)
                            wall(2, 4, 4, 6)
                        },
                    solution =
                        plain("walls-to-the-ground").with {
                            wall(0, 0, 2, 2)
                            wall(0, 2, 2, 4)
                        },
                    best =
                        plain("walls-to-the-ground").with {
                            wall(0, 0, 2, 2)
                            wall(0, 2, 2, 4)
                            wall(0, 4, 2, 6)
                        },
                ),
            "walls-and-frame" to
                Played(
                    naive = plain("walls-and-frame"),
                    // A heavy column under the tank for two storeys, and walls from the ground at both ends.
                    solution =
                        plain("walls-and-frame")
                            .swapping("c4-0", PartType.HEAVY_COLUMN)
                            .swapping("c4-2", PartType.HEAVY_COLUMN)
                            .with {
                                for (y in listOf(0, 2)) {
                                    wall(0, y, 2, y + 2)
                                    wall(6, y, 8, y + 2)
                                }
                            },
                    best =
                        plain("walls-and-frame")
                            .swapping("c4-0", PartType.HEAVY_COLUMN)
                            .swapping("c4-2", PartType.HEAVY_COLUMN)
                            .with {
                                for (y in listOf(0, 2, 4)) {
                                    wall(0, y, 2, y + 2)
                                    wall(6, y, 8, y + 2)
                                }
                            },
                ),
            "four-storeys" to
                Played(
                    naive = plain("four-storeys"),
                    solution =
                        plain("four-storeys").with {
                            wall(0, 0, 2, 2)
                            wall(0, 2, 2, 4)
                            wall(4, 0, 6, 2)
                            wall(4, 2, 6, 4)
                        },
                    best =
                        plain("four-storeys").heavyColumnsUpTo(2).with {
                            brace(0, 2, 2, 4)
                            brace(4, 2, 6, 4)
                        },
                ),
        )
}
