package io.github.jerrycode777.structlens.core.game

/**
 * Builds for the building levels' tests: a full frame of one column type and one beam type, every
 * column on every node of every storey, every beam on every bay of every line and level, and a slab
 * on every bay the level loads. Ids follow one scheme, so a test can swap a part by its id.
 */
internal object BuildingFixtures {
    fun columnId(
        node: PlanNode,
        storey: Int,
    ) = "c-${nodeLabel(node)}-$storey"

    fun beamId(
        line: FrameLine,
        bay: Int,
        level: Int,
    ) = "b-${lineLabel(line)}-$bay-$level"

    fun slabId(
        bay: PlanBay,
        level: Int,
    ) = "s-${bay.i}${bay.j}-$level"

    fun wallId(
        line: FrameLine,
        bay: Int,
        storey: Int,
    ) = "w-${lineLabel(line)}-$bay-$storey"

    /** Every column, every beam and a slab on every loaded bay, of the types given. */
    fun frame(
        level: BuildingLevel,
        column: PartType = PartType.LIGHT_COLUMN,
        beam: PartType = PartType.LIGHT_BEAM,
        slab: SlabType = SlabType.THIN_SLAB,
    ): BuildingBuild {
        val grid = level.grid
        val parts = mutableListOf<BuildingPart>()
        for (storey in grid.storeys.indices) {
            for (i in grid.xs.indices) {
                for (j in grid.ys.indices) {
                    val node = PlanNode(i, j)
                    if (storey == 0 && node !in level.foundations) continue
                    parts += BuildingPart.Column(columnId(node, storey), node, storey, column)
                }
            }
        }
        for (k in 1..grid.levels) {
            for (line in grid.lines) {
                for (bay in 0 until grid.baysOn(line)) {
                    parts +=
                        BuildingPart.Beam(beamId(line, bay, k), line, bay, k, beam)
                }
            }
        }
        val loaded = level.loads.flatMap { load -> (load.bays ?: grid.allBays()).map { it to load.level } }.distinct()
        for ((bay, k) in loaded) parts += BuildingPart.Slab(slabId(bay, k), bay, k, slab)
        val given = level.given.map { it.id }.toSet()
        return BuildingBuild(parts.filter { it.id !in given })
    }

    /** [build] with the part [id] swapped for [part], or [part] added when there is no such part. */
    fun BuildingBuild.with(part: BuildingPart): BuildingBuild =
        if (parts.any { it.id == part.id }) {
            copy(parts = parts.map { if (it.id == part.id) part else it })
        } else {
            copy(parts = parts + part)
        }

    /** [build] without the parts whose ids are in [ids]. */
    fun BuildingBuild.without(vararg ids: String): BuildingBuild = copy(parts = parts.filterNot { it.id in ids })

    fun wall(
        line: FrameLine,
        bay: Int,
        storey: Int,
    ) = BuildingPart.Wall(wallId(line, bay, storey), line, bay, storey)
}
