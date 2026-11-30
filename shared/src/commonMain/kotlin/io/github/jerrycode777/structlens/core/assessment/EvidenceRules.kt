package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

/** A screening without any photograph cannot say anything about the visible condition of the building. */
object MissingEvidenceRule : AssessmentRule {
    override val id = "missing-evidence"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> {
        if (assessment.evidence.isNotEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = "No photographs available",
                description = "The screening has no visual evidence yet.",
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.RULE_ENGINE),
                technicalBasis = "Visible indicators can only be screened from photographs of the building.",
                missingInformation =
                    listOf(
                        "Photographs of the facade, columns, beams and walls taken from a safe place.",
                    ),
                recommendedVerification = "Add photographs taken from safe, accessible locations.",
            ),
        )
    }
}

/**
 * Photographs reviewed as unclear or insufficient cannot support or rule out anything, so each
 * affected subject gets a finding that asks for a retake. One finding per photo subject.
 */
object EvidenceQualityRule : AssessmentRule {
    override val id = "evidence-quality"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> =
        assessment.evidence
            .filter { it.quality in LOW_EVIDENCE_QUALITIES }
            .groupBy { it.subject }
            .map { (subject, photos) ->
                val photoIds = photos.map { it.id }
                val affectedObservations = assessment.observations.filter { it.evidenceIds.any(photoIds::contains) }
                AssessmentFinding(
                    id = "$id:${subject.name.lowercase()}",
                    ruleId = id,
                    title = "Photographs of the ${subject.displayName()} need to be retaken",
                    description =
                        "${photos.size} photograph(s) of the ${subject.displayName()} were reviewed as unclear " +
                            "or insufficient, so this part of the building has not been screened reliably.",
                    priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                    element = subject,
                    sources = setOf(InformationSource.RULE_ENGINE),
                    technicalBasis =
                        "A photograph that is blurred, dark, too distant or partly hidden can neither show " +
                            "nor rule out visible indicators. Nothing may be concluded from it.",
                    limitations =
                        listOf("Until the photographs are retaken, any observation based on them stays uncertain."),
                    missingInformation = listOf("A clear photograph of the ${subject.displayName()}."),
                    recommendedVerification =
                        "Retake the photograph from a safe place, in good light, in focus and with the whole " +
                            "element in the frame.",
                    observationIds = affectedObservations.map { it.id },
                    evidenceIds = photoIds,
                )
            }
}

/**
 * A photograph that nobody has reviewed yet says nothing about the building. Until it is reviewed
 * the screening stays at "insufficient information" instead of looking clean.
 */
object UnreviewedEvidenceRule : AssessmentRule {
    override val id = "unreviewed-evidence"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> {
        val unreviewed = assessment.evidence.filter { it.quality == EvidenceQuality.NOT_REVIEWED }
        if (unreviewed.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = "Photographs waiting for review",
                description = "${unreviewed.size} photograph(s) have not been reviewed yet.",
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.RULE_ENGINE),
                technicalBasis =
                    "A photograph only contributes to the screening once it has been looked at. " +
                        "Nothing may be concluded from photographs that were not reviewed.",
                missingInformation = listOf("Review of the photographs that were added."),
                recommendedVerification = "Run the photo review, or have a professional look at the photographs.",
                evidenceIds = unreviewed.map { it.id },
            ),
        )
    }
}

/**
 * Parts of the building that the inspection plan asks for and that have no photograph at all.
 * Subjects that only need a retake are reported by [EvidenceQualityRule], and a screening without
 * any photograph by [MissingEvidenceRule].
 */
object IncompletePhotoCoverageRule : AssessmentRule {
    override val id = "incomplete-photo-coverage"

    override fun evaluate(assessment: BuildingAssessment): List<AssessmentFinding> {
        if (assessment.evidence.isEmpty()) return emptyList()
        val missing =
            inspectionPlanFor(assessment)
                .requests
                .filter { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED }
                .map { it.subject }
        if (missing.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = "Parts of the building have not been photographed",
                description =
                    "No photograph is available of: ${missing.joinToString { it.displayName() }}. " +
                        "These parts have not been screened.",
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.RULE_ENGINE),
                technicalBasis =
                    "Only what was photographed can be screened. A part of the building without a " +
                        "photograph is unknown, not free of indicators.",
                missingInformation = missing.map { "A photograph of the ${it.displayName()}." },
                recommendedVerification =
                    "Add the missing photographs from safe, accessible places, following the inspection plan.",
            ),
        )
    }
}
