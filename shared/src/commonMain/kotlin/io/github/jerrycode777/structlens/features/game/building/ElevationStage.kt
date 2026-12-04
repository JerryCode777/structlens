package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.jerrycode777.structlens.core.game.BuildingGap
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.onLine
import io.github.jerrycode777.structlens.core.game.partsOn
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.game.drawBar
import io.github.jerrycode777.structlens.features.game.drawJoint
import io.github.jerrycode777.structlens.features.game.drawPanel
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.thicknessOf
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max
import kotlin.math.min

/** The elevation of a line of a building, for tests to find. */
internal const val ELEVATION_STAGE_TAG = "building-elevation"

/** How the elevation is shown on screen, for tests to tap on its parts. */
internal val ElevationViewKey = SemanticsPropertyKey<CanvasView>("BuildingElevationView")

/** Where the frame of [line] goes in a canvas of [width] by [height] pixels: whole, centred, with sky above and ground below. */
internal fun elevationView(
    grid: BuildingGrid,
    line: FrameLine,
    width: Float,
    height: Float,
): CanvasView {
    val wide = grid.along(line).last().toFloat()
    val tall = grid.heightOf(grid.levels).toFloat()
    val scale = min(width / (wide + 2 * SIDE_ROOM), height / (tall + SKY_ROOM + GROUND_ROOM))
    return CanvasView(scale, (width - wide * scale) / 2, height - GROUND_ROOM * scale)
}

/**
 * The frame of [line] seen from the front: its columns, beams, walls and braces as on the elevation
 * levels, the slabs with an edge on it cut through as thick strips, and the beams that cross it cut
 * as small squares, which are shown and never edited here. The places [tool] could build are lit.
 */
