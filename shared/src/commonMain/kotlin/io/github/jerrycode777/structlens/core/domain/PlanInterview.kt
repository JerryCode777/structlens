package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable
import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

/** What kind of answer a [PlanQuestion] takes. */
@Serializable
enum class PlanQuestionKind {
    /** A whole number of things, such as columns. */
    COUNT,

    /** A length in metres, as the owner knows or measured it. */
    LENGTH_METRES,

    /** Yes or no. */
    YES_NO,

    /** One of the question's [PlanQuestion.choices]. */
    CHOICE,

    /** A few words of the owner's own. They are kept as words and never read as data. */
    FREE_TEXT,
}

/**
 * A fact about the building that a question about the drawing may settle, when the model asks it on
 * purpose. The list is short and closed: an answer to any other question is a record and changes
 * nothing. Each subject fixes the kind of question that may carry it, so the owner's reply is typed
 * and nothing is read out of free words.
 */
@Serializable
enum class PlanQuestionSubject(
    /** The profile answer this subject is, or null for an answer that only tells how to read the drawing. */
    val field: ProfileField?,
    /** The only kind of question that may ask about it. */
    val kind: PlanQuestionKind,
) {
    /** How many storeys the building has: a count within [BuildingProfile.STOREYS_RANGE]. */
    STOREYS(ProfileField.STOREYS, PlanQuestionKind.COUNT),

    /** Whether the roof is flat or sloped: a choice between [ROOF_SHAPE_CHOICES], shown in the owner's language. */
    ROOF_SHAPE(ProfileField.ROOF_SHAPE, PlanQuestionKind.CHOICE),

    /** Whether the other storeys have the same walls as the one drawn: yes or no. */
    STOREYS_ALIKE(ProfileField.STOREYS_ALIKE, PlanQuestionKind.YES_NO),

    /**
     * What holds the building up: a choice between [STRUCTURAL_SYSTEM_CHOICES], shown to the owner in
     * plain words of their language.
     */
    STRUCTURAL_SYSTEM(ProfileField.STRUCTURAL_SYSTEM, PlanQuestionKind.CHOICE),

    /**
     * What the pairs of lines drawn side by side in the sketch are: a choice between
     * [DOUBLE_LINE_CHOICES]. It is not a fact of the profile ([field] is null): the answer tells the
     * reader of the drawing whether those lines are walls, beams, or walls with a beam on top, and so
     * what goes into [PlanProposal.walls] and [PlanProposal.beams].
     */
    DOUBLE_LINES(null, PlanQuestionKind.CHOICE),
    ;

    /**
     * The choices a question about this subject offers, as they are stored: language-free names
     * that the app shows in the owner's words. Empty for a subject that is not a choice.
     */
    val choices: List<String>
        get() =
            when (this) {
                ROOF_SHAPE -> ROOF_SHAPE_CHOICES
                STRUCTURAL_SYSTEM -> STRUCTURAL_SYSTEM_CHOICES
                DOUBLE_LINES -> DOUBLE_LINE_CHOICES
                STOREYS, STOREYS_ALIKE -> emptyList()
            }

    companion object {
        /** The choices of a question about what holds the building up: the names of [StructuralSystem] but unknown. */
        val STRUCTURAL_SYSTEM_CHOICES: List<String> =
            listOf(
                StructuralSystem.COLUMNS_AND_BEAMS.name,
                StructuralSystem.BEARING_WALLS.name,
                StructuralSystem.BOTH.name,
            )

        /** The choices of a question about the double lines of a sketch: the names of [DoubleLineMeaning]. */
        val DOUBLE_LINE_CHOICES: List<String> = DoubleLineMeaning.entries.map { it.name }

        /** The two choices of a question about the roof, as they are stored: the names of [RoofShape]. */
        val ROOF_SHAPE_CHOICES: List<String> = listOf(RoofShape.FLAT.name, RoofShape.SLOPED.name)
    }
}

/** A straight stretch of the plan from [a] to [b], in the plan's normalised coordinates. */
@Serializable
data class PlanSegment(
    val a: PlanPoint,
    val b: PlanPoint,
) {
    /**
     * True when the stretch can be shown on the drawing: two different ends, both numbers and both
     * within [MARGIN] of the drawing's 0..1.
     */
    val isDrawable: Boolean
        get() = a != b && listOf(a.x, a.y, b.x, b.y).all { it.isFinite() && it in -MARGIN..1.0 + MARGIN }

    companion object {
        /** How far outside the drawing's 0..1 an end may lie: a model's stretch is rarely exact. */
        const val MARGIN = 0.05
    }
}

