package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.ProfileField

/** The [ProfileField]s that record [BuildingHistory]: what the owner knows and a photo does not show. */
internal val HISTORY_FIELDS: Set<ProfileField> =
    setOf(
        ProfileField.DAMAGE_NEW_OR_GROWING,
        ProfileField.DAMAGE_FOLLOWED_AN_EVENT,
        ProfileField.DAMAGE_NOTE,
        ProfileField.SUPPORT_REMOVED_OR_OPENED,
        ProfileField.SOMETHING_ABOVE_THE_REMOVAL,
        ProfileField.REMOVAL_NOTE,
        ProfileField.ON_SLOPE_CUT_OR_FILL,
        ProfileField.EXCAVATION_OR_LOST_GROUND_BESIDE,
        ProfileField.HEAVY_LOAD_ADDED,
        ProfileField.ADDED_LOAD_IS_ON_AN_UPPER_FLOOR,
    )

/**
 * Returns the history with one answer replaced by what the owner said, then normalized, so nothing
 * is left over from a question that no longer applies. A follow-up or a note is refused unless its
 * main answer is already "yes": it would have nothing to refer to.
 */
internal fun BuildingHistory.withAnswer(
    field: ProfileField,
    value: String,
): BuildingHistory {
    fun answer() = enumValue<Answer>("value", value)

    fun followUp(main: Answer): Answer {
        requireYes(main)
        return answer()
    }
    return when (field) {
        ProfileField.DAMAGE_NEW_OR_GROWING -> copy(damageNewOrGrowing = answer())
        ProfileField.DAMAGE_FOLLOWED_AN_EVENT -> copy(damageFollowedAnEvent = followUp(damageNewOrGrowing))
        ProfileField.DAMAGE_NOTE -> copy(damageNote = note(value, damageNewOrGrowing))
        ProfileField.SUPPORT_REMOVED_OR_OPENED -> copy(supportRemovedOrOpened = answer())
        ProfileField.SOMETHING_ABOVE_THE_REMOVAL -> copy(somethingAboveTheRemoval = followUp(supportRemovedOrOpened))
        ProfileField.REMOVAL_NOTE -> copy(removalNote = note(value, supportRemovedOrOpened))
        ProfileField.ON_SLOPE_CUT_OR_FILL -> copy(onSlopeCutOrFill = answer())
        ProfileField.EXCAVATION_OR_LOST_GROUND_BESIDE -> copy(excavationOrLostGroundBeside = answer())
        ProfileField.HEAVY_LOAD_ADDED -> copy(heavyLoadAdded = answer())
        ProfileField.ADDED_LOAD_IS_ON_AN_UPPER_FLOOR -> copy(addedLoadIsOnAnUpperFloor = followUp(heavyLoadAdded))
        else -> this
    }.normalized()
}

private fun requireYes(main: Answer) {
    if (main != Answer.YES) {
        reject(
            ToolRejection.INVALID_VALUE,
            "This is a follow-up. It can be recorded only after the owner answered YES to its main question.",
        )
    }
}

/**
 * The owner's own words, kept as a short single-line remark. "UNKNOWN" clears it. It ends up in a
 * finding's text, so it is held to the same rules as any text shown to the owner, and anything that
 * looks like an access key is refused rather than stored.
 */
private fun note(
    value: String,
    main: Answer,
): String? {
    requireYes(main)
    val text = value.replace(CONTROL_OR_SPACE, " ").trim()
    if (text.equals(InspectionToolbox.UNKNOWN, ignoreCase = true)) return null
    if (text.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "The note is empty. Use UNKNOWN to clear it.")
    if (text.length > BuildingHistory.MAX_NOTE_LENGTH) {
        reject(ToolRejection.OUT_OF_RANGE, "A note has at most ${BuildingHistory.MAX_NOTE_LENGTH} characters.")
    }
    if (VerdictLanguage.containsVerdict(text)) {
        reject(
            ToolRejection.VERDICT_NOT_ALLOWED,
            "A note holds only what the owner said happened, not a conclusion about the building.",
        )
    }
    if (KEY_LIKE.containsMatchIn(text)) {
        reject(ToolRejection.INVALID_VALUE, "A note cannot contain an access key or a similar secret.")
    }
    return text
}

private val CONTROL_OR_SPACE = Regex("[\\s\\p{Cntrl}]+")

/** A provider key ("sk-..."), a bearer token, or any unbroken run of 32 or more key characters. */
private val KEY_LIKE = Regex("""(?i)\bsk-[a-z0-9_-]{8,}|\bbearer\s+\S{8,}|[a-z0-9_-]{32,}""")
