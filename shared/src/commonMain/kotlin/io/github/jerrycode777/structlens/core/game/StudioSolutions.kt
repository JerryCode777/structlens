package io.github.jerrycode777.structlens.core.game

/**
 * For every level of the campaign ([BuildingLevels.all]), a 3-star solution from the studio: a build
 * that passes core's checks, fits the budget and stands with three stars (see `StudioSolutionsTest`).
 * It is one good way to build the level, never the only one and never called the best. A player who is
 * stuck may see it as the last hint, and one who passed may compare it with their own.
 *
 * Each starts from the plain frame of light parts and changes only what the level's lesson is about.
 * Its parts carry the ids the building screen gives a part in the same place, so a copied solution is
 * edited like one built by hand. The training building and the free site have none.
 */
object StudioSolutions {
    private val X1 = FrameLine(Axis.X, 0)
    private val X2 = FrameLine(Axis.X, 1)
    private val A = FrameLine(Axis.Y, 0)
    private val B = FrameLine(Axis.Y, 1)
    private val C = FrameLine(Axis.Y, 2)
    private val E = FrameLine(Axis.Y, 4)

    /** The studio's solution of the level with [levelId], or null when the studio has none for it. */
    fun of(levelId: String): BuildingBuild? {
        val level = BuildingLevels.byId(levelId) ?: return null
        val recipe = RECIPES[levelId] ?: return null
        return Draft(level).apply(recipe).build()
    }

    /** The ids of the levels with a solution: every level of the campaign. */
    val levelIds: Set<String> get() = RECIPES.keys

    private val RECIPES: Map<String, Draft.() -> Unit> =
        mapOf(
            "first-beam" to { heavyBeams { it.line == A || it.line == B } },
            "two-storeys" to { heavyColumns { it.storey == 0 } },
            "two-rooms" to {
                heavyColumns { it.at.i == 1 }
                heavyBeams { it.line == B }
            },
            "long-rooms" to {
                heavyBeams { it.line.axis == Axis.Y }
                heavyColumns { it.at.i in 1..2 }
            },
            "big-room" to {
                heavyBeams { it.line == B || it.line == C || (it.line.axis == Axis.X && it.bay == 1) }
                heavyColumns { it.at.i >= 1 }
            },
            "first-shake" to { braces(X1 to 0, X2 to 0, storeys = 0..0) },
            "too-much-sway" to { braces(X1 to 0, X1 to 1, X2 to 0, X2 to 1, storeys = 0..1) },
            "long-shed" to {
                heavyBeams { it.line.axis == Axis.Y }
                heavyColumns { it.storey == 0 }
            },
            "soft-storey" to { braces(X1 to 1, X2 to 0, X2 to 1, storeys = 0..0) },
            "heavy-top" to { braces(X1 to 0, X1 to 1, X2 to 0, X2 to 1, storeys = 0..1) },
            "tall-first-storey" to {
                braces(X1 to 1, X2 to 0, X2 to 1, storeys = 0..0)
                heavyColumns { it.storey == 0 }
            },
            "narrow-tower" to {
                braces(X1 to 0, X2 to 0, A to 0, B to 0, storeys = 0..3)
                heavyColumns { it.storey <= 1 }
            },
            "first-wall" to { walls(X1 to 0, X2 to 1, storeys = 0..1) },
            "walls-to-the-ground" to { walls(X1 to 2, X2 to 2, storeys = 0..1) },
            "walls-and-frame" to {
                walls(X1 to 0, X1 to 2, X2 to 0, X2 to 2, storeys = 0..2)
                heavyBeams { it.line.axis == Axis.X && it.bay == 1 }
                heavyColumns { it.at.i in 1..2 }
            },
            "wind-from-two-sides" to {
                walls(X1 to 0, X2 to 0, A to 0, B to 0, storeys = 0..2)
                heavyColumns { it.storey == 0 }
            },
            "corner-shop" to {
                heavyColumns { it.at.i == 1 }
                heavyBeams { it.line == B }
                walls(X2 to 0, X2 to 1, A to 0, C to 0, storeys = 0..1)
            },
            "row-houses" to { walls(A to 0, E to 0, X2 to 0, X2 to 3, storeys = 0..1) },
            "four-storeys" to {
                walls(X1 to 1, X2 to 0, X2 to 1, A to 0, C to 0, storeys = 0..3)
                heavyColumns { it.storey == 0 }
            },
        )

