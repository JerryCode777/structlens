package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import kotlinx.serialization.Serializable

/** One thing to do next. Findings that recommend the same verification share a single action. */
@Serializable
data class ReportAction(
    val priority: InspectionPriority,
    val action: String,
    val findingIds: List<String>,
)

/**
 * A printable summary of a screening. It only rearranges what the rule engine produced: it adds no
 * judgement of its own, no score and no statement about safety.
 */
@Serializable
data class AssessmentReport(
    val assessmentId: String,
    val title: String,
    /** True for synthetic demo cases; a report of demo data must be labelled as such. */
    val isDemo: Boolean,
    val overallPriority: InspectionPriority,
    val requiresSafetyInterrupt: Boolean,
    /** Number of findings per priority, most urgent first. Priorities without findings are present with 0. */
    val findingCounts: Map<InspectionPriority, Int>,
    /** Next steps, most urgent first. */
    val actions: List<ReportAction>,
    /** Everything that is still not known: unanswered profile questions first, then what findings miss. */
    val unknowns: List<String>,
    /** What this screening cannot tell. Never empty. */
    val limitations: List<String>,
    /**
     * "Region, Country" as declared, or null. Only text that reads as a place name gets here, so a
     * blank value or a sentence stored in those fields is never printed in a report.
     */
    val location: String? = null,
)

/** Builds the report for [assessment] from the [result] the rule engine produced for it. Pure and deterministic. */
fun buildAssessmentReport(
    assessment: BuildingAssessment,
    result: AssessmentResult,
): AssessmentReport {
    val findings = result.findings
    val actions =
        findings
            .groupBy { it.recommendedVerification }
            .map { (action, sameAction) ->
                ReportAction(
                    priority = sameAction.minOf { it.priority },
                    action = action,
                    findingIds = sameAction.map { it.id },
                )
            }.sortedBy { it.priority }
    return AssessmentReport(
        assessmentId = assessment.id,
        title = assessment.title,
        isDemo = assessment.isDemo,
        overallPriority = result.overallPriority,
        requiresSafetyInterrupt = result.requiresSafetyInterrupt,
        findingCounts =
            InspectionPriority.entries
                .filter { it != InspectionPriority.NO_CONCERNING_INDICATORS }
                .associateWith { priority -> findings.count { it.priority == priority } },
        actions = actions,
        unknowns = (assessment.profile.unknownFacts() + findings.flatMap { it.missingInformation }).distinct(),
        limitations =
            (
                listOfNotNull(
                    SCREENING_LIMITATION,
                    NO_FINDING_LIMITATION,
                    DEMO_LIMITATION.takeIf { assessment.isDemo },
                ) +
                    findings.flatMap { it.limitations }
            ).distinct(),
        location = assessment.profile.location,
    )
}

internal const val SCREENING_LIMITATION =
    "This is a preliminary screening based on photographs and the owner's answers. It is not an " +
        "inspection, it does not certify that the building is safe or unsafe, and it does not replace " +
        "an on-site evaluation by a qualified structural engineer."

internal const val NO_FINDING_LIMITATION =
    "The absence of a finding does not mean the absence of a problem: only what was photographed and " +
        "declared could be screened."

internal const val DEMO_LIMITATION =
    "This report is built from synthetic demo data. It does not describe a real building or a live AI analysis."

private fun BuildingProfile.unknownFacts(): List<String> =
    listOfNotNull(
        "Location of the building (country and region).".takeIf { countryName == null || regionName == null },
        "Number of storeys.".takeIf { storeys == null },
        "Approximate age of the building.".takeIf { approximateAgeYears == null },
        "Primary construction material.".takeIf { primaryMaterial == ConstructionMaterial.UNKNOWN },
        "Use of the building.".takeIf { use == BuildingUse.UNKNOWN },
        "Whether storeys were added after the original construction.".takeIf {
            hasVerticalExpansion == Answer.UNKNOWN
        },
        "Whether an engineer assessed the added storeys.".takeIf {
            hasVerticalExpansion != Answer.NO && expansionAssessedByEngineer == Answer.UNKNOWN
        },
        "Whether structural drawings exist.".takeIf { hasStructuralDrawings == Answer.UNKNOWN },
        "Whether the building was built with professional supervision.".takeIf {
            builtWithProfessionalSupervision == Answer.UNKNOWN
        },
        "Whether any information about the foundation is available.".takeIf {
            hasFoundationInformation == Answer.UNKNOWN
        },
    )
