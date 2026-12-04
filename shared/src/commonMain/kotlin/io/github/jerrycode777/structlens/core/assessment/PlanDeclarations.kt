package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DeclaredLength
import io.github.jerrycode777.structlens.core.domain.DeclaredLengthSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanExchange
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanScale
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/** One question about the plan and what the owner replied, as a report prints them. */
@Serializable
data class ReportPlanExchange(
    /** The question, in the words the model asked it. */
    val question: String,
    /** The owner's reply in words: a number, a length with its unit, yes or no, or that they do not know. */
    val answer: String,
    /** True when the owner said they do not know, or did not reply. */
    val isUnknown: Boolean,
)

/** One length the owner declared, as a report prints it: the length and where the owner gave it. */
@Serializable
data class ReportDeclaredLength(
    val length: String,
    val origin: String,
)

/**
 * The "What was asked about the plan" block of a report: the questions a model asked on the way to
 * the confirmed plan, the owner's replies, and the real lengths the owner declared.
 *
 * It is a record with its sources named in [note]: the questions are a model's, the replies and the
 * lengths are the owner's word. Nothing in it was measured and no rule or finding uses a length.
 */
@Serializable
data class PlanDeclarations(
    val exchanges: List<ReportPlanExchange>,
    val lengths: List<ReportDeclaredLength>,
    /** Who asked, who answered, and that nothing was measured or calculated. */
    val note: String,
    /** Set when two declared lengths do not fit the drawing's proportions. It takes no side. */
    val disagreement: String? = null,
    /**
     * What the owner replied when the app asked the typical size of the columns, the beams and the
     * walls of the plan, with "I don't know" kept as that. Declared and printed; never judged.
     */
    val sizes: List<ReportMemberSize> = emptyList(),
    /** The heading over [sizes], in the report's language. */
    val sizesHeading: String = "",
    /** How many beams the confirmed plan shows, or null when it shows none. */
    val beams: String? = null,
)

/** The typical size of one kind of member, as a report prints it: which members, and the owner's reply. */
@Serializable
data class ReportMemberSize(
    /** "Columns", "Beams" or "Walls", in the report's language. */
    val member: String,
    /** The size with its unit, or that the owner does not know. */
    val size: String,
    val isUnknown: Boolean,
)

/**
 * The plan declarations of [assessment], or null when it has no confirmed plan or that plan came
 * with no question and no declared length. Questions still being asked are not in a report: only
 * what led to the plan the owner confirmed is.
 */
fun planDeclarationsFor(
    assessment: BuildingAssessment,
    language: Language = Language.ENGLISH,
): PlanDeclarations? {
    val plan = assessment.confirmedPlan?.takeIf { it.isUsable } ?: return null
    val exchanges = plan.interview?.exchanges.orEmpty()
    val sizes = plan.interview?.sizes.orEmpty()
    val beams = plan.proposal.beams.size
    if (exchanges.isEmpty() && plan.declaredLengths.isEmpty() && sizes.isEmpty() && beams == 0) return null
    return PlanDeclarations(
        exchanges = exchanges.map { it.forReport(language) },
        lengths =
            plan.declaredLengths.map { declared ->
                ReportDeclaredLength(length = metresText(declared.metres, language), origin = declared.origin(language))
            },
        note =
            language.text(
                english =
                    "An AI model asked these questions about the owner's drawing. The answers, the lengths and " +
                        "the sizes are what the owner declared: nothing was measured, no length or size was " +
                        "used in a calculation or in a finding, and no size was compared with a requirement.",
                spanish =
                    "Un modelo de IA hizo estas preguntas sobre el dibujo del propietario. Las respuestas, las " +
                        "longitudes y los tamaños son lo que el propietario declaró: nada se midió, ninguna " +
                        "longitud ni tamaño se usó en un cálculo ni en un hallazgo, y ningún tamaño se comparó " +
                        "con un requisito.",
            ),
        disagreement = (plan.scale() as? PlanScale.Disagreeing)?.let { lengthsDisagree(it, language) },
        sizes =
            sizes.map { reply ->
                ReportMemberSize(
                    member = memberWord(reply.member, language).substringAfter(' ').replaceFirstChar(Char::uppercase),
                    size =
                        reply.value?.let { sizeText(reply.member, it) }
                            ?: language.text(english = "I don't know", spanish = "No lo sé"),
                    isUnknown = reply.value == null,
                )
            },
        sizesHeading =
            language.text(
                english = "Typical sizes, as the owner declared them",
                spanish = "Tamaños típicos, como los declaró el propietario",
            ),
        beams =
            beams.takeIf { it > 0 }?.let {
                language.text(
                    english = if (it == 1) "The plan shows 1 beam." else "The plan shows $it beams.",
                    spanish = if (it == 1) "La planta muestra 1 viga." else "La planta muestra $it vigas.",
                )
            },
    )
}

