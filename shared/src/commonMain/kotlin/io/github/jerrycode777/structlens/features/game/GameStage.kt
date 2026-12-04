package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildGap
import io.github.jerrycode777.structlens.core.game.BuildGapKind
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import io.github.jerrycode777.structlens.features.plan.freehand.wheelZoomFactor
import kotlin.math.max
import kotlin.math.min

internal const val GAME_STAGE_TAG = "game-stage"

/** Where the stage is looked at from, told to whoever examines the screen: a test finds a point of the grid by it. */
internal val StageViewKey = SemanticsPropertyKey<CanvasView>("GameStageView")

/** What the hand does on the stage: build parts of a type, or take parts away. */
internal sealed interface GameTool {
    data class Build(
        val type: PartType,
    ) : GameTool

    data object Remove : GameTool
}

/** The part a drag is proposing, and why it cannot be built, if it cannot. */
internal data class Proposal(
    val part: GamePart,
    val refusal: EditRefusal?,
)

/**
 * Where the stage is looked at from: how large a cell is on screen and where the grid lies. Kept by
 * the screen so that the zoom buttons and the stage move the same view.
 */
@Stable
internal class StageViewState {
    var size by mutableStateOf(IntSize.Zero)
    var view by mutableStateOf(CanvasView())

    /** The scale at which the whole level fits the stage; the zoom is told and limited against it. */
    var fitScale by mutableStateOf(1f)
    private var moved = false

    val zoomPercent: Int get() = view.zoomPercent(fitScale)

    /**
     * What is kept clear of the level at the right, the bottom and the top of the stage, in pixels: signs stand there.
     */
    private var keptRight = 0f
    private var keptBottom = 0f
    private var keptTop = 0f

    /** Shows the whole of [level], with room for the ground under it and the sky over it. */
    fun fit(level: GameLevel) {
        if (size.width == 0 || size.height == 0) return
        val width = (size.width - keptRight).coerceAtLeast(size.width * LEAST_SHARE)
        val height = (size.height - keptBottom - keptTop).coerceAtLeast(size.height * LEAST_SHARE)
        view = fitView(level, width, height).pannedBy(0f, keptTop)
        fitScale = view.scale
        moved = false
    }

    /**
     * Fits [level] into what is left of the stage beside a card [right] pixels wide or over one [bottom] pixels tall.
     */
    fun fitBeside(
        level: GameLevel,
        right: Float,
        bottom: Float,
        top: Float = 0f,
    ) {
        keptRight = right
        keptBottom = bottom
        keptTop = top
        fit(level)
    }

    /** Fits again when the stage changes size, unless the player has chosen a view of their own. */
    fun resized(
        to: IntSize,
        level: GameLevel,
    ) {
        if (to == size) return
        size = to
        if (!moved) fit(level)
    }

    fun zoom(
        factor: Float,
        focus: Offset = Offset(size.width / 2f, size.height / 2f),
    ) {
        view = view.zoomedBy(factor, focus.x, focus.y, fitScale)
        moved = true
    }

    fun pan(by: Offset) {
        view = view.pannedBy(by.x, by.y)
        moved = true
    }

    /** The point of the grid, in cells with y up, under [screen]. */
    fun cellAt(screen: Offset): Offset =
        Offset(
            (screen.x - view.offsetX) / view.scale,
            (view.offsetY - screen.y) / view.scale,
        )
}

/** The view in which the whole of [level] is seen in [width] by [height] pixels, with its ground and some sky. */
internal fun fitView(
    level: GameLevel,
    width: Float,
    height: Float,
): CanvasView {
    val scale = min(width / (level.width + 2 * SIDE_ROOM), height / (level.height + SKY_ROOM + GROUND_ROOM))
    val centreX = level.width / 2f
    val centreY = (level.height + SKY_ROOM - GROUND_ROOM) / 2f
    return CanvasView(scale, width / 2f - centreX * scale, height / 2f + centreY * scale)
}

