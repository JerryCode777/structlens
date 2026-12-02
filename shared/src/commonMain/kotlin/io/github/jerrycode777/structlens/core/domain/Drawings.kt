package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** What a sheet of the building's drawings is. [UNKNOWN] is a valid, lasting answer. */
@Serializable
enum class DrawingKind { ARCHITECTURAL, STRUCTURAL, OTHER, UNKNOWN }

/**
 * Things a sheet can be seen to contain. A closed list: a reading can say that a sheet shows
 * reinforcement details, never what those details are.
 */
@Serializable
enum class DrawingContent {
    GRID_AXES,
    COLUMN_LAYOUT,
    WALL_LAYOUT,
    FOUNDATION_PLAN,
    REINFORCEMENT_DETAILS,
    DIMENSIONS,

    /** A title block that names or carries the stamp of a professional. The name itself is not recorded. */
    PROFESSIONAL_TITLE_BLOCK,
}

/**
 * What an AI model made of a sheet at a glance: what kind of sheet it appears to be, whether it can
 * be read, and which of the listed things it shows. It holds no value taken from the sheet (no bar
 * size, dimension, name or note) and no opinion on the design. It is AI visual analysis and is
 * always shown as such.
 */
@Serializable
data class DrawingReading(
    val apparentKind: DrawingKind,
    val isLegible: Boolean,
    val shows: Set<DrawingContent> = emptySet(),
)

/**
 * One sheet of the building's drawings, kept as an image. A sheet is a document about the building,
 * not a photograph of it: it is never evidence, nothing is observed on it, and it does not count as
 * a photograph of any part of the building.
 *
 * [kind] is what the owner says the sheet is; [reading] is what an AI model made of it, if it was
 * asked. The two are kept apart so a report can say who said what.
 */
@Serializable
data class DrawingSheet(
    val id: String,
    /** Where the image is, relative to the photo folder: "<assessmentId>/<file>". */
    val uri: String,
    val kind: DrawingKind = DrawingKind.UNKNOWN,
    /** The owner's own remark about the sheet, at most [MAX_NOTE_LENGTH] characters. */
    val note: String? = null,
    val reading: DrawingReading? = null,
) {
    /** The owner's word when they gave one, otherwise what the AI reading suggests, otherwise unknown. */
    val effectiveKind: DrawingKind
        get() = kind.takeIf { it != DrawingKind.UNKNOWN } ?: reading?.apparentKind ?: DrawingKind.UNKNOWN

    /** Who [effectiveKind] comes from, or null when nobody has said what the sheet is. */
    val kindSource: InformationSource?
        get() =
            when {
                kind != DrawingKind.UNKNOWN -> InformationSource.OWNER_DECLARED
                effectiveKind != DrawingKind.UNKNOWN -> InformationSource.AI_VISUAL_ANALYSIS
                else -> null
            }

    /** False only when an AI reading found the sheet unreadable. Nobody having looked is not "illegible". */
    val isReadable: Boolean
        get() = reading?.isLegible != false

    companion object {
        const val MAX_NOTE_LENGTH = 200

        /** Most sheets one assessment keeps. */
        const val MAX_SHEETS = 40

        /** [text] as a note: one line, trimmed and capped, or null when nothing is left. */
        fun noteOf(text: String?): String? =
            text
                ?.replace(Regex("[\\s\\p{Cntrl}]+"), " ")
                ?.trim()
                ?.take(MAX_NOTE_LENGTH)
                ?.ifEmpty { null }
    }
}
