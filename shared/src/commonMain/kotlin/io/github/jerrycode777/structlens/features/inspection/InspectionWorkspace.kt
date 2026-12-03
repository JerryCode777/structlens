package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.InspectionPlan
import io.github.jerrycode777.structlens.core.assessment.PhotoRequest
import io.github.jerrycode777.structlens.core.assessment.PhotoRequestReason
import io.github.jerrycode777.structlens.core.assessment.plannedSubjectsFor
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.findings.DemoNotice
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.features.findings.dashedBorder
import io.github.jerrycode777.structlens.features.profile.PlanEntryCard
import io.github.jerrycode777.structlens.features.profile.QuickProfile
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.count_observations
import io.github.jerrycode777.structlens.resources.evidence_overline
import io.github.jerrycode777.structlens.resources.inspection_demo_read_only
import io.github.jerrycode777.structlens.resources.inspection_evidence
import io.github.jerrycode777.structlens.resources.inspection_overview
import io.github.jerrycode777.structlens.resources.inspection_photos_complete
import io.github.jerrycode777.structlens.resources.inspection_still_needed
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val EvidenceListWidth = 232.dp
private val InterviewPaneWidth = 360.dp
private val ListThumbnailSize = 44.dp

/**
 * The inspection on a wide window: the evidence list, the selected photo with what was observed in
 * it (or the next photo to take), and the interview, side by side. Nothing leaves this screen to
 * look at a photo; selecting a row changes the middle pane.
 */
@Composable
internal fun InspectionWorkspace(
    assessment: BuildingAssessment,
    plan: InspectionPlan,
    result: AssessmentResult,
    session: InspectionSession?,
    thumbnailLoader: EvidenceImageLoader?,
    imageLoader: EvidenceImageLoader?,
    header: @Composable () -> Unit,
    interview: @Composable () -> Unit,
    onOpenFinding: (AssessmentFinding) -> Unit,
    onOpenFindings: () -> Unit,
    quickProfile: QuickProfile?,
    onOpenSettings: (() -> Unit)?,
    onOpenPlan: (() -> Unit)?,
) {
    val findings = result.findings
    var selectedEvidenceId by rememberSaveable(assessment.id) { mutableStateOf<String?>(null) }
    var selectedSubject by rememberSaveable(assessment.id) { mutableStateOf<ElementType?>(null) }
    val selectedRequest = plan.requests.firstOrNull { it.subject == selectedSubject }
    // Nothing chosen is the overview: the house, the result of the last photo and what to do next.
    // A photo is shown only when its row was chosen, so the overview can always be come back to.
    val shownEvidence = assessment.evidence.firstOrNull { it.id == selectedEvidenceId }
    val isOverview = shownEvidence == null && selectedRequest == null
    val shownRequest = if (shownEvidence == null) selectedRequest ?: plan.requests.firstOrNull() else null
    val divider = MaterialTheme.colorScheme.outlineVariant

    Row(Modifier.fillMaxSize()) {
        EvidenceList(
            assessment = assessment,
            plan = plan,
            thumbnailLoader = thumbnailLoader,
            shownEvidence = shownEvidence,
            shownRequest = selectedRequest,
            isOverview = isOverview,
            onSelectOverview = {
                selectedEvidenceId = null
                selectedSubject = null
            },
            onSelectEvidence = {
                selectedEvidenceId = it.id
                selectedSubject = null
            },
            onSelectRequest = {
                selectedSubject = it.subject
                selectedEvidenceId = null
            },
            modifier = Modifier.width(EvidenceListWidth).fillMaxHeight(),
        )
        Box(Modifier.width(Dimens.Hairline).fillMaxHeight().background(divider))
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.Xxl, vertical = 28.dp),
        ) {
            header()
            if (assessment.isDemo) {
                DemoNotice()
                Note(stringResource(Res.string.inspection_demo_read_only))
            }
            // Straight under the header, where it cannot be missed: a stored photo that nobody has
            // looked at yet, and the one button that sends it.
            session?.let {
                val unreviewed = shownEvidence?.takeIf { it.quality == EvidenceQuality.NOT_REVIEWED }
                PhotoConsentCard(unreviewed ?: assessment.firstUnreviewed(), it)
            }
            // The house is the centre of the wide inspection, with the result of the last photo beside it.
            // While a photo is selected its own panel already says what was seen in it.
            if (shownEvidence == null) {
                InspectionStage(
                    assessment = assessment,
                    plan = plan,
                    result = result,
                    session = session,
                    imageLoader = thumbnailLoader,
                    onOpenFindings = onOpenFindings,
                    quickProfile = quickProfile,
                    onOpenFinding = onOpenFinding,
                )
            }
            when {
                shownEvidence != null -> {
                    SelectedPhoto(assessment, shownEvidence, findings, imageLoader, onOpenFinding, session)
                }

                shownRequest != null -> {
                    NextPhotoCard(shownRequest, session, Modifier.widthIn(max = 640.dp))
                }

                plan.isComplete -> {
                    Note(stringResource(Res.string.inspection_photos_complete))
                    // Every requested part has its photo; one more can still be added.
                    session?.let {
                        AddAnotherPhotoCard(
                            plannedSubjectsFor(assessment.profile),
                            it,
                            Modifier.widthIn(max = 640.dp),
                        )
                    }
                }
            }
            if (onOpenPlan != null && shownEvidence == null) {
                PlanEntryCard(
                    hasSketch = assessment.planSketch != null,
                    onOpen = onOpenPlan,
                    modifier = Modifier.widthIn(max = 640.dp),
                )
            }
            session?.let { SessionStatus(it, onOpenSettings) }
            Disclaimer()
        }
        Box(Modifier.width(Dimens.Hairline).fillMaxHeight().background(divider))
        Column(Modifier.width(InterviewPaneWidth).fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
            Box(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.Xl)) { interview() }
            InterviewControls(assessment, session, onOpenSettings)
        }
    }
}

