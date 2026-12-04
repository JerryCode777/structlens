package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/**
 * What holds the building up, as its owner describes it: its columns and beams, its walls, or both.
 * [UNKNOWN] is a valid, lasting answer.
 *
 * It is the owner's word in plain terms, not an engineering classification, and it is kept beside
 * [BuildingProfile.primaryMaterial] without either being worked out from the other. It is read by the
 * model of the home and printed in the report; no rule reads it.
 */
@Serializable
enum class StructuralSystem {
    /** Columns and beams carry the building; the walls only close it. */
    COLUMNS_AND_BEAMS,

    /** The walls themselves carry the building. */
    BEARING_WALLS,

    /** Both: some parts stand on columns and beams and others on their walls, or the owner sees both at work. */
    BOTH,
    UNKNOWN,
}

/** The kinds of member an owner can declare a typical size for. */
@Serializable
enum class MemberKind { COLUMN, BEAM, WALL }

/**
 * What a pair of lines drawn close together and side by side shows in a sketch, as the owner says.
 * Engineers and owners both draw a wall, a beam, and a wall with a beam on top of it this way, so
 * only the owner's answer tells them apart.
 */
@Serializable
enum class DoubleLineMeaning {
    /** A wall, drawn with its thickness. Nothing is said about a beam. */
    WALL,

    /** A beam between two columns, with no wall under it. */
    BEAM,

    /** A wall with a beam along its top. */
    WALL_WITH_BEAM,
}

/** A straight beam from [a] to [b], in the plan's normalised coordinates. It has no size here: see [MemberSizes]. */
@Serializable
data class ProposedBeam(
    val a: PlanPoint,
    val b: PlanPoint,
)

/**
 * The cross-section of a column or a beam in whole centimetres, as its owner declared it. For a
 * column [widthCm] and [depthCm] are its two sides as seen from above; for a beam [widthCm] is how
 * wide it is and [depthCm] how tall. Declared, never measured, and never compared with anything.
 */
@Serializable
data class SectionCm(
    val widthCm: Int,
    val depthCm: Int,
) {
    /** True when both sides are within [SIDE_RANGE_CM]. */
    val isAcceptable: Boolean get() = widthCm in SIDE_RANGE_CM && depthCm in SIDE_RANGE_CM

    /** The one form a section is stored and compared in: "25x40". */
    fun stored(): String = "${widthCm}x$depthCm"

    companion object {
        /**
         * The sides a section may have, in centimetres. The range only catches slips of the finger,
         * such as metres typed for centimetres. An unvalidated limit of this app: it is not a
         * minimum or a maximum of any standard, and a size inside it is not thereby adequate.
         */
        val SIDE_RANGE_CM: IntRange = 5..200

        private val SECTION =
            Regex("""^(\d{1,3})\s*(?:cm)?\s*(?:x|×|\*|por|by)\s*(\d{1,3})\s*(?:cm)?$""", RegexOption.IGNORE_CASE)

        /**
         * The section [text] says, or null when it is not two whole numbers of centimetres within
         * [SIDE_RANGE_CM]: "25x40", "25 x 40", "25×40 cm", "25 por 40".
         */
        fun parse(text: String): SectionCm? {
            val match = SECTION.matchEntire(text.trim()) ?: return null
            val width = match.groupValues[1].toIntOrNull() ?: return null
            val depth = match.groupValues[2].toIntOrNull() ?: return null
            return SectionCm(width, depth).takeIf { it.isAcceptable }
        }
    }
}

/**
 * The typical sizes the owner declared for the members of the building: one for its columns, one
 * for its beams and one for its walls. Each is null until the owner declares it, and "I don't know"
 * leaves it null: nothing ever fills one in.
 *
 * One value stands for every member of its kind, which is how an owner knows them ("the columns are
 * 25 by 25"). They let the model of the home be drawn nearer to the real thing and they are printed
 * in the report as declared. No rule reads them, and none is compared with a requirement.
 */
