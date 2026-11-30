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
)