/** Left column: the overview first, then every photo with its state, then the subjects the plan still asks for. */
@Composable
private fun EvidenceList(
    assessment: BuildingAssessment,
    plan: InspectionPlan,
    thumbnailLoader: EvidenceImageLoader?,
    shownEvidence: Evidence?,
    shownRequest: PhotoRequest?,
    isOverview: Boolean,
    onSelectOverview: () -> Unit,
    onSelectEvidence: (Evidence) -> Unit,
    onSelectRequest: (PhotoRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val missing = plan.requests.count { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xl)
                .selectableGroup(),
    ) {
        MonoLabel(
            stringResource(
                Res.string.inspection_evidence,
                assessment.photosOfTheBuilding,
                assessment.photosOfTheBuilding + missing,
            ),
        )
        OverviewRow(selected = isOverview, onClick = onSelectOverview)
        assessment.evidence.forEach { photo ->
            EvidenceRow(
                evidence = photo,
                observations = assessment.observations.count { photo.id in it.evidenceIds },
                thumbnailLoader = thumbnailLoader,
                selected = photo.id == shownEvidence?.id,
                onClick = { onSelectEvidence(photo) },
            )
        }
        if (plan.requests.isNotEmpty()) {
            MonoLabel(stringResource(Res.string.inspection_still_needed), modifier = Modifier.padding(top = Spacing.Sm))
            plan.requests.forEach { request ->
                RequestRow(request, selected = request == shownRequest, onClick = { onSelectRequest(request) })
            }
        }
    }
}

@Composable
private fun EvidenceRow(
    evidence: Evidence,
    observations: Int,
    thumbnailLoader: EvidenceImageLoader?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val caution = StructLensTheme.palette.caution
    val retake = evidence.quality.needsRetake
    val border =
        when {
            selected -> scheme.primary
            retake -> caution.accent.copy(alpha = 0.6f)
            else -> scheme.outlineVariant
        }
    // What matters most about a photo, in one line: its observations, or else how well it could be read.
    val status =
        if (observations > 0 && !retake) {
            pluralStringResource(Res.plurals.count_observations, observations, observations)
        } else {
            evidence.statusLabel()
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(StructLensShapes.Control)
                .background(if (selected) scheme.primaryContainer else scheme.surface)
                .border(if (selected) 1.5.dp else Dimens.Hairline, border, StructLensShapes.Control)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(Spacing.Sm),
    ) {
        EvidenceImage(
            evidence = evidence,
            imageLoader = thumbnailLoader,
            contentDescription = evidence.subject.label(),
            modifier = Modifier.size(ListThumbnailSize).clip(StructLensShapes.Inset),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = evidence.subject.label(),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurface,
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color =
                    when {
                        retake -> caution.content
                        selected -> scheme.onPrimaryContainer
                        else -> scheme.onSurfaceVariant
                    },
            )
        }
    }
}

/** The way back to the house, the last result and what to do next, always first in the list. */
@Composable
private fun OverviewRow(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = stringResource(Res.string.inspection_overview),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(StructLensShapes.Control)
                .background(if (selected) scheme.primaryContainer else scheme.surface)
                .border(
                    if (selected) 1.5.dp else Dimens.Hairline,
                    if (selected) scheme.primary else scheme.outlineVariant,
                    StructLensShapes.Control,
                ).selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = Spacing.Md, vertical = 12.dp),
    )
}

/** A subject without a usable photo: dashed, because it is not there yet. */
@Composable
private fun RequestRow(
    request: PhotoRequest,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = request.subject.label(),
        style = MaterialTheme.typography.bodySmall,
        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(StructLensShapes.Control)
                .background(if (selected) scheme.primaryContainer else Color.Transparent)
                .dashedBorder(
                    color = if (selected) scheme.primary else StructLensTheme.palette.drawingUnknownLine,
                    cornerRadius = 12f,
                ).selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = Spacing.Md, vertical = 10.dp),
    )
}

/** Middle pane for a photo: the photo itself and, in a card, what was observed in it. */
@Composable
private fun SelectedPhoto(
    assessment: BuildingAssessment,
    evidence: Evidence,
    findings: List<AssessmentFinding>,
    imageLoader: EvidenceImageLoader?,
    onOpenFinding: (AssessmentFinding) -> Unit,
    session: InspectionSession?,
) {
    val subject = evidence.subject.label()
    val position = assessment.evidence.indexOf(evidence) + 1
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.widthIn(max = 720.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = evidence.caption ?: subject,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            MonoLabel(
                stringResource(Res.string.evidence_overline, position, assessment.evidence.size, subject.uppercase()),
            )
        }
        EvidencePhoto(assessment, evidence, imageLoader, findings = findings, onOpenFinding = onOpenFinding)
        StructLensCard(Modifier.fillMaxWidth()) {
            ObservationList(evidence, assessment, findings, onOpenFinding, Modifier.padding(Spacing.Lg))
        }
        // The demo case has no session: its photos are drawings and cannot be changed.
        if (session != null) PhotoActions(evidence, session)
    }
}
