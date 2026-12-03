package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.ContextQuestion
import io.github.jerrycode777.structlens.core.assessment.withAnswer
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.SettlementKind

/** The [ProfileField] that records the answer to each [ContextQuestion]. */
internal val CONTEXT_FIELDS: Map<ProfileField, ContextQuestion> =
    mapOf(
        ProfileField.FLOODS_OR_IS_NEAR_WATER to ContextQuestion.FLOODING_OR_WATER_NEARBY,
        ProfileField.TIMBER_TOUCHES_GROUND_OR_DECAYS to ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY,
        ProfileField.EARTHEN_WALL_BASE_GETS_WET to ContextQuestion.EARTHEN_WALL_BASE_WET,
        ProfileField.HEAVY_ROOF_ON_EARTHEN_WALLS to ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS,
        ProfileField.RUST_NEAR_THE_SEA to ContextQuestion.RUST_NEAR_THE_SEA,
    )

/** The field of [question], the inverse of [CONTEXT_FIELDS]. */
internal fun fieldOf(question: ContextQuestion): ProfileField =
    CONTEXT_FIELDS.entries.first { it.value == question }.key

/**
 * The two parts of the place a model may record: what kind of land the owner says the building is
 * on, and whether it is in a town or in the countryside. Both are a choice from a short list. The
 * names of places are not here: the owner picks those in the app, and nothing typed in a
 * conversation becomes a department or a province.
 */
internal val SETTING_FIELDS: Set<ProfileField> = setOf(ProfileField.GEOGRAPHIC_SETTING, ProfileField.SETTLEMENT_KIND)

/** This profile with the kind of land or the kind of settlement replaced by what the owner said. */
internal fun BuildingProfile.withSetting(
    field: ProfileField,
    value: String,
): BuildingProfile {
    val place = declaredPlace
    return when (field) {
        ProfileField.GEOGRAPHIC_SETTING -> withPlace(place.copy(setting = enumValue<GeographicSetting>("value", value)))
        ProfileField.SETTLEMENT_KIND -> withPlace(place.copy(settlement = enumValue<SettlementKind>("value", value)))
        else -> this
    }
}

/**
 * This profile with the owner's answer to one context question. The answer is refused while the
 * question is not asked for this building: an answer about adobe walls recorded for a concrete
 * building would be kept in the file and say nothing, or worse, start counting later by accident.
 */
internal fun BuildingProfile.withContextAnswer(
    field: ProfileField,
    value: String,
): BuildingProfile {
    val question = CONTEXT_FIELDS[field] ?: return this
    val answer = enumValue<Answer>("value", value)
    if (!question.appliesTo(this)) {
        reject(
            ToolRejection.INVALID_VALUE,
            "This question is not asked for the kind of land and the material declared for this building. " +
                "The inspection status lists the context questions that are.",
        )
    }
    return copy(siteContext = siteContext.withAnswer(question, answer))
}