private fun PlanExchange.forReport(language: Language): ReportPlanExchange {
    val value = answer?.value
    val text =
        when {
            answer == null -> {
                language.text(english = "Not answered", spanish = "Sin responder")
            }

            value == null -> {
                language.text(english = "I don't know", spanish = "No lo sé")
            }

            question.kind == PlanQuestionKind.LENGTH_METRES -> {
                metres?.let { metresText(it, language) } ?: value
            }

            // The choices about the roof are stored as names; a report prints them as words.
            question.answers == PlanQuestionSubject.ROOF_SHAPE -> {
                roofWord(value, language).replaceFirstChar(Char::uppercase)
            }

            question.answers == PlanQuestionSubject.STRUCTURAL_SYSTEM -> {
                structuralSystemWord(value, language).replaceFirstChar(Char::uppercase)
            }

            question.answers == PlanQuestionSubject.DOUBLE_LINES -> {
                doubleLineWord(value, language).replaceFirstChar(Char::uppercase)
            }

            value == PlanAnswer.YES && question.kind == PlanQuestionKind.YES_NO -> {
                language.text(
                    english = "Yes",
                    spanish = "Sí",
                )
            }

            value == PlanAnswer.NO && question.kind == PlanQuestionKind.YES_NO -> {
                language.text(
                    english = "No",
                    spanish = "No",
                )
            }

            else -> {
                value
            }
        }
    return ReportPlanExchange(question = question.text, answer = text, isUnknown = value == null)
}

private fun DeclaredLength.origin(language: Language): String =
    when (source) {
        DeclaredLengthSource.MEASURE_LINE -> {
            language.text(
                english = "typed on a measure line of the drawing",
                spanish = "escrita en una línea de medida del dibujo",
            )
        }

        DeclaredLengthSource.INTERVIEW_ANSWER -> {
            language.text(english = "answered for a wall of the plan", spanish = "respondida para un muro de la planta")
        }
    }

/** The sentence that says two declared lengths do not fit the drawing, without choosing one. */
internal fun lengthsDisagree(
    scale: PlanScale.Disagreeing,
    language: Language,
): String {
    val one = metresText(scale.smallest.metres, language)
    val other = metresText(scale.largest.metres, language)
    return language.text(
        english =
            "Two of the declared lengths, $one and $other, do not fit the proportions of the drawing. One of " +
                "the numbers may be off, or the drawing may be far from in proportion; neither was preferred, " +
                "and the plan was given no size.",
        spanish =
            "Dos de las longitudes declaradas, $one y $other, no encajan con las proporciones del dibujo. Uno de " +
                "los números puede estar equivocado, o el dibujo puede estar muy fuera de proporción; no se " +
                "prefirió ninguno, y a la planta no se le dio un tamaño.",
    )
}

/** [metres] as an owner would write it, to the centimetre: "8 m", "4.5 m"; with a decimal comma in Spanish. */
internal fun metresText(
    metres: Double,
    language: Language,
): String {
    val hundredths = (metres * CENTIMETRES).roundToLong()
    val whole = hundredths / CENTIMETRES
    val rest = (hundredths % CENTIMETRES).toString().padStart(2, '0').trimEnd('0')
    val mark = language.text(english = ".", spanish = ",")
    return if (rest.isEmpty()) "$whole m" else "$whole$mark$rest m"
}

private const val CENTIMETRES = 100