private const val SIDE_ROOM = 1.2f
private const val LEAST_SHARE = 0.4f
private const val SKY_ROOM = 1.6f
private const val GROUND_ROOM = 1.1f

/**
 * The stage of a level: the site, what the level asks to be carried, the structure, and the hand.
 *
 * While [playback] is null it is the editor. One finger (or the mouse) drags a part of the tool in
 * hand from joint to joint, and the part shown while dragging is the one that would be built, in
 * the colour of "this can be built" or of "it cannot". With the remove tool a tap takes a part
 * away. Two fingers move and zoom the site, and the wheel zooms about the pointer, as on the
 * drawing board of the app.
 *
 * With a [playback] it shows that film and takes no touch; [frame] is read so that every frame of
 * the film is drawn.
 */
@Composable
internal fun GameStage(
    level: GameLevel,
    parts: List<GamePart>,
    tool: GameTool,
    viewState: StageViewState,
    gaps: List<BuildGap>,
    check: (GamePart) -> EditRefusal?,
    onAdd: (from: GridPoint, to: GridPoint) -> Unit,
    onRemove: (partId: String) -> Unit,
    onProposal: (Proposal?) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    playback: GamePlayback? = null,
    frame: Int = 0,
    highlighted: Set<String> = emptySet(),
    /** Parts someone suggests adding, drawn dashed over the build: shown, never built. */
    suggested: List<GamePart> = emptyList(),
    /** Parts someone suggests taking away, crossed out: shown, never removed. */
    crossed: Set<String> = emptySet(),
    /** True when less motion was asked for: no blinking, no pop as a part lands. */
    still: Boolean = false,
) {
    val colors = gameColors()
    val path = remember { Path() }
    var proposal by remember { mutableStateOf<Proposal?>(null) }
    val currentParts by rememberUpdatedState(parts)
    val currentCheck by rememberUpdatedState(check)
    val currentAdd by rememberUpdatedState(onAdd)
    val currentRemove by rememberUpdatedState(onRemove)
    val currentProposal by rememberUpdatedState(onProposal)
    val givenIds = remember(level) { level.given.mapTo(HashSet()) { it.id } }
    // Tap a point, then another: the part between them is built, as a drag would build it.
    var anchor by remember(level.id, tool) { mutableStateOf<GridPoint?>(null) }
    // Where the hand started a part, by tap or by press: the ends a part from there could have light up.
    var startedAt by remember(level.id, tool) { mutableStateOf<GridPoint?>(null) }
    val buildType = (tool as? GameTool.Build)?.type
    val start = anchor ?: startedAt
    val validEnds =
        remember(start, buildType, parts) {
            if (start == null || buildType == null || playback != null) {
                emptyList()
            } else {
                endsFrom(level, start, buildType, currentCheck)
            }
        }
    // A part that has just been built lands with a small bounce.
    val landing = remember { Animatable(1f) }
    var landed by remember { mutableStateOf<String?>(null) }
    var known by remember(level.id) { mutableStateOf(parts.mapTo(HashSet()) { it.id }) }
    LaunchedEffect(parts) {
        val fresh = parts.firstOrNull { it.id !in known }
        known = parts.mapTo(HashSet()) { it.id }
        if (fresh != null && !still) {
            landed = fresh.id
            landing.snapTo(LAND_FROM)
            landing.animateTo(1f, spring(dampingRatio = LAND_BOUNCE, stiffness = Spring.StiffnessMedium))
        }
    }
    // A floor that nothing carries yet blinks, so the eye finds what is missing.
    val blink =
        if (still || playback != null || gaps.none { it.kind == BuildGapKind.FLOOR_NOT_CARRIED }) {
            null
        } else {
            rememberInfiniteTransition(label = "blink").animateFloat(
                initialValue = 1f,
                targetValue = BLINK_LOW,
                animationSpec = infiniteRepeatable(tween(BLINK_MILLIS), RepeatMode.Reverse),
                label = "blink-alpha",
            )
        }
    val uncarried =
        remember(gaps) { gaps.filter { it.kind == BuildGapKind.FLOOR_NOT_CARRIED }.mapNotNullTo(HashSet()) { it.at } }
    val unjoined =
        remember(
            gaps,
        ) { gaps.filter { it.kind == BuildGapKind.LOAD_WITHOUT_A_JOINT }.mapNotNullTo(HashSet()) { it.at } }
    val editing = playback == null

    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { viewState.resized(it, level) }
            .testTag(GAME_STAGE_TAG)
            .semantics {
                contentDescription = description
                this[StageViewKey] = viewState.view
            }.pointerInput(level.id) {
                // The wheel of a mouse zooms about the pointer, in the editor and in the film alike.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val wheel = event.changes.first()
                        val factor = wheelZoomFactor(wheel.scrollDelta.y) ?: continue
                        viewState.zoom(factor, wheel.position)
                        wheel.consume()
                    }
                }
            }.pointerInput(level.id, tool, editing) {
                val pick = PICK_REACH.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startCell = viewState.cellAt(down.position)
                    val from = nearestGridPoint(level, startCell.x.toDouble(), startCell.y.toDouble())
                    var moving = false
                    var dragged = false
                    if (editing && tool is GameTool.Build && anchor == null) startedAt = from

                    fun propose(next: Proposal?) {
                        proposal = next
                        currentProposal(next)
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2) {
                            // A second finger: whatever was being placed is dropped and the site moves.
                            moving = true
                            propose(null)
                            viewState.zoom(event.calculateZoom(), event.calculateCentroid(useCurrent = true))
                            viewState.pan(event.calculatePan())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val build = tool as? GameTool.Build
                        if (fingers == 0) {
                            if (moving || !editing) break
                            val held = proposal
                            val first = anchor
                            when {
                                build != null && held != null && held.refusal == null -> {
                                    currentAdd(held.part.a, held.part.b)
                                    anchor = null
                                }

                                // A tap with a piece in hand: the first chooses where it starts, the second where it ends.
                                build != null && !dragged && first == null -> {
                                    anchor = from
                                }

                                build != null && !dragged && first == from -> {
                                    anchor = null
                                }

                                build != null && !dragged && first != null -> {
                                    val part = proposedPart(build.type, first, from, GHOST_ID)
                                    currentAdd(part.a, part.b)
                                    anchor = null
                                }

                                tool == GameTool.Remove && !dragged -> {
                                    val at = viewState.cellAt(change.position)
                                    partAt(
                                        currentParts,
                                        at.x.toDouble(),
                                        at.y.toDouble(),
                                        (pick / viewState.view.scale).toDouble(),
                                    )?.let { currentRemove(it.id) }
                                }
                            }
                            break
                        }
                        if (moving || !editing || build == null || anchor != null) continue
                        val at = viewState.cellAt(change.position)
                        val to = nearestGridPoint(level, at.x.toDouble(), at.y.toDouble())
                        if (to != from) dragged = true
                        if (dragged) {
                            val part = proposedPart(build.type, from, to, GHOST_ID)
                            // A drag that has come back to its start proposes nothing.
                            propose(if (part.a == part.b) null else Proposal(part, currentCheck(part)))
                        }
                        change.consume()
                    }
                    propose(null)
                    startedAt = null
                }
            },
    ) {
        // Read so that the canvas is drawn again for every frame of a film.
        @Suppress("UNUSED_EXPRESSION")
        frame
        val view = viewState.view
        if (playback == null) {
            drawSite(level, view, colors)
            drawWindScene(level, view, 0f, 0f, moving = false, colors)
            drawTask(level, view, colors, uncarried, unjoined, missingAlpha = blink?.value ?: 1f)
            drawBuild(parts, givenIds, view, path, colors, highlighted, landed, landing.value)
            // The ends a part could reach from where the hand started it, lit; and the start itself.
            for (end in validEnds) {
                drawCircle(
                    colors.accent.copy(alpha = END_ALPHA),
                    view.scale * END_DOT,
                    view.cell(end.x.toFloat(), end.y.toFloat()),
                )
            }
            anchor?.let {
                drawCircle(
                    colors.accent,
                    view.scale * END_RING,
                    view.cell(it.x.toFloat(), it.y.toFloat()),
                    style =
                        Stroke(
                            max(
                                2f,
                                view.scale * RING_LINE,
                            ),
                        ),
                )
            }
            for (part in suggested) drawPartAtRest(part, view, path, colors.accent, colors, dashed = true)
            for (part in parts) {
                if (part.id !in crossed) continue
                // A cross on its middle: this is the part the suggestion would take away.
                val middle = view.cell((part.a.x + part.b.x) / 2f, (part.a.y + part.b.y) / 2f)
                val arm = max(CROSS_ARM.toPx(), view.scale * CROSS)
                val line = max(2.5f, view.scale * RING_LINE)
                drawLine(colors.refused, middle - Offset(arm, arm), middle + Offset(arm, arm), line, StrokeCap.Round)
                drawLine(colors.refused, middle - Offset(arm, -arm), middle + Offset(arm, -arm), line, StrokeCap.Round)
            }
            proposal?.let { drawProposal(it, view, path, colors) }
        } else {
            // While the ground shakes the whole scene sways with it, a little less than the ground itself,
            // and the structure's own movement is drawn on top of that. The far hills stay where they are.
            val swayed = view.pannedBy(playback.cameraShift * view.scale, 0f)
            translate(playback.joltX * view.scale, -playback.joltY * view.scale) {
                drawSite(level, swayed, colors, playback.groundShift, playback.cameraShift)
                if (!playback.calm) {
                    drawWindScene(
                        level,
                        swayed,
                        playback.wind,
                        playback.millis / MILLIS_IN_SECOND,
                        moving = true,
                        colors,
                    )
                }
                drawFilm(level, playback, givenIds, swayed, path, colors, highlighted)
            }
        }
    }
}

