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
)
