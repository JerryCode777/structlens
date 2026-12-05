package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.Serializable

/** One change to a building build, checked like any other whether the player or a coach makes it. */
@Serializable
sealed interface BuildingEdit {
    @Serializable
    data class Add(
        val part: BuildingPart,
    ) : BuildingEdit

    @Serializable
    data class Remove(
        val partId: String,
    ) : BuildingEdit
}

/**
 * Why [part] cannot be added to [build] in [level], or null when it can. It uses the refusals of the
 * elevation levels: [EditRefusal.WRONG_SHAPE] is a part type of the wrong kind, such as a beam type
 * for a column, and [EditRefusal.OUTSIDE_THE_GRID] a line, node, bay or storey the grid does not have.
 * Pure and quick, so a screen can ask it for every place a part is dragged over.
 */
fun checkBuildingPart(
    level: BuildingLevel,
    build: BuildingBuild,
    part: BuildingPart,
): EditRefusal? {
    val grid = level.grid
    val others = level.given + build.parts
    return when {
        !part.fitsIn(grid) -> EditRefusal.OUTSIDE_THE_GRID
        !part.typeAllowedIn(level) -> EditRefusal.TYPE_NOT_ALLOWED
        !part.typeHasItsKind() -> EditRefusal.WRONG_SHAPE
        grid.longestOf(part) > part.maxLength() + LENGTH_SLACK -> EditRefusal.TOO_LONG
        part is BuildingPart.Column && part.storey == 0 && part.at !in level.foundations -> EditRefusal.NO_FOUNDATION
        others.any { part.sitsOn(it) } -> EditRefusal.OVERLAPS_ANOTHER
        part.isOpenBlocked(level) -> EditRefusal.IN_AN_OPEN_AREA
        others.any { it.id == part.id } -> EditRefusal.ID_TAKEN
        build.costIn(grid) + part.costIn(grid) > level.budget -> EditRefusal.OVER_BUDGET
        others.size >= BuildingLevel.MAX_PARTS -> EditRefusal.TOO_MANY_PARTS
        else -> null
    }
}

/** Why [edit] cannot be made to [build] in [level], or null when it can. */
fun checkBuildingEdit(
    level: BuildingLevel,
    build: BuildingBuild,
    edit: BuildingEdit,
): EditRefusal? =
    when (edit) {
        is BuildingEdit.Add -> {
            checkBuildingPart(level, build, edit.part)
        }

        is BuildingEdit.Remove -> {
            when {
                build.parts.any { it.id == edit.partId } -> null
                level.given.any { it.id == edit.partId } -> EditRefusal.GIVEN_BY_THE_LEVEL
                else -> EditRefusal.NOT_FOUND
            }
        }
    }

/** This build after [edit]. Check the edit first with [checkBuildingEdit]: nothing is checked here. */
fun BuildingBuild.applying(edit: BuildingEdit): BuildingBuild =
    when (edit) {
        is BuildingEdit.Add -> copy(parts = parts + edit.part)
        is BuildingEdit.Remove -> copy(parts = parts.filterNot { it.id == edit.partId })
    }

/**
 * This build with only the parts [level] accepts, taken in order as [checkBuildingPart] would take
 * them. When a free site is set up again (see [BuildingLevels.freeSite]), a part on a line, bay or
 * storey that is gone, or now too long for its place, is dropped, and the rest is kept as built.
 */
fun BuildingBuild.keptFor(level: BuildingLevel): BuildingBuild =
    BuildingBuild(
        parts.fold(emptyList()) { kept, part ->
            if (checkBuildingPart(level, BuildingBuild(kept), part) == null) kept + part else kept
        },
    )

/** What still keeps a building from being tested. */
@Serializable
enum class BuildingGapKind {
    /** A part breaks a rule of the level, which a build made through [checkBuildingEdit] never does. */
    PART_REFUSED,

    /** A column above the ground has no column under it. */
    COLUMN_HANGS,

    /** A beam has no column under one of its ends. */
    BEAM_HANGS,

    /** A wall or a brace lacks a column at one side of its bay. */
    BAY_NOT_FRAMED,

    /** A slab lacks a beam under an edge that carries it (see [SlabSpan]). */
    SLAB_HANGS,

    /** A bay the level loads has no slab. */
    FLOOR_MISSING,
}

/** One thing that keeps a building from being tested, with the part or the place it is about. */
@Serializable
data class BuildingGap(
    val kind: BuildingGapKind,
    val partId: String? = null,
    val refusal: EditRefusal? = null,
    /** For a missing floor: the bay and its level. For a hanging slab: the edge without a beam. */
    val bay: PlanBay? = null,
    val level: Int? = null,
    val edge: FrameLine? = null,
)

