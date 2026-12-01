package io.github.jerrycode777.structlens.features.building

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.building_storeys_unknown
import io.github.jerrycode777.structlens.resources.count_findings
import io.github.jerrycode777.structlens.resources.count_storeys
import io.github.jerrycode777.structlens.resources.element_adjacent_building
import io.github.jerrycode777.structlens.resources.element_beam
import io.github.jerrycode777.structlens.resources.element_column
import io.github.jerrycode777.structlens.resources.element_expansion
import io.github.jerrycode777.structlens.resources.element_facade
import io.github.jerrycode777.structlens.resources.element_foundation
import io.github.jerrycode777.structlens.resources.element_joint
import io.github.jerrycode777.structlens.resources.element_wall
import io.github.jerrycode777.structlens.resources.finding_unclear_photo
import io.github.jerrycode777.structlens.resources.sketch_a11y_added
import io.github.jerrycode777.structlens.resources.sketch_a11y_features
import io.github.jerrycode777.structlens.resources.sketch_a11y_findings
import io.github.jerrycode777.structlens.resources.sketch_a11y_intro
import io.github.jerrycode777.structlens.resources.sketch_a11y_seen
import io.github.jerrycode777.structlens.resources.sketch_a11y_seen_none
import io.github.jerrycode777.structlens.resources.sketch_a11y_unseen
import io.github.jerrycode777.structlens.resources.sketch_feature_excavation
import io.github.jerrycode777.structlens.resources.sketch_feature_load
import io.github.jerrycode777.structlens.resources.sketch_feature_neighbour
import io.github.jerrycode777.structlens.resources.sketch_feature_open_ground
import io.github.jerrycode777.structlens.resources.sketch_feature_opening
import io.github.jerrycode777.structlens.resources.sketch_feature_slope
import io.github.jerrycode777.structlens.resources.sketch_legend_added
import io.github.jerrycode777.structlens.resources.sketch_legend_declared
import io.github.jerrycode777.structlens.resources.sketch_legend_seen
import io.github.jerrycode777.structlens.resources.sketch_legend_unknown
import io.github.jerrycode777.structlens.resources.sketch_pin
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What a screen reader says for a pin: its number, its priority, and whether it rests on an unclear photo. */
@Composable
internal fun pinLabel(pin: ScenePin): String {
    val label = stringResource(Res.string.sketch_pin, pin.number, pin.priority.label())
    return if (pin.restsOnLowQualityEvidence) "$label · ${stringResource(Res.string.finding_unclear_photo)}" else label
}

/**
 * The scene in words, for a screen reader: how many storeys, what was seen, what was not, what was
 * declared, and how many findings are marked.
 */
@Composable
internal fun sceneDescription(scene: BuildingScene): String {
    val storeys =
        scene.storeys?.let { pluralStringResource(Res.plurals.count_storeys, it, it) }
            ?: stringResource(Res.string.building_storeys_unknown)
    val seen = scene.seenParts.map { it.name() }
    val unseen = scene.unseenParts.map { it.name() }
    val features = SceneFeature.entries.filter { it in scene.features }.map { it.name() }
    val findings = pluralStringResource(Res.plurals.count_findings, scene.pins.size, scene.pins.size)
    return listOfNotNull(
        stringResource(Res.string.sketch_a11y_intro, storeys),
        stringResource(Res.string.sketch_a11y_added).takeIf { scene.topStoreyAdded },
        if (seen.isEmpty()) {
            stringResource(Res.string.sketch_a11y_seen_none)
        } else {
            stringResource(Res.string.sketch_a11y_seen, seen.joinToString())
        },
        stringResource(Res.string.sketch_a11y_unseen, unseen.joinToString()).takeIf { unseen.isNotEmpty() },
        stringResource(Res.string.sketch_a11y_features, features.joinToString()).takeIf { features.isNotEmpty() },
        stringResource(Res.string.sketch_a11y_findings, findings),
    ).joinToString(" ")
}

@Composable
private fun BuildingPart.name(): String =
    stringResource(
        when (this) {
            BuildingPart.FACADE -> Res.string.element_facade
            BuildingPart.COLUMNS -> Res.string.element_column
            BuildingPart.BEAMS -> Res.string.element_beam
            BuildingPart.WALLS -> Res.string.element_wall
            BuildingPart.JOINTS -> Res.string.element_joint
            BuildingPart.EXPANSION -> Res.string.element_expansion
            BuildingPart.NEIGHBOUR -> Res.string.element_adjacent_building
            BuildingPart.FOUNDATION -> Res.string.element_foundation
        },
    ).lowercase()

@Composable
private fun SceneFeature.name(): String =
    stringResource(
        when (this) {
            SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED -> Res.string.sketch_feature_opening
            SceneFeature.SLOPE_OR_FILL -> Res.string.sketch_feature_slope
            SceneFeature.EXCAVATION_BESIDE -> Res.string.sketch_feature_excavation
            SceneFeature.ADDED_LOAD_ON_TOP -> Res.string.sketch_feature_load
            SceneFeature.NEIGHBOUR_CLOSE_BY -> Res.string.sketch_feature_neighbour
            SceneFeature.OPEN_GROUND_FLOOR -> Res.string.sketch_feature_open_ground
        },
    )

/** How a line of the sketch is drawn, shown next to what it means. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SketchLegend(modifier: Modifier = Modifier) {
    val palette = StructLensTheme.palette
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = modifier,
    ) {
        LegendEntry(stringResource(Res.string.sketch_legend_seen), palette.drawingLine, dash = null)
        LegendEntry(stringResource(Res.string.sketch_legend_declared), palette.drawingLine, dash = DOTS)
        LegendEntry(stringResource(Res.string.sketch_legend_unknown), palette.drawingUnknownLine, dash = DASHES)
        LegendEntry(stringResource(Res.string.sketch_legend_added), palette.caution.accent, dash = DASHES)
    }
}

/** On and off lengths in dp: round dots, and dashes. */
private val DOTS = floatArrayOf(0.1f, 5f)
private val DASHES = floatArrayOf(6f, 4f)

@Composable
private fun LegendEntry(
    label: String,
    color: Color,
    dash: FloatArray?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Canvas(Modifier.size(width = 26.dp, height = 10.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                cap = if (dash === DOTS) StrokeCap.Round else StrokeCap.Butt,
                pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it[0].dp.toPx(), it[1].dp.toPx())) },
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
