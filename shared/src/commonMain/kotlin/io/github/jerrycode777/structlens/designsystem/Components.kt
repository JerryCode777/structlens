package io.github.jerrycode777.structlens.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

private val DotSize = 8.dp
private const val DISABLED_ALPHA = 0.38f

/**
 * Review priority as a tinted pill. "Insufficient information" gets a hollow dot, so it differs
 * from "no concerning indicators" by shape and not only by wording.
 */
@Composable
fun PriorityChip(
    priority: InspectionPriority,
    label: String,
    modifier: Modifier = Modifier,
) {
    val tone = StructLensTheme.palette.toneOf(priority)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .background(tone.container, StructLensShapes.Pill)
                .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    ) {
        StatusDot(color = tone.accent, hollow = priority == InspectionPriority.INSUFFICIENT_INFORMATION)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = tone.content)
    }
}

@Composable
private fun StatusDot(
    color: Color,
    hollow: Boolean,
) {
    Canvas(Modifier.size(DotSize)) {
        if (hollow) {
            // A plain ring: at this size a dashed one breaks up into specks.
            val stroke = 1.5.dp.toPx()
            drawCircle(color = color, radius = (size.minDimension - stroke) / 2, style = Stroke(width = stroke))
        } else {
            drawCircle(color)
        }
    }
}

/** White card with a hairline border. [highlighted] marks the selected card in a list. */
@Composable
fun StructLensCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val border =
        if (highlighted) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(Dimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
        }
    Surface(
        modifier =
            modifier
                .clip(StructLensShapes.Card)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = StructLensShapes.Card,
        color = MaterialTheme.colorScheme.surface,
        border = border,
        content = content,
    )
}

/** Small monospaced caption for ids, sources and drawing labels. The caller passes the final casing. */
@Composable
fun MonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        textAlign = textAlign,
        modifier = modifier,
    )
}

/**
 * One choice out of a few, shown as joined segments. Generic so the same control serves
 * yes / no / not sure answers and any other short enum.
 */
@Composable
fun <T> SegmentedAnswer(
    options: List<T>,
    selected: T?,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // Grows when a label needs two lines at a large font size; every segment stays equally tall.
                .height(IntrinsicSize.Min)
                .defaultMinSize(minHeight = Dimens.SegmentedHeight)
                .clip(StructLensShapes.Control)
                .background(colors.surface)
                .border(Dimens.Hairline, StructLensTheme.palette.controlBorder, StructLensShapes.Control)
                .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            if (index > 0) {
                Box(Modifier.width(Dimens.Hairline).fillMaxHeight().background(colors.outlineVariant))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (isSelected) colors.secondary else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) }),
            ) {
                Text(
                    text = labelOf(option),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.onSecondary else colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Spacing.Xs, vertical = Spacing.Xs),
                )
            }
        }
    }
}

/** Pill for a multiple-choice question with longer labels. Use inside a `selectableGroup` flow row. */
@Composable
fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val border =
        if (selected) {
            BorderStroke(1.5.dp, colors.primary)
        } else {
            BorderStroke(Dimens.Hairline, StructLensTheme.palette.controlBorder)
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .defaultMinSize(minHeight = Dimens.TouchTarget)
                .clip(StructLensShapes.Pill)
                .background(if (selected) colors.primaryContainer else colors.surface)
                .border(border, StructLensShapes.Pill)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
        )
    }
}

/**
 * The single main action of a screen. Colors can be overridden for use on an ink surface. The label
 * may wrap to two lines, and the button grows with it, so long translations and large fonts fit.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .defaultMinSize(minHeight = Dimens.PrimaryButtonHeight)
                .clip(StructLensShapes.Card)
                .background(containerColor.copy(alpha = if (enabled) 1f else DISABLED_ALPHA))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.Xl, vertical = Spacing.Sm),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** An alternative action: outlined, never competing with the primary button. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = StructLensTheme.palette.controlBorder,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .defaultMinSize(minHeight = Dimens.SecondaryButtonHeight)
                .clip(StructLensShapes.Card)
                .border(Dimens.Hairline, borderColor, StructLensShapes.Card)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.Xl, vertical = Spacing.Sm),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = contentColor.copy(alpha = if (enabled) 1f else DISABLED_ALPHA),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * An action that must not compete with the main one on its screen: words in the accent colour, no
 * box around them, and still a full-size target for a finger.
 */
