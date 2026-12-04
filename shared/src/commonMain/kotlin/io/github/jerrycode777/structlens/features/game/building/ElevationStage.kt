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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingGap
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.GridNode
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.onLine
import io.github.jerrycode777.structlens.core.game.partsOn
import io.github.jerrycode777.structlens.features.game.FallSimulation
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.game.drawBar
import io.github.jerrycode777.structlens.features.game.drawFurniture
import io.github.jerrycode777.structlens.features.game.drawJoint
import io.github.jerrycode777.structlens.features.game.drawPanel
import io.github.jerrycode777.structlens.features.game.drawPerson
import io.github.jerrycode777.structlens.features.game.drawWindScene
import io.github.jerrycode777.structlens.features.game.furnitureAt
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.ofUse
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
    // A test being played back, and its step: the frame moves, and its parts take the colour of their use.
    playback: BuildingPlayback? = null,
    step: Int = 0,
    // How far the people have got in leaving before a fall, from 0 to 1.
    fleeing: Float = 0f,
    // The fall of this frame, once it has begun, with the frame it was made from and how long it has gone on.
    fall: FallSimulation? = null,
    fallFrame: FrameAsLevel? = null,
    fallSeconds: Float = 0f,
    // Seconds that move the wind's streaks and leaves.
    seconds: Float = 0f,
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
            // What falls stays in the frame's own pane.
            .clipToBounds()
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
        // Parts are drawn a little bolder than a cell's share, so a column reads as a column at any size.
        val bold = cell * PART_SCALE
        val along = grid.along(line)

        fun at(
            x: Int,
            y: Int,
        ) = view.cell(x.toFloat(), y.toFloat())

        // Sky, hills of colour only, and the ground with its line.
        // The screen's own sky is behind the frame; here only its ground, melting into the scene at the sides.
        val ground = view.offsetY
        val fade =
            Brush.horizontalGradient(
                0f to Color.Transparent,
                SIDE_FADE to Color.Black,
                1f - SIDE_FADE to Color.Black,
                1f to Color.Transparent,
            )
        drawIntoCanvas { canvas ->
            canvas.saveLayer(
                androidx.compose.ui.geometry
                    .Rect(0f, 0f, size.width, size.height),
                androidx.compose.ui.graphics
                    .Paint(),
            )
            drawRect(colors.ground, Offset(0f, ground), Size(size.width, size.height - ground))
            drawRect(colors.grass, Offset(0f, ground - cell * GRASS), Size(size.width, cell * GRASS))
            drawLine(colors.groundLine, Offset(0f, ground), Offset(size.width, ground), max(1.5f, cell * LINE))
            drawRect(fade, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            canvas.restore()
        }

        // The wind's scene, a tree and, where the level has wind, a flag; blown by the wind along this line.
        val asLevel = fallFrame?.takeIf { it.line == line } ?: FrameAsLevel(level, parts, line)
        val played = playback?.step(step)
        val windHere = played?.takeIf { it.direction == line.axis }?.wind?.toFloat() ?: 0f
        drawWindScene(asLevel.level, view, windHere, seconds, !still, colors)
        if (fall != null && fallFrame?.line == line) {
            // The fall takes the place of the frame: the test's result is already told.
            for (node in level.foundations.filter { it.onLine(line) }) {
                val x = grid.positionOn(line, node) ?: continue
                val c = at(x, 0)
                drawRect(
                    colors.foundation,
                    Offset(c.x - cell * FOOTING / 2, c.y),
                    Size(
                        cell * FOOTING,
                        cell * FOOTING / 2,
                    ),
                )
            }
            drawFrameFall(fallFrame, fall, view, colors, fallSeconds)
            return@Canvas
        }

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

        // The point of node [i] along the line at level [k], where the test being played has moved it.
        fun p(
            i: Int,
            k: Int,
        ): Offset {
            val base = at(along[i], grid.heightOf(k))
            val node = grid.nodeOn(line, i)
            val (dAlong, dUp) = playback?.shiftOn(line, step, GridNode(node.i, node.j, k)) ?: (0f to 0f)
            return base + Offset(dAlong * cell, -dUp * cell)
        }
        val use = playback?.useAt(step).orEmpty()
        val broken = playback?.brokenAt(step).orEmpty()

        // A part's colour: its own, tinted by its use in a test, red once broken; a given part a little apart.
        fun stateOf(part: BuildingPart): Color {
            val rest = if (part.id in given) colors.given else colors.part
            val tinted =
                when {
                    part.id in broken -> colors.breaking
                    playback != null -> colors.ofUse((use[part.id] ?: 0.0).toFloat(), rest)
                    else -> rest
                }
            return tinted.copy(alpha = if (part.id in hanging) blink else 1f)
        }

        fun indexOn(node: PlanNode) = if (line.axis == Axis.X) node.i else node.j

        val path = Path()
        // Walls and braces behind the frame.
        for (part in shown) {
            when (part) {
                is BuildingPart.Wall -> {
                    val corners =
                        listOf(
                            p(part.bay, part.storey),
                            p(part.bay + 1, part.storey),
                            p(
                                part.bay + 1,
                                part.storey + 1,
                            ),
                            p(part.bay, part.storey + 1),
                        )
                    drawPanel(path, corners, bold, stateOf(part), colors, dashed = part.id in broken)
                    if (part.id in chosen) drawPath(path, colors.accent, style = Stroke(cell * SELECT))
                }

                is BuildingPart.Brace -> {
                    val low = if (part.rising) part.bay else part.bay + 1
                    val high = if (part.rising) part.bay + 1 else part.bay
                    val a = p(low, part.storey)
                    val b = p(high, part.storey + 1)
                    if (part.id in
                        chosen
                    ) {
                        drawLine(
                            colors.accent,
                            a,
                            b,
                            bold * (thicknessOf(PartType.BRACE) + SELECT),
                            StrokeCap.Round,
                        )
                    }
                    drawBar(PartType.BRACE, a, b, bold, stateOf(part), colors, dashed = part.id in broken)
                }

                else -> {
                    Unit
                }
            }
        }
        // Slabs on this line, cut through: a thick strip over the bay, hatched where it is cut.
        for (part in shown.filterIsInstance<BuildingPart.Slab>()) {
            val bay = if (line.axis == Axis.X) part.bay.i else part.bay.j
            val a = p(bay, part.level)
            val b = p(bay + 1, part.level)
            val lift = Offset(0f, -cell * (SLAB_SEAT + SLAB / 2))
            val alpha = if (part.id in hanging) blink else 1f
            drawLine(colors.ink.copy(alpha = alpha), a + lift, b + lift, cell * SLAB + cell * LINE * 2)
            drawLine(
                (
                    if (part.id in
                        broken
                    ) {
                        colors.breaking
                    } else {
                        colors.slab
                    }
                ).copy(alpha = alpha),
                a + lift,
                b + lift,
                cell * SLAB,
            )
            val length = (b - a).getDistance()
            var t = HATCH * cell
            while (t < length) {
                val c = a + (b - a) * (t / length) + lift
                drawLine(
                    colors.ink.copy(alpha = alpha * HATCH_ALPHA),
                    c + Offset(-cell * SLAB / 2, cell * SLAB / 2),
                    c + Offset(cell * SLAB / 2, -cell * SLAB / 2),
                    max(1f, cell * LINE),
                )
                t += cell * HATCH
            }
            if (part.id in chosen) drawLine(colors.accent, a + lift, b + lift, cell * SLAB, alpha = SELECT_ALPHA)
            // What it carries: a piece of furniture on each cell, and, while they are in, the people.
            val top = Offset(0f, -cell * (SLAB_SEAT + SLAB))
            val from = along[bay]
            val to = along[bay + 1]
            val live = played?.live?.toFloat() ?: 0f
            for (x in from until to) {
                val t = (x + HALF - from) / (to - from)
                val foot = a + (b - a) * t + top
                drawFurniture(furnitureAt(x, part.level), foot, cell, colors, alpha)
                val seed = x * PEOPLE_MIX + part.level
                if (live > 0f && (seed.mod(PEOPLE_STEPS)) < live * PEOPLE_STEPS) {
                    // Before a fall they leave by the nearer end of the bay, fading as they go.
                    val out = if (x - from < to - x) -1f else 1f
                    val walk = Offset(out * fleeing * (to - from) / 2f * cell, 0f)
                    if (fleeing <
                        1f
                    ) {
                        drawPerson(foot + Offset(cell * PERSON_SIDE, 0f) + walk, cell, seed, fleeing, colors)
                    }
                }
            }
        }
        // Beams of this line, then columns.
        for (part in shown.filterIsInstance<BuildingPart.Beam>()) {
            val a = p(part.bay, part.level)
            val b = p(part.bay + 1, part.level)
            if (part.id in
                chosen
            ) {
                drawLine(colors.accent, a, b, bold * (thicknessOf(part.type) + SELECT), StrokeCap.Round)
            }
            drawBar(
                part.type,
                a,
                b,
                bold,
                stateOf(part),
                colors,
                dashed = part.id in broken,
                strain =
                    (
                        use[part.id]
                            ?: 0.0
                    ).toFloat(),
            )
        }
        for (part in shown.filterIsInstance<BuildingPart.Column>()) {
            val i = indexOn(part.at)
            val a = p(i, part.storey)
            val b = p(i, part.storey + 1)
            if (part.id in
                chosen
            ) {
                drawLine(colors.accent, a, b, bold * (thicknessOf(part.type) + SELECT), StrokeCap.Round)
            }
            drawBar(
                part.type,
                a,
                b,
                bold,
                stateOf(part),
                colors,
                dashed = part.id in broken,
                strain =
                    (
                        use[part.id]
                            ?: 0.0
                    ).toFloat(),
            )
        }
        // Beams crossing this line, cut: a small square at the node and floor where they meet it.
        for (part in parts.filterIsInstance<BuildingPart.Beam>().filter { it.line != line }) {
            for (end in listOf(grid.nodeOn(part.line, part.bay), grid.nodeOn(part.line, part.bay + 1))) {
                if (!end.onLine(line)) continue
                val c = p(indexOn(end), part.level)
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
                            listOf(
                                indexOn(part.at) to part.storey,
                                indexOn(part.at) to part.storey + 1,
                            )
                        }

                        is BuildingPart.Beam -> {
                            listOf(part.bay to part.level, part.bay + 1 to part.level)
                        }

                        else -> {
                            emptyList()
                        }
                    }
                }.toSet()
        for ((i, k) in ends) drawJoint(p(i, k), bold, colors)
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

private const val SIDE_ROOM = 1.2f
private const val HALF = 0.5f
private const val SIDE_FADE = 0.06f
private const val PART_SCALE = 1.7f
private const val PEOPLE_MIX = 37
private const val PEOPLE_STEPS = 10
private const val PERSON_SIDE = 0.28f
private const val SKY_ROOM = 1.4f
private const val GROUND_ROOM = 1.0f
private const val GRASS = 0.12f
private const val LINE = 0.025f
private const val FOOTING = 0.7f
private const val PLACE = 0.45f
private const val PLACE_WIDE = 0.3f
private const val PLACE_FILL = 0.18f
private const val SELECT = 0.14f
private const val SELECT_ALPHA = 0.6f
private const val SLAB = 0.16f
private const val SLAB_SEAT = 0.06f
private const val HATCH = 0.3f
private const val HATCH_ALPHA = 0.35f
private const val CUT = 0.24f
private const val FLOOR_LINE = 0.18f
private const val DASH = 0.2f
private const val BLINK_LOW = 0.3f
private const val BLINK_MILLIS = 600
