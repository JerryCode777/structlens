package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.detectContradictions
import io.github.jerrycode777.structlens.core.assessment.inspectionPlanFor
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Returns the profile with one answer replaced by what the owner said. "UNKNOWN" clears an answer:
 * the owner may say they do not know. Invalid values are rejected, never corrected.
 */
internal fun BuildingProfile.withAnswer(
    field: ProfileField,
    value: String,
): BuildingProfile =
    when (field) {
        ProfileField.COUNTRY -> {
            copy(country = placeName(value))
        }

        ProfileField.REGION -> {
            copy(region = placeName(value))
        }

        ProfileField.STOREYS -> {
            copy(storeys = number(value, BuildingProfile.STOREYS_RANGE))
        }

        ProfileField.APPROXIMATE_AGE_YEARS -> {
            copy(approximateAgeYears = number(value, BuildingProfile.AGE_YEARS_RANGE))
        }

        ProfileField.PRIMARY_MATERIAL -> {
            copy(primaryMaterial = enumValue<ConstructionMaterial>("value", value))
        }

        ProfileField.USE -> {
            copy(use = enumValue<BuildingUse>("value", value))
        }

        ProfileField.HAS_VERTICAL_EXPANSION -> {
            copy(hasVerticalExpansion = enumValue<Answer>("value", value))
        }

        ProfileField.EXPANSION_ASSESSED_BY_ENGINEER -> {
            copy(
                expansionAssessedByEngineer = enumValue<Answer>("value", value),
            )
        }

        ProfileField.HAS_STRUCTURAL_DRAWINGS -> {
            copy(hasStructuralDrawings = enumValue<Answer>("value", value))
        }

        ProfileField.BUILT_WITH_PROFESSIONAL_SUPERVISION -> {
            copy(
                builtWithProfessionalSupervision = enumValue<Answer>("value", value),
            )
        }

        ProfileField.HAS_FOUNDATION_INFORMATION -> {
            copy(
                hasFoundationInformation = enumValue<Answer>("value", value),
            )
        }
    }

private fun placeName(value: String): String? {
    if (value.equals(InspectionToolbox.UNKNOWN, ignoreCase = true)) return null
    if (value.length > InspectionToolbox.MAX_PLACE_NAME ||
        value.any { !it.isLetter() && it !in PLACE_NAME_PUNCTUATION }
    ) {
        reject(
            ToolRejection.INVALID_VALUE,
            "A place name has letters only, up to $InspectionToolbox.MAX_PLACE_NAME characters.",
        )
    }
    return value
}

private fun number(
    value: String,
    range: IntRange,
): Int? {
    if (value.equals(InspectionToolbox.UNKNOWN, ignoreCase = true)) return null
    val number = value.toIntOrNull() ?: reject(ToolRejection.INVALID_VALUE, "Expected a whole number or UNKNOWN.")
    if (number !in
        range
    ) {
        reject(ToolRejection.OUT_OF_RANGE, "Expected a value from ${range.first} to ${range.last}.")
    }
    return number
}

private const val PLACE_NAME_PUNCTUATION = " -'.,"
