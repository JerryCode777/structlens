package io.github.jerrycode777.structlens.features.location

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.location.DepartmentOutline
import io.github.jerrycode777.structlens.core.location.PeruDepartment
import io.github.jerrycode777.structlens.core.location.PeruMap
import io.github.jerrycode777.structlens.core.location.PeruMapProjection
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.location_map_description
import io.github.jerrycode777.structlens.resources.location_selected_none
import org.jetbrains.compose.resources.stringResource

private class MapColors(
    val paper: Color,
    val land: Color,
    val border: Color,
    val selected: Color,
    val selectedBorder: Color,
)

/**
 * The departments of Peru drawn from their simplified outlines. A tap selects the department under
 * the finger; a tap just off the coast or the border selects the nearest one. The drawing is a way
 * of choosing a name and nothing more: it is too coarse to say where a border runs.
 *
 * Callao is smaller than a fingertip at this size, so it is chosen from the list.
 */
@Composable
internal fun PeruDepartmentMap(
    selected: PeruDepartment?,
    enabled: Boolean,
    onSelect: (PeruDepartment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors =
        MapColors(
            paper = scheme.surface,
            land = scheme.surfaceVariant,
            border = scheme.outline,
            selected = scheme.primary,
            selectedBorder = scheme.onSurface,
        )
    val select by rememberUpdatedState(onSelect)
    val description =
        stringResource(
            Res.string.location_map_description,
            selected?.name ?: stringResource(Res.string.location_selected_none),
        )
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(PeruMapProjection.ASPECT_RATIO)
            .clip(StructLensShapes.Card)
            .background(colors.paper)
            .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
            .testTag(LOCATION_MAP_TAG)
            .semantics { contentDescription = description }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { tap ->
                    val projection =
                        PeruMapProjection(size.width.toFloat(), size.height.toFloat(), MAP_PADDING.toPx())
                    val tolerance = TAP_TOLERANCE.toPx() / projection.unitsPerDegree
                    PeruMap.departmentNear(projection.pointAt(tap.x, tap.y), tolerance.toDouble())?.let { select(it) }
                }
            },
    ) {
        val projection = PeruMapProjection(size.width, size.height, MAP_PADDING.toPx())
        val border = Stroke(BORDER_LINE.toPx(), join = StrokeJoin.Round)
        PeruMap.outlines.forEach { outline ->
            val path = outline.pathIn(projection)
            drawPath(path, colors.land)
            drawPath(path, colors.border, style = border)
        }
        // Drawn last so its outline is not covered by the borders of its neighbours.
        PeruMap.outlines.firstOrNull { it.department == selected }?.let { outline ->
            drawSelected(outline.pathIn(projection), colors)
        }
    }
}

private fun DrawScope.drawSelected(
    path: Path,
    colors: MapColors,
) {
    drawPath(path, colors.selected)
    drawPath(path, colors.selectedBorder, style = Stroke(SELECTED_LINE.toPx(), join = StrokeJoin.Round))
}

private fun DepartmentOutline.pathIn(projection: PeruMapProjection): Path =
    Path().apply {
        ring.forEachIndexed { index, point ->
            val x = projection.x(point)
            val y = projection.y(point)
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

/** Space left around the country inside the drawing; a test needs it to tap where a department is drawn. */
internal val MAP_PADDING = 12.dp
private val TAP_TOLERANCE = 10.dp
private val BORDER_LINE = 1.dp
private val SELECTED_LINE = 2.dp