@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .heightIn(min = Dimens.TouchTarget)
                .clip(StructLensShapes.Control)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.Md),
    ) {
        Text(
            text = text,
            style = style,
            color = if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
}

/** Square 44 dp button holding a drawn icon, so no icon dependency is needed. */
@Composable
fun SquareIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawScope.(Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(Dimens.TouchTarget)
                .clip(StructLensShapes.Control)
                .background(colors.surface)
                .border(Dimens.Hairline, colors.outlineVariant, StructLensShapes.Control)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
    ) {
        val stroke = colors.onSurface
        Canvas(Modifier.size(20.dp)) { icon(stroke) }
    }
}

/** Back chevron in a 44 dp square. [contentDescription] says where it leads, for screen readers. */
@Composable
fun BackButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SquareIconButton(contentDescription, onClick, modifier) { color ->
        val width = 1.8.dp.toPx()
        val tip = Offset(size.width * 0.3f, size.height * 0.5f)
        drawLine(color, Offset(size.width * 0.6f, size.height * 0.2f), tip, width, StrokeCap.Round)
        drawLine(color, tip, Offset(size.width * 0.6f, size.height * 0.8f), width, StrokeCap.Round)
    }
}

/** Settings glyph: two sliders. */
@Composable
fun SettingsButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SquareIconButton(contentDescription, onClick, modifier) { color ->
        val width = 1.6.dp.toPx()
        val unit = size.width / 20f
        val knob = 2f * unit
        listOf(6f to 14f, 14f to 6f).forEach { (y, knobX) ->
            drawLine(color, Offset(3f * unit, y * unit), Offset((knobX - 2f) * unit, y * unit), width, StrokeCap.Round)
            drawLine(color, Offset((knobX + 2f) * unit, y * unit), Offset(17f * unit, y * unit), width, StrokeCap.Round)
            drawCircle(color, knob, Offset(knobX * unit, y * unit), style = Stroke(width))
        }
    }
}

/** Minus / value / plus control. A null [value] is shown with [unknownLabel]: unknown stays unknown. */
@Composable
fun NumberStepper(
    value: Int?,
    unknownLabel: String,
    decreaseDescription: String,
    increaseDescription: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
            modifier
                .fillMaxWidth()
                .height(Dimens.PrimaryButtonHeight)
                .background(colors.surface, StructLensShapes.Card)
                .border(Dimens.Hairline, colors.outlineVariant, StructLensShapes.Card)
                .padding(horizontal = Spacing.Xs),
    ) {
        StepperKey(symbol = "−", description = decreaseDescription, onClick = onDecrease)
        Text(
            text = value?.toString() ?: unknownLabel,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
        )
        StepperKey(symbol = "+", description = increaseDescription, onClick = onIncrease)
    }
}

@Composable
private fun StepperKey(
    symbol: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(Dimens.TouchTarget)
                .clip(StructLensShapes.Inset)
                .background(colors.surfaceVariant)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
    ) {
        Text(text = symbol, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
    }
}

/**
 * Fades the last stretch of a scrolling area into [page] while [moreBelow] says there is more to
 * scroll to. Under a bar that stays in place, a card cut by a hard edge reads as a broken layout;
 * one that fades reads as a list that goes on.
 */
fun Modifier.fadeWhereItGoesOn(
    page: Color,
    moreBelow: () -> Boolean,
): Modifier =
    drawWithContent {
        drawContent()
        if (moreBelow()) {
            val top = size.height - ScrollFade.toPx()
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, page), startY = top, endY = size.height),
                topLeft = Offset(0f, top),
                size = Size(size.width, size.height - top),
            )
        }
    }

private val ScrollFade = 40.dp
