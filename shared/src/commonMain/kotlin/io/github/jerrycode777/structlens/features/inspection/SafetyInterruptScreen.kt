package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.NumberBadge
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.lead
import io.github.jerrycode777.structlens.designsystem.StructLensType.sectionTitle
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.features.findings.dashedBorder
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.safety_body
import io.github.jerrycode777.structlens.resources.safety_open_report
import io.github.jerrycode777.structlens.resources.safety_overline
import io.github.jerrycode777.structlens.resources.safety_rule_source
import io.github.jerrycode777.structlens.resources.safety_see_recorded
import io.github.jerrycode777.structlens.resources.safety_step_contact
import io.github.jerrycode777.structlens.resources.safety_step_no_reentry
import io.github.jerrycode777.structlens.resources.safety_step_place
import io.github.jerrycode777.structlens.resources.safety_title
import io.github.jerrycode777.structlens.resources.safety_why_body
import io.github.jerrycode777.structlens.resources.safety_why_title
import org.jetbrains.compose.resources.stringResource

/**
 * Shown instead of the inspection when the rule engine reports possible immediate danger. It asks
 * for nothing: no photos, no answers. The guidance is the conservative one from the methodology
 * document, and [finding] (the engine's own finding) is quoted as the reason.
 *
 * @param showBack true where no navigation rail offers the way back.
 */
@Composable
fun SafetyInterruptScreen(
    finding: AssessmentFinding?,
    onSeeRecorded: () -> Unit,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    onOpenReport: (() -> Unit)? = null,
) {
    val tone = StructLensTheme.palette.attention
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().background(tone.container).verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(Spacing.Xl),
        ) {
            if (showBack) BackButton(contentDescription = stringResource(Res.string.back), onClick = onBack)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(12.dp).background(tone.accent, CircleShape))
                MonoLabel(stringResource(Res.string.safety_overline), color = tone.content)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(Res.string.safety_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.safety_body),
                    style = MaterialTheme.typography.lead,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, StructLensShapes.Card)
                        .border(1.5.dp, tone.accent, StructLensShapes.Card),
            ) {
                listOf(
                    Res.string.safety_step_place,
                    Res.string.safety_step_no_reentry,
                    Res.string.safety_step_contact,
                ).forEachIndexed { index, step ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(tone.container))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                        modifier = Modifier.padding(Spacing.Lg),
                    ) {
                        NumberBadge(index + 1, InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION, size = 28.dp)
                        Text(
                            text = stringResource(step),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .dashedBorder(StructLensTheme.palette.drawingUnknownLine)
                        .padding(horizontal = Spacing.Lg, vertical = 14.dp),
            ) {
                Text(
                    text = stringResource(Res.string.safety_why_title),
                    style = MaterialTheme.typography.sectionTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.safety_why_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (finding != null) {
                    val sources = finding.sources.filter { it != InformationSource.RULE_ENGINE }.map { it.label() }
                    MonoLabel(
                        text =
                            stringResource(
                                Res.string.safety_rule_source,
                                finding.ruleId,
                                sources.joinToString(", "),
                            ),
                        modifier = Modifier.padding(top = Spacing.Xxs),
                    )
                }
            }

            PrimaryButton(
                text = stringResource(Res.string.safety_see_recorded),
                onClick = onSeeRecorded,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
            // What to show a professional is in the report; the inspection is not the only way on.
            if (onOpenReport != null) {
                SecondaryButton(
                    text = stringResource(Res.string.safety_open_report),
                    onClick = onOpenReport,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Disclaimer()
        }
    }
}
