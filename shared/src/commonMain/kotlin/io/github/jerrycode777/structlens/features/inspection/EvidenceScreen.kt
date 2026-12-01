package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence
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
private val SideSheetShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
private val SideBySideMinWidth = 820.dp
private val SideSheetWidth = 400.dp
private val ThumbnailSize = 56.dp
private const val PHOTO_ASPECT_RATIO = 4f / 3f

/**
 * One photo with what was observed in it. The photo sits on ink like a viewer; the sheet lists the
 * observations tied to this photo, each with its source and confidence, and links to the findings
 * the rule engine derived from them. An observation is never worded as a diagnosis.
 *
 * On wide windows the sheet stands beside the photo instead of under it.
 */
@Composable
fun EvidenceScreen(
    assessment: BuildingAssessment,
    evidence: Evidence,
    findings: List<AssessmentFinding>,
    thumbnailLoader: EvidenceImageLoader?,
    imageLoader: EvidenceImageLoader?,
    showBack: Boolean,
    onBack: () -> Unit,
    onSelectEvidence: (Evidence) -> Unit,
    onOpenFinding: (AssessmentFinding) -> Unit,
) {
    val viewer: @Composable (Modifier) -> Unit = { modifier ->
        PhotoViewer(
            assessment = assessment,
            evidence = evidence,
            thumbnailLoader = thumbnailLoader,
            imageLoader = imageLoader,
            onBack = onBack.takeIf { showBack },
            onSelectEvidence = onSelectEvidence,
            modifier = modifier,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= SideBySideMinWidth) {
            Row(Modifier.fillMaxSize().background(StructLensColors.Ink)) {
                viewer(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
                ObservationSheet(
                    evidence = evidence,
                    assessment = assessment,
                    findings = findings,
                    shape = SideSheetShape,
                    onOpenFinding = onOpenFinding,
                    modifier = Modifier.width(SideSheetWidth).fillMaxHeight().verticalScroll(rememberScrollState()),
                )
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                viewer(Modifier.fillMaxWidth())
                ObservationSheet(evidence, assessment, findings, SheetShape, onOpenFinding, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The ink part: header, the photo and the strip of the other photos. */
@Composable
private fun PhotoViewer(
    assessment: BuildingAssessment,
    evidence: Evidence,
    thumbnailLoader: EvidenceImageLoader?,
    imageLoader: EvidenceImageLoader?,
    onBack: (() -> Unit)?,
    onSelectEvidence: (Evidence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position = assessment.evidence.indexOf(evidence) + 1
    val subject = evidence.subject.label()
    // The viewer chrome is ink in every theme, like the welcome screen.
    StructLensTheme(darkTheme = true) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier = modifier.background(StructLensColors.Ink).padding(Spacing.Xl),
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
                onBack = onBack,
            )
            EvidencePhoto(
                assessment = assessment,
                evidence = evidence,
                imageLoader = imageLoader,
                modifier = Modifier.widthIn(max = 720.dp).align(Alignment.CenterHorizontally),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                assessment.evidence.forEach { other ->
                    val selected = other.id == evidence.id
                    EvidenceImage(
                        evidence = other,
                        imageLoader = thumbnailLoader,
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
}

/** The whole photo inside a 4:3 frame, or the labelled placeholder when there is no file to show. */
@Composable
internal fun EvidencePhoto(
    assessment: BuildingAssessment,
    evidence: Evidence,
    imageLoader: EvidenceImageLoader?,
    modifier: Modifier = Modifier,
) {
    EvidenceImage(
        evidence = evidence,
        imageLoader = imageLoader,
        contentDescription = evidence.caption ?: evidence.subject.label(),
        placeholderLabel =
            stringResource(if (assessment.isDemo) Res.string.evidence_demo_image else Res.string.evidence_no_image),
        // Evidence is shown whole, never cropped: what is outside a crop could be what matters.
        contentScale = ContentScale.Fit,
        modifier =
            modifier
                .fillMaxWidth()
                .aspectRatio(PHOTO_ASPECT_RATIO)
                .clip(StructLensShapes.Card)
                .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun ObservationSheet(
    evidence: Evidence,
    assessment: BuildingAssessment,
    findings: List<AssessmentFinding>,
    shape: Shape,
    onOpenFinding: (AssessmentFinding) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    // On the dark theme the page is ink like the viewer, so the sheet is lifted to the card color.
    val sheetColor = if (StructLensTheme.isDark) scheme.surface else scheme.background
    // Ink shows only behind the rounded corners, joining the sheet to the viewer beside it.
    Column(modifier.background(StructLensColors.Ink).background(sheetColor, shape).padding(Spacing.Xl)) {
        ObservationList(evidence, assessment, findings, onOpenFinding)
    }
}

/**
 * What was observed in [evidence]: each observation with its source and confidence, the photo
 * quality, and a button per finding the rule engine derived from this photo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ObservationList(
    evidence: Evidence,
    assessment: BuildingAssessment,
    findings: List<AssessmentFinding>,
    onOpenFinding: (AssessmentFinding) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val observations = assessment.observations.filter { evidence.id in it.evidenceIds }
    val relatedFindings = findings.withIndex().filter { (_, finding) -> evidence.id in finding.evidenceIds }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = modifier) {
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
        val scopeIssue = evidence.scopeIssue
        if (scopeIssue == null) {
            Tag(stringResource(Res.string.evidence_quality, evidence.quality.label()))
        } else {
            Tag(evidence.statusLabel())
            Note(scopeIssue.text())
        }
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
