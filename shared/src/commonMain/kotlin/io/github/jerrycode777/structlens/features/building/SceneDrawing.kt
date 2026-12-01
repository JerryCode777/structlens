package io.github.jerrycode777.structlens.features.building

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * The animated values of one frame. Everything is a fraction read in the draw phase, so a change
 * between two scenes redraws without recomposing.
 */
internal class SceneMotion(
    /** Levels drawn right now; it moves towards the scene's drawn storeys, so a storey rises. */
    val height: Float,
    /** 0 while a part is drawn as not seen, 1 once it is drawn as seen in a photograph. */
    val solid: (BuildingPart) -> Float,
    /** 0 while a feature is absent, 1 once it is fully drawn. */
    val shown: (SceneFeature) -> Float,
    /** 0 while a pin has not arrived, 1 once it sits on the drawing. */
    val pin: (String) -> Float,
    /** Position of the idle scan line as a fraction of the height, or null when nothing idles. */
    val scan: Float?,
    /** Phase of the ring around the emphasised pin, or null when nothing idles. */
    val pulse: Float?,
)

/** The three ways a line can be drawn, so knowledge is told by line style and never by colour alone. */
internal enum class LineKind { SOLID, DOTTED, DASHED }

/** Draws a [BuildingScene]. Every length is in drawing units and scaled here. */
internal class SceneSketch(
    internal val scope: DrawScope,
    internal val geometry: IsoBuildingGeometry,
    internal val scale: Float,
    internal val colors: BuildingColors,
    internal val scene: BuildingScene,
    internal val motion: SceneMotion,
) {
    internal fun at(point: IsoPoint) = geometry.toCanvas(point, scale)

    internal fun pathOf(
        vararg points: IsoPoint,
        closed: Boolean = false,
    ) = Path().apply {
        points.forEachIndexed { index, point ->
            val offset = at(point)
            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
        }
        if (closed) close()
    }

    internal fun stroke(
        width: Float,
        kind: LineKind = LineKind.SOLID,
    ) = Stroke(
        width = width * scale,
        join = StrokeJoin.Round,
        cap = if (kind == LineKind.DOTTED) StrokeCap.Round else StrokeCap.Butt,
        pathEffect =
            when (kind) {
                LineKind.SOLID -> null
                LineKind.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(0.1f * scale, 3.2f * scale))
                LineKind.DASHED -> PathEffect.dashPathEffect(floatArrayOf(4.5f * scale, 3.5f * scale))
            },
    )

    /**
     * Draws [path] as a part in [state]: dashed grey while nothing usable shows it, dotted while a
     * photograph exists but is unclear or not reviewed, and solid once seen. The solid line fades in
     * over the other one as [solid] goes from 0 to 1.
     */
    internal fun partLine(
        path: Path,
        state: PartState,
        solid: Float,
        width: Float,
    ) {
        if (solid < 1f) {
            val kind = if (state.isUnknown) LineKind.DASHED else LineKind.DOTTED
            val color = if (state.isUnknown) colors.muted else colors.ink
            scope.drawPath(path, color.copy(alpha = color.alpha * (1f - solid)), style = stroke(LINE, kind))
        }
        if (solid > 0f) scope.drawPath(path, colors.ink.copy(alpha = solid), style = stroke(width))
    }

    /** Draws something the owner declared and nobody saw: always dotted, fading in with [shown]. */
    internal fun declaredLine(
        path: Path,
        shown: Float,
        color: Color = colors.ink,
    ) {
        if (shown > 0f) scope.drawPath(path, color.copy(alpha = shown), style = stroke(LINE, LineKind.DOTTED))
    }

    fun draw() {
        slope()
        neighbour()
        excavation()
        foundation()
        storeys()
        opening()
        addedLoad()
    }

    internal fun solidOf(part: BuildingPart) = motion.solid(part).coerceIn(0f, 1f)

    private fun foundation() {
        val depth = IsoBuildingGeometry.FOUNDATION_DEPTH
        val left = geometry.left(0f)
        val front = geometry.front(0f)
        val right = geometry.right(0f)
        val outline =
            pathOf(left, left.movedBy(0f, depth), front.movedBy(0f, depth), right.movedBy(0f, depth), right).apply {
                val corner = at(front)
                moveTo(corner.x, corner.y)
                lineTo(corner.x, corner.y + depth * scale)
            }
        // Never solid: photographs cannot establish a foundation. Dotted says the owner has information about it.
        if (scene.foundationDeclared) {
            scope.drawPath(outline, colors.ink, style = stroke(LINE, LineKind.DOTTED))
        } else {
            scope.drawPath(outline, colors.muted, style = stroke(LINE, LineKind.DASHED))
        }
    }

    private fun storeys() {
        val height = motion.height
        if (height <= 0f) return
        val facade = scene.stateOf(BuildingPart.FACADE)
        val facadeSolid = solidOf(BuildingPart.FACADE)
        val topIndex = scene.drawnStoreys - 1
        var storey = 0
        while (storey < height) {
            val base = storey.toFloat()
            val ceiling = minOf(base + 1f, height)
            val isTop = ceiling >= height
            if (scene.topStoreyAdded && storey == topIndex) {
                addedStorey(base, ceiling)
            } else {
                box(base, ceiling, isTop, colors.leftFace, colors.rightFace, facadeSolid) { path ->
                    partLine(path, facade, facadeSolid, LINE)
                }
                structure(base, ceiling, isTop)
            }
            storey++
        }
        walls()
    }

    /** The three visible faces of one level: filled so lower levels never show through, then outlined. */
    private fun box(
        base: Float,
        ceiling: Float,
        withRoof: Boolean,
        leftFill: Color,
        rightFill: Color,
        fillAlpha: Float,
        outline: (Path) -> Unit,
    ) {
        val faces =
            listOfNotNull(
                pathOf(
                    geometry.left(base),
                    geometry.front(base),
                    geometry.front(ceiling),
                    geometry.left(ceiling),
                    closed = true,
                ) to leftFill,
                pathOf(
                    geometry.front(base),
                    geometry.right(base),
                    geometry.right(ceiling),
                    geometry.front(ceiling),
                    closed = true,
                ) to rightFill,
                (
                    pathOf(
                        geometry.back(ceiling),
                        geometry.right(ceiling),
                        geometry.front(ceiling),
                        geometry.left(ceiling),
                        closed = true,
                    ) to leftFill
                ).takeIf { withRoof },
            )
        faces.forEach { (path, fill) ->
            scope.drawPath(path, colors.ground)
            scope.drawPath(path, fill.copy(alpha = fill.alpha * (GHOST_FILL + (1f - GHOST_FILL) * fillAlpha)))
            outline(path)
        }
    }

    /** A storey the owner declared was added: always dashed amber, and filled more once it was photographed. */
    private fun addedStorey(
        base: Float,
        ceiling: Float,
    ) {
        val seen = solidOf(BuildingPart.EXPANSION)
        box(base, ceiling, withRoof = true, colors.addedLeftFace, colors.addedRightFace, seen) { path ->
            scope.drawPath(path, colors.addedLine, style = stroke(LINE + seen * ADDED_SEEN_EXTRA, LineKind.DASHED))
        }
    }

    /** Columns, beams and joints of one level, only for a building declared to have a frame. */
    private fun structure(
        base: Float,
        ceiling: Float,
        isTop: Boolean,
    ) {
        if (!scene.hasFrame) {
            // No frame to show: a thin line still separates the levels, in the style of the facade.
            if (!isTop) {
                partLine(
                    pathOf(geometry.left(ceiling), geometry.front(ceiling), geometry.right(ceiling)),
                    scene.stateOf(BuildingPart.FACADE),
                    solidOf(BuildingPart.FACADE),
                    LINE,
                )
            }
            return
        }
        val columns = scene.stateOf(BuildingPart.COLUMNS)
        if (columns != PartState.NOT_APPLICABLE) {
            LEFT_FACE_COLUMNS.forEach { along ->
                partLine(
                    pathOf(geometry.onLeftFace(along, base), geometry.onLeftFace(along, ceiling)),
                    columns,
                    solidOf(BuildingPart.COLUMNS),
                    COLUMN_LINE,
                )
            }
            RIGHT_FACE_COLUMNS.forEach { along ->
                partLine(
                    pathOf(geometry.onRightFace(along, base), geometry.onRightFace(along, ceiling)),
                    columns,
                    solidOf(BuildingPart.COLUMNS),
                    COLUMN_LINE,
                )
            }
        }
        // Only a level that has fully risen has a beam on top of it.
        if (ceiling < base + 1f) return
        val beams = scene.stateOf(BuildingPart.BEAMS)
        if (beams != PartState.NOT_APPLICABLE) {
            partLine(
                pathOf(geometry.left(ceiling), geometry.front(ceiling), geometry.right(ceiling)),
                beams,
                solidOf(BuildingPart.BEAMS),
                BEAM_LINE,
            )
        }
        val joints = scene.stateOf(BuildingPart.JOINTS)
        if (joints != PartState.NOT_APPLICABLE) {
            val solid = solidOf(BuildingPart.JOINTS)
            JOINT_POSITIONS.forEach { along ->
                val center = at(geometry.onLeftFace(along, ceiling))
                val half = JOINT_HALF * scale
                val square =
                    Path().apply {
                        addRect(
                            Rect(
                                center.x - half,
                                center.y - half,
                                center.x + half,
                                center.y + half,
                            ),
                        )
                    }
                scope.drawPath(square, colors.ground)
                scope.drawPath(square, colors.ink.copy(alpha = solid))
                partLine(square, joints, solid, LINE)
            }
        }
    }

    /**
     * How the walls show. A wall-bearing building gets thick corners and course lines, because its
     * walls are its structure; any other building gets its window openings. Both follow the state
     * of the wall photographs.
     */
    private fun walls() {
        val state = scene.stateOf(BuildingPart.WALLS)
        if (state == PartState.NOT_APPLICABLE || motion.height < 1f) return
        val solid = solidOf(BuildingPart.WALLS)
        if (scene.wallBearing) {
            val top = minOf(motion.height, scene.drawnStoreys - if (scene.topStoreyAdded) 1f else 0f)
            listOf(geometry::left, geometry::front, geometry::right).forEach { corner ->
                partLine(pathOf(corner(0f), corner(top)), state, solid, WALL_LINE)
            }
            COURSE_LEVELS.forEach { level ->
                // Courses are a texture of a wall that was seen; an unseen wall has only its outline.
                scope.drawPath(
                    pathOf(geometry.left(level), geometry.front(level), geometry.right(level)),
                    colors.ink.copy(alpha = solid * COURSE_STRENGTH),
                    style = stroke(LINE),
                )
            }
            return
        }
        val leftWindow =
            pathOf(
                geometry.onLeftFace(0.40f, 0.27f),
                geometry.onLeftFace(0.58f, 0.27f),
                geometry.onLeftFace(0.58f, 0.67f),
                geometry.onLeftFace(0.40f, 0.67f),
                closed = true,
            )
        val rightWindow =
            pathOf(
                geometry.onRightFace(0.21f, 0.27f),
                geometry.onRightFace(0.41f, 0.27f),
                geometry.onRightFace(0.41f, 0.63f),
                geometry.onRightFace(0.21f, 0.63f),
                closed = true,
            )
        // Openings are a detail of walls somebody photographed; an unseen wall is left blank.
        if (state.isUnknown) return
        listOf(leftWindow, rightWindow).forEach { window ->
            scope.drawPath(window, colors.glass.copy(alpha = colors.glass.alpha * solid))
            partLine(window, state, solid, WINDOW_LINE)
        }
    }
}

private const val LINE = 1.5f
private const val COLUMN_LINE = 3.5f
private const val BEAM_LINE = 4f
private const val WALL_LINE = 4f
private const val WINDOW_LINE = 1.2f
private const val ADDED_SEEN_EXTRA = 0.8f

/** How much of a face's fill shows before the facade was seen: enough to read as a volume. */
private const val GHOST_FILL = 0.35f
private const val COURSE_STRENGTH = 0.55f
private const val JOINT_HALF = 3.2f
private val LEFT_FACE_COLUMNS = listOf(0f, 0.33f, 0.66f, 1f)
private val RIGHT_FACE_COLUMNS = listOf(0.5f, 1f)
private val JOINT_POSITIONS = listOf(0.33f, 0.66f, 1f)
private val COURSE_LEVELS = listOf(0.33f, 0.66f)