/**
 * One thing a model asks the owner about their drawing before it proposes a plan. Questions come
 * before any proposal exists, so a question about a wall says which one with [wall], the stretch of
 * the drawing it means, which the screen can highlight.
 *
 * [wallIndex] is not the model's to write: it is filled in when the proposal arrives, with the wall
 * of the proposal that matches [wall], and kept in step when the owner edits the proposal. A length
 * answered for a question with a [wallIndex] becomes a declared length of the confirmed plan (see
 * [declaredLengthsOf]); without one, the answer is kept as an answer and declares no length.
 *
 * [answers] says that the reply is also an answer of the building's profile: see
 * [PlanQuestionSubject] and [withPlanAnswers]. Without it a reply is only a record.
 *
 * The question is the model's; only the answer is information about the building.
 */
@Serializable
data class PlanQuestion(
    val id: String,
    val text: String,
    val kind: PlanQuestionKind,
    val choices: List<String> = emptyList(),
    val wallIndex: Int? = null,
    val wall: PlanSegment? = null,
    val answers: PlanQuestionSubject? = null,
) {
    /**
     * True when the question can be put to the owner: a short id without spaces, one line of text
     * within [MAX_TEXT_LENGTH], between two and [MAX_CHOICES] distinct choices for a [PlanQuestionKind.CHOICE]
     * and none for any other kind, a wall index that is not negative, and a [wall] that
     * can be shown (see [PlanSegment.isDrawable]). A question that [answers] a subject must be of
     * that subject's kind, and one whose subject is a choice must offer exactly that subject's
     * [PlanQuestionSubject.choices].
     */
    val isAskable: Boolean
        get() =
            id.isNotEmpty() &&
                id.length <= MAX_ID_LENGTH &&
                id.none { it.isWhitespace() || it.isISOControl() } &&
                text.isOneLineWithin(MAX_TEXT_LENGTH) &&
                (wallIndex == null || wallIndex >= 0) &&
                (wall == null || wall.isDrawable) &&
                (answers == null || answers.kind == kind) &&
                (answers == null || answers.choices.isEmpty() || choices == answers.choices) &&
                if (kind == PlanQuestionKind.CHOICE) {
                    choices.size in 2..MAX_CHOICES &&
                        choices.distinct().size == choices.size &&
                        choices.all { it.isOneLineWithin(MAX_CHOICE_LENGTH) }
                } else {
                    choices.isEmpty()
                }

    /**
     * The owner's answer to this question in the one form it is stored in, or null when [raw] is not
     * an answer this question takes. A null [raw] is the owner saying they do not know: it is a
     * valid answer, stored as unknown, and never replaced by a guess.
     *
     * A count is a whole number from 0 to [MAX_COUNT]; a length is read by
     * [PlanDimension.parseMetres]; yes or no is [PlanAnswer.YES] or [PlanAnswer.NO]; a choice is one
     * of [choices], exactly; free text is one line of at most [MAX_FREE_TEXT_LENGTH] characters. A
     * question that [answers] the number of storeys takes only a count a building can have.
     */
    fun answerOf(raw: String?): PlanAnswer? {
        if (raw == null) return PlanAnswer(id, null)
        val text = raw.trim()
        val value =
            when (kind) {
                PlanQuestionKind.COUNT -> {
                    text
                        .takeIf { it.length in 1..COUNT_DIGITS && it.all(Char::isDigit) }
                        ?.toIntOrNull()
                        ?.takeIf { it <= MAX_COUNT }
                        ?.takeIf { answers != PlanQuestionSubject.STOREYS || BuildingProfile.isValidStoreys(it) }
                        ?.toString()
                }

                PlanQuestionKind.LENGTH_METRES -> {
                    PlanDimension.parseMetres(text)?.toString()
                }

                PlanQuestionKind.YES_NO -> {
                    text.lowercase().takeIf { it == PlanAnswer.YES || it == PlanAnswer.NO }
                }

                PlanQuestionKind.CHOICE -> {
                    text.takeIf { it in choices }
                }

                PlanQuestionKind.FREE_TEXT -> {
                    text
                        .replace(LINE_BREAKS_AND_CONTROLS, " ")
                        .take(MAX_FREE_TEXT_LENGTH)
                        .trim()
                        .takeIf { it.isNotEmpty() }
                }
            }
        return value?.let { PlanAnswer(id, it) }
    }

    companion object {
        /** Longest id a question may have. */
        const val MAX_ID_LENGTH = 40

        /** Longest text a question may have. */
        const val MAX_TEXT_LENGTH = 200

        /** Most choices a question may offer. */
        const val MAX_CHOICES = 6

        /** Longest text one choice may have. */
        const val MAX_CHOICE_LENGTH = 40

        /** Largest count an answer may give. It only catches slips of the finger. */
        const val MAX_COUNT = 500

        /** Longest free-text answer that is kept. */
        const val MAX_FREE_TEXT_LENGTH = 200

        private const val COUNT_DIGITS = 3
        private val LINE_BREAKS_AND_CONTROLS = Regex("[\\s\\p{Cntrl}]+")

        private fun String.isOneLineWithin(limit: Int): Boolean =
            isNotBlank() && length <= limit && none { it == '\n' || it == '\r' || it.isISOControl() }
    }
}

