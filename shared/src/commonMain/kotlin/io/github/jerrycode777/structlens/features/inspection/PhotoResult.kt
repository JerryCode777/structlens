package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.InspectionPlan
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.profile.lacksDecisiveFacts
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.progress_done
import io.github.jerrycode777.structlens.resources.progress_now
import io.github.jerrycode777.structlens.resources.progress_reading
import io.github.jerrycode777.structlens.resources.progress_rules
import io.github.jerrycode777.structlens.resources.progress_stored
import io.github.jerrycode777.structlens.resources.progress_title
import io.github.jerrycode777.structlens.resources.progress_waiting
import io.github.jerrycode777.structlens.resources.result_adds
import io.github.jerrycode777.structlens.resources.result_adds_count
import io.github.jerrycode777.structlens.resources.result_adds_none
import io.github.jerrycode777.structlens.resources.result_next
import io.github.jerrycode777.structlens.resources.result_next_list
import io.github.jerrycode777.structlens.resources.result_next_other_photo
import io.github.jerrycode777.structlens.resources.result_next_photo
import io.github.jerrycode777.structlens.resources.result_next_profile
import io.github.jerrycode777.structlens.resources.result_next_retake
import io.github.jerrycode777.structlens.resources.result_open_list
import io.github.jerrycode777.structlens.resources.result_seen
import io.github.jerrycode777.structlens.resources.result_seen_nothing
import io.github.jerrycode777.structlens.resources.result_seen_unclear
import io.github.jerrycode777.structlens.resources.result_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ResultPhotoSize = 96.dp

/** The last photo that has been reviewed, whose result leads the inspection screen. */
internal fun BuildingAssessment.latestReviewedPhoto(): Evidence? =
    evidence.lastOrNull()?.takeIf { it.quality != EvidenceQuality.NOT_REVIEWED }

/**
 * What is happening to the photo, step by step, while it is stored and analysed. The steps are the
 * ones the app really goes through; the current one comes from the running action, which outlives
 * the screen, so a rotation or a language switch shows the same step again.
 */
@Composable
internal fun AnalysisProgressCard(
    stage: InspectionStage,
    modifier: Modifier = Modifier,
) {
    StructLensCard(modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.padding(Spacing.Lg)) {
            MonoLabel(stringResource(Res.string.progress_title))
            ProgressStep(Res.string.progress_stored, InspectionStage.STORING_PHOTO, stage)
            ProgressStep(Res.string.progress_reading, InspectionStage.READING_PHOTO, stage)
            ProgressStep(Res.string.progress_rules, InspectionStage.APPLYING_RULES, stage)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = Spacing.Xs))
        }
    }
}

/** One step with its state in words, so the progress does not rely on color or motion alone. */
@Composable
private fun ProgressStep(
    label: StringResource,
    step: InspectionStage,
    current: InspectionStage,
) {
    val scheme = MaterialTheme.colorScheme
    val state =
        when {
            step < current -> Res.string.progress_done
            step == current -> Res.string.progress_now
            else -> Res.string.progress_waiting
        }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (step == current) FontWeight.SemiBold else FontWeight.Normal,
            color = if (step > current) scheme.onSurfaceVariant else scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        MonoLabel(
            text = stringResource(state).uppercase(),
            color = if (step == current) scheme.primary else scheme.onSurfaceVariant,
        )
    }
}

/**
 * The result of one reviewed photo in plain words: what was seen in it, what that adds to the list
 * of things to check, and what to do next, with one tap to the list. It repeats what is stored;
 * nothing here is a new conclusion.
 */
@Composable
internal fun PhotoResultCard(
    assessment: BuildingAssessment,
    evidence: Evidence,
    plan: InspectionPlan,
    findings: List<AssessmentFinding>,
    imageLoader: EvidenceImageLoader?,
    onOpenFindings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val observations = assessment.observations.filter { evidence.id in it.evidenceIds }
    val added = findings.filter { evidence.id in it.evidenceIds }
    val scopeIssue = evidence.scopeIssue
    StructLensCard(modifier = modifier.fillMaxWidth(), highlighted = true) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg), modifier = Modifier.padding(Spacing.Lg)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                // A box of its own: marks over the photo for what was seen can be layered here later.
                Box(Modifier.size(ResultPhotoSize).clip(StructLensShapes.Inset)) {
                    EvidenceImage(
                        evidence = evidence,
                        imageLoader = imageLoader,
                        contentDescription = evidence.subject.label(),
                        modifier = Modifier.size(ResultPhotoSize),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.weight(1f)) {
                    MonoLabel(stringResource(Res.string.result_title, evidence.subject.label().uppercase()))
                    ResultHeading(Res.string.result_seen)
                    when {
                        scopeIssue != null -> {
                            ResultLine(evidence.statusLabel())
                            ResultLine(scopeIssue.text())
                        }

                        observations.isNotEmpty() -> {
                            observations.forEach { ResultLine(it.description) }
                        }

                        evidence.quality.needsRetake -> {
                            ResultLine(stringResource(Res.string.result_seen_unclear))
                        }

                        else -> {
                            ResultLine(stringResource(Res.string.result_seen_nothing))
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                ResultHeading(Res.string.result_adds)
                if (added.isEmpty()) {
                    ResultLine(stringResource(Res.string.result_adds_none))
                } else {
                    ResultLine(pluralStringResource(Res.plurals.result_adds_count, added.size, added.size))
                    added.forEach { finding ->
                        Text(
                            text = finding.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                ResultHeading(Res.string.result_next)
                ResultLine(nextStepAfter(evidence, assessment, plan))
            }
            PrimaryButton(
                text = stringResource(Res.string.result_open_list),
                onClick = onOpenFindings,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The one thing to do after this photo, most pressing first. */
@Composable
internal fun nextStepAfter(
    evidence: Evidence,
    assessment: BuildingAssessment,
    plan: InspectionPlan,
): String {
    val nextRequest = plan.requests.firstOrNull()
    return when {
        evidence.scopeIssue != null -> stringResource(Res.string.result_next_other_photo)
        evidence.quality.needsRetake -> stringResource(Res.string.result_next_retake)
        assessment.profile.lacksDecisiveFacts -> stringResource(Res.string.result_next_profile)
        nextRequest != null -> stringResource(Res.string.result_next_photo, nextRequest.subject.label())
        else -> stringResource(Res.string.result_next_list)
    }
}

@Composable
private fun ResultHeading(label: StringResource) {
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ResultLine(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
