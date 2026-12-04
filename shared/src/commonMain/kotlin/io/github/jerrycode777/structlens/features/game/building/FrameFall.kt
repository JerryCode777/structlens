package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FloorLoad
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.JointShift
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunStep
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.onLine
import io.github.jerrycode777.structlens.core.game.partsOn
import io.github.jerrycode777.structlens.features.game.FallBodyKind
import io.github.jerrycode777.structlens.features.game.FallSimulation
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.game.drawBar
import io.github.jerrycode777.structlens.features.game.drawJoint
import io.github.jerrycode777.structlens.features.game.drawPanel
import io.github.jerrycode777.structlens.features.game.fallOf
import io.github.jerrycode777.structlens.features.game.thicknessOf
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max

/*
 * The fall of a building, drawn in the frame of one line: that frame is turned into a flat level of
 * the elevation levels, and the elevation levels' fall (GameFall.kt) brings it down from where the
 * test left it. Decoration, as there: nothing here is solved; core's result is already told.
 */

/**
 * The frame of [line] of [level] as a flat level: its columns, beams, walls and braces as parts at the
 * same places along the line and up, with the same ids, and its slabs as floors carrying them.
 */
internal class FrameAsLevel(
    level: BuildingLevel,
    parts: List<BuildingPart>,
    val line: FrameLine,
) {
    private val grid = level.grid
    private val along = grid.along(line)

    /** The joint of the flat level at node [i] along the line and level [k]. */
    fun point(
        i: Int,
        k: Int,
    ) = GridPoint(along[i], grid.heightOf(k))

    private fun indexOn(part: BuildingPart.Column) = if (line.axis == Axis.X) part.at.i else part.at.j

    val parts: List<GamePart> =
        parts.partsOn(line, grid).mapNotNull { part ->
            when (part) {
                is BuildingPart.Column -> {
                    GamePart(
                        part.id,
                        point(indexOn(part), part.storey),
                        point(indexOn(part), part.storey + 1),
                        part.type,
                    )
                }

                is BuildingPart.Beam -> {
                    GamePart(part.id, point(part.bay, part.level), point(part.bay + 1, part.level), part.type)
                }

                is BuildingPart.Wall -> {
                    GamePart(part.id, point(part.bay, part.storey), point(part.bay + 1, part.storey + 1), PartType.WALL)
                }

                is BuildingPart.Brace -> {
                    val (low, high) = if (part.rising) part.bay to part.bay + 1 else part.bay + 1 to part.bay
                    GamePart(part.id, point(low, part.storey), point(high, part.storey + 1), PartType.BRACE)
                }

                is BuildingPart.Slab -> {
                    null
                }
            }
        }

    /** The slabs on the line, as the floors of the flat level, with the furniture and people of the building. */
    private val floors: List<FloorLoad> =
        parts.partsOn(line, grid).filterIsInstance<BuildingPart.Slab>().map { slab ->
            val bay = if (line.axis == Axis.X) slab.bay.i else slab.bay.j
            val load = level.loads.firstOrNull { it.level == slab.level }
            FloorLoad(grid.heightOf(slab.level), along[bay], along[bay + 1], load?.dead ?: 0.0, load?.people ?: 0.0)
        }

    val level: GameLevel =
        GameLevel(
            id = "frame-${line.id}",
            number = 0,
            width = along.last(),
            height = grid.heightOf(grid.levels),
            foundations =
                level.foundations.filter { it.onLine(line) }.map {
                    GridPoint(
                        if (line.axis ==
                            Axis.X
                        ) {
                            along[it.i]
                        } else {
                            along[it.j]
                        },
                        0,
                    )
                },
            floors = floors,
            allowed = PartType.entries.toSet(),
            budget = 0,
            wind = level.wind,
            stars = StarRule(thriftyCost = 0, calmUse = 1.0),
            scored = false,
        )

    /** Step [index] of [playback] as the flat level's step: the movements of the nodes on the line, as solved. */
    fun stepOf(
        playback: BuildingPlayback,
        index: Int,
    ): RunStep? {
        val step = playback.step(index) ?: return null
        val shifts =
            step.shifts.mapNotNull { shift ->
                val node = shift.at
                if (!node.plan.onLine(line)) return@mapNotNull null
                val i = if (line.axis == Axis.X) node.i else node.j
                JointShift(point(i, node.k), if (line.axis == Axis.X) shift.dx else shift.dy, shift.dz)
            }
        return RunStep(index, step.loadStep, step.phase, shifts = shifts, use = step.use)
    }

    /** The fall of this frame from the last step of [playback], with what broke there; null when nothing fell. */
    fun fallOf(playback: BuildingPlayback): FallSimulation? {
        val run = playback.run
        if (run.collapse == null) return null
        val last = playback.steps.lastIndex
        return fallOf(
            level,
            parts,
            stepOf(playback, last),
            playback.brokenAt(last),
            run.collapse,
            playback.exaggeration.toFloat(),
        )
    }
}