private fun DrawScope.drawBuild(
    parts: List<GamePart>,
    givenIds: Set<String>,
    view: CanvasView,
    path: Path,
    colors: GameColors,
    highlighted: Set<String>,
    landed: String? = null,
    landing: Float = 1f,
) {
    // Walls first: they are the background of the frame drawn over them.
    for (wallsTurn in listOf(true, false)) {
        for (part in parts) {
            if ((part.type.kind == PartKind.WALL) != wallsTurn) continue
            val colour =
                when {
                    part.id in highlighted -> colors.breaking
                    part.id in givenIds -> colors.given
                    else -> colors.part
                }
            if (part.id == landed && landing != 1f) {
                // Just built: it lands a little larger and settles to its size.
                val middle = view.cell((part.a.x + part.b.x) / 2f, (part.a.y + part.b.y) / 2f)
                scale(landing, pivot = middle) { drawPartAtRest(part, view, path, colour, colors) }
            } else {
                drawPartAtRest(part, view, path, colour, colors)
            }
        }
    }
    for (joint in parts.flatMap { it.shownCorners() }.distinct()) {
        drawJoint(view.cell(joint.x.toFloat(), joint.y.toFloat()), view.scale, colors)
    }
}

private fun DrawScope.drawProposal(
    proposal: Proposal,
    view: CanvasView,
    path: Path,
    colors: GameColors,
) {
    val colour = if (proposal.refusal == null) colors.accent else colors.refused
    drawPartAtRest(proposal.part, view, path, colour, colors, dashed = proposal.refusal != null)
    // A ring round each end, wide enough to be seen round a finger.
    for (end in listOf(proposal.part.a, proposal.part.b)) {
        drawCircle(
            colour,
            max(FINGER_RING.toPx(), view.scale * END_RING),
            view.cell(end.x.toFloat(), end.y.toFloat()),
            style = Stroke(max(2f, view.scale * RING_LINE)),
        )
    }
}