/** Everything that keeps [build] from being tested in [level]; empty when it can be. */
fun buildingGapsOf(
    level: BuildingLevel,
    build: BuildingBuild,
): List<BuildingGap> {
    val gaps = mutableListOf<BuildingGap>()
    var checked = BuildingBuild()
    for (part in build.parts) {
        val refusal = checkBuildingPart(level, checked, part)
        if (refusal != null) gaps += BuildingGap(BuildingGapKind.PART_REFUSED, partId = part.id, refusal = refusal)
        checked = checked.copy(parts = checked.parts + part)
    }
    if (gaps.isNotEmpty()) return gaps
    val grid = level.grid
    val parts = level.given + build.parts
    val columns = parts.filterIsInstance<BuildingPart.Column>().map { it.at to it.storey }.toSet()
    val beams = parts.filterIsInstance<BuildingPart.Beam>().map { Triple(it.line, it.bay, it.level) }.toSet()

    fun columnUnder(
        node: PlanNode,
        level: Int,
    ) = (node to level - 1) in columns
    for (part in parts) {
        when (part) {
            is BuildingPart.Column -> {
                if (part.storey > 0 && !columnUnder(part.at, part.storey)) {
                    gaps += BuildingGap(BuildingGapKind.COLUMN_HANGS, partId = part.id)
                }
            }

            is BuildingPart.Beam -> {
                val (a, b) = grid.endsOf(part.line, part.bay)
                if (!columnUnder(a, part.level) || !columnUnder(b, part.level)) {
                    gaps += BuildingGap(BuildingGapKind.BEAM_HANGS, partId = part.id)
                }
            }

            is BuildingPart.Wall, is BuildingPart.Brace -> {
                val (line, bay, storey) =
                    when (part) {
                        is BuildingPart.Wall -> Triple(part.line, part.bay, part.storey)
                        else -> (part as BuildingPart.Brace).let { Triple(it.line, it.bay, it.storey) }
                    }
                val (a, b) = grid.endsOf(line, bay)
                if ((a to storey) !in columns || (b to storey) !in columns) {
                    gaps += BuildingGap(BuildingGapKind.BAY_NOT_FRAMED, partId = part.id)
                }
            }

            is BuildingPart.Slab -> {
                for (edge in grid.carryingEdgesOf(part.bay)) {
                    if (Triple(edge, part.bay.bayAlong(edge), part.level) !in beams) {
                        gaps += BuildingGap(BuildingGapKind.SLAB_HANGS, partId = part.id, edge = edge)
                    }
                }
            }
        }
    }
    val slabs = parts.filterIsInstance<BuildingPart.Slab>().map { it.bay to it.level }.toSet()
    for (load in level.loads) {
        for (bay in load.bays ?: grid.allBays()) {
            if ((bay to load.level) !in slabs) {
                gaps += BuildingGap(BuildingGapKind.FLOOR_MISSING, bay = bay, level = load.level)
            }
        }
    }
    return gaps
}

/** Every bay of the plan, front to back and left to right within each row. */
fun BuildingGrid.allBays(): List<PlanBay> =
    (0 until ys.size - 1).flatMap { j -> (0 until xs.size - 1).map { i -> PlanBay(i, j) } }

private fun BuildingPart.fitsIn(grid: BuildingGrid): Boolean =
    when (this) {
        is BuildingPart.Column -> grid.has(at) && storey in grid.storeys.indices
        is BuildingPart.Beam -> grid.has(line) && bay in 0 until grid.baysOn(line) && level in 1..grid.levels
        is BuildingPart.Wall -> grid.has(line) && bay in 0 until grid.baysOn(line) && storey in grid.storeys.indices
        is BuildingPart.Brace -> grid.has(line) && bay in 0 until grid.baysOn(line) && storey in grid.storeys.indices
        is BuildingPart.Slab -> grid.has(bay) && level in 1..grid.levels
    }

private fun BuildingPart.typeAllowedIn(level: BuildingLevel): Boolean =
    when (this) {
        is BuildingPart.Column -> type in level.allowed
        is BuildingPart.Beam -> type in level.allowed
        is BuildingPart.Wall -> type in level.allowed
        is BuildingPart.Brace -> type in level.allowed
        is BuildingPart.Slab -> type in level.slabs
    }

private fun BuildingPart.typeHasItsKind(): Boolean =
    when (this) {
        is BuildingPart.Column -> type.kind == PartKind.COLUMN
        is BuildingPart.Beam -> type.kind == PartKind.BEAM
        is BuildingPart.Wall -> type.kind == PartKind.WALL
        is BuildingPart.Brace -> type.kind == PartKind.BRACE
        is BuildingPart.Slab -> true
    }

private fun BuildingPart.maxLength(): Int =
    when (this) {
        is BuildingPart.Column -> type.maxLength
        is BuildingPart.Beam -> type.maxLength
        is BuildingPart.Wall -> type.maxLength
        is BuildingPart.Brace -> type.maxLength
        is BuildingPart.Slab -> type.maxSpan
    }

/** True when this part takes the place of [other]: the same place for a kind, and one wall or brace to a bay. */
private fun BuildingPart.sitsOn(other: BuildingPart): Boolean =
    when (this) {
        is BuildingPart.Column -> {
            other is BuildingPart.Column && other.at == at && other.storey == storey
        }

        is BuildingPart.Beam -> {
            other is BuildingPart.Beam && other.line == line && other.bay == bay && other.level == level
        }

        is BuildingPart.Slab -> {
            other is BuildingPart.Slab && other.bay == bay && other.level == level
        }

        is BuildingPart.Wall, is BuildingPart.Brace -> {
            val mine = fillsBay()
            mine != null && mine == other.fillsBay()
        }
    }

/** The bay a wall or a brace fills, or null for other parts. */
private fun BuildingPart.fillsBay(): OpenBay? =
    when (this) {
        is BuildingPart.Wall -> OpenBay(line, bay, storey)
        is BuildingPart.Brace -> OpenBay(line, bay, storey)
        else -> null
    }

private fun BuildingPart.isOpenBlocked(level: BuildingLevel): Boolean = fillsBay()?.let { it in level.keepOpen } == true

private const val LENGTH_SLACK = 1e-9
