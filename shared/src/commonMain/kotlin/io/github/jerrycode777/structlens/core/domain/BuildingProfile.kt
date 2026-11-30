package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** A yes/no fact that the owner may legitimately not know. Unknown is never coerced to a guess. */
@Serializable
enum class Answer { YES, NO, UNKNOWN }

/** Main structural material as declared by the owner. [UNKNOWN] is a valid, lasting answer. */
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

/** What the building is used for. [UNKNOWN] is a valid, lasting answer. */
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
) {
    /** True when every declared number is inside its accepted range. Unknown values are always valid. */
    val hasValidNumbers: Boolean
        get() = isValidStoreys(storeys) && isValidAgeYears(approximateAgeYears)

    companion object {
        /** Storeys a home in scope of this screening can have. Taller buildings are out of scope. */
        val STOREYS_RANGE: IntRange = 1..10

        /** Accepted approximate age of a building, in years. */
        val AGE_YEARS_RANGE: IntRange = 0..300

        /** Null means "unknown" and is valid; a number must be inside [STOREYS_RANGE]. */
        fun isValidStoreys(storeys: Int?): Boolean = storeys == null || storeys in STOREYS_RANGE

        /** Null means "unknown" and is valid; a number must be inside [AGE_YEARS_RANGE]. */
        fun isValidAgeYears(ageYears: Int?): Boolean = ageYears == null || ageYears in AGE_YEARS_RANGE
    }
}
