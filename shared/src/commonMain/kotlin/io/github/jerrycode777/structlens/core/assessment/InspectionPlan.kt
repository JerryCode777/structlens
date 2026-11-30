package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import kotlinx.serialization.Serializable

/** Why the inspection plan asks for a photograph. */
@Serializable
enum class PhotoRequestReason {
    /** No photograph of this subject exists yet. */
    NOT_PHOTOGRAPHED,

    /** Every photograph of this subject was reviewed as unclear or insufficient. */
    RETAKE_NEEDED,
}

/** One photograph the screening still needs, with the reason and how to take it. */
@Serializable
data class PhotoRequest(
    val subject: ElementType,
    val reason: PhotoRequestReason,
    val purpose: String,
    val guidance: String,
)

/**
 * What is still missing to finish the visual part of a screening. Read by the UI and by the AI
 * agent, so both ask the owner for the same things.
 */
@Serializable
data class InspectionPlan(
    val requests: List<PhotoRequest>,
    /** True when a sign of possible immediate danger was reported: nobody should be sent to take photos. */
    val isSuspendedForSafety: Boolean = false,
) {
    /** True only when nothing else is requested and the plan was not cut short for safety. */
    val isComplete: Boolean
        get() = requests.isEmpty() && !isSuspendedForSafety
}

/**
 * Builds the inspection plan for [assessment]. Pure and deterministic: requests always come in the
 * same order, from the general view of the building to its details.
 *
 * A subject counts as covered when at least one of its photographs is sufficient or still waiting
 * for review. The expansion is requested unless the owner declared that there is none; an unknown
 * answer is not treated as "no".
 */
fun inspectionPlanFor(assessment: BuildingAssessment): InspectionPlan {
    if (assessment.observations.any { it.indicator.signalsImmediateDanger }) {
        return InspectionPlan(requests = emptyList(), isSuspendedForSafety = true)
    }
    val photosBySubject = assessment.evidence.groupBy { it.subject }
    val requests =
        PLANNED_SUBJECTS
            .filter { it.subject != ElementType.EXPANSION || assessment.profile.hasVerticalExpansion != Answer.NO }
            .mapNotNull { planned ->
                val photos = photosBySubject[planned.subject].orEmpty()
                val reason =
                    when {
                        photos.isEmpty() -> PhotoRequestReason.NOT_PHOTOGRAPHED
                        photos.all { it.quality in LOW_EVIDENCE_QUALITIES } -> PhotoRequestReason.RETAKE_NEEDED
                        else -> null
                    }
                reason?.let { PhotoRequest(planned.subject, it, planned.purpose, planned.guidance) }
            }
    return InspectionPlan(requests)
}

private data class PlannedSubject(
    val subject: ElementType,
    val purpose: String,
    val guidance: String,
)

private const val SAFE_PLACE = "Take it from a safe, accessible place"

private val PLANNED_SUBJECTS =
    listOf(
        PlannedSubject(
            subject = ElementType.FACADE,
            purpose =
                "Shows the overall shape of the building: number of storeys, openings and whether one " +
                    "storey looks different from the others.",
            guidance = "$SAFE_PLACE across the street, with the whole front of the building in the frame.",
        ),
        PlannedSubject(
            subject = ElementType.COLUMN,
            purpose = "Columns carry the building's weight to the ground, so visible damage in them matters most.",
            guidance = "$SAFE_PLACE, showing a ground-floor column from base to top, and its base up close.",
        ),
        PlannedSubject(
            subject = ElementType.BEAM,
            purpose = "Beams carry the floors to the columns; cracks, sagging or exposed steel show there.",
            guidance = "$SAFE_PLACE, showing a beam along its length and where it meets a column.",
        ),
        PlannedSubject(
            subject = ElementType.WALL,
            purpose = "Walls show crack patterns and whether the masonry is framed by columns and beams.",
            guidance = "$SAFE_PLACE, showing a whole wall including its corners and any window or door.",
        ),
        PlannedSubject(
            subject = ElementType.JOINT,
            purpose = "The meeting point of beams and columns is where damage tends to concentrate.",
            guidance = "$SAFE_PLACE, showing closely where a beam meets a column.",
        ),
        PlannedSubject(
            subject = ElementType.EXPANSION,
            purpose =
                "Added storeys change the load on the original structure; the photo shows how the newer " +
                    "part sits on the older one.",
            guidance = "$SAFE_PLACE, showing the upper storeys and the line where newer and older construction meet.",
        ),
        PlannedSubject(
            subject = ElementType.ADJACENT_BUILDING,
            purpose =
                "Shows how close the neighbouring buildings are and whether their floors line up with " +
                    "this building's floors.",
            guidance = "$SAFE_PLACE in the street, showing the side where this building meets its neighbour.",
        ),
    )
