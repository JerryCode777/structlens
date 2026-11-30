package io.github.jerrycode777.structlens.features.building

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.StructLensPalette
import io.github.jerrycode777.structlens.designsystem.StructLensTheme

private const val PULSE_GROWTH = 1f
private const val PULSE_START_ALPHA = 0.9f
private val AddedFaceOnInk = Color(0xFF4D3C12)
private val AddedShadedFaceOnInk = Color(0xFF3A2C0E)
private val ScanColor = Color(0xFF5B8CFF)
private val TextOnBrightMarker = Color(0xFF1F1400)

/** What the profile lets us draw. Derived once so the drawing code never reads the profile itself. */
@Immutable
internal data class BuildingShape(
    val storeys: Int,
    val storeysKnown: Boolean,
    val topStoreyAdded: Boolean,
    val foundationDocumented: Boolean,
    val showColumns: Boolean,
) {
    companion object {
        fun of(profile: BuildingProfile): BuildingShape {
            val added = profile.hasVerticalExpansion == Answer.YES
            // A declared added floor needs something to sit on, even if the storey count is unknown.
            val minimum = if (added) 2 else 1
            return BuildingShape(
                storeys = maxOf(profile.storeys ?: minimum, minimum),
                storeysKnown = profile.storeys != null,
                topStoreyAdded = added,
                foundationDocumented = profile.hasFoundationInformation == Answer.YES,
                showColumns =
                    profile.primaryMaterial == ConstructionMaterial.REINFORCED_CONCRETE ||
                        profile.primaryMaterial == ConstructionMaterial.CONFINED_MASONRY,
            )
        }
    }
}

@Immutable
internal data class BuildingColors(
    val ink: Color,
    val muted: Color,
    val ground: Color,
    val leftFace: Color,
    val rightFace: Color,
    val addedLeftFace: Color,
    val addedRightFace: Color,
    val addedLine: Color,
    val glass: Color,
    val palette: StructLensPalette,
)

@Composable
internal fun buildingColors(): BuildingColors {
    val scheme = MaterialTheme.colorScheme
    val palette = StructLensTheme.palette
    val dark = StructLensTheme.isDark
    val amber = palette.caution.accent
    return BuildingColors(
        ink = palette.drawingLine,
        muted = palette.drawingUnknownLine,
        ground = scheme.surface,
        leftFace = if (dark) scheme.surfaceVariant else scheme.surface,
        rightFace = if (dark) scheme.surface else scheme.surfaceVariant,
        // Opaque on dark: translucent amber over navy turns gray and stops reading as "added later".
        addedLeftFace = if (dark) AddedFaceOnInk else amber.copy(alpha = 0.14f),
        addedRightFace = if (dark) AddedShadedFaceOnInk else amber.copy(alpha = 0.26f),
        addedLine = amber,
        glass = scheme.primaryContainer,
        palette = palette,
    )
}

internal fun IsoBuildingGeometry.toCanvas(
    point: IsoPoint,
    scale: Float,
) = Offset((point.x - viewLeft) * scale, (point.y - viewTop) * scale)

