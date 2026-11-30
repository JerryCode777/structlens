package io.github.jerrycode777.structlens.features.building

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.designsystem.LegendLine
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.building_description
import io.github.jerrycode777.structlens.resources.building_note
import io.github.jerrycode777.structlens.resources.building_overview
import io.github.jerrycode777.structlens.resources.building_storeys_unknown
import io.github.jerrycode777.structlens.resources.count_findings
import io.github.jerrycode777.structlens.resources.count_storeys
import io.github.jerrycode777.structlens.resources.legend_added
import io.github.jerrycode777.structlens.resources.legend_declared
import io.github.jerrycode777.structlens.resources.legend_unknown
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The building sketch with its caption, legend and the note that it is not a survey. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildingOverview(
    profile: BuildingProfile,
    findings: List<AssessmentFinding>,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    onFindingClick: ((String) -> Unit)? = null,
) {
    val palette = StructLensTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = modifier) {
        MonoLabel(stringResource(Res.string.building_overview))
        IsoBuilding(
            profile = profile,
            findings = findings,
            contentDescription = buildingDescription(profile, findings),
            selectedFindingId = selectedFindingId,
            onFindingClick = onFindingClick,
            modifier =
                Modifier
                    .widthIn(
                        max = 420.dp,
                    ).align(Alignment.CenterHorizontally)
                    .padding(horizontal = Spacing.Sm),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            LegendEntry(stringResource(Res.string.legend_declared), palette.drawingLine, dashed = false)
            LegendEntry(stringResource(Res.string.legend_added), palette.caution.accent, dashed = true)
            LegendEntry(stringResource(Res.string.legend_unknown), palette.drawingUnknownLine, dashed = true)
        }
        Text(
            text = stringResource(Res.string.building_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendEntry(
    label: String,
    color: Color,
    dashed: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        LegendLine(color = color, dashed = dashed)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What a screen reader says for the sketch: how tall the building is and how many findings are marked. */
@Composable
fun buildingDescription(
    profile: BuildingProfile,
    findings: List<AssessmentFinding>,
): String {
    val storeys =
        profile.storeys?.let { pluralStringResource(Res.plurals.count_storeys, it, it) }
            ?: stringResource(Res.string.building_storeys_unknown)
    val marked = pluralStringResource(Res.plurals.count_findings, findings.size, findings.size)
    return stringResource(Res.string.building_description, storeys, marked)
}
