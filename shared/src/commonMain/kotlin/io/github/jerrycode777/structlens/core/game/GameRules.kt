package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One change to a build. A change a coach suggests is one of these, checked like any other. */
@Serializable
sealed interface BuildEdit {
    /** Adds [part]. */
    @Serializable
    data class Add(
        val part: GamePart,
    ) : BuildEdit

    /** Removes the part with [partId]. */
    @Serializable
    data class Remove(
        val partId: String,
    ) : BuildEdit
}

/** Why a part cannot be built, or a change cannot be made. */
@Serializable
enum class EditRefusal {
    /** An end lies outside the grid. */
    OUTSIDE_THE_GRID,

    /** The level does not offer this type of part. */
    TYPE_NOT_ALLOWED,

    /** Both ends are the same point. */
    NO_LENGTH,

    /** A column that is not upright, a beam that is not level, a brace or a wall that is not slanted. */
    WRONG_SHAPE,

    /** Longer than its type can be built. */
    TOO_LONG,

    /** An end touches the ground where there is no foundation. */
    NO_FOUNDATION,

    /** It lies along a part that is already there, or covers a wall that is. */
    OVERLAPS_ANOTHER,

    /** A brace or a wall where the level keeps the space open. */
    IN_AN_OPEN_AREA,

    /** Another part already has this id. */
    ID_TAKEN,

    /** With it the build would cost more than the budget. */
    OVER_BUDGET,

    /** The level and the build together would have more parts than a test takes. */
    TOO_MANY_PARTS,

    /** There is no part with that id to remove. */
    NOT_FOUND,

    /** The part belongs to the level and cannot be removed. */
    GIVEN_BY_THE_LEVEL,
}

/**
 * Why [part] cannot be added to [build] in [level], or null when it can. Pure and quick, so a
 * screen can ask it for every position of a part being dragged.
 */
fun checkPart(
    level: GameLevel,
    build: GameBuild,
    part: GamePart,
): EditRefusal? {
    val others = level.given + build.parts
    val dx = abs(part.b.x - part.a.x)
    val dy = abs(part.b.y - part.a.y)
    val shapeFits =
        when (part.type.kind) {
            PartKind.COLUMN -> dx == 0
            PartKind.BEAM -> dy == 0
            PartKind.BRACE, PartKind.WALL -> dx != 0 && dy != 0
        }
    val longest = if (part.type.kind == PartKind.BRACE) part.length else max(dx, dy).toDouble()
    return when {
        listOf(
            part.a,
            part.b,
        ).any { it.x !in 0..level.width || it.y !in 0..level.height } -> EditRefusal.OUTSIDE_THE_GRID

        part.type !in level.allowed -> EditRefusal.TYPE_NOT_ALLOWED

        part.a == part.b -> EditRefusal.NO_LENGTH

        !shapeFits -> EditRefusal.WRONG_SHAPE

        longest > part.type.maxLength + LENGTH_SLACK -> EditRefusal.TOO_LONG

        listOf(part.a, part.b).any { it.y == 0 && it !in level.foundations } -> EditRefusal.NO_FOUNDATION

        others.any { part.overlaps(it) } -> EditRefusal.OVERLAPS_ANOTHER

        part.type.kind.fillsABay && level.keepOpen.any { part.crosses(it) } -> EditRefusal.IN_AN_OPEN_AREA

        others.any { it.id == part.id } -> EditRefusal.ID_TAKEN

        build.cost + part.cost > level.budget -> EditRefusal.OVER_BUDGET

        others.size >= GameLevel.MAX_PARTS -> EditRefusal.TOO_MANY_PARTS

        else -> null
    }
}

/** Why [edit] cannot be made to [build] in [level], or null when it can. */
fun checkEdit(
    level: GameLevel,
    build: GameBuild,
    edit: BuildEdit,
): EditRefusal? =
    when (edit) {
        is BuildEdit.Add -> {
            checkPart(level, build, edit.part)
        }

        is BuildEdit.Remove -> {
            when {
                build.parts.any { it.id == edit.partId } -> null
                level.given.any { it.id == edit.partId } -> EditRefusal.GIVEN_BY_THE_LEVEL
                else -> EditRefusal.NOT_FOUND
            }
        }
    }

/** This build after [edit]. Check the edit first with [checkEdit]: nothing is checked here. */
fun GameBuild.applying(edit: BuildEdit): GameBuild =
    when (edit) {
        is BuildEdit.Add -> copy(parts = parts + edit.part)
        is BuildEdit.Remove -> copy(parts = parts.filterNot { it.id == edit.partId })
    }