/** One frame of the film: the task, every part where it is now and as hard as it works now, the dust. */
private fun DrawScope.drawFilm(
    level: GameLevel,
    playback: GamePlayback,
    givenIds: Set<String>,
    view: CanvasView,
    path: Path,
    colors: GameColors,
    highlighted: Set<String>,
) {
    val fall = playback.fall
    if (fall != null) {
        drawFall(playback, fall, givenIds, view, path, colors, highlighted)
    } else {
        drawTest(level, playback, givenIds, view, path, colors, highlighted)
    }
    val dust = playback.dust
    for (i in dust.life.indices) {
        val left = dust.life[i]
        if (left <= 0f) continue
        drawCircle(
            colors.dust.copy(alpha = left * DUST_ALPHA),
            view.scale * DUST_SIZE * (2.4f - left),
            view.cell(dust.x[i], dust.y[i]),
        )
    }
}

/** The structure as the test left it at this moment: every part where it is and as hard as it works. */
private fun DrawScope.drawTest(
    level: GameLevel,
    playback: GamePlayback,
    givenIds: Set<String>,
    view: CanvasView,
    path: Path,
    colors: GameColors,
    highlighted: Set<String>,
) {
    val cell = view.scale

    fun shown(joint: GridPoint): Offset {
        val index = playback.indexOf(joint)
        if (index >= 0) return view.cell(joint.x + playback.dx[index], joint.y + playback.dy[index])
        // A point along a beam, where a floor lies on it, moves as the beam does between its two ends.
        for (part in playback.parts) {
            if (part.type.kind != PartKind.BEAM || part.a.y != joint.y) continue
            if (joint.x !in min(part.a.x, part.b.x)..max(part.a.x, part.b.x)) continue
            val a = playback.indexOf(part.a)
            val b = playback.indexOf(part.b)
            val t = (joint.x - part.a.x).toFloat() / (part.b.x - part.a.x)
            return view.cell(
                joint.x + playback.dx[a] + (playback.dx[b] - playback.dx[a]) * t,
                joint.y + playback.dy[a] + (playback.dy[b] - playback.dy[a]) * t,
            )
        }
        return view.cell(joint.x.toFloat(), joint.y.toFloat())
    }
    // What has to be carried rides on the structure.
    drawTask(level, view, colors, emptySet(), emptySet(), shiftOf = { joint ->
        shown(joint) - view.cell(joint.x.toFloat(), joint.y.toFloat())
    })
    drawPeople(
        level,
        playback,
        view,
        colors,
    ) { joint -> shown(joint) - view.cell(joint.x.toFloat(), joint.y.toFloat()) }
    for (wallsTurn in listOf(true, false)) {
        playback.parts.forEachIndexed { index, part ->
            if ((part.type.kind == PartKind.WALL) != wallsTurn) return@forEachIndexed
            val rest = if (part.id in givenIds) colors.given else colors.part
            val brokenFor = playback.brokenFor[index]
            val broken = brokenFor >= 0f
            var colour = if (broken) colors.breaking else colors.ofUse(playback.use[index], rest)
            if (broken && brokenFor < FLASH_SECONDS) colour = lerp(colors.flash, colour, brokenFor / FLASH_SECONDS)
            if (part.id in highlighted) colour = colors.breaking
            if (part.type.kind == PartKind.WALL) {
                val alpha = if (broken) BROKEN_WALL_ALPHA else 1f
                drawPanel(
                    path,
                    part.shownCorners().map { shown(it) },
                    cell,
                    colour.copy(alpha = alpha),
                    colors,
                    dashed = broken,
                )
                return@forEachIndexed
            }
            val a = shown(part.a)
            val b = shown(part.b)
            if (broken) {
                // Broken in two: each half keeps its joint and they no longer meet.
                drawBar(
                    part.type,
                    a,
                    androidx.compose.ui.geometry
                        .lerp(a, b, BROKEN_HALF),
                    cell,
                    colour,
                    colors,
                )
                drawBar(
                    part.type,
                    b,
                    androidx.compose.ui.geometry
                        .lerp(b, a, BROKEN_HALF),
                    cell,
                    colour,
                    colors,
                )
            } else {
                drawBar(part.type, a, b, cell, colour, colors, strain = if (broken) 0f else playback.use[index])
            }
        }
    }
    for (joint in playback.joints) drawJoint(shown(joint), cell, colors)
}