    /**
     * A solution being written: the plain frame of [level] (a light column on every node of every
     * storey, a light beam on every bay of every line and floor, and on every loaded bay the lightest
     * slab that reaches across it), then the changes of its recipe.
     */
    private class Draft(
        val level: BuildingLevel,
    ) {
        private val grid = level.grid
        private val parts: MutableList<BuildingPart> = plainFrame().toMutableList()

        fun build(): BuildingBuild = BuildingBuild(parts.toList())

        fun heavyColumns(pick: (BuildingPart.Column) -> Boolean) =
            change { if (it is BuildingPart.Column && pick(it)) it.copy(type = PartType.HEAVY_COLUMN) else it }

        fun heavyBeams(pick: (BuildingPart.Beam) -> Boolean) =
            change { if (it is BuildingPart.Beam && pick(it)) it.copy(type = PartType.HEAVY_BEAM) else it }

        /** Every part put through [how], in place. */
        private fun change(how: (BuildingPart) -> BuildingPart) {
            for (index in parts.indices) parts[index] = how(parts[index])
        }

        /** A wall in each bay of [bays] (a line and a bay of it), through every storey of [storeys]. */
        fun walls(
            vararg bays: Pair<FrameLine, Int>,
            storeys: IntRange,
        ) {
            for ((line, bay) in bays) {
                for (s in storeys) parts += BuildingPart.Wall("w-${line.id}-$bay-$s", line, bay, s)
            }
        }

        /** A brace in each bay of [bays] through every storey of [storeys], slanting one way and the other in turn. */
        fun braces(
            vararg bays: Pair<FrameLine, Int>,
            storeys: IntRange,
        ) {
            for ((line, bay) in bays) {
                for (s in storeys) {
                    parts += BuildingPart.Brace("r-${line.id}-$bay-$s", line, bay, s, rising = (s + bay) % 2 == 0)
                }
            }
        }

        private fun plainFrame(): List<BuildingPart> {
            val frame = mutableListOf<BuildingPart>()
            for (storey in grid.storeys.indices) {
                for (i in grid.xs.indices) {
                    for (j in grid.ys.indices) {
                        val node = PlanNode(i, j)
                        if (storey == 0 && node !in level.foundations) continue
                        frame += BuildingPart.Column("c-$i-$j-$storey", node, storey, PartType.LIGHT_COLUMN)
                    }
                }
            }
            for (k in 1..grid.levels) {
                for (line in grid.lines) {
                    for (bay in 0 until grid.baysOn(line)) {
                        frame += BuildingPart.Beam("b-${line.id}-$bay-$k", line, bay, k, PartType.LIGHT_BEAM)
                    }
                }
            }
            val loaded =
                level.loads
                    .flatMap { load ->
                        (load.bays ?: grid.allBays()).map { it to load.level }
                    }.distinct()
            for ((bay, k) in loaded) frame += BuildingPart.Slab("s-${bay.i}-${bay.j}-$k", bay, k, lightestSlab(bay))
            return frame
        }

        /** The lightest slab the level offers that reaches across [bay]. */
        private fun lightestSlab(bay: PlanBay): SlabType {
            val span = grid.sidesOf(bay).let { (x, y) -> minOf(x, y) }
            return level.slabs.filter { it.maxSpan >= span }.minByOrNull { it.weightPerCell } ?: SlabType.THIN_SLAB
        }
    }
}
