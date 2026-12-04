package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** Who put a question to the owner. */
@Serializable
enum class Interviewer {
    /** A fixed question of the app, such as a field of the profile form. */
    APP,

    /** A follow-up question chosen by the AI agent. */
    AI_AGENT,
}

/** The answerable fields of [BuildingProfile], so a record can say which one an answer changed. */
@Serializable
enum class ProfileField {
    COUNTRY,
    REGION,
    STOREYS,
    APPROXIMATE_AGE_YEARS,
    PRIMARY_MATERIAL,
    USE,
    HAS_VERTICAL_EXPANSION,
    EXPANSION_ASSESSED_BY_ENGINEER,
    HAS_STRUCTURAL_DRAWINGS,
    BUILT_WITH_PROFESSIONAL_SUPERVISION,
    HAS_FOUNDATION_INFORMATION,

    // The answers of [BuildingHistory]. A follow-up or a note belongs to the main answer before it.
    DAMAGE_NEW_OR_GROWING,
    DAMAGE_FOLLOWED_AN_EVENT,
    DAMAGE_NOTE,
    SUPPORT_REMOVED_OR_OPENED,
    SOMETHING_ABOVE_THE_REMOVAL,
    REMOVAL_NOTE,
    ON_SLOPE_CUT_OR_FILL,
    EXCAVATION_OR_LOST_GROUND_BESIDE,
    HEAVY_LOAD_ADDED,
    ADDED_LOAD_IS_ON_AN_UPPER_FLOOR,

    // [BuildingProfile.hasOpenGroundFloor]. Added last so that recorded logs keep reading the same.
    HAS_OPEN_GROUND_FLOOR,

    // The kind of land and of settlement in [BuildingLocation], each a choice from a short list.
    // The names of places are not answerable fields: they are picked in the app.
    GEOGRAPHIC_SETTING,
    SETTLEMENT_KIND,

    // The answers of [SiteContext], one per context question.
    FLOODS_OR_IS_NEAR_WATER,
    TIMBER_TOUCHES_GROUND_OR_DECAYS,
    EARTHEN_WALL_BASE_GETS_WET,
    HEAVY_ROOF_ON_EARTHEN_WALLS,
    RUST_NEAR_THE_SEA,

    // [BuildingProfile.roofShape], a choice from a short list. Only the model of the home uses it.
    ROOF_SHAPE,

    // [BuildingProfile.storeysAlike]: yes, no or unknown. Only the model of the home uses it.
    STOREYS_ALIKE,

    // [BuildingProfile.structuralSystem], a choice from a short list. The model of the home and the
    // report show it; no rule reads it.
    STRUCTURAL_SYSTEM,

    // The typical sizes of [BuildingProfile.memberSizes], in centimetres: two numbers for a section,
    // one for the thickness of a wall. Shown, never judged.
    COLUMN_SECTION,
    BEAM_SECTION,
    WALL_THICKNESS,
}

/**
 * One question of the interview and what came of it. The log is append-only and ordered: it shows
 * how each piece of the assessment was obtained, and it is never an input of the rule engine.
 */
@Serializable
data class InterviewEntry(
    val id: String,
    val askedBy: Interviewer,
    val question: String,
    /** The answer in the owner's words, or null while the question is unanswered or was skipped. */
    val answer: String? = null,
    /** Where the answer came from; null while there is no answer. */
    val answerSource: InformationSource? = null,
    /** Profile fields that were set from this answer. */
    val changedProfileFields: Set<ProfileField> = emptySet(),
    /** Observations that were added or replaced because of this answer. */
    val changedObservationIds: List<String> = emptyList(),
    /**
     * Set when this entry is the owner asking about one finding and [answer] is the explanation
     * given. Such entries are a record only: they are never replayed into the interview.
     */
    val findingId: String? = null,
) {
    val isAnswered: Boolean
        get() = answer != null
}