/**
 * The people of the test: walking in from the end of their floor to their place, and, before a
 * fall, running off to the nearer side. Not drawn when less motion is asked for. Decoration.
 */
private fun DrawScope.drawPeople(
    level: GameLevel,
    playback: GamePlayback,
    view: CanvasView,
    colors: GameColors,
    shiftOf: (GridPoint) -> Offset,
) {
    if (playback.calm) return
    val cell = view.scale
    playback.people.forEachIndexed { k, person ->
        val came = playback.cameIn[k]
        if (came < 0f) return@forEachIndexed
        val walked = ((playback.millis - came) / WALK_MILLIS).coerceIn(0f, 1f)
        val entry = if (k % 2 == 0) person.fromX.toFloat() else person.toX.toFloat()
        var x = entry + (person.x - entry) * walked
        // Leaving: to the nearer end of the floor and over it.
        val middle = (person.fromX + person.toX) / 2f
        val exit = if (person.x < middle) person.fromX - 1f else person.toX + 1f
        x += (exit - x) * playback.fled
        val stride = if (walked < 1f || playback.fled > 0f) playback.millis / STRIDE_MILLIS else 0f
        val base = GridPoint(x.toInt().coerceIn(0, level.width), person.y)
        val foot = view.cell(x, person.y.toFloat()) + shiftOf(base) + Offset(0f, -cell * SLAB_TOP)
        if (playback.fled >= 1f) return@forEachIndexed
        drawPerson(foot, cell, person.seed, stride, colors)
    }
}

