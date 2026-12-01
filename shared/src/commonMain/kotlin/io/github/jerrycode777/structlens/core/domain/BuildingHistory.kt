package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/**
 * What the owner knows about the building's past and its surroundings and a photograph does not
 * show. Every answer is an owner statement and can stay unknown for good; a follow-up answer only
 * means something while its main answer is "yes". Files written before these questions existed
 * load with everything unknown.
 */
@Serializable
data class BuildingHistory(
    /** A crack or other damage appeared recently or has got bigger. */
    val damageNewOrGrowing: Answer = Answer.UNKNOWN,
    /** Follow-up: it appeared after an event such as an earthquake, heavy rain, an impact, a fire or nearby works. */
    val damageFollowedAnEvent: Answer = Answer.UNKNOWN,
    /** The owner's own words about what the damage is and roughly when it appeared. */
    val damageNote: String? = null,
    /** A wall, a column or a support was removed, or an opening was made after the building was built. */
    val supportRemovedOrOpened: Answer = Answer.UNKNOWN,
    /** Follow-up: there is a floor or a roof above the place where it was removed or opened. */
    val somethingAboveTheRemoval: Answer = Answer.UNKNOWN,
    /** The owner's own words about what was removed or opened. */
    val removalNote: String? = null,
    /** The building is on a slope, at the edge of a cut in the ground, or on filled ground. */
    val onSlopeCutOrFill: Answer = Answer.UNKNOWN,
    /** There is a recent excavation right next to the building, or ground beside it washed away or fell. */
    val excavationOrLostGroundBeside: Answer = Answer.UNKNOWN,
    /** Something heavy was added (a tank, machinery, a heavier roof) or a floor is now used for storage. */
    val heavyLoadAdded: Answer = Answer.UNKNOWN,
    /** Follow-up: it is on an upper floor or on the roof. */
    val addedLoadIsOnAnUpperFloor: Answer = Answer.UNKNOWN,
) {
    /**
     * This history with nothing left over from a question that no longer applies: follow-ups and
     * notes of a main answer that is not "yes" are cleared, and notes are trimmed and capped.
     */
    fun normalized(): BuildingHistory {
        val damage = damageNewOrGrowing == Answer.YES
        val removal = supportRemovedOrOpened == Answer.YES
        val load = heavyLoadAdded == Answer.YES
        return copy(
            damageFollowedAnEvent = if (damage) damageFollowedAnEvent else Answer.UNKNOWN,
            damageNote = damageNote.takeIf { damage }.asNote(),
            somethingAboveTheRemoval = if (removal) somethingAboveTheRemoval else Answer.UNKNOWN,
            removalNote = removalNote.takeIf { removal }.asNote(),
            addedLoadIsOnAnUpperFloor = if (load) addedLoadIsOnAnUpperFloor else Answer.UNKNOWN,
        )
    }

    companion object {
        /** Longest note kept; a note is a short remark, not a report. */
        const val MAX_NOTE_LENGTH = 200

        private fun String?.asNote(): String? = this?.trim()?.take(MAX_NOTE_LENGTH)?.ifEmpty { null }
    }
}