/** Drawing helpers bound to one frame: every length is given in drawing units and scaled here. */
internal class Sketch(
    private val scope: DrawScope,
    private val geometry: IsoBuildingGeometry,
    private val scale: Float,
) {
    private fun at(point: IsoPoint) = geometry.toCanvas(point, scale)

    private fun pathOf(
        vararg points: IsoPoint,
        closed: Boolean = false,
    ) = Path().apply {
        points.forEachIndexed { index, point ->
            val offset = at(point)
            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
        }
        if (closed) close()
    }

    private fun stroke(
        width: Float,
        dash: Float? = null,
        gap: Float? = null,
    ) = Stroke(
        width = width * scale,
        join = StrokeJoin.Round,
        pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it * scale, (gap ?: it) * scale)) },
    )

    fun foundation(
        colors: BuildingColors,
        documented: Boolean,
    ) {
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
        if (documented) {
            scope.drawPath(outline, colors.ink, style = stroke(LINE))
        } else {
            scope.drawPath(outline, colors.muted, style = stroke(LINE, dash = 4f))
        }
    }

    fun storeys(
        colors: BuildingColors,
        shape: BuildingShape,
    ) {
        val top = geometry.storeys - 1
        for (storey in 0..top) {
            val base = storey.toFloat()
            val ceiling = base + 1f
            val added = shape.topStoreyAdded && storey == top
            val line =
                when {
                    added -> LineStyle(colors.addedLine, stroke(LINE, dash = 5f, gap = 4f))
                    shape.storeysKnown -> LineStyle(colors.ink, stroke(LINE))
                    else -> LineStyle(colors.muted, stroke(LINE, dash = 4f))
                }
            face(
                pathOf(
                    geometry.left(base),
                    geometry.front(base),
                    geometry.front(ceiling),
                    geometry.left(ceiling),
                    closed = true,
                ),
                fill = if (added) colors.addedLeftFace else colors.leftFace,
                ground = colors.ground,
                line = line,
            )
            face(
                pathOf(
                    geometry.front(base),
                    geometry.right(base),
                    geometry.right(ceiling),
                    geometry.front(ceiling),
                    closed = true,
                ),
                fill = if (added) colors.addedRightFace else colors.rightFace,
                ground = colors.ground,
                line = line,
            )
            if (storey == top) {
                face(
                    pathOf(
                        geometry.back(ceiling),
                        geometry.right(ceiling),
                        geometry.front(ceiling),
                        geometry.left(ceiling),
                        closed = true,
                    ),
                    fill = if (added) colors.addedLeftFace else colors.leftFace,
                    ground = colors.ground,
                    line = line,
                )
            }
            if (!added && shape.storeysKnown) {
                if (shape.showColumns) columns(colors.ink, base)
                if (storey < top) {
                    scope.drawPath(
                        pathOf(geometry.left(ceiling), geometry.front(ceiling), geometry.right(ceiling)),
                        colors.ink,
                        style = stroke(SLAB_LINE),
                    )
                }
            }
        }
        if (shape.storeysKnown) windows(colors)
    }

    private fun face(
        path: Path,
        fill: Color,
        ground: Color,
        line: LineStyle,
    ) {
        // Translucent fills are laid over the ground color so lower storeys never show through.
        scope.drawPath(path, ground)
        scope.drawPath(path, fill)
        scope.drawPath(path, line.color, style = line.stroke)
    }

    private fun columns(
        ink: Color,
        base: Float,
    ) {
        val style = stroke(COLUMN_LINE)
        LEFT_FACE_COLUMNS.forEach { along ->
            scope.drawPath(
                pathOf(geometry.onLeftFace(along, base), geometry.onLeftFace(along, base + 1f)),
                ink,
                style = style,
            )
        }
        RIGHT_FACE_COLUMNS.forEach { along ->
            scope.drawPath(
                pathOf(geometry.onRightFace(along, base), geometry.onRightFace(along, base + 1f)),
                ink,
                style = style,
            )
        }
    }

    private fun windows(colors: BuildingColors) {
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
        listOf(leftWindow, rightWindow).forEach { window ->
            scope.drawPath(window, colors.glass)
            scope.drawPath(window, colors.ink, style = stroke(1.2f))
        }
    }

    fun scanLine(level: Float) {
        scope.drawPath(
            pathOf(geometry.left(level), geometry.front(level), geometry.right(level)),
            ScanColor,
            style = stroke(2.5f),
        )
    }

    fun marker(
        marker: BuildingMarker,
        colors: BuildingColors,
        pulse: Float?,
        emphasized: Boolean,
        textMeasurer: TextMeasurer,
        numberStyle: TextStyle,
    ) {
        val tone = colors.palette.toneOf(marker.priority)
        val center = at(marker.position)
        val radius = IsoBuildingGeometry.MARKER_RADIUS * (if (emphasized) EMPHASIS else 1f) * scale
        // Missing information is a hollow dashed marker: unknown must look different from observed.
        val hollow = marker.priority == InspectionPriority.INSUFFICIENT_INFORMATION

        if (pulse != null) {
            scope.drawCircle(
                color = tone.accent.copy(alpha = PULSE_START_ALPHA * (1f - pulse)),
                radius = radius * (1f + PULSE_GROWTH * pulse),
                center = center,
                style = stroke(LINE),
            )
        }
        val textColor: Color
        if (hollow) {
            scope.drawCircle(colors.ground, radius, center)
            scope.drawCircle(colors.muted, radius, center, style = stroke(LINE, dash = 3f))
            textColor = colors.ink
        } else {
            scope.drawCircle(tone.accent, radius, center)
            textColor = if (tone.accent.luminance() > BRIGHT_MARKER_LUMINANCE) TextOnBrightMarker else Color.White
        }
        val fontSize = with(scope) { (radius * NUMBER_SIZE_RATIO).toSp() }
        val layout =
            textMeasurer.measure(
                marker.number.toString(),
                numberStyle.copy(fontSize = fontSize, color = textColor),
            )
        scope.drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
    }

    private class LineStyle(
        val color: Color,
        val stroke: Stroke,
    )

    private companion object {
        const val LINE = 1.5f
        const val COLUMN_LINE = 3.5f
        const val SLAB_LINE = 4f
        const val EMPHASIS = 1.22f
        const val NUMBER_SIZE_RATIO = 1.1f
        const val BRIGHT_MARKER_LUMINANCE = 0.3f
        val LEFT_FACE_COLUMNS = listOf(0f, 0.33f, 0.66f, 1f)
        val RIGHT_FACE_COLUMNS = listOf(0.5f, 1f)
    }
}
