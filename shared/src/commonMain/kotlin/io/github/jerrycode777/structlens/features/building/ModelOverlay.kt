package io.github.jerrycode777.structlens.features.building

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.structuralSystemWord
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.onAccent
import io.github.jerrycode777.structlens.features.building.scene3d.BuildingModelSpec
import io.github.jerrycode777.structlens.features.building.scene3d.ModelPins
import io.github.jerrycode777.structlens.features.building.scene3d.OutlineSource
import io.github.jerrycode777.structlens.features.building.scene3d.RoofKind
import io.github.jerrycode777.structlens.features.building.scene3d.slopedRoofNotDrawn
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.model3d_close
import io.github.jerrycode777.structlens.resources.model3d_demo
import io.github.jerrycode777.structlens.resources.model3d_exit_full_screen
import io.github.jerrycode777.structlens.resources.model3d_full_screen
import io.github.jerrycode777.structlens.resources.model3d_legend_beams
import io.github.jerrycode777.structlens.resources.model3d_legend_carries
import io.github.jerrycode777.structlens.resources.model3d_legend_columns
import io.github.jerrycode777.structlens.resources.model3d_legend_declared
import io.github.jerrycode777.structlens.resources.model3d_legend_hide
import io.github.jerrycode777.structlens.resources.model3d_legend_show
import io.github.jerrycode777.structlens.resources.model3d_legend_unknown
import io.github.jerrycode777.structlens.resources.model3d_look_into
import io.github.jerrycode777.structlens.resources.model3d_member_beams
import io.github.jerrycode777.structlens.resources.model3d_member_columns
import io.github.jerrycode777.structlens.resources.model3d_member_walls
import io.github.jerrycode777.structlens.resources.model3d_open_finding
import io.github.jerrycode777.structlens.resources.model3d_other_storeys_repeat
import io.github.jerrycode777.structlens.resources.model3d_paint_door
import io.github.jerrycode777.structlens.resources.model3d_paint_frames
import io.github.jerrycode777.structlens.resources.model3d_paint_hint
import io.github.jerrycode777.structlens.resources.model3d_paint_original
import io.github.jerrycode777.structlens.resources.model3d_paint_roof
import io.github.jerrycode777.structlens.resources.model3d_paint_swatch
import io.github.jerrycode777.structlens.resources.model3d_paint_walls
import io.github.jerrycode777.structlens.resources.model3d_pin
import io.github.jerrycode777.structlens.resources.model3d_reset
import io.github.jerrycode777.structlens.resources.model3d_see_findings
import io.github.jerrycode777.structlens.resources.model3d_short_full_screen
import io.github.jerrycode777.structlens.resources.model3d_short_reset
import io.github.jerrycode777.structlens.resources.model3d_sizes_declared
import io.github.jerrycode777.structlens.resources.model3d_sizes_schematic
import io.github.jerrycode777.structlens.resources.model3d_sloped_roof_not_drawn
import io.github.jerrycode777.structlens.resources.model3d_storey
import io.github.jerrycode777.structlens.resources.model3d_structure_declared
import io.github.jerrycode777.structlens.resources.model3d_structure_unknown
import io.github.jerrycode777.structlens.resources.model3d_unknown_bearing
import io.github.jerrycode777.structlens.resources.model3d_unknown_foundation
import io.github.jerrycode777.structlens.resources.model3d_unknown_material
import io.github.jerrycode777.structlens.resources.model3d_unknown_other_storeys
import io.github.jerrycode777.structlens.resources.model3d_unknown_roof
import io.github.jerrycode777.structlens.resources.model3d_unknown_shape
import io.github.jerrycode777.structlens.resources.model3d_unknown_storeys
import io.github.jerrycode777.structlens.resources.model3d_unknown_walls
import io.github.jerrycode777.structlens.resources.model3d_view_cutaway
import io.github.jerrycode777.structlens.resources.model3d_view_exploded
import io.github.jerrycode777.structlens.resources.model3d_view_paint
import io.github.jerrycode777.structlens.resources.model3d_view_structure
import io.github.jerrycode777.structlens.resources.model3d_without_place
import org.jetbrains.compose.resources.stringResource

