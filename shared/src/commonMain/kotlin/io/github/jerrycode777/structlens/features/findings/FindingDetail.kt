package io.github.jerrycode777.structlens.features.findings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PriorityChip
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.sectionTitle
import io.github.jerrycode777.structlens.features.inspection.NeedsKeyNote
import io.github.jerrycode777.structlens.features.inspection.ReadAloudButton
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.ask_about_finding
import io.github.jerrycode777.structlens.resources.count_observations
import io.github.jerrycode777.structlens.resources.finding_code
import io.github.jerrycode777.structlens.resources.finding_explanations
import io.github.jerrycode777.structlens.resources.finding_limits
import io.github.jerrycode777.structlens.resources.finding_next
import io.github.jerrycode777.structlens.resources.finding_references
import io.github.jerrycode777.structlens.resources.finding_unknown
import io.github.jerrycode777.structlens.resources.finding_why
import io.github.jerrycode777.structlens.resources.source_rule_engine
import io.github.jerrycode777.structlens.resources.trace_note
import io.github.jerrycode777.structlens.resources.trace_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Dashed outline used for everything that is unknown or a stated limit. */
internal fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Float = 14f,
): Modifier =
    drawBehind {
        val stroke = 1.dp.toPx()
        val dash = 4.dp.toPx()
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(cornerRadius.dp.toPx()),
            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
        )
    }

/** Whether the assistant can be asked about a finding, and what to show when it cannot. */
internal sealed interface AskAboutFinding {
    /** There is nothing to ask here, as in the read-only demo case: no button. */
    data object Hidden : AskAboutFinding

    /** A key is saved: the button opens the conversation about the finding. */
    class Available(
        val onAsk: (AssessmentFinding) -> Unit,
    ) : AskAboutFinding

    /** No key is saved: the button is shown switched off, with the reason and the way to Settings if there is one. */
    class NeedsKey(
        val onOpenSettings: (() -> Unit)?,
    ) : AskAboutFinding
}