/** What still keeps a build from being tested. */
@Serializable
enum class BuildGapKind {
    /** A stretch of a floor has no beam under it. */
    FLOOR_NOT_CARRIED,

    /** A heavy thing stands where no part ends. */
    LOAD_WITHOUT_A_JOINT,

    /** A part breaks a rule of the level, which a build made through [checkEdit] never does. */
    PART_REFUSED,
}

/** One thing that keeps a build from being tested, with where it is. */
@Serializable
data class BuildGap(
    val kind: BuildGapKind,
    /** For a floor: the left end of the cell that is not carried, at the floor's height. For a load: where it stands. */
    val at: GridPoint? = null,
    /** For a refused part: its id and why. */
    val partId: String? = null,
    val refusal: EditRefusal? = null,
)

/** Everything that keeps [build] from being tested in [level]; empty when it can be. */
fun gapsOf(
    level: GameLevel,
    build: GameBuild,
): List<BuildGap> {
    val gaps = mutableListOf<BuildGap>()
    var checked = GameBuild()
    for (part in build.parts) {
        val refusal = checkPart(level, checked, part)
        if (refusal != null) gaps += BuildGap(BuildGapKind.PART_REFUSED, partId = part.id, refusal = refusal)
        checked = checked.copy(parts = checked.parts + part)
    }
    val parts = level.given + build.parts
    for (cell in uncarriedCells(level, parts)) gaps += BuildGap(BuildGapKind.FLOOR_NOT_CARRIED, at = cell)
    val ends = parts.flatMap { it.corners() }.toSet()
    for (load in level.pointLoads) {
        if (load.at !in ends) gaps += BuildGap(BuildGapKind.LOAD_WITHOUT_A_JOINT, at = load.at)
    }
    return gaps
}

/** The cells of the floors of [level] that no beam among [parts] lies under, each by its left end. */
internal fun uncarriedCells(
    level: GameLevel,
    parts: List<GamePart>,
): List<GridPoint> {
    val beams = parts.filter { it.type.kind == PartKind.BEAM }
    return level.floors.flatMap { floor ->
        (floor.fromX until floor.toX)
            .filter { x ->
                beams.none { it.a.y == floor.y && min(it.a.x, it.b.x) <= x && max(it.a.x, it.b.x) >= x + 1 }
            }.map { GridPoint(it, floor.y) }
    }
}

/** The points where this part is joined to others whatever else is built: its ends, or the four corners of a wall. */
internal fun GamePart.corners(): List<GridPoint> =
    if (type.kind == PartKind.WALL) listOf(a, b, GridPoint(a.x, b.y), GridPoint(b.x, a.y)) else listOf(a, b)

private val PartKind.fillsABay: Boolean get() = this == PartKind.BRACE || this == PartKind.WALL

private val PartKind.isStraightOnTheGrid: Boolean get() = this == PartKind.COLUMN || this == PartKind.BEAM

/** True when this part lies along [other] for some length, is the same brace, or covers part of the same wall. */
private fun GamePart.overlaps(other: GamePart): Boolean =
    when {
        type.kind.isStraightOnTheGrid && other.type.kind.isStraightOnTheGrid -> {
            val upright = a.x == b.x
            val otherUpright = other.a.x == other.b.x
            when {
                upright != otherUpright -> false
                upright -> a.x == other.a.x && sharedLength(a.y, b.y, other.a.y, other.b.y) > 0
                else -> a.y == other.a.y && sharedLength(a.x, b.x, other.a.x, other.b.x) > 0
            }
        }

        type.kind == PartKind.BRACE && other.type.kind == PartKind.BRACE -> {
            setOf(a, b) == setOf(other.a, other.b)
        }

        type.kind == PartKind.WALL && other.type.kind == PartKind.WALL -> {
            sharedLength(a.x, b.x, other.a.x, other.b.x) > 0 && sharedLength(a.y, b.y, other.a.y, other.b.y) > 0
        }

        else -> {
            false
        }
    }

/** True when the rectangle this part spans shares some area with [area]. */
private fun GamePart.crosses(area: GridArea): Boolean =
    sharedLength(a.x, b.x, area.lowerLeft.x, area.upperRight.x) > 0 &&
        sharedLength(a.y, b.y, area.lowerLeft.y, area.upperRight.y) > 0

/** How much of the stretch between [a] and [b] is also between [c] and [d]; zero or less when none. */
private fun sharedLength(
    a: Int,
    b: Int,
    c: Int,
    d: Int,
): Int = min(max(a, b), max(c, d)) - max(min(a, b), min(c, d))

private const val LENGTH_SLACK = 1e-9