/**
 * What the owner answered to the question with [questionId]. A null [value] means "I don't know":
 * unknown stays unknown, and nothing fills it in. Build one with [PlanQuestion.answerOf], which
 * keeps every value in one form per kind of question.
 */
@Serializable
data class PlanAnswer(
    val questionId: String,
    val value: String? = null,
) {
    /** True when the owner said they do not know. */
    val isUnknown: Boolean get() = value == null

    // YES and NO are words of Objective-C: under those names the header of the iOS framework does
    // not compile, so each has another name there. Kotlin code sees no difference.
    @OptIn(ExperimentalObjCName::class)
    companion object {
        /** The stored value of a yes. */
        @ObjCName("yesValue")
        const val YES = "yes"

        /** The stored value of a no. */
        @ObjCName("noValue")
        const val NO = "no"
    }
}

/** A question and, once the owner has replied, their answer. A null [answer] is a question still waiting. */
@Serializable
data class PlanExchange(
    val question: PlanQuestion,
    val answer: PlanAnswer? = null,
) {
    /** The answered count, or null when the question is not a count, waits, or was answered "I don't know". */
    val count: Int? get() = valueOf(PlanQuestionKind.COUNT)?.toIntOrNull()

    /** The answered length in metres, or null when there is none. */
    val metres: Double?
        get() = valueOf(PlanQuestionKind.LENGTH_METRES)?.toDoubleOrNull()?.takeIf(PlanDimension::isAcceptable)

    /** True for yes, false for no, null when there is neither. */
    val yesNo: Boolean?
        get() =
            when (valueOf(PlanQuestionKind.YES_NO)) {
                PlanAnswer.YES -> true
                PlanAnswer.NO -> false
                else -> null
            }

    /** The answered choice, or null when the question is not a choice, waits, or was answered "I don't know". */
    val choice: String? get() = valueOf(PlanQuestionKind.CHOICE)?.takeIf { it in question.choices }

    private fun valueOf(kind: PlanQuestionKind): String? = answer?.value?.takeIf { question.kind == kind }
}

/**
 * What a model asked the owner about their drawing and what the owner replied, in the order asked.
 * It is kept on the assessment while the plan is being worked out and inside the [ConfirmedPlan]
 * once the owner confirms, so a report can show what was asked and what was declared.
 *
 * The questions come from a model and the answers from the owner. Like the interview log, it is a
 * record: the rule engine does not read it.
 *
 * [sizes] are the typical sizes of columns, beams and walls, which the app asks itself after the
 * model's questions (see [MemberSizeAnswer]). They do not count among the [exchanges].
 */
