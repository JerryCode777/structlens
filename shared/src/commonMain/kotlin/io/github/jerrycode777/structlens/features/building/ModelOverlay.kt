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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.onAccent
import io.github.jerrycode777.structlens.features.building.scene3d.BuildingModelSpec
import io.github.jerrycode777.structlens.features.building.scene3d.ModelPins
import io.github.jerrycode777.structlens.features.building.scene3d.OutlineSource
import io.github.jerrycode777.structlens.features.building.scene3d.RoofKind
import io.github.jerrycode777.structlens.features.building.scene3d.slopedRoofNotDrawn
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.model3d_close
import io.github.jerrycode777.structlens.resources.model3d_demo
import io.github.jerrycode777.structlens.resources.model3d_exit_full_screen
import io.github.jerrycode777.structlens.resources.model3d_full_screen
import io.github.jerrycode777.structlens.resources.model3d_legend_carries
import io.github.jerrycode777.structlens.resources.model3d_legend_columns
import io.github.jerrycode777.structlens.resources.model3d_legend_declared
import io.github.jerrycode777.structlens.resources.model3d_legend_unknown
import io.github.jerrycode777.structlens.resources.model3d_look_into
import io.github.jerrycode777.structlens.resources.model3d_open_finding
import io.github.jerrycode777.structlens.resources.model3d_paint_door
import io.github.jerrycode777.structlens.resources.model3d_paint_frames
import io.github.jerrycode777.structlens.resources.model3d_paint_hint
import io.github.jerrycode777.structlens.resources.model3d_paint_original
import io.github.jerrycode777.structlens.resources.model3d_paint_roof
import io.github.jerrycode777.structlens.resources.model3d_paint_swatch
import io.github.jerrycode777.structlens.resources.model3d_paint_walls
import io.github.jerrycode777.structlens.resources.model3d_pin
import io.github.jerrycode777.structlens.resources.model3d_reset
import io.github.jerrycode777.structlens.resources.model3d_sloped_roof_not_drawn
import io.github.jerrycode777.structlens.resources.model3d_storey
import io.github.jerrycode777.structlens.resources.model3d_unknown_bearing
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

/** The views of the model, and the way back to the first one. */
@OptIn(ExperimentalLayoutApi::class)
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
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = modifier) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            ModelChip(stringResource(Res.string.model3d_view_exploded), {
                state.exploded = !state.exploded
            }, selected = state.exploded)
            ModelChip(
                stringResource(Res.string.model3d_view_cutaway),
                { state.cutAway = !state.cutAway },
                selected = state.cutAway,
            )
            ModelChip(
                stringResource(Res.string.model3d_view_structure),
                { state.structureOnly = !state.structureOnly },
                selected = state.structureOnly,
            )
            if (canPaint) {
                ModelChip(stringResource(Res.string.model3d_view_paint), {
                    state.painting = !state.painting
                }, selected = state.painting)
            }
            ModelChip(stringResource(Res.string.model3d_reset), onReset)
            if (onFullScreenChange != null) {
                ModelChip(
                    stringResource(
                        if (fullScreen) Res.string.model3d_exit_full_screen else Res.string.model3d_full_screen,
                    ),
                    { onFullScreenChange(!fullScreen) },
                )
            }
            if (isDemo) {
                // A demo case is made up, and says so wherever it is shown.
                Text(
                    text = stringResource(Res.string.model3d_demo),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .align(
                                Alignment.CenterVertically,
                            ).floating()
                            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
                )
            }
        }
        // Which storey to look into: only when there is more than one to choose from.
        if (state.cutAway && storeys > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(Res.string.model3d_look_into),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.floating().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                )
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
                Text(
                    text = stringResource(Res.string.model3d_without_place, pins.withoutPlace),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.floating().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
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
) {
    val unknowns =
        listOfNotNull(
            Res.string.model3d_unknown_shape.takeIf { spec.outlineSource == OutlineSource.PLACEHOLDER },
            Res.string.model3d_unknown_walls.takeIf {
                spec.outlineSource == OutlineSource.GRID_SKETCH ||
                    (spec.outlineKnown && !spec.wallsKnown)
            },
            Res.string.model3d_unknown_storeys.takeIf { !spec.storeysDeclared },
            Res.string.model3d_unknown_other_storeys.takeIf { spec.wallsKnown && spec.storeys > 1 },
            Res.string.model3d_unknown_roof.takeIf { spec.roof == RoofKind.UNDECLARED },
            Res.string.model3d_sloped_roof_not_drawn.takeIf { spec.slopedRoofNotDrawn },
            Res.string.model3d_unknown_material.takeIf { spec.material == ConstructionMaterial.UNKNOWN },
            Res.string.model3d_unknown_bearing.takeIf { structureOnly && spec.wallsKnown && !spec.wallBearing },
        ).distinct()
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
                    Res.string.model3d_legend_carries.takeIf { structureOnly && spec.wallBearing && spec.wallsKnown },
                )
            for (entry in carrying) {
                LegendEntry(stringResource(entry)) {
                    drawRoundRect(Color(scenery.structure), cornerRadius = CornerRadius(3.dp.toPx()))
                }
            }
        }
        if (showNotes) {
            for (unknown in unknowns) {
                Text(
                    text = "· " + stringResource(unknown),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(text = caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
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
private const val PANEL_ALPHA = 0.9f