/** The fall: whole parts, the pieces of broken ones, the slabs of the floors and what stood on them. Decoration. */
private fun DrawScope.drawFall(
    playback: GamePlayback,
    fall: FallSimulation,
    givenIds: Set<String>,
    view: CanvasView,
    path: Path,
    colors: GameColors,
    highlighted: Set<String>,
) {
    val cell = view.scale

    fun at(point: Int): Offset = view.cell(fall.x[point], fall.y[point])
    // What lies there fades a little, so that the eye stays on what is still coming down.
    val lying = (1f - ((playback.fallSeconds - FADE_AFTER) / FADE_OVER).coerceIn(0f, 1f) * FADE_BY)
    // The weight a floor carried leaves with it in the first moment of the fall.
    val arrows = (1f - playback.fallSeconds / ARROWS_GONE).coerceIn(0f, 1f)
    // Whole walls first, as the background of the frame.
    for (part in playback.parts) {
        if (part.type.kind != PartKind.WALL) continue
        val index = playback.parts.indexOf(part)
        if (playback.brokenFor[index] >= 0f || fall.isShattered(part.id)) continue
        val colour = if (part.id in givenIds) colors.given else colors.part
        val corners = part.shownCorners().map { corner -> fall.pointOf[corner]?.let { at(it) } ?: Offset.Zero }
        drawPanel(path, corners, cell, colour, colors)
    }
    for (body in fall.bodies) {
        if (body.hidden || !body.active) continue
        val fade = if (body.settled) lying else 1f
        when (body.kind) {
            FallBodyKind.SLAB -> {
                val a = at(body.from)
                val b = at(body.to)
                drawLine(colors.slab.copy(alpha = fade), a, b, max(3f, cell * SLAB_SHOWN), StrokeCap.Butt)
                if (arrows > 0f) {
                    val mid = (a + b) / 2f
                    val tip = Offset(mid.x, mid.y - cell * SLAB_SHOWN)
                    val stem = cell * ARROW_SHOWN
                    val colour = colors.load.copy(alpha = arrows)
                    drawLine(colour, Offset(tip.x, tip.y - stem), tip, max(1f, cell * RING_LINE), StrokeCap.Round)
                }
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
                // A lump of wall: brick, outlined, a few courses thick.
                val width = max(4f, cell * LUMP_SHOWN)
                val ink = max(1.5f, cell * RING_LINE * HALF_LINE)
                drawLine(colors.ink.copy(alpha = fade), at(body.from), at(body.to), width + ink * 2, StrokeCap.Butt)
                drawLine(colors.brick.copy(alpha = fade), at(body.from), at(body.to), width, StrokeCap.Butt)
            }

            FallBodyKind.PIECE -> {
                val part = playback.partOf(body.partId)
                val width = max(2f, cell * (part?.let { thicknessOf(it.type) } ?: BROKEN_LINE))
                drawLine(colors.breaking.copy(alpha = fade), at(body.from), at(body.to), width, StrokeCap.Round)
            }

            FallBodyKind.PART -> {
                val part = playback.partOf(body.partId) ?: continue
                if (part.type.kind == PartKind.WALL) continue
                val rest = if (part.id in givenIds) colors.given else colors.part
                val colour = if (part.id in highlighted) colors.breaking else rest
                drawBar(part.type, at(body.from), at(body.to), cell, colour.copy(alpha = fade), colors)
            }
        }
    }
    for (point in fall.pointOf.values) drawJoint(at(point), cell, colors)
}

