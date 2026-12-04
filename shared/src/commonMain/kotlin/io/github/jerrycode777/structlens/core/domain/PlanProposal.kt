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
    /**
     * Where the stairs are, one point per flight, inside the outline or on it. A point says that
     * stairs are there and nothing else: not which way they climb, not their size, not what they
     * are made of. Plans made before stairs were part of a plan have none.
     */
    val stairs: List<PlanPoint> = emptyList(),
    /**
     * The beams the drawing shows, each a straight stretch at the top of the storey, inside the
     * outline or on it. A beam says that there is one there and nothing else: not its size (see
     * [MemberSizes]) and not what it is made of. A beam may run where a wall also runs, which is a
     * wall with a beam along its top. Plans made before beams were part of a plan have none.
     */
    val beams: List<ProposedBeam> = emptyList(),
    /** The storey the drawing shows, counted from 1 at the ground, or null when it was not said. */
    val storey: Int? = null,
    /** True when the drawing could not be read as a plan. Nothing else is then proposed. */
    val unreadable: Boolean = false,
) {
    /** The kinds of member this plan shows, which are the ones a typical size is worth asking for. */
    val memberKinds: Set<MemberKind>
        get() =
            buildSet {
                if (columns.isNotEmpty()) add(MemberKind.COLUMN)
                if (beams.isNotEmpty()) add(MemberKind.BEAM)
                if (walls.isNotEmpty()) add(MemberKind.WALL)
            }

    /**
     * Checks this proposal against everything a plan must satisfy and says every way it fails:
     * a closed outline that does not cross itself, every point within 0..1, walls, beams, columns and
     * stairs inside the outline or on it, openings on a wall that exists, counts within the limits. A proposal is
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

        /** Most flights of stairs a proposal may have. */
        const val MAX_STAIRS = 20

        /** Most beams a proposal may have. */
        const val MAX_BEAMS = 200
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

    /** A flight of stairs is outside the outline. */
    STAIRS_OUTSIDE_OUTLINE,

    /** A beam has no length. */
    BEAM_WITHOUT_LENGTH,

    /** A beam leaves the outline. */
    BEAM_OUTSIDE_OUTLINE,

    /** An opening names a wall that does not exist. */
    OPENING_WITHOUT_WALL,

    /** An opening does not run forwards within its wall: 0 <= from < to <= 1 is required. */
    OPENING_OUT_OF_ITS_WALL,

    /** The storey is not one a building can have here. */
    STOREY_OUT_OF_RANGE,

    /** More corners, walls, openings, columns, stairs or beams than a proposal may have. */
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

    /**
     * The app's own deterministic tidy, with no model involved. Nothing produces these any more:
     * a plan is always read by a model that asks the owner what it needs. Kept so that files
     * confirmed before that still load and still say where their plan came from.
     */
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
 * instead of silently changing or silently not changing the plan. [interview] is what the model
 * asked and the owner replied on the way to this plan, and [declaredLengths] are the real lengths
 * the owner gave, on a measure line or in an answer; see [scale]. Build one with [confirmedPlanOf],
 * which fills all of them in. Files confirmed before the interview existed load without either.
 */
@Serializable
data class ConfirmedPlan(
    val proposal: PlanProposal,
    val proposedBy: PlanProposer,
    val front: PlanPoint? = null,
    val drawingFingerprint: Long? = null,
    val interview: PlanInterview? = null,
    val declaredLengths: List<DeclaredLength> = emptyList(),
) {
    /** True when the proposal is a readable, valid plan. Anything else is not a plan the engine may read. */
    val isUsable: Boolean
        get() = !proposal.unreadable && proposal.validated() is PlanValidation.Valid

    /**
     * What the declared lengths say about the real size of this plan: nothing, one size, or two
     * lengths that disagree. Declared by the owner, never taken from the picture.
     */
    fun scale(): PlanScale = planScaleOf(declaredLengths)

    /**
     * This plan with nothing in its interview or its declared lengths that could not have been
     * recorded here. The proposal is not touched: see [isUsable] for that.
     */
    fun normalized(): ConfirmedPlan =
        copy(
            interview = interview?.normalized()?.takeIf { it.exchanges.isNotEmpty() || it.sizes.isNotEmpty() },
            declaredLengths = declaredLengths.filter { it.isAcceptable }.take(MAX_DECLARED_LENGTHS),
        )

    companion object {
        /** Most declared lengths a plan keeps: every measure line and every question. */
        const val MAX_DECLARED_LENGTHS = PlanDrawing.MAX_DIMENSIONS + PlanInterview.MAX_EXCHANGES
    }
}

/**
 * [proposal] as the confirmed plan of [drawing], or null when it cannot be one: the drawing is
 * empty, or the proposal is unreadable or not a valid plan. Call it when the owner confirms, with
 * the [interview] that led to the proposal if there was one; the declared lengths are taken from
 * the drawing's measure lines and from the interview's answers (see [declaredLengthsOf]).
 */
fun confirmedPlanOf(
    drawing: PlanDrawing,
    proposal: PlanProposal,
    proposedBy: PlanProposer,
    interview: PlanInterview? = null,
): ConfirmedPlan? {
    val box = drawing.normalisedBox() ?: return null
    if (proposal.unreadable || proposal.validated() !is PlanValidation.Valid) return null
    return ConfirmedPlan(
        proposal = proposal,
        proposedBy = proposedBy,
        front = drawing.frontMarker?.let(box::toNormalised),
        drawingFingerprint = drawing.fingerprint(),
        interview = interview,
        declaredLengths = declaredLengthsOf(drawing, proposal, interview),
    ).normalized()
}

/**
 * True when [assessment] has a confirmed plan and its drawing is no longer the one that plan was
 * made from: the ink, the street-side mark, a stamp or a measure line changed, or the drawing was
 * removed. The plan is kept
 * as confirmed; the screen can say that the drawing changed since it was interpreted. A plan that
 * does not say which drawing it came from is never reported as stale.
 */
fun isConfirmedPlanStale(assessment: BuildingAssessment): Boolean {
    val made = assessment.confirmedPlan?.drawingFingerprint ?: return false
    return assessment.planDrawing?.fingerprint() != made
}
