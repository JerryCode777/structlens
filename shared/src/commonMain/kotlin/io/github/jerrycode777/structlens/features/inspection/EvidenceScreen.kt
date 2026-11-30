package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.findings.ordinalCode
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.evidence_confidence
import io.github.jerrycode777.structlens.resources.evidence_demo_image
import io.github.jerrycode777.structlens.resources.evidence_no_image
import io.github.jerrycode777.structlens.resources.evidence_no_observation
import io.github.jerrycode777.structlens.resources.evidence_observed
import io.github.jerrycode777.structlens.resources.evidence_open_finding
import io.github.jerrycode777.structlens.resources.evidence_overline
import io.github.jerrycode777.structlens.resources.evidence_quality
import io.github.jerrycode777.structlens.resources.finding_code
import org.jetbrains.compose.resources.stringResource

private val SheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
private val ThumbnailSize = 56.dp
private const val PHOTO_ASPECT_RATIO = 4f / 3f

/**
 * One photo with what was observed in it. The photo sits on ink like a viewer; the sheet below
 * lists the observations tied to this photo, each with its source and confidence, and links to the
 * findings the rule engine derived from them. An observation is never worded as a diagnosis.
 */
@Composable
fun EvidenceScreen(
    assessment: BuildingAssessment,
    evidence: Evidence,
    findings: List<AssessmentFinding>,
    imageLoader: EvidenceImageLoader?,
    showBack: Boolean,
    onBack: () -> Unit,
    onSelectEvidence: (Evidence) -> Unit,
    onOpenFinding: (AssessmentFinding) -> Unit,
) {
    val observations = assessment.observations.filter { evidence.id in it.evidenceIds }
    val relatedFindings = findings.withIndex().filter { (_, finding) -> evidence.id in finding.evidenceIds }
    val position = assessment.evidence.indexOf(evidence) + 1
    val subject = evidence.subject.label()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // The viewer chrome is ink in every theme, like the welcome screen.
        StructLensTheme(darkTheme = true) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                modifier = Modifier.fillMaxWidth().background(StructLensColors.Ink).padding(Spacing.Xl),
            ) {
                ScreenHeader(
                    overline =
                        stringResource(
                            Res.string.evidence_overline,
                            position,
                            assessment.evidence.size,
                            subject.uppercase(),
                        ),
                    title = evidence.caption ?: subject,
                    backDescription = stringResource(Res.string.back),
                    onBack = onBack.takeIf { showBack },
                )
                EvidenceImage(
                    evidence = evidence,
                    imageLoader = imageLoader,
                    contentDescription = evidence.caption ?: subject,
                    placeholderLabel =
                        stringResource(
                            if (assessment.isDemo) Res.string.evidence_demo_image else Res.string.evidence_no_image,
                        ),
                    modifier =
                        Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .aspectRatio(PHOTO_ASPECT_RATIO)
                            .clip(StructLensShapes.Card)
                            .align(Alignment.CenterHorizontally),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    assessment.evidence.forEach { other ->
                        val selected = other.id == evidence.id
                        EvidenceImage(
                            evidence = other,
                            imageLoader = imageLoader,
                            contentDescription = other.subject.label(),
                            modifier =
                                Modifier
                                    .size(ThumbnailSize)
                                    .clip(StructLensShapes.Inset)
                                    .then(
                                        if (selected) {
                                            Modifier.border(2.dp, StructLensColors.InkAccent, StructLensShapes.Inset)
                                        } else {
                                            Modifier
                                        },
                                    ).clickable(role = Role.Tab) { onSelectEvidence(other) },
                        )
                    }
                }
            }
        }
        ObservationSheet(evidence, observations, relatedFindings, onOpenFinding)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObservationSheet(
    evidence: Evidence,
    observations: List<StructuralObservation>,
    relatedFindings: List<IndexedValue<AssessmentFinding>>,
    onOpenFinding: (AssessmentFinding) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // On the dark theme the page is ink like the viewer, so the sheet is lifted to the card color.
    val sheetColor = if (StructLensTheme.isDark) scheme.surface else scheme.background
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        // Ink shows only behind the rounded corners, joining the sheet to the viewer above it.
        modifier =
            Modifier
                .fillMaxWidth()
                .background(StructLensColors.Ink)
                .background(sheetColor, SheetShape)
                .padding(Spacing.Xl),
    ) {
        MonoLabel(stringResource(Res.string.evidence_observed))
        if (observations.isEmpty()) {
            Text(
                text = stringResource(Res.string.evidence_no_observation),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
            )
        }
        observations.forEach { observation ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Text(
                    text = observation.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                ) {
                    Tag(observation.source.label())
                    Tag(stringResource(Res.string.evidence_confidence, observation.confidence.label()))
                }
            }
        }
        Tag(stringResource(Res.string.evidence_quality, evidence.quality.label()))
        relatedFindings.forEach { (index, finding) ->
            PrimaryButton(
                text =
                    stringResource(
                        Res.string.evidence_open_finding,
                        stringResource(Res.string.finding_code, ordinalCode(index + 1)),
                    ),
                onClick = { onOpenFinding(finding) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Tag(text: String) {
    MonoLabel(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        modifier =
            Modifier
                .border(Dimens.Hairline, StructLensTheme.palette.controlBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
    )
}
