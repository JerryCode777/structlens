package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** Aggregate root: everything known about one building screening. Immutable; changes produce copies. */
@Serializable
data class BuildingAssessment(
    val id: String,
    val title: String,
    val profile: BuildingProfile = BuildingProfile(),
    val evidence: List<Evidence> = emptyList(),
    val observations: List<StructuralObservation> = emptyList(),
    /** Questions asked and answers given, in order. Empty for files written before the log existed. */
    val interview: List<InterviewEntry> = emptyList(),
    val isDemo: Boolean = false,
    /** The plan the owner drew on a grid, or null when they drew none. See [PlanSketch] for what it is not. */
    val planSketch: PlanSketch? = null,
    /** Sheets of the building's drawings, as images. Documents, not evidence: see [DrawingSheet]. */
    val drawings: List<DrawingSheet> = emptyList(),
    /** The plan the owner drew freehand, or null when they drew none. Ink only: see [PlanDrawing]. */
    val planDrawing: PlanDrawing? = null,
    /**
     * The plan the owner confirmed from [planDrawing], or null until they confirm one. This, not the
     * ink, is what the rule engine reads. See [isConfirmedPlanStale] for a drawing changed afterwards.
     */
    val confirmedPlan: ConfirmedPlan? = null,
    /**
     * What a model has asked about [planDrawing] and what the owner replied so far, while the plan
     * is being worked out; null when nothing is being asked. Once the owner confirms, it moves into
     * [ConfirmedPlan.interview] and this is cleared.
     */
    val planInterview: PlanInterview? = null,
    /**
     * What the building looks like, for colouring the 3D sketch, or null when nothing is known.
     * Cosmetic only: see [BuildingAppearance].
     */
    val appearance: BuildingAppearance? = null,
)