/**
 * The points of [level] a part of [type] started at [start] could end at and be built: where the
 * part would really reach (a column or a beam is not cut short) and the rules of the level let it.
 */
internal fun endsFrom(
    level: GameLevel,
    start: GridPoint,
    type: io.github.jerrycode777.structlens.core.game.PartType,
    check: (GamePart) -> EditRefusal?,
): List<GridPoint> {
    val ends = ArrayList<GridPoint>()
    for (x in 0..level.width) {
        for (y in 0..level.height) {
            val end = GridPoint(x, y)
            if (end == start) continue
            val part = proposedPart(type, start, end, GHOST_ID)
            if (part.b == end && check(part) == null) ends += end
        }
    }
    return ends
}

private val PICK_REACH = 22.dp
private val FINGER_RING = 20.dp
private val CROSS_ARM = 9.dp
private const val CROSS = 0.16f
private const val GHOST_ID = "proposed"
private const val END_RING = 0.22f
private const val END_DOT = 0.09f
private const val END_ALPHA = 0.6f
private const val LAND_FROM = 1.18f
private const val LAND_BOUNCE = 0.4f
private const val BLINK_LOW = 0.25f
private const val BLINK_MILLIS = 520
private const val RING_LINE = 0.04f
private const val FLASH_SECONDS = 0.18f
private const val BROKEN_HALF = 0.42f
private const val BROKEN_WALL_ALPHA = 0.5f
private const val BROKEN_LINE = 0.1f
private const val DUST_ALPHA = 0.5f
private const val DUST_SIZE = 0.06f
private const val WALK_MILLIS = 700f
private const val MILLIS_IN_SECOND = 1000f
private const val STRIDE_MILLIS = 320f
private const val SLAB_TOP = 0.2f
private const val FADE_AFTER = 1.5f
private const val FADE_OVER = 2f
private const val FADE_BY = 0.35f
private const val ARROWS_GONE = 0.5f
private const val SLAB_SHOWN = 0.2f
private const val ARROW_SHOWN = 0.3f
private const val LOAD_SHOWN = 0.3f
private const val LUMP_SHOWN = 0.22f
private const val HALF_LINE = 0.7f