@Composable
internal fun ElevationStage(
    level: BuildingLevel,
    parts: List<BuildingPart>,
    line: FrameLine,
    tool: BuildingTool,
    places: List<FrameTarget>,
    selected: String?,
    gaps: List<BuildingGap>,
    description: String,
    onTap: (FrameTarget) -> Unit,
    onMissed: () -> Unit,
    modifier: Modifier = Modifier,
    still: Boolean = false,
    colors: GameColors = gameColors(),
    // Parts lit by someone else than the player, such as the coach: drawn as chosen too.
    lit: Set<String> = emptySet(),
) {
    val grid = level.grid
    val currentTool by rememberUpdatedState(tool)
    val currentTap by rememberUpdatedState(onTap)
    val currentLine by rememberUpdatedState(line)
    val currentMissed by rememberUpdatedState(onMissed)
    var canvas by remember { mutableStateOf(Size.Zero) }
    // The view follows the line: lines of different lengths fit the same pane.
    val view = remember(grid, line, canvas) { elevationView(grid, line, canvas.width, canvas.height) }
    val currentView by rememberUpdatedState(view)
    val blink =
        if (still) {
            1f
        } else {
            rememberInfiniteTransition()
                .animateFloat(BLINK_LOW, 1f, infiniteRepeatable(tween(BLINK_MILLIS), RepeatMode.Reverse))
                .value
        }
    val hanging = gaps.mapNotNull { it.partId }.toSet()
    val given = level.given.map { it.id }.toSet()
    val shown = remember(parts, line, grid) { parts.partsOn(line, grid) }
    Canvas(
        modifier
            .testTag(ELEVATION_STAGE_TAG)
            .onSizeChanged {
                canvas = Size(it.width.toFloat(), it.height.toFloat())
            }.semantics {
                contentDescription = description
                this[ElevationViewKey] = view
            }.pointerInput(grid) {
                detectTapGestures { at ->
                    val x = (at.x - currentView.offsetX) / currentView.scale
                    val y = (currentView.offsetY - at.y) / currentView.scale
                    val target = grid.frameTargetAt(currentLine, x, y, currentTool)
                    if (target != null) currentTap(target) else currentMissed()
                }
            },
    ) {
        // Drawn from its own size, which is known here even on the first frame.
        if (size.minDimension <= 0f) return@Canvas
        @Suppress("NAME_SHADOWING")
        val view = elevationView(grid, line, size.width, size.height)
        val cell = view.scale
        val chosen = lit + listOfNotNull(selected)
        val along = grid.along(line)

        fun at(
            x: Int,
            y: Int,
        ) = view.cell(x.toFloat(), y.toFloat())

        // Sky, hills of colour only, and the ground with its line.
        drawRect(Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom)))
        val ground = view.offsetY
        drawRect(colors.ground, Offset(0f, ground), Size(size.width, size.height - ground))
        drawRect(colors.grass, Offset(0f, ground - cell * GRASS), Size(size.width, cell * GRASS))
        drawLine(colors.groundLine, Offset(0f, ground), Offset(size.width, ground), max(1.5f, cell * LINE))

        // Footings of the nodes of this line.
        for (node in level.foundations.filter { it.onLine(line) }) {
            val x = grid.positionOn(line, node) ?: continue
            val c = at(x, 0)
            drawRect(colors.foundation, Offset(c.x - cell * FOOTING / 2, c.y), Size(cell * FOOTING, cell * FOOTING / 2))
        }

        // The places the part in hand could go.
        for (place in places) {
            when (place) {
                is FrameTarget.Column -> {
                    drawLine(
                        colors.accent.copy(alpha = PLACE),
                        at(along[place.at], grid.heightOf(place.storey)),
                        at(along[place.at], grid.heightOf(place.storey + 1)),
                        cell * PLACE_WIDE,
                        StrokeCap.Round,
                    )
                }

                is FrameTarget.Beam -> {
                    drawLine(
                        colors.accent.copy(alpha = PLACE),
                        at(along[place.bay], grid.heightOf(place.level)),
                        at(along[place.bay + 1], grid.heightOf(place.level)),
                        cell * PLACE_WIDE,
                        StrokeCap.Round,
                    )
                }

                is FrameTarget.Panel -> {
                    val a = at(along[place.bay], grid.heightOf(place.storey + 1))
                    val b = at(along[place.bay + 1], grid.heightOf(place.storey))
                    drawRect(colors.accent.copy(alpha = PLACE_FILL), a, Size(b.x - a.x, b.y - a.y))
                }
            }
        }

        val path = Path()
        // Walls and braces behind the frame.
        for (part in shown) {
            val alpha = if (part.id in hanging) blink else 1f
            when (part) {
                is BuildingPart.Wall -> {
                    val corners =
                        listOf(
                            at(along[part.bay], grid.heightOf(part.storey)),
                            at(along[part.bay + 1], grid.heightOf(part.storey)),
                            at(along[part.bay + 1], grid.heightOf(part.storey + 1)),
                            at(along[part.bay], grid.heightOf(part.storey + 1)),
                        )
                    drawPanel(path, corners, cell, stateOf(part.id, given, colors).copy(alpha = alpha), colors)
                    if (part.id in chosen) drawPath(path, colors.accent, style = Stroke(cell * SELECT))
                }

                is BuildingPart.Brace -> {
                    val low = if (part.rising) along[part.bay] else along[part.bay + 1]
                    val high = if (part.rising) along[part.bay + 1] else along[part.bay]
                    val a = at(low, grid.heightOf(part.storey))
                    val b = at(high, grid.heightOf(part.storey + 1))
                    if (part.id in chosen) {
                        drawLine(
                            colors.accent,
                            a,
                            b,
                            cell * (thicknessOf(PartType.BRACE) + SELECT),
                            StrokeCap.Round,
                        )
                    }
                    drawBar(PartType.BRACE, a, b, cell, stateOf(part.id, given, colors).copy(alpha = alpha), colors)
                }

                else -> {
                    Unit
                }
            }
        }
        // Slabs on this line, cut through: a thick strip over the bay, hatched where it is cut.
        for (part in shown.filterIsInstance<BuildingPart.Slab>()) {
            val bay = if (line.axis == io.github.jerrycode777.structlens.core.game.Axis.X) part.bay.i else part.bay.j
            val a = at(along[bay], grid.heightOf(part.level))
            val b = at(along[bay + 1], grid.heightOf(part.level))
            val top = a.y - cell * (SLAB_SEAT + SLAB)
            val alpha = if (part.id in hanging) blink else 1f
            drawRect(
                colors.ink.copy(alpha = alpha),
                Offset(a.x, top - cell * LINE),
                Size(
                    b.x - a.x,
                    cell * SLAB + cell * LINE * 2,
                ),
            )
            drawRect(colors.slab.copy(alpha = alpha), Offset(a.x, top), Size(b.x - a.x, cell * SLAB))
            var x = a.x + cell * HATCH
            while (x < b.x) {
                drawLine(
                    colors.ink.copy(alpha = alpha * HATCH_ALPHA),
                    Offset(x, top + cell * SLAB),
                    Offset(x + cell * SLAB, top),
                    max(1f, cell * LINE),
                )
                x += cell * HATCH
            }
            if (part.id in chosen) {
                drawRect(
                    colors.accent,
                    Offset(a.x, top),
                    Size(b.x - a.x, cell * SLAB),
                    style =
                        Stroke(cell * SELECT / 2),
                )
            }
        }
        // Beams of this line, then columns.
        for (part in shown.filterIsInstance<BuildingPart.Beam>()) {
            val a = at(along[part.bay], grid.heightOf(part.level))
            val b = at(along[part.bay + 1], grid.heightOf(part.level))
            if (part.id in chosen) {
                drawLine(colors.accent, a, b, cell * (thicknessOf(part.type) + SELECT), StrokeCap.Round)
            }
            drawBar(
                part.type,
                a,
                b,
                cell,
                stateOf(part.id, given, colors).copy(
                    alpha =
                        if (part.id in
                            hanging
                        ) {
                            blink
                        } else {
                            1f
                        },
                ),
                colors,
            )
        }
        for (part in shown.filterIsInstance<BuildingPart.Column>()) {
            val x = grid.positionOn(line, part.at) ?: continue
            val a = at(x, grid.heightOf(part.storey))
            val b = at(x, grid.heightOf(part.storey + 1))
            if (part.id in chosen) {
                drawLine(colors.accent, a, b, cell * (thicknessOf(part.type) + SELECT), StrokeCap.Round)
            }
            drawBar(
                part.type,
                a,
                b,
                cell,
                stateOf(part.id, given, colors).copy(
                    alpha =
                        if (part.id in
                            hanging
                        ) {
                            blink
                        } else {
                            1f
                        },
                ),
                colors,
            )
        }
        // Beams crossing this line, cut: a small square at the node and floor where they meet it.
        for (part in parts.filterIsInstance<BuildingPart.Beam>().filter { it.line != line }) {
            for (end in listOf(grid.nodeOn(part.line, part.bay), grid.nodeOn(part.line, part.bay + 1))) {
                val x = grid.positionOn(line, end) ?: continue
                val c = at(x, grid.heightOf(part.level))
                val half = cell * CUT / 2
                drawRect(colors.part, Offset(c.x - half, c.y - half), Size(half * 2, half * 2))
                drawRect(
                    colors.ink,
                    Offset(c.x - half, c.y - half),
                    Size(half * 2, half * 2),
                    style =
                        Stroke(
                            max(
                                1f,
                                cell * LINE,
                            ),
                        ),
                )
                drawLine(
                    colors.ink,
                    Offset(c.x - half, c.y + half),
                    Offset(c.x + half, c.y - half),
                    max(1f, cell * LINE),
                )
            }
        }
        // The joints, where parts of this frame meet.
        val ends =
            shown
                .flatMap { part ->
                    when (part) {
                        is BuildingPart.Column -> {
                            val x = grid.positionOn(line, part.at) ?: return@flatMap emptyList()
                            listOf(x to grid.heightOf(part.storey), x to grid.heightOf(part.storey + 1))
                        }

                        is BuildingPart.Beam -> {
                            listOf(
                                along[part.bay] to grid.heightOf(part.level),
                                along[part.bay + 1] to grid.heightOf(part.level),
                            )
                        }

                        else -> {
                            emptyList()
                        }
                    }
                }.toSet()
        for ((x, y) in ends) drawJoint(at(x, y), cell, colors)
        // The level of each floor, a faint dashed line, so the storeys can be read.
        for (k in 1..grid.levels) {
            val y = at(0, grid.heightOf(k)).y
            drawLine(
                colors.ink.copy(alpha = FLOOR_LINE),
                Offset(at(-1, 0).x, y),
                Offset(at(along.last() + 1, 0).x, y),
                max(1f, cell * LINE),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * DASH, cell * DASH)),
            )
        }
    }
}

private fun stateOf(
    id: String,
    given: Set<String>,
    colors: GameColors,
) = if (id in given) colors.given else colors.part

private const val SIDE_ROOM = 1.2f
private const val SKY_ROOM = 1.4f
private const val GROUND_ROOM = 1.0f
private const val GRASS = 0.12f
private const val LINE = 0.025f
private const val FOOTING = 0.7f
private const val PLACE = 0.45f
private const val PLACE_WIDE = 0.3f
private const val PLACE_FILL = 0.18f
private const val SELECT = 0.14f
private const val SLAB = 0.16f
private const val SLAB_SEAT = 0.06f
private const val HATCH = 0.3f
private const val HATCH_ALPHA = 0.35f
private const val CUT = 0.24f
private const val FLOOR_LINE = 0.18f
private const val DASH = 0.2f
private const val BLINK_LOW = 0.3f
private const val BLINK_MILLIS = 600
