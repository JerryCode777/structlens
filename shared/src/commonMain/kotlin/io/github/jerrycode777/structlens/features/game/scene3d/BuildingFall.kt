package io.github.jerrycode777.structlens.features.game.scene3d

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.features.game.FALL_STEP_SECONDS
import io.github.jerrycode777.structlens.features.game.FallBodyKind
import io.github.jerrycode777.structlens.features.game.FallSimulation
import io.github.jerrycode777.structlens.features.game.building.BuildingPlayback
import io.github.jerrycode777.structlens.features.game.building.FrameAsLevel
import kotlin.math.abs
import kotlin.math.sqrt

/*
 * The fall of a whole building in 3D. THIS IS DECORATION, as the fall of the frame is: the test ended
 * when the building could no longer stand, and nothing works out what happens after. There is no second
 * physics here: each frame line of the building falls as the frame view lets it fall (FrameAsLevel and
 * GameFall), and this file only stands each of those flat falls up on its own line in 3D.
 *
 * A column stands on one X line and one Y line, so both frames carry it: it is taken from its X line.
 * Every other part stands on one line only. A slab rides on the joints of the beams along its edges,
 * and the furniture on the slab. The same build and test always fall the same way.
 */

/** The fall of [build] in [level] after [run], which collapsed; [make] returns null when it did not. */
internal class BuildingFall private constructor(
    private val level: BuildingLevel,
    private val build: BuildingBuild,
    private val frames: List<Pair<FrameAsLevel, FallSimulation>>,
) {
    private val parts = level.given + build.parts
    private val columns = parts.filterIsInstance<BuildingPart.Column>().map { it.id }.toSet()
    private val given = level.given.map { it.id }.toSet()
    private val typeOf = parts.associate { it.id to it }

    /**
     * For each frame, the floor of each bay at each level as it starts to fall: the first and the last
     * point of the cells of floor between the bay's two joints. A slab rides on these, so it drops with
     * its floor when the beam under it breaks, even where the columns stand.
     */
    private val floors: Map<Triple<FrameLine, Int, Int>, Pair<Int, Int>> =
        buildMap {
            for ((frame, fall) in frames) {
                val along = level.grid.along(frame.line)
                val cells = fall.bodies.filter { it.kind == FallBodyKind.SLAB }
                for (k in 1..level.grid.levels) {
                    val height = level.grid.heightOf(k).toFloat()
                    for (bay in 0 until along.lastIndex) {
                        val from = along[bay].toFloat()
                        val to = along[bay + 1].toFloat()
                        val points =
                            cells
                                .flatMap { listOf(it.from, it.to) }
                                .distinct()
                                .filter {
                                    abs(fall.y[it] - height) < FLOOR_REACH && fall.x[it] > from - FLOOR_REACH &&
                                        fall.x[it] < to + FLOOR_REACH
                                }
                        if (points.size < 2) continue
                        put(Triple(frame.line, bay, k), points.minBy { fall.x[it] } to points.maxBy { fall.x[it] })
                    }
                }
            }
        }

    /** How long it has fallen, in steps of [FALL_STEP_SECONDS]. */
    var steps = 0
        private set

    /** True once everything lies still, or it has fallen for [MOST_SECONDS]. */
    val finished: Boolean get() = steps >= MOST_STEPS || frames.all { it.second.finished }

    /** One step of every frame's fall. */
    fun step() {
        if (finished) return
        frames.forEach { it.second.step() }
        steps++
    }

    /** Steps on until it lies still: what is shown at once when motion is reduced. */
    fun settle() {
        while (!finished) step()
    }

    /** Where point [point] of the fall of [line] stands in 3D: along its line, up, on the line's place in plan. */
    private fun place(
        line: FrameLine,
        fall: FallSimulation,
        point: Int,
    ): P3 {
        val along = fall.x[point]
        val up = fall.y[point]
        return if (line.axis == Axis.X) {
            P3(along, up, -level.grid.ys[line.index].toFloat())
        } else {
            P3(level.grid.xs[line.index].toFloat(), up, -along)
        }
    }

    /** The building as it lies now. */
    fun scene(): GameScene {
        val solids = worldOf(level).toMutableList()
        for ((frame, fall) in frames) {
            val line = frame.line
            // The walls that have not broken up: panels on their four corners as they fall.
            for (part in frame.parts) {
                if (part.type.kind != PartKind.WALL || fall.isShattered(part.id)) continue
                val corners =
                    listOf(
                        part.a,
                        part.a.copy(x = part.b.x),
                        part.b,
                        part.b.copy(x = part.a.x),
                    ).map { fall.pointOf[it] ?: return@map null }
                if (corners.any { it == null }) continue
                solids +=
                    GameSolid.Panel(
                        part.id,
                        SolidKind.WALL,
                        corners.map { place(line, fall, it!!) },
                        WALL,
                        part.id in given,
                    )
            }
            for (body in fall.bodies) {
                if (body.hidden || !body.active) continue
                val id = body.partId
                // A column is drawn from its X line only; the slabs and the weights come from the slabs below.
                if (id != null && id in columns && line.axis != Axis.X) continue
                when (body.kind) {
                    FallBodyKind.PART, FallBodyKind.PIECE -> {
                        val part = typeOf[id] ?: continue
                        if (part is BuildingPart.Wall) continue
                        solids +=
                            GameSolid.Bar(
                                id,
                                kindOf(part),
                                place(line, fall, body.from),
                                place(line, fall, body.to),
                                widthOf(part),
                                id in given,
                            )
                    }

                    FallBodyKind.BRICK -> {
                        solids +=
                            GameSolid.Bar(
                                id,
                                SolidKind.WALL,
                                place(line, fall, body.from),
                                place(line, fall, body.to),
                                WALL,
                                false,
                            )
                    }

                    FallBodyKind.SLAB, FallBodyKind.LOAD -> {
                        Unit
                    }
                }
            }
        }
        // A slab on the joints of the beams along its edges as they lie now, and its furniture on it.
        val loads = level.loads.filter { it.dead > 0.0 }
        for (slab in parts.filterIsInstance<BuildingPart.Slab>()) {
            val corners = cornersOf(slab) ?: continue
            solids += GameSolid.Panel(slab.id, SolidKind.SLAB, seated(corners), SLAB, slab.id in given)
            if (loads.any { it.level == slab.level && (it.bays == null || slab.bay in it.bays) }) {
                solids +=
                    furnitureOn(seated(corners))
            }
        }
        // A piece crushed to a point, or a panel folded flat, has no face to draw, and would leave the
        // depth sort without a plane to cut by.
        return GameScene(solids.filter(::hasShape), envelopeOf(level))
    }

    /**
     * The four corners of [slab] as they lie now: the ends of its floor in the frames of the two X lines
     * along its edges, or else of the two Y lines. Null when no frame carries it.
     */
    private fun cornersOf(slab: BuildingPart.Slab): List<P3>? {
        val bay = slab.bay

        fun edges(
            first: FrameLine,
            second: FrameLine,
            along: Int,
        ): List<P3>? {
            val fallA = frames.firstOrNull { it.first.line == first }?.second ?: return null
            val fallB = frames.firstOrNull { it.first.line == second }?.second ?: return null
            val (p, q) = floors[Triple(first, along, slab.level)] ?: return null
            val (s, r) = floors[Triple(second, along, slab.level)] ?: return null
            return listOf(
                place(first, fallA, p),
                place(first, fallA, q),
                place(second, fallB, r),
                place(second, fallB, s),
            )
        }
        return edges(FrameLine(Axis.X, bay.j), FrameLine(Axis.X, bay.j + 1), bay.i)
            ?: edges(FrameLine(Axis.Y, bay.i), FrameLine(Axis.Y, bay.i + 1), bay.j)
    }

    private fun kindOf(part: BuildingPart): SolidKind =
        when (part) {
            is BuildingPart.Column -> SolidKind.COLUMN
            is BuildingPart.Beam -> SolidKind.BEAM
            is BuildingPart.Brace -> SolidKind.BRACE
            is BuildingPart.Wall -> SolidKind.WALL
            is BuildingPart.Slab -> SolidKind.SLAB
        }

    private fun widthOf(part: BuildingPart): Float =
        when (part) {
            is BuildingPart.Column -> sideOf(part.type)
            is BuildingPart.Beam -> sideOf(part.type)
            is BuildingPart.Brace -> BRACE
            else -> WALL
        }

    companion object {
        /** The longest a fall is shown, in seconds: then it stands still, wherever it is. */
        const val MOST_SECONDS = 3f
        val MOST_STEPS = (MOST_SECONDS / FALL_STEP_SECONDS).toInt()

        /** The fall after [run] of [build] in [level], or null when the building stood. */
        fun make(
            level: BuildingLevel,
            build: BuildingBuild,
            run: BuildingRun?,
        ): BuildingFall? {
            if (run?.collapse == null || run.steps.isEmpty()) return null
            val playback = BuildingPlayback(run)
            val parts = level.given + build.parts
            val frames =
                level.grid.lines.mapNotNull { line ->
                    val frame = FrameAsLevel(level, parts, line)
                    frame.fallOf(playback)?.let { frame to it }
                }
            return BuildingFall(level, build, frames)
        }
    }
}

/** True when [solid] has a body to draw: a bar of some length, a panel with some area. */
internal fun hasShape(solid: GameSolid): Boolean =
    when (solid) {
        is GameSolid.Bar -> {
            distance(solid.a, solid.b) > SHORTEST
        }

        is GameSolid.Panel -> {
            val (a, b, c, d) = solid.corners
            // Twice the area of the panel, from its two diagonals.
            val u = P3(c.x - a.x, c.y - a.y, c.z - a.z)
            val v = P3(d.x - b.x, d.y - b.y, d.z - b.z)
            val cross = P3(u.y * v.z - u.z * v.y, u.z * v.x - u.x * v.z, u.x * v.y - u.y * v.x)
            distance(P3(0f, 0f, 0f), cross) > SMALLEST_AREA
        }

        is GameSolid.Block -> {
            true
        }
    }

private fun distance(
    a: P3,
    b: P3,
): Float = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z))

/** How far from a bay's joints, in cells, a point of floor may start and still be that bay's floor. */
private const val FLOOR_REACH = 0.6f

/** The shortest bar drawn, in cells. */
private const val SHORTEST = 0.05f

/** The smallest panel drawn: twice its area, in square cells. */
private const val SMALLEST_AREA = 0.02f