@Serializable
data class MemberSizes(
    val column: SectionCm? = null,
    val beam: SectionCm? = null,
    val wallThicknessCm: Int? = null,
) {
    /** True when nothing was declared. */
    val isEmpty: Boolean get() = column == null && beam == null && wallThicknessCm == null

    /** The declared size of [member] in the form it is stored and compared in, or null while it is unknown. */
    fun stored(member: MemberKind): String? =
        when (member) {
            MemberKind.COLUMN -> column?.stored()
            MemberKind.BEAM -> beam?.stored()
            MemberKind.WALL -> wallThicknessCm?.toString()
        }

    /**
     * These sizes with [member] declared as [raw], or cleared when [raw] is null. A [raw] that is
     * not a size of that member (see [canonical]) changes nothing.
     */
    fun with(
        member: MemberKind,
        raw: String?,
    ): MemberSizes {
        val value = raw?.let { canonical(member, it) ?: return this }
        return when (member) {
            MemberKind.COLUMN -> copy(column = value?.let(SectionCm::parse))
            MemberKind.BEAM -> copy(beam = value?.let(SectionCm::parse))
            MemberKind.WALL -> copy(wallThicknessCm = value?.toInt())
        }
    }

    /** These sizes without any that is outside its range, as a file written by hand might hold. */
    fun normalized(): MemberSizes =
        MemberSizes(
            column = column?.takeIf { it.isAcceptable },
            beam = beam?.takeIf { it.isAcceptable },
            wallThicknessCm = wallThicknessCm?.takeIf { it in WALL_THICKNESS_RANGE_CM },
        )

    companion object {
        /**
         * The thickness a wall may be declared with, in centimetres. Like [SectionCm.SIDE_RANGE_CM]
         * it only catches slips of the finger; it is an unvalidated limit of this app and no
         * standard's.
         */
        val WALL_THICKNESS_RANGE_CM: IntRange = 5..150

        private val THICKNESS = Regex("""^(\d{1,3})\s*(?:cm)?$""", RegexOption.IGNORE_CASE)

        /**
         * What the owner typed for the size of [member], in the one form it is stored in, or null
         * when it is not a size that member can have: two whole centimetres for a column or a beam
         * ("25x40"), one for the thickness of a wall ("15"). Language-free, with no unit.
         */
        fun canonical(
            member: MemberKind,
            raw: String,
        ): String? =
            when (member) {
                MemberKind.COLUMN, MemberKind.BEAM -> {
                    SectionCm.parse(raw)?.stored()
                }

                MemberKind.WALL -> {
                    THICKNESS
                        .matchEntire(raw.trim())
                        ?.groupValues
                        ?.get(1)
                        ?.toIntOrNull()
                        ?.takeIf { it in WALL_THICKNESS_RANGE_CM }
                        ?.toString()
                }
            }
    }
}

/**
 * What the owner replied when the app asked the typical size of [member], on the way to a plan. A
 * null [value] means "I don't know": unknown stays unknown. Build one with
 * [PlanInterview.answeringSize], which keeps the value in the form of [MemberSizes.canonical].
 *
 * The app asks these itself, with fixed words, after the model's questions; they are not questions
 * of a model and do not count among them.
 */
@Serializable
data class MemberSizeAnswer(
    val member: MemberKind,
    val value: String? = null,
) {
    /** True when the owner said they do not know. */
    val isUnknown: Boolean get() = value == null
}

/**
 * A size the owner gave while the plan was worked out that differs from the one their details
 * already hold for the same kind of member. Both are the owner's words; neither is preferred here.
 */
data class MemberSizeConflict(
    val member: MemberKind,
    /** What the details say, in the form of [MemberSizes.canonical]. */
    val declared: String,
    /** What the owner answered on the way to the plan, in the same form. */
    val answered: String,
)

/** The profile field that holds the declared size of this kind of member. */
val MemberKind.field: ProfileField
    get() =
        when (this) {
            MemberKind.COLUMN -> ProfileField.COLUMN_SECTION
            MemberKind.BEAM -> ProfileField.BEAM_SECTION
            MemberKind.WALL -> ProfileField.WALL_THICKNESS
        }
