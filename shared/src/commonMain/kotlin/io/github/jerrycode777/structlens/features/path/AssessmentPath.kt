package io.github.jerrycode777.structlens.features.path

import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.InspectionPlan
import io.github.jerrycode777.structlens.core.assessment.PhotoRequestReason
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.assessment.showsTheBuilding
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.isConfirmedPlanStale

/** The steps of an assessment, in the one order they are walked. */
enum class PathStepId { PHOTOS, DETAILS, FLOOR_PLAN, FINDINGS, REPORT }

/** Where a step stands. Exactly one step is [NEXT] until every required step is [DONE]. */
enum class StepState {
    DONE,

    /** The step to do now. */
    NEXT,

    /** A required step that comes after the next one. */
    TODO,

    /** A step that may be skipped and has not been done. It is never the next step. */
    OPTIONAL,
}

/** Why a step is in its state, as data. The screens turn it into one line of text. */
sealed interface StepReason {
    /** [taken] photos show the building, out of the [planned] the inspection plan asks for in all. */
    data class Photos(
        val taken: Int,
        val planned: Int,
    ) : StepReason

    /**
     * [missing] of the questions of the details have no answer yet; zero when all are answered.
     * [basicsKnown] is true once the two the screening cannot start without are among the answered:
     * what is still missing is then optional.
     */
    data class Answers(
        val missing: Int,
        val basicsKnown: Boolean = false,
    ) : StepReason

    /**
     * What the owner added of the two optional things: a floor plan [drawn] by hand, and [sheets]
     * of the building's drawings. [drawingsDeclared] is true when the owner said drawings exist.
     */
    data class FloorPlan(
        val drawn: Boolean,
        val sheets: Int = 0,
        val drawingsDeclared: Boolean = false,
        /** True when there is a freehand drawing that has not been read into a plan yet. */
        val startedOnly: Boolean = false,
    ) : StepReason

    /** The rule engine lists [count] things to review. */
    data class ThingsToReview(
        val count: Int,
    ) : StepReason

    /** The report gathers what the findings say for a professional. */
    data object ReportToRead : StepReason
}

/** One step of the path with its state and the reason for it. */
data class PathStep(
    val id: PathStepId,
    val state: StepState,
    val reason: StepReason,
) {
    /** Position in the path, starting at 1. */
    val number: Int get() = id.ordinal + 1
}

/**
 * The path through [assessment]: photos, details, the optional floor plan and drawings, findings, report.
 *
 * Photos are done once one photo shows the building, and the details once the material and the
 * number of storeys are known: the two things the screening cannot start without. The reason line
 * still says how much is left, so "done" never claims the inspection is complete. Findings and the
 * report are done once opened ([visited]) and only when there is a photo behind them.
 *
 * Pure: the same inputs always give the same path.
 */
fun assessmentPath(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    visited: Set<PathStepId> = emptySet(),
    plan: InspectionPlan = inspectionPlanFor(assessment),
): List<PathStep> {
    val profile = assessment.profile
    val taken = assessment.evidence.count { it.showsTheBuilding }
    val stillToTake = plan.requests.count { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED }
    val basicAnswers =
        listOf(profile.hasVerticalExpansion, profile.hasOpenGroundFloor, profile.hasFoundationInformation)
    val missingAnswers =
        basicAnswers.count { it == Answer.UNKNOWN } +
            (if (profile.primaryMaterial == ConstructionMaterial.UNKNOWN) 1 else 0) +
            (if (profile.storeys == null) 1 else 0) +
            (if (profile.declaredPlace.isEmpty) 1 else 0)
    val decisiveFactsKnown = profile.primaryMaterial != ConstructionMaterial.UNKNOWN && profile.storeys != null
    // A plan the rules can read: the grid sketch, or a drawing confirmed and not changed since.
    val planRead =
        assessment.planSketch?.isEmpty == false ||
            (assessment.confirmedPlan != null && !isConfirmedPlanStale(assessment))
    val drawingStarted = assessment.planDrawing != null
    val planDrawn = planRead || drawingStarted
    val sheets = assessment.drawings.size

    val done =
        mapOf(
            PathStepId.PHOTOS to (taken > 0),
            PathStepId.DETAILS to decisiveFactsKnown,
            PathStepId.FLOOR_PLAN to (planDrawn || sheets > 0),
            // Opening the findings or the report of a building nobody has photographed reads nothing:
            // they count as read only once there is a photo behind them.
            PathStepId.FINDINGS to (taken > 0 && PathStepId.FINDINGS in visited),
            PathStepId.REPORT to (taken > 0 && PathStepId.REPORT in visited),
        )
    val reasons =
        mapOf(
            PathStepId.PHOTOS to StepReason.Photos(taken, taken + stillToTake),
            PathStepId.DETAILS to StepReason.Answers(missingAnswers, basicsKnown = decisiveFactsKnown),
            PathStepId.FLOOR_PLAN to
                StepReason.FloorPlan(
                    drawn = planDrawn,
                    sheets = sheets,
                    drawingsDeclared = profile.hasStructuralDrawings == Answer.YES,
                    startedOnly = drawingStarted && !planRead,
                ),
            PathStepId.FINDINGS to StepReason.ThingsToReview(result.findings.size),
            PathStepId.REPORT to StepReason.ReportToRead,
        )
    // The first required step that is not done; the optional floor plan is never it.
    val next = PathStepId.entries.firstOrNull { it != PathStepId.FLOOR_PLAN && done[it] != true }
    return PathStepId.entries.map { id ->
        val state =
            when {
                done[id] == true -> StepState.DONE
                id == PathStepId.FLOOR_PLAN -> StepState.OPTIONAL
                id == next -> StepState.NEXT
                else -> StepState.TODO
            }
        PathStep(id, state, reasons.getValue(id))
    }
}

/** The step to continue with: the next one, or the report once everything is done. */
val List<PathStep>.stepToContinue: PathStep
    get() = firstOrNull { it.state == StepState.NEXT } ?: last()

/** The step after [id] in the fixed order, or null after the last one. */
fun PathStepId.following(): PathStepId? = PathStepId.entries.getOrNull(ordinal + 1)

/** The step before [id] in the fixed order, or null before the first one. */
fun PathStepId.preceding(): PathStepId? = PathStepId.entries.getOrNull(ordinal - 1)
