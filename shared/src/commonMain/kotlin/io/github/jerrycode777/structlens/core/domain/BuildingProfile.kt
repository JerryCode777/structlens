package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** A yes/no fact that the owner may legitimately not know. Unknown is never coerced to a guess. */
@Serializable
enum class Answer { YES, NO, UNKNOWN }

@Serializable
enum class ConstructionMaterial {
    REINFORCED_CONCRETE,
    CONFINED_MASONRY,
    UNREINFORCED_MASONRY,
    ADOBE,
    TIMBER,
    STEEL,
    UNKNOWN,
}

@Serializable
enum class BuildingUse { RESIDENTIAL, MIXED_USE, COMMERCIAL, OTHER, UNKNOWN }

/** What the owner declared about the building. Every field can stay unknown. */
@Serializable
data class BuildingProfile(
    val country: String? = null,
    val region: String? = null,
    val storeys: Int? = null,
    val approximateAgeYears: Int? = null,
    val primaryMaterial: ConstructionMaterial = ConstructionMaterial.UNKNOWN,
    val use: BuildingUse = BuildingUse.UNKNOWN,
    val hasVerticalExpansion: Answer = Answer.UNKNOWN,
    val expansionAssessedByEngineer: Answer = Answer.UNKNOWN,
    val hasStructuralDrawings: Answer = Answer.UNKNOWN,
    val builtWithProfessionalSupervision: Answer = Answer.UNKNOWN,
    val hasFoundationInformation: Answer = Answer.UNKNOWN,
)
