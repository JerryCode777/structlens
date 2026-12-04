package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.applying
import io.github.jerrycode777.structlens.core.game.checkEdit
import io.github.jerrycode777.structlens.core.game.checkPart
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/*
 * What a player's hand does on the grid of a level, without a screen: which point a touch means,
 * which part a drag proposes, which part lies under a finger, and the build with its history. The
 * rules of what may be built are the game's (`checkPart`); nothing here decides them again.
 */

/**
 * The build of a level while it is being made, with what came before and what was undone. Every
 * change goes through the rules of the game: one that is refused changes nothing and says why.
 */
data class GameEditorState(
    val build: GameBuild = GameBuild(),
    private val past: List<GameBuild> = emptyList(),
    private val future: List<GameBuild> = emptyList(),
    /** Counts the parts ever added, so that the id of a removed part is never given again. */
    private val added: Int = 0,
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** The id the next part gets. */
    val nextId: String get() = PLAYER_PART + (added + 1)

    /**
     * With a part of [type] from [from] to wherever a drag to [to] leads, or unchanged with the reason it is refused.
     */
    fun adding(
        level: GameLevel,
        type: PartType,
        from: GridPoint,
        to: GridPoint,
    ): Pair<GameEditorState, EditRefusal?> {
        val part = proposedPart(type, from, to, nextId)
        val refusal = checkPart(level, build, part)
        if (refusal != null) return this to refusal
        return changed(build.applying(BuildEdit.Add(part))).copy(added = added + 1) to null
    }

    /** Without the part with [partId], or unchanged with the reason: a part of the level stays. */
    fun removing(
        level: GameLevel,
        partId: String,
    ): Pair<GameEditorState, EditRefusal?> {
        val edit = BuildEdit.Remove(partId)
        val refusal = checkEdit(level, build, edit)
        if (refusal != null) return this to refusal
        return changed(build.applying(edit)) to null
    }

    /** With nothing built. It can be undone like any other change. */
    fun cleared(): GameEditorState = if (build.parts.isEmpty()) this else changed(GameBuild())

    fun undone(): GameEditorState =
        if (!canUndo) this else copy(build = past.last(), past = past.dropLast(1), future = future + build)

    fun redone(): GameEditorState =
        if (!canRedo) this else copy(build = future.last(), past = past + build, future = future.dropLast(1))

    private fun changed(next: GameBuild) =
        copy(build = next, past = (past + build).takeLast(MAX_HISTORY), future = emptyList())

    private companion object {
        const val PLAYER_PART = "p"
        const val MAX_HISTORY = 100
    }
}

/**
 * The part of [type] a drag from [from] to [to] means. A column stays upright and a beam level
 * however the finger wanders, and neither is drawn longer than its type can be built: the hand
 * shows a direction and a length, and the part follows what it can be. A brace and a wall go
 * where the finger is, and the rules say whether that can be built.
 */
fun proposedPart(
    type: PartType,
    from: GridPoint,
    to: GridPoint,
    id: String,
): GamePart {
    val end =
        when (type.kind) {
            PartKind.COLUMN -> GridPoint(from.x, from.y + reach(to.y - from.y, type.maxLength))
            PartKind.BEAM -> GridPoint(from.x + reach(to.x - from.x, type.maxLength), from.y)
            PartKind.BRACE, PartKind.WALL -> to
        }
    return GamePart(id, from, end, type)
}

private fun reach(
    wanted: Int,
    most: Int,
): Int = wanted.sign * min(abs(wanted), most)

/** The point of the grid of [level] nearest to ([x], [y]), given in cells with y up. Never outside the grid. */
fun nearestGridPoint(
    level: GameLevel,
    x: Double,
    y: Double,
): GridPoint = GridPoint(x.roundToInt().coerceIn(0, level.width), y.roundToInt().coerceIn(0, level.height))

/**
 * The part among [parts] under ([x], [y]), in cells, within [reach] cells: the nearest column, beam
 * or brace, and only when there is none, a wall the point is inside of. A wall is the background of
 * what is drawn over it, so the line on top is what a finger means.
 */
fun partAt(
    parts: List<GamePart>,
    x: Double,
    y: Double,
    reach: Double,
): GamePart? {
    val line =
        parts
            .filter { it.type.kind != PartKind.WALL }
            .map { it to distanceToSegment(x, y, it.a, it.b) }
            .filter { it.second <= reach }
            .minByOrNull { it.second }
            ?.first
    if (line != null) return line
    return parts.lastOrNull {
        it.type.kind == PartKind.WALL &&
            x in min(it.a.x, it.b.x).toDouble()..max(it.a.x, it.b.x).toDouble() &&
            y in min(it.a.y, it.b.y).toDouble()..max(it.a.y, it.b.y).toDouble()
    }
}

private fun distanceToSegment(
    x: Double,
    y: Double,
    a: GridPoint,
    b: GridPoint,
): Double {
    val dx = (b.x - a.x).toDouble()
    val dy = (b.y - a.y).toDouble()
    val lengthSquared = dx * dx + dy * dy
    val along =
        if (lengthSquared ==
            0.0
        ) {
            0.0
        } else {
            (((x - a.x) * dx + (y - a.y) * dy) / lengthSquared).coerceIn(0.0, 1.0)
        }
    return hypot(x - (a.x + along * dx), y - (a.y + along * dy))
}