/*
 * What lies over the 3D model: the buttons that change the view, the colours to paint with, the
 * findings that have a place on it, and the legend that says what is known and what is not.
 */

/** A panel that floats over the model: the page's surface, a little see-through, so the model stays the picture. */
@Composable
private fun Modifier.floating(): Modifier =
    this
        .clip(StructLensShapes.Control)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = PANEL_ALPHA))
        .border(1.dp, StructLensTheme.palette.divider, StructLensShapes.Control)

/** A small pill over the model. [selected] is null for a button that is not a switch. */
@Composable
private fun ModelChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    choice: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val on = selected == true
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .defaultMinSize(minWidth = CHIP_HEIGHT, minHeight = CHIP_HEIGHT)
                .clip(StructLensShapes.Pill)
                .background(if (on) colors.primary else colors.surface.copy(alpha = PANEL_ALPHA))
                .border(1.dp, if (on) colors.primary else StructLensTheme.palette.controlBorder, StructLensShapes.Pill)
                .then(
                    when {
                        selected == null -> Modifier.clickable(role = Role.Button, onClick = onClick)
                        choice -> Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                        else -> Modifier.toggleable(value = selected, role = Role.Switch, onValueChange = { onClick() })
                    },
                ).padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (on) colors.onPrimary else colors.onSurface,
            maxLines = 1,
        )
    }
}

/** What one button of the view bar shows. */
private enum class ViewIcon { EXPLODED, CUT_AWAY, STRUCTURE, PAINT, RESET, FULL_SCREEN, CLOSE_FULL_SCREEN }

/**
 * One button of the view bar: a small picture with its name under it, like a tool of the
 * whiteboard. [selected] is null for a button that is not a switch.
 */
@Composable
private fun ViewButton(
    icon: ViewIcon,
    label: String,
    onClick: () -> Unit,
    selected: Boolean? = null,
    description: String = label,
) {
    val colors = MaterialTheme.colorScheme
    val on = selected == true
    val ink = if (on) colors.onPrimaryContainer else colors.onSurface
    val roomy = LocalRoomyModel.current
    val side = if (roomy) ROOMY_VIEW_BUTTON else VIEW_BUTTON
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier =
            Modifier
                .defaultMinSize(minWidth = side, minHeight = side)
                .clip(StructLensShapes.Control)
                .background(if (on) colors.primaryContainer else Color.Transparent)
                .then(
                    if (selected == null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier.toggleable(value = selected, role = Role.Switch, onValueChange = { onClick() })
                    },
                ).semantics { if (description != label) contentDescription = description }
                // On a phone six buttons have to fit the width: they stand closer together there.
                .padding(horizontal = if (roomy) Spacing.Sm else Spacing.Xs, vertical = Spacing.Xxs),
    ) {
        Canvas(Modifier.size(if (roomy) 28.dp else 20.dp)) { drawViewIcon(icon, ink) }
        Text(
            text = label,
            style = if (roomy) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
            color = ink,
            maxLines = 1,
        )
    }
}

/**
 * The views of the model and the way back to the first one, as one row that slides sideways when
 * the screen is narrower than it. The storeys to look into follow the cut-away button they belong to.
 */
@Composable
internal fun ModelViewBar(
    state: ModelViewState,
    storeys: Int,
    lookInto: Int,
    canPaint: Boolean,
    fullScreen: Boolean,
    onFullScreenChange: ((Boolean) -> Unit)?,
    onReset: () -> Unit,
    isDemo: Boolean,
    modifier: Modifier = Modifier,
    roomy: Boolean = false,
) {
    CompositionLocalProvider(LocalRoomyModel provides roomy) {
        ViewBarRow(state, storeys, lookInto, canPaint, fullScreen, onFullScreenChange, onReset, isDemo, modifier)
    }
}

/** True where the model is on a tablet: its buttons are then larger. */
private val LocalRoomyModel = compositionLocalOf { false }

