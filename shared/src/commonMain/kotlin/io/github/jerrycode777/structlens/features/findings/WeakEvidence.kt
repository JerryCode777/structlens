package io.github.jerrycode777.structlens.features.findings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.EvidenceQualityRule
import io.github.jerrycode777.structlens.core.assessment.observationIdsBackedOnlyByLowQualityEvidence
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.finding_unclear_photo
import org.jetbrains.compose.resources.stringResource

/**
 * Ids of the [findings] that have an observation resting only on unclear or insufficient
 * photographs. It is the condition under which the rule engine adds its evidence-quality limit to a
 * finding, read from the same typed data, so a list can say it without opening the finding.
 */
internal fun BuildingAssessment.findingIdsBasedOnUnclearPhotos(findings: List<AssessmentFinding>): Set<String> {
    val weakObservationIds = observationIdsBackedOnlyByLowQualityEvidence()
    return findings
        // The retake finding is about the photographs themselves and already says so.
        .filter { it.ruleId != EvidenceQualityRule.id && it.observationIds.any(weakObservationIds::contains) }
        .mapTo(mutableSetOf()) { it.id }
}

/** Says in words, not by color alone, that a finding rests on a photo that could not be read well. */
@Composable
internal fun UnclearPhotoMarker(modifier: Modifier = Modifier) {
    val caution = StructLensTheme.palette.caution
    MonoLabel(
        text = stringResource(Res.string.finding_unclear_photo),
        color = caution.content,
        modifier =
            modifier
                .border(Dimens.Hairline, caution.accent, RoundedCornerShape(6.dp))
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
    )
}
