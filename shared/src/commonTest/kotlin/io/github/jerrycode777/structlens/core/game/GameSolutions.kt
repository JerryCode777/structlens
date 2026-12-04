package io.github.jerrycode777.structlens.core.game

/** A level played three ways: what a first try looks like, a build that passes, and one that takes every star. */
class Played(
    /** The obvious first try, which must not pass. */
    val naive: GameBuild,
    /** A build that stands. */
    val solution: GameBuild,
    /** A build that earns three stars, where one is stored. */
    val best: GameBuild? = null,
)

/** Stored builds for every level of the game, so that each is proven to be both failable and solvable. */
object GameSolutions {
    private val bays4 = listOf(0, 2, 4)
    private val bays6 = listOf(0, 2, 4, 6)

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
                    solution =
                        buildOf {
                            column(0, 0, 2)
                            column(4, 0, 2)
                            beam(2, 0, 4, heavy = true)
                        },
                    best = buildOf { frame(bays4, listOf(0, 2)) },
                ),
            "two-storeys" to
                Played(
                    naive = buildOf { frame(bays4, listOf(0, 2, 4)) },
                    solution = buildOf { frame(bays4, listOf(0, 2, 4), heavyColumnsBelow = 2) },
                    best =
                        buildOf {
                            column(0, 0, 2)
                            column(2, 0, 2, heavy = true)
                            column(4, 0, 2)
                            beam(2, 0, 2)
                            beam(2, 2, 4)
                            frame(bays4, listOf(2, 4))
                        },
                ),
            "first-shake" to
                Played(
                    naive = buildOf { frame(listOf(0, 3), listOf(0, 2)) },
                    solution =
                        buildOf {
                            frame(listOf(0, 3), listOf(0, 2))
                            brace(0, 0, 3, 2)
                        },
                ),
            "too-much-sway" to
                Played(
                    naive = buildOf { frame(listOf(0, 3, 6), listOf(0, 2, 4)) },
                    solution =
                        buildOf {
                            frame(listOf(0, 3, 6), listOf(0, 2, 4))
                            brace(0, 0, 3, 2)
                            brace(0, 2, 3, 4)
                            brace(6, 0, 3, 2)
                            brace(6, 2, 3, 4)
                        },
                ),
            "soft-storey" to
                Played(
                    naive = buildOf { frame(bays6, listOf(0, 2, 4, 6)) },
                    solution =
                        buildOf {
                            frame(bays6, listOf(0, 2, 4, 6))
                            brace(4, 0, 6, 2)
                            brace(6, 0, 4, 2)
                        },
                ),
            "heavy-top" to
                Played(
                    naive = buildOf { frame(bays4, listOf(0, 2, 4)) },
                    solution =
                        buildOf {
                            frame(bays4, listOf(0, 2, 4))
                            brace(0, 0, 2, 2)
                            brace(0, 2, 2, 4)
                            brace(4, 0, 2, 2)
                            brace(4, 2, 2, 4)
                        },
                ),
            "tall-first-storey" to
                Played(
                    naive = buildOf { frame(bays4, listOf(0, 3, 5)) },
                    solution = buildOf { frame(bays4, listOf(0, 3, 5), heavyColumnsBelow = 3) },
                ),
            "short-column" to
                Played(
                    naive =
                        buildOf {
                            column(0, 0, 3)
                            column(3, 0, 3)
                            column(6, 2, 3)
                            beam(3, 0, 3)
                            beam(3, 3, 6)
                        },
                    solution =
                        buildOf {
                            column(0, 0, 3)
                            column(3, 0, 3)
                            column(6, 2, 3, heavy = true)
                            beam(3, 0, 3)
                            beam(3, 3, 6)
                        },
                ),
            "first-wall" to
                Played(
                    naive = buildOf { frame(bays6, listOf(0, 2, 4)) },
                    solution =
                        buildOf {
                            frame(bays6, listOf(0, 2, 4))
                            wall(2, 0, 4, 2)
                            wall(2, 2, 4, 4)
                        },
                ),
            "walls-to-the-ground" to
                Played(
                    naive =
                        buildOf {
                            frame(bays6, listOf(0, 2, 4, 6))
                            wall(2, 2, 4, 4)
                            wall(2, 4, 4, 6)
                        },
                    solution =
                        buildOf {
                            frame(bays6, listOf(0, 2, 4, 6))
                            wall(0, 0, 2, 2)
                            wall(0, 2, 2, 4)
                            wall(0, 4, 2, 6)
                        },
                ),
            "walls-and-frame" to
                Played(
                    naive =
                        buildOf {
                            frame(listOf(0, 2, 4, 6, 8), listOf(0, 2, 4, 6))
                            for (y in listOf(0, 2, 4)) wall(0, y, 2, y + 2)
                        },
                    solution =
                        buildOf {
                            frame(listOf(0, 2, 4, 6, 8), listOf(0, 2, 4, 6))
                            for (y in listOf(0, 2, 4)) {
                                wall(0, y, 2, y + 2)
                                wall(6, y, 8, y + 2)
                            }
                        },
                ),
            "four-storeys" to
                Played(
                    naive =
                        buildOf {
                            frame(bays6, listOf(0, 2, 4, 6, 8))
                            for (y in listOf(0, 2, 4, 6)) wall(0, y, 2, y + 2)
                        },
                    solution =
                        buildOf {
                            frame(bays6, listOf(0, 2, 4, 6, 8))
                            for (y in listOf(0, 2, 4, 6)) {
                                wall(0, y, 2, y + 2)
                                wall(4, y, 6, y + 2)
                            }
                        },
                ),
        )
}