@Composable
private fun ViewBarRow(
    state: ModelViewState,
    storeys: Int,
    lookInto: Int,
    canPaint: Boolean,
    fullScreen: Boolean,
    onFullScreenChange: ((Boolean) -> Unit)?,
    onReset: () -> Unit,
    isDemo: Boolean,
    modifier: Modifier,
) {
    val scroll = rememberScrollState()
    val page = MaterialTheme.colorScheme.surface
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                // Where the row is wider than the screen its end fades out, which says there is more to slide to.
                .drawWithCache {
                    val fade =
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, page),
                            size.width - FADE.toPx(),
                            size.width,
                        )
                    onDrawWithContent {
                        drawContent()
                        if (scroll.canScrollForward) drawRect(fade)
                    }
                }.horizontalScroll(scroll),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.floating().padding(Spacing.Xxs),
        ) {
            ViewButton(
                ViewIcon.EXPLODED,
                stringResource(Res.string.model3d_view_exploded),
                { state.exploded = !state.exploded },
                selected = state.exploded,
            )
            ViewButton(
                ViewIcon.CUT_AWAY,
                stringResource(Res.string.model3d_view_cutaway),
                { state.cutAway = !state.cutAway },
                selected = state.cutAway,
            )
            // Which storey to look into: only when there is more than one to choose from.
            if (state.cutAway && storeys > 1) {
                val lookIntoWords = stringResource(Res.string.model3d_look_into)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                    modifier =
                        Modifier
                            .padding(
                                horizontal = Spacing.Xxs,
                            ).semantics { contentDescription = lookIntoWords },
                ) {
                    for (storey in 0 until storeys) {
                        val name = stringResource(Res.string.model3d_storey, storey + 1)
                        ModelChip(
                            label = (storey + 1).toString(),
                            onClick = { state.lookInto = storey },
                            selected = storey == lookInto,
                            choice = true,
                            modifier = Modifier.semantics { contentDescription = name },
                        )
                    }
                }
            }
            ViewButton(
                ViewIcon.STRUCTURE,
                stringResource(Res.string.model3d_view_structure),
                { state.structureOnly = !state.structureOnly },
                selected = state.structureOnly,
            )
            if (canPaint) {
                ViewButton(
                    ViewIcon.PAINT,
                    stringResource(Res.string.model3d_view_paint),
                    { state.painting = !state.painting },
                    selected = state.painting,
                )
            }
            ViewButton(
                ViewIcon.RESET,
                stringResource(Res.string.model3d_short_reset),
                onReset,
                description = stringResource(Res.string.model3d_reset),
            )
            if (onFullScreenChange != null) {
                ViewButton(
                    if (fullScreen) ViewIcon.CLOSE_FULL_SCREEN else ViewIcon.FULL_SCREEN,
                    stringResource(if (fullScreen) Res.string.model3d_close else Res.string.model3d_short_full_screen),
                    { onFullScreenChange(!fullScreen) },
                    description =
                        stringResource(
                            if (fullScreen) Res.string.model3d_exit_full_screen else Res.string.model3d_full_screen,
                        ),
                )
            }
        }
        if (isDemo) {
            // A demo case is made up, and says so wherever it is shown.
            Text(
                text = stringResource(Res.string.model3d_demo),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.floating().padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawViewIcon(
    icon: ViewIcon,
    color: Color,
) {
    val w = size.width
    val h = size.height
    val line = 1.6.dp.toPx()
    val stroke = Stroke(line)

    fun segment(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
    ) = drawLine(color, Offset(w * x1, h * y1), Offset(w * x2, h * y2), line, StrokeCap.Round)
    when (icon) {
        // Two slabs lifted apart.
        ViewIcon.EXPLODED -> {
            drawRect(color, Offset(w * 0.15f, h * 0.12f), Size(w * 0.7f, h * 0.22f), style = stroke)
            drawRect(color, Offset(w * 0.15f, h * 0.62f), Size(w * 0.7f, h * 0.26f), style = stroke)
            segment(0.5f, 0.4f, 0.5f, 0.56f)
        }

        // A box with its top cut off at a slant.
        ViewIcon.CUT_AWAY -> {
            segment(0.15f, 0.85f, 0.85f, 0.85f)
            segment(0.15f, 0.85f, 0.15f, 0.5f)
            segment(0.85f, 0.85f, 0.85f, 0.25f)
            segment(0.15f, 0.5f, 0.85f, 0.25f)
        }

        // Columns under a beam.
        ViewIcon.STRUCTURE -> {
            segment(0.12f, 0.2f, 0.88f, 0.2f)
            segment(0.22f, 0.2f, 0.22f, 0.88f)
            segment(0.5f, 0.2f, 0.5f, 0.88f)
            segment(0.78f, 0.2f, 0.78f, 0.88f)
        }

        // A roller with its handle.
        ViewIcon.PAINT -> {
            drawRoundRect(
                color,
                Offset(w * 0.12f, h * 0.12f),
                Size(w * 0.66f, h * 0.3f),
                CornerRadius(h * 0.06f),
                style = stroke,
            )
            segment(0.78f, 0.27f, 0.9f, 0.27f)
            segment(0.9f, 0.27f, 0.9f, 0.56f)
            segment(0.9f, 0.56f, 0.46f, 0.56f)
            segment(0.46f, 0.56f, 0.46f, 0.9f)
        }

        // Most of a circle, with an arrow head where it ends.
        ViewIcon.RESET -> {
            drawArc(color, -60f, 300f, false, Offset(w * 0.15f, h * 0.15f), Size(w * 0.7f, h * 0.7f), style = stroke)
            segment(0.68f, 0.1f, 0.7f, 0.3f)
            segment(0.7f, 0.3f, 0.9f, 0.26f)
        }

        // Four corners pointing out, or pointing in.
        ViewIcon.FULL_SCREEN, ViewIcon.CLOSE_FULL_SCREEN -> {
            val near = if (icon == ViewIcon.FULL_SCREEN) 0.12f else 0.38f
            val arm = if (icon == ViewIcon.FULL_SCREEN) 0.26f else -0.26f
            for ((sx, sy) in listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
                val x = if (sx > 0) near else 1f - near
                val y = if (sy > 0) near else 1f - near
                segment(x, y, x + arm * sx, y)
                segment(x, y, x, y + arm * sy)
            }
        }
    }
}

/** The colours offered for one part of the building. Quiet, and without green, which this app never uses. */
internal fun swatchesFor(part: ModelPart): List<Int> =
    when (part) {
        ModelPart.WALLS -> listOf(0xFFFFFF, 0xF2EBDD, 0xE6D3B3, 0xE9C46A, 0xD9A679, 0xC8704F, 0xB9C4C9, 0x8FA9BF)
        ModelPart.ROOF -> listOf(0xB4583F, 0x8C3F2E, 0xC9A26B, 0x9AA3AD, 0x6B7280, 0x3F4754)
        ModelPart.DOORS -> listOf(0x7E5538, 0x5B3A29, 0xE8E2D6, 0x2F4B6E, 0x8C2F2F, 0x3B3B3B)
        ModelPart.WINDOW_FRAMES -> listOf(0xFFFFFF, 0x9AA3AD, 0x7E5538, 0x2F4B6E, 0x3B3B3B)
    }

/** The row of colours for the part that was tapped, or a hint to tap one. */
@Composable
internal fun ModelPaintBar(
    part: ModelPart?,
    onPick: (ModelPart, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = modifier.floating().padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
    ) {
        if (part == null) {
            Text(stringResource(Res.string.model3d_paint_hint), style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        Text(
            text =
                stringResource(
                    when (part) {
                        ModelPart.WALLS -> Res.string.model3d_paint_walls
                        ModelPart.ROOF -> Res.string.model3d_paint_roof
                        ModelPart.DOORS -> Res.string.model3d_paint_door
                        ModelPart.WINDOW_FRAMES -> Res.string.model3d_paint_frames
                    },
                ),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            ModelChip(stringResource(Res.string.model3d_paint_original), { onPick(part, null) })
            swatchesFor(part).forEachIndexed { index, rgb ->
                val name = stringResource(Res.string.model3d_paint_swatch, index + 1)
                Box(
                    Modifier
                        .size(CHIP_HEIGHT)
                        .clip(CircleShape)
                        .background(Color(withAlpha(rgb, 1f)))
                        .border(1.5.dp, StructLensTheme.palette.controlBorder, CircleShape)
                        .clickable(role = Role.Button) { onPick(part, rgb) }
                        .semantics { contentDescription = name },
                )
            }
        }
    }
}

/**
 * The findings that have a place on the model, as numbered buttons, with the title of the selected
 * one and the way to it. A line says how many findings have no place, so nobody takes the pins for
 * the whole list.
 */
@Composable
internal fun ModelFindingsBar(
    pins: ModelPins,
    selectedFindingId: String?,
    onSelect: (String) -> Unit,
    onOpen: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    onOpenAll: (() -> Unit)? = null,
) {
    val placed = pins.pins.distinctBy { it.findingId }
    if (placed.isEmpty() && pins.withoutPlace == 0) return
    val palette = StructLensTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = modifier) {
        val selected = placed.firstOrNull { it.findingId == selectedFindingId }
        if (selected != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .widthIn(
                            max = 520.dp,
                        ).floating()
                        .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
            ) {
                Text(
                    text = selected.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onOpen !=
                    null
                ) {
                    ModelChip(stringResource(Res.string.model3d_open_finding), { onOpen(selected.findingId) })
                }
                ModelChip(stringResource(Res.string.model3d_close), { onSelect(selected.findingId) })
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            for (pin in placed) {
                val tone = palette.toneOf(pin.priority)
                val name = stringResource(Res.string.model3d_pin, pin.number, pin.title)
                val on = pin.findingId == selectedFindingId
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(CHIP_HEIGHT)
                            .clip(CircleShape)
                            .background(tone.accent)
                            .border(if (on) 3.dp else 1.5.dp, tone.onAccent, CircleShape)
                            .selectable(selected = on, role = Role.Button) { onSelect(pin.findingId) }
                            .semantics { contentDescription = name },
                ) {
                    Text(
                        text = pin.number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tone.onAccent,
                    )
                }
            }
            if (pins.withoutPlace > 0) {
                // The pins are not the whole list: the line says so, and leads to the list where it can.
                val seeAll = stringResource(Res.string.model3d_see_findings)
                Text(
                    text = stringResource(Res.string.model3d_without_place, pins.withoutPlace),
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (onOpenAll !=
                            null
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    modifier =
                        Modifier
                            .floating()
                            .then(
                                if (onOpenAll != null) {
                                    Modifier.clickable(role = Role.Button, onClickLabel = seeAll, onClick = onOpenAll)
                                } else {
                                    Modifier
                                },
                            ).padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                )
            }
        }
    }
}

/**
 * What the model's two ways of drawing mean, what is not known about this building, and the
 * sentence that says what the model is and is not. Always shown with the model.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelLegend(
    spec: BuildingModelSpec,
    structureOnly: Boolean,
    showNotes: Boolean,
    scenery: ModelScenery,
    caption: String,
    wallRgb: Int,
    modifier: Modifier = Modifier,
    onHide: (() -> Unit)? = null,
) {
    val unknowns =
        listOfNotNull(
            Res.string.model3d_unknown_shape.takeIf { spec.outlineSource == OutlineSource.PLACEHOLDER },
            Res.string.model3d_unknown_walls.takeIf {
                spec.outlineSource == OutlineSource.GRID_SKETCH ||
                    (spec.outlineKnown && !spec.wallsKnown)
            },
            Res.string.model3d_unknown_storeys.takeIf { !spec.storeysDeclared },
            // Either the owner said the other storeys have the same walls, or their walls are not known.
            when {
                !spec.wallsKnown || spec.storeys <= 1 -> null
                spec.otherStoreysRepeat -> Res.string.model3d_other_storeys_repeat
                else -> Res.string.model3d_unknown_other_storeys
            },
            Res.string.model3d_unknown_roof.takeIf { spec.roof == RoofKind.UNDECLARED },
            // Only for a building that was drawn: a placeholder has no band to explain.
            Res.string.model3d_unknown_foundation.takeIf { !spec.foundationKnown && spec.outlineKnown },
            Res.string.model3d_sloped_roof_not_drawn.takeIf { spec.slopedRoofNotDrawn },
            Res.string.model3d_unknown_material.takeIf { spec.material == ConstructionMaterial.UNKNOWN },
            Res.string.model3d_unknown_bearing.takeIf { structureOnly && spec.wallsKnown && !spec.wallBearing },
        ).distinct()
    val structure = structureNotes(spec)
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.widthIn(max = 400.dp).floating().padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        ) {
            if (spec.outlineKnown) {
                LegendEntry(stringResource(Res.string.model3d_legend_declared)) {
                    drawRoundRect(
                        Color(withAlpha(wallRgb, 1f)),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                    drawRoundRect(
                        Color(scenery.marker).copy(alpha = 0.55f),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                        style = Stroke(1.dp.toPx()),
                    )
                }
            }
            LegendEntry(stringResource(Res.string.model3d_legend_unknown)) {
                drawRoundRect(Color(scenery.ghostFill).copy(alpha = 0.22f), cornerRadius = CornerRadius(3.dp.toPx()))
                drawRoundRect(
                    Color(scenery.ghostEdge),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style =
                        Stroke(
                            1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                        ),
                )
            }
            val carrying =
                listOfNotNull(
                    Res.string.model3d_legend_columns.takeIf { structureOnly && spec.columns.isNotEmpty() },
                    Res.string.model3d_legend_beams.takeIf { structureOnly && spec.beams.isNotEmpty() },
                    Res.string.model3d_legend_carries.takeIf { structureOnly && spec.wallBearing && spec.wallsKnown },
                )
            for (entry in carrying) {
                LegendEntry(stringResource(entry)) {
                    drawRoundRect(Color(scenery.structure), cornerRadius = CornerRadius(3.dp.toPx()))
                }
            }
        }
        if (showNotes) {
            for (note in structure + unknowns.map { stringResource(it) }) {
                Text(
                    text = "· $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(text = caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        if (onHide != null) {
            ModelChip(stringResource(Res.string.model3d_legend_hide), onHide, Modifier.align(Alignment.End))
        }
    }
}

/**
 * What the model says about the structure of a building that was drawn: what holds it up in the
 * owner's words, and which of its columns, beams and walls are as thick as the owner declared and
 * which are only a schematic thickness. It tells where a size comes from and nothing about whether
 * a size is enough.
 */
@Composable
private fun structureNotes(spec: BuildingModelSpec): List<String> {
    if (!spec.outlineKnown) return emptyList()
    val language = LocalAppLanguage.current.content
    val drawn =
        listOfNotNull(
            (Res.string.model3d_member_columns to spec.sizes.columnDeclared).takeIf { spec.columns.isNotEmpty() },
            (Res.string.model3d_member_beams to spec.sizes.beamDeclared).takeIf { spec.beams.isNotEmpty() },
            (Res.string.model3d_member_walls to spec.sizes.wallDeclared).takeIf { spec.wallsKnown },
        )
    val declared = drawn.filter { it.second }.map { stringResource(it.first) }
    val schematic = drawn.filterNot { it.second }.map { stringResource(it.first) }
    return listOfNotNull(
        if (spec.structuralSystem == StructuralSystem.UNKNOWN) {
            stringResource(Res.string.model3d_structure_unknown)
        } else {
            stringResource(
                Res.string.model3d_structure_declared,
                structuralSystemWord(spec.structuralSystem.name, language),
            )
        },
        declared.takeIf { it.isNotEmpty() }?.let {
            stringResource(Res.string.model3d_sizes_declared, it.joinToString(", "))
        },
        schematic.takeIf { it.isNotEmpty() }?.let {
            stringResource(Res.string.model3d_sizes_schematic, it.joinToString(", "))
        },
    )
}

/**
 * The legend folded away: the one line that says what the model is and is not, which is always on
 * screen, and, where the legend can be opened, the button that opens it.
 */
@Composable
internal fun ModelShortCaption(
    line: String,
    onShowLegend: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        if (onShowLegend != null) ModelChip(stringResource(Res.string.model3d_legend_show), onShowLegend)
        Text(
            text = line,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.floating().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
        )
    }
}

@Composable
private fun LegendEntry(
    label: String,
    swatch: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 22.dp, height = 14.dp)) { swatch() }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private val CHIP_HEIGHT = 36.dp
private val VIEW_BUTTON = 48.dp
private val FADE = 28.dp
private val ROOMY_VIEW_BUTTON = 72.dp
private const val PANEL_ALPHA = 0.9f