@Serializable
data class PlanInterview(
    val exchanges: List<PlanExchange> = emptyList(),
    val sizes: List<MemberSizeAnswer> = emptyList(),
) {
    /** The questions the owner has not replied to yet. "I don't know" is a reply. */
    val pending: List<PlanQuestion> get() = exchanges.filter { it.answer == null }.map { it.question }

    /** True when no question waits for a reply. */
    val isComplete: Boolean get() = exchanges.all { it.answer != null }

    /**
     * This interview with [question] added at the end, or null when it cannot be asked: it is not
     * askable (see [PlanQuestion.isAskable]), its id was already used, or [MAX_EXCHANGES] questions
     * have been asked.
     */
    fun asking(question: PlanQuestion): PlanInterview? {
        if (!question.isAskable || exchanges.size >= MAX_EXCHANGES) return null
        if (exchanges.any { it.question.id == question.id }) return null
        return copy(exchanges = exchanges + PlanExchange(question))
    }

    /**
     * This interview with the reply [raw] to the question [questionId], or null when there is no
     * such question or [raw] is not an answer it takes. A null [raw] records "I don't know". A
     * question may be answered again; the last reply is the one kept.
     */
    fun answering(
        questionId: String,
        raw: String?,
    ): PlanInterview? {
        val index = exchanges.indexOfFirst { it.question.id == questionId }
        if (index == -1) return null
        val answer = exchanges[index].question.answerOf(raw) ?: return null
        return copy(exchanges = exchanges.toMutableList().also { it[index] = it[index].copy(answer = answer) })
    }

    /**
     * What the owner said the double lines of the sketch are, or null when it was not asked, still
     * waits or was answered "I don't know". See [PlanQuestionSubject.DOUBLE_LINES].
     */
    val doubleLines: DoubleLineMeaning?
        get() =
            exchanges
                .firstOrNull { it.question.answers == PlanQuestionSubject.DOUBLE_LINES && it.question.isAskable }
                ?.choice
                ?.let { stored -> DoubleLineMeaning.entries.firstOrNull { it.name == stored } }

    /** What the owner replied about the size of [member], or null while the app has not had a reply. */
    fun sizeOf(member: MemberKind): MemberSizeAnswer? = sizes.firstOrNull { it.member == member }

    /**
     * This interview with the reply [raw] about the typical size of [member], or null when [raw] is
     * not a size that member can have (see [MemberSizes.canonical]). A null [raw] records "I don't
     * know". A member may be answered again; the last reply is the one kept.
     */
    fun answeringSize(
        member: MemberKind,
        raw: String?,
    ): PlanInterview? {
        val value = raw?.let { MemberSizes.canonical(member, it) ?: return null }
        return copy(sizes = sizes.filter { it.member != member } + MemberSizeAnswer(member, value))
    }

    /**
     * This interview with nothing that could not have been asked or answered here: questions that
     * are not askable or repeat an id are dropped, at most [MAX_EXCHANGES] are kept, and an answer
     * its question does not take is removed, which leaves that question waiting. Of the sizes, one
     * reply is kept for each kind of member, and one that is not a size is dropped.
     */
    fun normalized(): PlanInterview {
        val seen = mutableSetOf<String>()
        val kept =
            exchanges
                .asSequence()
                .filter { it.question.isAskable && seen.add(it.question.id) }
                .take(MAX_EXCHANGES)
                .map { exchange ->
                    val given = exchange.answer
                    val answer =
                        when {
                            given == null -> null
                            given.questionId != exchange.question.id -> null
                            else -> exchange.question.answerOf(given.value)
                        }
                    exchange.copy(answer = answer)
                }.toList()
        val members = mutableSetOf<MemberKind>()
        val sized =
            sizes.filter { reply ->
                (reply.value == null || MemberSizes.canonical(reply.member, reply.value) == reply.value) &&
                    members.add(reply.member)
            }
        return PlanInterview(kept, sized)
    }

    companion object {
        /** Most questions one plan may take. A drawing that needs more than this needs redrawing, not more questions. */
        const val MAX_EXCHANGES = 12
    }
}

/** Where a declared length comes from. Either way it is the owner's word. */
@Serializable
enum class DeclaredLengthSource {
    /** The owner typed it on a measure line of the drawing. */
    MEASURE_LINE,

    /** The owner gave it in answer to a question about a wall. */
    INTERVIEW_ANSWER,
}

/**
 * A real length the owner declared for the stretch from [a] to [b] of the plan, both in the plan's
 * normalised coordinates (a measure line drawn beside the building may lie outside 0..1). It is
 * declared, never measured from the picture.
 */
