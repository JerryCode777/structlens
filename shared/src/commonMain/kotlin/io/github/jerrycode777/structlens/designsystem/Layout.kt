package io.github.jerrycode777.structlens.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/** Windows at least this wide get the navigation rail and multi-pane layouts, on any platform. */
val WideLayoutMinWidth = 840.dp

/**
 * The page of the screening as the game's world: [page] under a band of [sky] at the top that fades
 * into it over [band], as the sky over the game's site. Headers stand on the sky; content on the page.
 */
fun Modifier.skyBackdrop(
    page: Color,
    sky: Color,
    band: Dp = SkyBand,
): Modifier =
    drawBehind {
        drawRect(page)
        val height = minOf(band.toPx(), size.height)
        drawRect(
            brush = Brush.verticalGradient(listOf(sky, page), startY = 0f, endY = height),
            size = Size(size.width, height),
        )
    }

/** How far down the sky of [skyBackdrop] reaches before it is all page. */
val SkyBand = 220.dp

/** Drafting-paper grid behind the ink surfaces. */
fun Modifier.gridBackground(
    lineColor: Color,
    cell: Dp = 24.dp,
): Modifier =
    drawBehind {
        val step = cell.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height))
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y))
            y += step
        }
    }

/** StructLens mark: a ring holding a two-storey frame. */
@Composable
fun BrandMark(
    ringColor: Color,
    frameColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Canvas(modifier.size(size)) {
        val unit = this.size.width / 28f
        drawCircle(ringColor, radius = 12.5f * unit, style = Stroke(1.5f * unit))
        val stroke = 1.8f * unit

        fun line(
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
        ) = drawLine(frameColor, Offset(x1 * unit, y1 * unit), Offset(x2 * unit, y2 * unit), stroke, StrokeCap.Square)
        line(8.5f, 20f, 8.5f, 9.5f)
        line(8.5f, 9.5f, 19.5f, 9.5f)
        line(19.5f, 9.5f, 19.5f, 20f)
        line(8.5f, 14.5f, 19.5f, 14.5f)
    }
}

/** Mark plus wordmark. */
@Composable
fun BrandLockup(
    name: String,
    ringColor: Color,
    frameColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        BrandMark(ringColor = ringColor, frameColor = frameColor)
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
            color = ringColor,
        )
    }
}

/**
 * Top row of a screen: optional back button, a mono overline with a title under it, and an optional
 * trailing action. Wide layouts pass a null [onBack] because the navigation rail takes that role.
 */
@Composable
fun ScreenHeader(
    overline: String,
    backDescription: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (onBack != null) BackButton(contentDescription = backDescription, onClick = onBack)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            MonoLabel(overline)
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/** Progress through the assessment flow as short bars. */
@Composable
fun StepProgress(
    current: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    val done = MaterialTheme.colorScheme.primary
    val pending = MaterialTheme.colorScheme.outlineVariant
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs), modifier = modifier.fillMaxWidth()) {
        repeat(total) { index ->
            Canvas(Modifier.weight(1f).height(4.dp)) {
                drawLine(
                    color = if (index < current) done else pending,
                    start = Offset(size.height / 2, size.height / 2),
                    end = Offset(size.width - size.height / 2, size.height / 2),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * The numbered marker of a finding, identical to the one on the building sketch. Missing information
 * is hollow and dashed so it never looks like an observed problem.
 */
@Composable
fun NumberBadge(
    number: Int,
    priority: InspectionPriority,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val palette = StructLensTheme.palette
    val tone = palette.toneOf(priority)
    val hollow = priority == InspectionPriority.INSUFFICIENT_INFORMATION
    val textColor = if (hollow) MaterialTheme.colorScheme.onSurface else tone.onAccent
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            if (hollow) {
                val stroke = 1.5.dp.toPx()
                val dash = 3.dp.toPx()
                drawCircle(
                    color = palette.drawingUnknownLine,
                    radius = (this.size.minDimension - stroke) / 2,
                    style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            } else {
                drawCircle(tone.accent)
            }
        }
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
    }
}
