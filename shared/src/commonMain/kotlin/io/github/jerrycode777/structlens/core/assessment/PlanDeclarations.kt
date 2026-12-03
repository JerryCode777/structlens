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
    if (exchanges.isEmpty() && plan.declaredLengths.isEmpty()) return null
    return PlanDeclarations(
        exchanges = exchanges.map { it.forReport(language) },
        lengths =
            plan.declaredLengths.map { declared ->
                ReportDeclaredLength(length = metresText(declared.metres, language), origin = declared.origin(language))
            },
        note =
            language.text(
                english =
                    "An AI model asked these questions about the owner's drawing. The answers and the lengths are " +
                        "what the owner declared: nothing was measured, and no length was used in a calculation " +
                        "or in a finding.",
                spanish =
                    "Un modelo de IA hizo estas preguntas sobre el dibujo del propietario. Las respuestas y las " +
                        "longitudes son lo que el propietario declaró: nada se midió, y ninguna longitud se usó " +
                        "en un cálculo ni en un hallazgo.",
            ),
        disagreement = (plan.scale() as? PlanScale.Disagreeing)?.let { lengthsDisagree(it, language) },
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