/**
 * The fall drawn in a frame shown by [view]: whole walls behind, then the slabs, the weights, the lumps
 * of brick, the pieces of broken parts and the whole parts, each fading a little once it lies still.
 */
internal fun DrawScope.drawFrameFall(
    frame: FrameAsLevel,
    fall: FallSimulation,
    view: CanvasView,
    colors: GameColors,
    seconds: Float,
) {
    val cell = view.scale
    val byId = frame.parts.associateBy { it.id }

    fun at(point: Int): Offset = view.cell(fall.x[point], fall.y[point])
    val lying = 1f - ((seconds - FADE_AFTER) / FADE_OVER).coerceIn(0f, 1f) * FADE_BY
    val path = Path()
    for (part in frame.parts) {
        if (part.type.kind != PartKind.WALL || fall.isShattered(part.id)) continue
        val corners =
            listOf(part.a, GridPoint(part.b.x, part.a.y), part.b, GridPoint(part.a.x, part.b.y))
                .map { corner -> fall.pointOf[corner]?.let { at(it) } ?: return@map null }
        if (corners.any { it == null }) continue
        drawPanel(path, corners.filterNotNull(), cell * PART_SCALE, colors.part, colors)
    }
    for (body in fall.bodies) {
        if (body.hidden || !body.active) continue
        val fade = if (body.settled) lying else 1f
        when (body.kind) {
            FallBodyKind.SLAB -> {
                drawLine(
                    colors.slab.copy(alpha = fade),
                    at(body.from),
                    at(body.to),
                    max(3f, cell * SLAB_SHOWN),
                    StrokeCap.Butt,
                )
            }

            FallBodyKind.LOAD -> {
                val centre = at(body.from)
                val side = cell * LOAD_SHOWN
                drawRect(
                    colors.load.copy(alpha = fade),
                    Offset(centre.x - side, centre.y - side * 2),
                    androidx.compose.ui.geometry
                        .Size(side * 2, side * 2),
                )
            }

            FallBodyKind.BRICK -> {
                val width = max(4f, cell * LUMP_SHOWN)
                drawLine(colors.ink.copy(alpha = fade), at(body.from), at(body.to), width + 3f, StrokeCap.Butt)
                drawLine(colors.brick.copy(alpha = fade), at(body.from), at(body.to), width, StrokeCap.Butt)
            }

            FallBodyKind.PIECE -> {
                val part = body.partId?.let { byId[it] }
                val width = max(2f, cell * (part?.let { thicknessOf(it.type) } ?: BROKEN_LINE))
                drawLine(colors.breaking.copy(alpha = fade), at(body.from), at(body.to), width, StrokeCap.Round)
            }

            FallBodyKind.PART -> {
                val part = body.partId?.let { byId[it] } ?: continue
                if (part.type.kind == PartKind.WALL) continue
                drawBar(
                    part.type,
                    at(body.from),
                    at(body.to),
                    cell * PART_SCALE,
                    colors.part.copy(alpha = fade),
                    colors,
                )
            }
        }
    }
    for (point in fall.pointOf.values) drawJoint(at(point), cell * PART_SCALE, colors)
}

private const val FADE_AFTER = 1.2f
private const val PART_SCALE = 1.7f
private const val FADE_OVER = 1.5f
private const val FADE_BY = 0.35f
private const val SLAB_SHOWN = 0.16f
private const val LOAD_SHOWN = 0.14f
private const val LUMP_SHOWN = 0.18f
private const val BROKEN_LINE = 0.1f