/** Chip, code and title of a finding. [number] is its position in the engine's ordered list. */
@Composable
internal fun FindingTitleBlock(
    finding: AssessmentFinding,
    number: Int,
    large: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            PriorityChip(finding.priority, finding.priority.label())
            MonoLabel(stringResource(Res.string.finding_code, ordinalCode(number)))
        }
        Text(
            text = finding.title,
            style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        // Shown with the title wherever the finding is open, not only on its collapsed row.
        if (finding.restsOnLowQualityEvidence) UnclearPhotoMarker()
        Text(
            text = finding.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Everything the rule engine recorded for one finding, ending with the trace that shows which
 * inputs led to it. [sideBySide] puts explanations and unknowns in two columns on wide windows.
 * [ask] says whether the assistant can be asked about this finding and, when it cannot for lack of
 * a key, shows the button switched off with the reason instead of hiding it.
 */
@Composable
internal fun FindingDetail(
    finding: AssessmentFinding,
    number: Int,
    sideBySide: Boolean,
    modifier: Modifier = Modifier,
    ask: AskAboutFinding = AskAboutFinding.Hidden,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xl), modifier = modifier) {
        TextSection(stringResource(Res.string.finding_why), listOf(finding.technicalBasis))

        if (sideBySide && finding.hypotheses.isNotEmpty() && finding.missingInformation.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
                modifier = Modifier.height(IntrinsicSize.Min),
            ) {
                ExplanationsPanel(finding.hypotheses, Modifier.weight(1f).fillMaxHeight())
                UnknownPanel(finding.missingInformation, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            if (finding.hypotheses.isNotEmpty()) ExplanationsPanel(finding.hypotheses, Modifier.fillMaxWidth())
            if (finding.missingInformation.isNotEmpty()) {
                UnknownPanel(
                    finding.missingInformation,
                    Modifier.fillMaxWidth(),
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer, StructLensShapes.Card)
                    .padding(Spacing.Lg),
        ) {
            Text(
                text = stringResource(Res.string.finding_next),
                style = MaterialTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = finding.recommendedVerification,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        TextSection(stringResource(Res.string.finding_limits), finding.limitations)
        TextSection(
            stringResource(Res.string.finding_references),
            finding.references.map { reference -> "${reference.title} · ${reference.publisher}" },
        )
        FindingTrace(finding, number)
        // The finding in the engine's own words, read aloud where the device can speak.
        ReadAloudButton("${finding.title}. ${finding.description} ${finding.recommendedVerification}")
        when (ask) {
            AskAboutFinding.Hidden -> {
                Unit
            }

            is AskAboutFinding.Available -> {
                SecondaryButton(
                    text = stringResource(Res.string.ask_about_finding),
                    onClick = { ask.onAsk(finding) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            is AskAboutFinding.NeedsKey -> {
                SecondaryButton(
                    text = stringResource(Res.string.ask_about_finding),
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                NeedsKeyNote(ask.onOpenSettings)
            }
        }
    }
}

@Composable
private fun TextSection(
    title: String,
    lines: List<String>,
) {
    if (lines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text(text = title, style = MaterialTheme.typography.sectionTitle, color = MaterialTheme.colorScheme.onSurface)
        lines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExplanationsPanel(
    hypotheses: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .background(MaterialTheme.colorScheme.surface, StructLensShapes.Card)
                .border(Dimens.Hairline, MaterialTheme.colorScheme.outlineVariant, StructLensShapes.Card)
                .padding(Spacing.Lg),
    ) {
        Text(
            text = stringResource(Res.string.finding_explanations),
            style = MaterialTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        hypotheses.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UnknownPanel(
    missing: List<String>,
    modifier: Modifier = Modifier,
) {
    val unknownLine = StructLensTheme.palette.drawingUnknownLine
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .background(MaterialTheme.colorScheme.surface, StructLensShapes.Card)
                .dashedBorder(unknownLine)
                .padding(Spacing.Lg),
    ) {
        Text(
            text = stringResource(Res.string.finding_unknown),
            style = MaterialTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        missing.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Text(text = "?", style = MaterialTheme.typography.bodyMedium, color = unknownLine)
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * "Your answers → rule engine → finding". Inputs are the recorded sources of the finding, so the
 * trace shows where the information came from and that the priority was set by a rule, not a model.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FindingTrace(
    finding: AssessmentFinding,
    number: Int,
) {
    val tone = StructLensTheme.palette.toneOf(finding.priority)
    val separator = StructLensTheme.palette.drawingUnknownLine
    val inputs = finding.sources.filter { it != InformationSource.RULE_ENGINE }.map { it.label() }
    val observations = finding.observationIds.size
    val inputChips =
        if (observations > 0) {
            inputs + pluralStringResource(Res.plurals.count_observations, observations, observations)
        } else {
            inputs
        }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MonoLabel(stringResource(Res.string.trace_title))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            inputChips.forEachIndexed { index, input ->
                if (index > 0) TraceSeparator("+", separator)
                TraceChip(
                    text = input,
                    background = MaterialTheme.colorScheme.surface,
                    content = MaterialTheme.colorScheme.onSurface,
                    border = StructLensTheme.palette.controlBorder,
                )
            }
            if (inputChips.isNotEmpty()) TraceSeparator("→", separator)
            TraceChip(
                text = "${stringResource(Res.string.source_rule_engine)} · ${finding.ruleId}",
                background = MaterialTheme.colorScheme.secondary,
                content = MaterialTheme.colorScheme.onSecondary,
                border = Color.Transparent,
            )
            TraceSeparator("→", separator)
            TraceChip(
                text = stringResource(Res.string.finding_code, ordinalCode(number)),
                background = tone.container,
                content = tone.content,
                border = tone.accent.copy(alpha = 0.45f),
            )
        }
        Text(
            text = stringResource(Res.string.trace_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TraceChip(
    text: String,
    background: Color,
    content: Color,
    border: Color,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = content,
        modifier =
            Modifier
                .background(background, StructLensShapes.Inset)
                .border(Dimens.Hairline, border, StructLensShapes.Inset)
                .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
    )
}

@Composable
private fun TraceSeparator(
    symbol: String,
    color: Color,
) {
    Text(text = symbol, style = MaterialTheme.typography.bodyMedium, color = color)
}
