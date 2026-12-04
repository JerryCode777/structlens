package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.StructuralSystem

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

        ProfileField.HAS_OPEN_GROUND_FLOOR -> {
            copy(hasOpenGroundFloor = enumValue<Answer>("value", value))
        }

        in HISTORY_FIELDS -> {
            copy(history = history.withAnswer(field, value))
        }

        in SETTING_FIELDS -> {
            withSetting(field, value)
        }

        ProfileField.ROOF_SHAPE -> {
            copy(roofShape = enumValue<RoofShape>("value", value))
        }

        ProfileField.STOREYS_ALIKE -> {
            copy(storeysAlike = enumValue<Answer>("value", value))
        }

        ProfileField.STRUCTURAL_SYSTEM -> {
            copy(structuralSystem = enumValue<StructuralSystem>("value", value))
        }

        ProfileField.COLUMN_SECTION -> {
            copy(memberSizes = memberSizes.withSize(MemberKind.COLUMN, value))
        }

        ProfileField.BEAM_SECTION -> {
            copy(memberSizes = memberSizes.withSize(MemberKind.BEAM, value))
        }

        ProfileField.WALL_THICKNESS -> {
            copy(memberSizes = memberSizes.withSize(MemberKind.WALL, value))
        }

        in CONTEXT_FIELDS -> {
            withContextAnswer(field, value)
        }

        else -> {
            this
        }
    }

/** A declared size in centimetres, as the domain reads it; "UNKNOWN" clears it. Out of range or not a size is rejected. */
private fun MemberSizes.withSize(
    member: MemberKind,
    value: String,
): MemberSizes {
    if (value.equals(InspectionToolbox.UNKNOWN, ignoreCase = true)) return with(member, null)
    val size =
        MemberSizes.canonical(member, value)
            ?: reject(
                ToolRejection.INVALID_VALUE,
                "Expected whole centimetres as the owner said them: two numbers such as 25x40 for a column or a " +
                    "beam, one such as 15 for the thickness of a wall, or UNKNOWN.",
            )
    return with(member, size)
}

/** A country or region. The domain decides what reads as a place name; "UNKNOWN" clears the answer. */
private fun placeName(value: String): String? {
    val name = value.trim()
    if (name.equals(InspectionToolbox.UNKNOWN, ignoreCase = true)) return null
    if (name.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "The place name is empty. Use UNKNOWN to clear it.")
    if (VerdictLanguage.containsVerdict(name)) {
        reject(ToolRejection.VERDICT_NOT_ALLOWED, "A place name cannot state a conclusion about the building.")
    }
    if (!BuildingProfile.isPlaceName(name)) {
        reject(
            ToolRejection.INVALID_VALUE,
            "A place name has letters only, up to ${BuildingProfile.MAX_PLACE_NAME_LENGTH} characters.",
        )
    }
    return name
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
