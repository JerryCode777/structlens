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

    /** The two rooms with the line between them made heavy, as their lesson teaches: it stands, with three stars. */
    fun twoRoomsThatStand(level: BuildingLevel): BuildingBuild {
        val lineB = setOf("c-B-1-0", "c-B-2-0", "b-B-0-1")
        return frame(level).let { plain ->
            plain.copy(
                parts =
                    plain.parts.map { part ->
                        when {
                            part.id !in lineB -> part
                            part is BuildingPart.Column -> part.copy(type = PartType.HEAVY_COLUMN)
                            part is BuildingPart.Beam -> part.copy(type = PartType.HEAVY_BEAM)
                            else -> part
                        }
                    },
            )
        }
    }

    /**
     * Every column, every beam and a slab on every loaded bay, of the types given. Without a [slab]
     * type, each bay gets the lightest slab the level offers that reaches across it.
     */
    fun frame(
        level: BuildingLevel,
        column: PartType = if (PartType.LIGHT_COLUMN in level.allowed) PartType.LIGHT_COLUMN else PartType.HEAVY_COLUMN,
        beam: PartType = PartType.LIGHT_BEAM,
        slab: SlabType? = null,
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
        for ((bay, k) in loaded) parts += BuildingPart.Slab(slabId(bay, k), bay, k, slab ?: lightestSlab(level, bay))
        val given = level.given.map { it.id }.toSet()
        return BuildingBuild(parts.filter { it.id !in given })
    }

    /** The lightest slab [level] offers that reaches across [bay], or the thin one when none does. */
    fun lightestSlab(
        level: BuildingLevel,
        bay: PlanBay,
    ): SlabType {
        val span = level.grid.sidesOf(bay).let { (x, y) -> minOf(x, y) }
        return level.slabs.filter { it.maxSpan >= span }.minByOrNull { it.weightPerCell } ?: SlabType.THIN_SLAB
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
