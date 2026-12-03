package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** How the outside of a wall looks. It names a look, not what the wall is made of. */
@Serializable
enum class WallFinish { EXPOSED_BRICK, PLASTERED, PAINTED }

/**
 * A colour of the building, with where it comes from: [InformationSource.OWNER_DECLARED] when the
 * owner picked it, or [InformationSource.AI_VISUAL_ANALYSIS] with the photograph [evidenceId] a
 * model took it from. [rgb] is plain red, green and blue, 0xRRGGBB, without transparency.
 */
@Serializable
data class AppearanceColour(
    val rgb: Int,
    val source: InformationSource,
    val evidenceId: String? = null,
) {
    /** True when the colour is one and its source is told in full. */
    val isValid: Boolean get() = rgb in 0..MAX_RGB && isAppearanceSource(source, evidenceId)

    companion object {
        /** White: the largest value a colour may have. */
        const val MAX_RGB = 0xFFFFFF

        /** A colour the owner picked. */
        fun chosenByOwner(rgb: Int) = AppearanceColour(rgb, InformationSource.OWNER_DECLARED)

        /** A colour a model took from the photograph [evidenceId]. */
        fun seenInPhoto(
            rgb: Int,
            evidenceId: String,
        ) = AppearanceColour(rgb, InformationSource.AI_VISUAL_ANALYSIS, evidenceId)
    }
}

/** A wall finish with where it comes from, like [AppearanceColour]. */
@Serializable
data class AppearanceFinish(
    val finish: WallFinish,
    val source: InformationSource,
    val evidenceId: String? = null,
) {
    /** True when its source is told in full. */
    val isValid: Boolean get() = isAppearanceSource(source, evidenceId)

    companion object {
        /** A finish the owner picked. */
        fun chosenByOwner(finish: WallFinish) = AppearanceFinish(finish, InformationSource.OWNER_DECLARED)

        /** A finish a model saw in the photograph [evidenceId]. */
        fun seenInPhoto(
            finish: WallFinish,
            evidenceId: String,
        ) = AppearanceFinish(finish, InformationSource.AI_VISUAL_ANALYSIS, evidenceId)
    }
}

/** The owner picks without a photograph; a model always names the photograph it looked at. */
private fun isAppearanceSource(
    source: InformationSource,
    evidenceId: String?,
): Boolean =
    when (source) {
        InformationSource.OWNER_DECLARED -> evidenceId == null
        InformationSource.AI_VISUAL_ANALYSIS -> !evidenceId.isNullOrBlank()
        InformationSource.AI_INFERENCE, InformationSource.RULE_ENGINE -> false
    }

/**
 * What the building looks like, so the 3D sketch can resemble the real house: a few colours and
 * wall finishes, each optional. A slot that is null is unknown, and the sketch keeps its neutral
 * colour there; nothing is guessed.
 *
 * It is cosmetic and nothing else. No rule, finding, inspection plan or report reads it, and a
 * finish says nothing about the material or the state of a wall: a model reports what it sees of
 * the structure as observations, never here.
 */
@Serializable
data class BuildingAppearance(
    /** The colour of the outside walls of the whole building. */
    val wallColour: AppearanceColour? = null,
    val roofColour: AppearanceColour? = null,
    val doorColour: AppearanceColour? = null,
    val windowFrameColour: AppearanceColour? = null,
    /** The finish of the outside walls of the whole building. */
    val wallFinish: AppearanceFinish? = null,
    /** Wall colours of single storeys, counted from 1 at the ground, where one differs from [wallColour]. */
    val storeyWallColours: Map<Int, AppearanceColour> = emptyMap(),
    /** Wall finishes of single storeys, counted from 1 at the ground, where one differs from [wallFinish]. */
    val storeyWallFinishes: Map<Int, AppearanceFinish> = emptyMap(),
) {
    /** True when nothing is known about the look of the building. */
    val isEmpty: Boolean get() = this == BuildingAppearance()

    /** The wall colour of [storey]: its own if it has one, else the building's, else null (unknown). */
    fun wallColourOf(storey: Int): AppearanceColour? = storeyWallColours[storey] ?: wallColour

    /** The wall finish of [storey]: its own if it has one, else the building's, else null (unknown). */
    fun wallFinishOf(storey: Int): AppearanceFinish? = storeyWallFinishes[storey] ?: wallFinish

    /**
     * This appearance with every slot that is not valid emptied: a colour out of range, a source
     * that is not the owner or a photograph, a storey outside [BuildingProfile.STOREYS_RANGE], and,
     * when [evidenceIds] is given, anything taken from a photograph that is not among them.
     */
    fun normalized(evidenceIds: Set<String>? = null): BuildingAppearance {
        fun known(evidenceId: String?) = evidenceId == null || evidenceIds == null || evidenceId in evidenceIds

        fun AppearanceColour.kept() = takeIf { isValid && known(evidenceId) }

        fun AppearanceFinish.kept() = takeIf { isValid && known(evidenceId) }
        return BuildingAppearance(
            wallColour = wallColour?.kept(),
            roofColour = roofColour?.kept(),
            doorColour = doorColour?.kept(),
            windowFrameColour = windowFrameColour?.kept(),
            wallFinish = wallFinish?.kept(),
            storeyWallColours =
                storeyWallColours.filter { (storey, colour) ->
                    storey in BuildingProfile.STOREYS_RANGE && colour.kept() != null
                },
            storeyWallFinishes =
                storeyWallFinishes.filter { (storey, finish) ->
                    storey in BuildingProfile.STOREYS_RANGE && finish.kept() != null
                },
        )
    }

    /** This appearance without what was taken from the photograph [evidenceId]. What the owner picked stays. */
    fun withoutEvidence(evidenceId: String): BuildingAppearance =
        mapped(
            colour = { it.takeUnless { colour -> colour.evidenceId == evidenceId } },
            finish = { it.takeUnless { finish -> finish.evidenceId == evidenceId } },
        )

    /**
     * This appearance with every photograph id replaced through [newIds], for a copy whose
     * photographs got new ids. What was taken from a photograph that has no new id is dropped.
     */
    fun withEvidenceIds(newIds: Map<String, String>): BuildingAppearance =
        mapped(
            colour = { value ->
                if (value.evidenceId == null) value else newIds[value.evidenceId]?.let { value.copy(evidenceId = it) }
            },
            finish = { value ->
                if (value.evidenceId == null) value else newIds[value.evidenceId]?.let { value.copy(evidenceId = it) }
            },
        )

    private fun mapped(
        colour: (AppearanceColour) -> AppearanceColour?,
        finish: (AppearanceFinish) -> AppearanceFinish?,
    ): BuildingAppearance =
        BuildingAppearance(
            wallColour = wallColour?.let(colour),
            roofColour = roofColour?.let(colour),
            doorColour = doorColour?.let(colour),
            windowFrameColour = windowFrameColour?.let(colour),
            wallFinish = wallFinish?.let(finish),
            storeyWallColours =
                storeyWallColours.mapNotNull { (storey, value) -> colour(value)?.let { storey to it } }.toMap(),
            storeyWallFinishes =
                storeyWallFinishes.mapNotNull { (storey, value) -> finish(value)?.let { storey to it } }.toMap(),
        )
}
