package io.github.jerrycode777.structlens.core.game

/**
 * A short way to write a build in a test: each call adds one part with the next id. Columns and
 * beams are light unless said otherwise.
 */
class BuildWriter {
    private val parts = mutableListOf<GamePart>()

    private fun add(
        a: GridPoint,
        b: GridPoint,
        type: PartType,
    ) {
        parts += GamePart("p${parts.size + 1}", a, b, type)
    }

    fun column(
        x: Int,
        from: Int,
        to: Int,
        heavy: Boolean = false,
    ) = add(GridPoint(x, from), GridPoint(x, to), if (heavy) PartType.HEAVY_COLUMN else PartType.LIGHT_COLUMN)

    fun beam(
        y: Int,
        from: Int,
        to: Int,
        heavy: Boolean = false,
    ) = add(GridPoint(from, y), GridPoint(to, y), if (heavy) PartType.HEAVY_BEAM else PartType.LIGHT_BEAM)

    fun brace(
        fromX: Int,
        fromY: Int,
        toX: Int,
        toY: Int,
    ) = add(GridPoint(fromX, fromY), GridPoint(toX, toY), PartType.BRACE)

    fun wall(
        fromX: Int,
        fromY: Int,
        toX: Int,
        toY: Int,
    ) = add(GridPoint(fromX, fromY), GridPoint(toX, toY), PartType.WALL)

    /** Columns at every one of [xs] for every storey between the heights in [levels], and beams between them. */
    fun frame(
        xs: List<Int>,
        levels: List<Int>,
        heavyColumnsBelow: Int = -1,
        heavyBeams: Boolean = false,
    ) {
        for ((low, high) in levels.zipWithNext()) {
            for (x in xs) column(x, low, high, heavy = high <= heavyColumnsBelow)
            for ((left, right) in xs.zipWithNext()) beam(high, left, right, heavyBeams)
        }
    }

    fun build() = GameBuild(parts.toList())
}

fun buildOf(write: BuildWriter.() -> Unit): GameBuild = BuildWriter().apply(write).build()