@Serializable
data class DeclaredLength(
    val a: PlanPoint,
    val b: PlanPoint,
    val metres: Double,
    val source: DeclaredLengthSource,
    /** The question it answers, for a length that came from the interview. */
    val questionId: String? = null,
) {
    /** How long the stretch is on the plan, in plan units (the longer side of the drawing is 1). */
    val drawnLength: Double get() = distance(a, b)

    /** Metres per plan unit according to this length alone, or null when the stretch has no length on the plan. */
    val metresPerUnit: Double?
        get() = drawnLength.takeIf { it > MIN_DRAWN_LENGTH }?.let { metres / it }

    /** True when it can be stored: finite ends and an acceptable length. */
    val isAcceptable: Boolean
        get() = listOf(a.x, a.y, b.x, b.y).all { it.isFinite() } && PlanDimension.isAcceptable(metres)

    companion object {
        /** A stretch shorter than this on the plan is a dot: it cannot say how large the plan is. */
        const val MIN_DRAWN_LENGTH = 0.01
    }
}

/**
 * Every length the owner declared for [proposal]: the measured measure lines of [drawing], brought
 * into the plan's coordinates, and the lengths answered in [interview] for a wall of the proposal.
 * A measure line without a number, an "I don't know" and an answer about a wall that does not exist
 * declare nothing.
 */
fun declaredLengthsOf(
    drawing: PlanDrawing,
    proposal: PlanProposal,
    interview: PlanInterview? = null,
): List<DeclaredLength> {
    val box = drawing.normalisedBox()
    val measured =
        if (box == null) {
            emptyList()
        } else {
            drawing.dimensions.mapNotNull { line ->
                val metres = line.metres ?: return@mapNotNull null
                DeclaredLength(
                    box.toNormalised(line.a),
                    box.toNormalised(line.b),
                    metres,
                    DeclaredLengthSource.MEASURE_LINE,
                )
            }
        }
    val answered =
        interview?.exchanges.orEmpty().mapNotNull { exchange ->
            val metres = exchange.metres ?: return@mapNotNull null
            val wall = exchange.question.wallIndex?.let(proposal.walls::getOrNull) ?: return@mapNotNull null
            DeclaredLength(wall.a, wall.b, metres, DeclaredLengthSource.INTERVIEW_ANSWER, exchange.question.id)
        }
    return (measured + answered).filter { it.isAcceptable }
}

/** What the declared lengths say about the real size of a plan. */
sealed interface PlanScale {
    /** No length was declared, or none for a stretch long enough to tell: the plan has no real size. */
    data object Undeclared : PlanScale

    /**
     * The declared lengths fit the drawing's proportions, within [SCALE_AGREEMENT_RATIO]. [metresPerUnit]
     * is the one given by [from], the declared length drawn longest, where a slip of the hand matters
     * least. It is for showing an approximate size next to the owner's own numbers; it is never an
     * input to a rule or a calculation.
     */
    data class Declared(
        val metresPerUnit: Double,
        val from: DeclaredLength,
    ) : PlanScale

    /**
     * Two declared lengths give sizes that differ by more than [SCALE_AGREEMENT_RATIO]: one of the
     * numbers is off, or the drawing is far from in proportion. No size is chosen and none is
     * averaged; [smallest] and [largest] are the two lengths furthest apart.
     */
    data class Disagreeing(
        val smallest: DeclaredLength,
        val largest: DeclaredLength,
    ) : PlanScale

    companion object {
        /**
         * How far apart two declared lengths may put the size of the plan before they are said to
         * disagree: the larger metres-per-unit over the smaller. A freehand drawing is not to scale,
         * so the allowance is wide. An unvalidated threshold of this app, not a published one.
         */
        const val SCALE_AGREEMENT_RATIO = 1.5
    }
}

/** The scale that [lengths] give. Lengths for a stretch with no length on the plan are left out. */
fun planScaleOf(lengths: List<DeclaredLength>): PlanScale {
    val usable = lengths.filter { it.isAcceptable && it.metresPerUnit != null }
    if (usable.isEmpty()) return PlanScale.Undeclared
    val smallest = usable.minBy { checkNotNull(it.metresPerUnit) }
    val largest = usable.maxBy { checkNotNull(it.metresPerUnit) }
    if (checkNotNull(largest.metresPerUnit) > checkNotNull(smallest.metresPerUnit) * PlanScale.SCALE_AGREEMENT_RATIO) {
        return PlanScale.Disagreeing(smallest, largest)
    }
    val longest = usable.maxBy { it.drawnLength }
    return PlanScale.Declared(checkNotNull(longest.metresPerUnit), longest)
}
