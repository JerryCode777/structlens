package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** Whether a wall of a [PlanProposal] is on the outside of the building or inside it. */
@Serializable
enum class WallKind { EXTERIOR, INTERIOR }

/** A straight wall from [a] to [b]. It has no thickness and no material: a plan drawn from memory shows neither. */
@Serializable
data class ProposedWall(
    val a: PlanPoint,
    val b: PlanPoint,
    val kind: WallKind,
)

/** What an opening in a wall looks like on the drawing. [UNKNOWN] is a gap that nothing identifies. */
@Serializable
enum class OpeningKind { DOOR, WINDOW, WIDE_OPENING, UNKNOWN }

/**
 * An opening in the wall at [wallIndex] of [PlanProposal.walls]. [from] and [to] say where along
 * that wall it lies, as fractions of its length from its end `a`: 0 is `a`, 1 is `b`.
 */
@Serializable
data class ProposedOpening(
    val wallIndex: Int,
    val from: Double,
    val to: Double,
    val kind: OpeningKind = OpeningKind.UNKNOWN,
)

/**
 * What a [PlanDrawing] is taken to show: the outline of the building, its walls, the openings in
 * them and its columns. Every coordinate is normalised over the drawing's [PlanBox]: the longer side
 * of the drawing runs from 0 to 1 and both directions share that scale, so a proposal keeps the
 * proportions of the drawing and does not depend on how large the owner drew or where.
 *
 * It is a proposal: a reading of ink by a model or by the local tidy, which the owner looks at and
 * confirms or corrects. It carries no dimension, no material and no judgement, and the rule engine
 * does not use it until it is confirmed (see [ConfirmedPlan]).
 */
@Serializable
data class PlanProposal(
    /** The corners of the building's outline, in order, without repeating the first one at the end. */
    val outline: List<PlanPoint> = emptyList(),
    val walls: List<ProposedWall> = emptyList(),
    val openings: List<ProposedOpening> = emptyList(),
    val columns: List<PlanPoint> = emptyList(),
    /** The storey the drawing shows, counted from 1 at the ground, or null when it was not said. */
    val storey: Int? = null,
    /** True when the drawing could not be read as a plan. Nothing else is then proposed. */
    val unreadable: Boolean = false,
) {
    /**
     * Checks this proposal against everything a plan must satisfy and says every way it fails:
     * a closed outline that does not cross itself, every point within 0..1, walls and columns inside
     * the outline or on it, openings on a wall that exists, counts within the limits. A proposal is
     * never corrected here: it is accepted whole or refused with the reasons.
     */
    fun validated(): PlanValidation {
        val failures = planFailuresOf(this)
        return if (failures.isEmpty()) PlanValidation.Valid(this) else PlanValidation.Invalid(failures)
    }

    companion object {
        /** Most corners an outline may have. */
        const val MAX_OUTLINE_POINTS = 64

        /** Most walls a proposal may have. */
        const val MAX_WALLS = 200

        /** Most openings a proposal may have. */
        const val MAX_OPENINGS = 200

        /** Most columns a proposal may have. */
        const val MAX_COLUMNS = 200
    }
}

/** Why a [PlanProposal] is refused. */
@Serializable
enum class PlanFailureKind {
    /** It says the drawing is unreadable and proposes something all the same. */
    UNREADABLE_WITH_CONTENT,

    /** The outline has fewer than three corners, or encloses no area. */
    OUTLINE_NOT_CLOSED,

    /** Two sides of the outline cross, or a corner is repeated. */
    OUTLINE_CROSSES_ITSELF,

    /** A coordinate is not a number or lies outside 0..1. */
    POINT_OUT_OF_RANGE,

    /** A wall has no length. */
    WALL_WITHOUT_LENGTH,

    /** A wall leaves the outline. */
    WALL_OUTSIDE_OUTLINE,

    /** A column is outside the outline. */
    COLUMN_OUTSIDE_OUTLINE,

    /** An opening names a wall that does not exist. */
    OPENING_WITHOUT_WALL,

    /** An opening does not run forwards within its wall: 0 <= from < to <= 1 is required. */
    OPENING_OUT_OF_ITS_WALL,

    /** The storey is not one a building can have here. */
    STOREY_OUT_OF_RANGE,

    /** More corners, walls, openings or columns than a proposal may have. */
    TOO_MANY_ITEMS,
}

/** One reason a proposal is refused, with the position of the offending item in its list where there is one. */
@Serializable
data class PlanFailure(
    val kind: PlanFailureKind,
    val index: Int? = null,
)

/** The outcome of [PlanProposal.validated]. */
sealed interface PlanValidation {
    /** The proposal satisfies every rule of a plan. */
    data class Valid(
        val proposal: PlanProposal,
    ) : PlanValidation

    /** The proposal is refused, for every reason listed. */
    data class Invalid(
        val failures: List<PlanFailure>,
    ) : PlanValidation
}

/** Who the plan the owner confirmed came from. */
@Serializable
enum class PlanProposer {
    /** A model looked at the drawing. */
    AI_INFERENCE,

    /** The app's own deterministic tidy, with no model involved. */
    LOCAL_TIDY,

    /** The owner corrected a proposal by hand before confirming it. */
    OWNER_EDIT,
}

/**
 * The plan the owner confirmed, with who proposed it. It exists only after the owner looked at a
 * proposal and said it shows their home; this is what the rule engine reads.
 *
 * [front] is the owner's street-side mark in the proposal's coordinates, and [drawingFingerprint]
 * identifies the drawing the plan was made from, so a later change of the ink can be noticed
 * instead of silently changing or silently not changing the plan. Build one with [confirmedPlanOf],
 * which fills both in.
 */
@Serializable
data class ConfirmedPlan(
    val proposal: PlanProposal,
    val proposedBy: PlanProposer,
    val front: PlanPoint? = null,
    val drawingFingerprint: Long? = null,
) {
    /** True when the proposal is a readable, valid plan. Anything else is not a plan the engine may read. */
    val isUsable: Boolean
        get() = !proposal.unreadable && proposal.validated() is PlanValidation.Valid
}

/**
 * [proposal] as the confirmed plan of [drawing], or null when it cannot be one: the drawing is
 * empty, or the proposal is unreadable or not a valid plan. Call it when the owner confirms.
 */
fun confirmedPlanOf(
    drawing: PlanDrawing,
    proposal: PlanProposal,
    proposedBy: PlanProposer,
): ConfirmedPlan? {
    val box = drawing.normalisedBox() ?: return null
    if (proposal.unreadable || proposal.validated() !is PlanValidation.Valid) return null
    return ConfirmedPlan(
        proposal = proposal,
        proposedBy = proposedBy,
        front = drawing.frontMarker?.let(box::toNormalised),
        drawingFingerprint = drawing.fingerprint(),
    )
}

/**
 * True when [assessment] has a confirmed plan and its drawing is no longer the one that plan was
 * made from: the ink or the street-side mark changed, or the drawing was removed. The plan is kept
 * as confirmed; the screen can say that the drawing changed since it was interpreted. A plan that
 * does not say which drawing it came from is never reported as stale.
 */
fun isConfirmedPlanStale(assessment: BuildingAssessment): Boolean {
    val made = assessment.confirmedPlan?.drawingFingerprint ?: return false
    return assessment.planDrawing?.fingerprint() != made
}
