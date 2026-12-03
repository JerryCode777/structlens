package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The limits of the questions a model may put to the owner about their drawing. They keep the
 * interview short: a drawing that needs more than this needs redrawing, not more questions.
 */
object PlanQuestionLimits {
    /** Most questions one call of `ask_about_plan` may carry. */
    const val MAX_PER_ROUND = 4

    /** Most rounds of questions before the model has to propose the plan. */
    const val MAX_ROUNDS = 3

    /** How close, in plan units, both ends of a proposed wall must be to a question's stretch to be that wall. */
    const val WALL_MATCH = 0.08
}

/**
 * How many rounds of questions were asked. The app names every question itself, `r<round>-q<number>`,
 * so the round survives leaving and coming back without anything else being stored.
 */
val PlanInterview.roundsAsked: Int
    get() =
        exchanges.maxOfOrNull { exchange ->
            ROUND_ID
                .matchEntire(exchange.question.id)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull() ?: 1
        } ?: 0

/** True when a model may still ask: nothing waits for the owner, and neither limit is reached. */
val PlanInterview.canAskMore: Boolean
    get() = isComplete && roundsAsked < PlanQuestionLimits.MAX_ROUNDS && exchanges.size < PlanInterview.MAX_EXCHANGES

/**
 * This interview with the questions in the arguments of `ask_about_plan` added as one more round.
 * Each question is a text, a kind from a closed list, choices for a choice, and optionally the
 * stretch of the drawing it is about; any other field is refused. The batch is taken whole or
 * refused with the reason: nothing is trimmed or repaired.
 *
 * A question is only a question. One that states a length, or reads as a conclusion about the
 * building, is refused: lengths and counts come from the owner's answer, never from the model.
 */
internal fun PlanInterview.asking(arguments: JsonObject): PlanInterview {
    val items =
        arguments["questions"] as? JsonArray
            ?: reject(ToolRejection.MISSING_ARGUMENT, "Missing argument 'questions', a list.")
    if (items.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "Ask at least one question, or propose the plan.")
    if (items.size > PlanQuestionLimits.MAX_PER_ROUND) {
        reject(ToolRejection.LIMIT_REACHED, "At most ${PlanQuestionLimits.MAX_PER_ROUND} questions at a time.")
    }
    if (exchanges.size + items.size > PlanInterview.MAX_EXCHANGES) {
        val left = PlanInterview.MAX_EXCHANGES - exchanges.size
        reject(ToolRejection.LIMIT_REACHED, "Only $left more questions may be asked in all.")
    }
    val round = roundsAsked + 1
    var interview = this
    items.forEachIndexed { index, element ->
        val question = question(element, id = "r$round-q${index + 1}", where = "questions[$index]")
        if (interview.exchanges.any { it.question.text.equals(question.text, ignoreCase = true) }) {
            reject(ToolRejection.INVALID_VALUE, "questions[$index] was already asked. Use the answer you were given.")
        }
        interview = interview.asking(question)
            ?: reject(ToolRejection.INVALID_VALUE, "questions[$index] cannot be asked: check its text and choices.")
    }
    return interview
}

private fun question(
    element: JsonElement,
    id: String,
    where: String,
): PlanQuestion {
    val fields = element as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be an object.")
    if (fields.keys.any { it !in QUESTION_FIELDS }) reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown field in '$where'.")
    val text = fields.string("text", where).trim()
    val kind = enumValue<PlanQuestionKind>("$where.kind", fields.string("kind", where))
    val choices =
        when (val given = fields["choices"]) {
            null, JsonNull -> {
                emptyList()
            }

            is JsonArray -> {
                given.map {
                    (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.trim()
                        ?: reject(ToolRejection.INVALID_VALUE, "'$where.choices' must be a list of strings.")
                }
            }

            else -> {
                reject(ToolRejection.INVALID_VALUE, "'$where.choices' must be a list of strings.")
            }
        }
    if ((kind == PlanQuestionKind.CHOICE) != choices.isNotEmpty()) {
        reject(ToolRejection.INVALID_VALUE, "'$where.choices' goes with kind CHOICE, and only with it.")
    }
    val wall =
        when (val given = fields["wall"]) {
            null, JsonNull -> null
            else -> segment(given, "$where.wall")
        }
    if (text.length > PlanQuestion.MAX_TEXT_LENGTH) {
        reject(ToolRejection.OUT_OF_RANGE, "'$where.text' is longer than ${PlanQuestion.MAX_TEXT_LENGTH} characters.")
    }
    if (STATED_LENGTH.containsMatchIn(text)) {
        reject(ToolRejection.INVALID_VALUE, "'$where.text' states a length. Ask for it; only the owner gives lengths.")
    }
    if (VerdictLanguage.containsVerdict(text)) {
        reject(ToolRejection.INVALID_VALUE, "'$where.text' reads as a conclusion about the building. Ask a question.")
    }
    return PlanQuestion(id = id, text = text, kind = kind, choices = choices, wall = wall)
}

private fun segment(
    element: JsonElement,
    where: String,
): PlanSegment {
    val fields = element as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be an object.")
    if (fields.keys != setOf("a", "b")) reject(ToolRejection.INVALID_VALUE, "'$where' takes exactly 'a' and 'b'.")
    val segment = PlanSegment(point(fields.getValue("a"), "$where.a"), point(fields.getValue("b"), "$where.b"))
    if (!segment.isDrawable) {
        reject(ToolRejection.OUT_OF_RANGE, "'$where' must be two different points within the drawing, from 0 to 1.")
    }
    return segment
}

private fun point(
    element: JsonElement,
    where: String,
): PlanPoint {
    val fields = element as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be an object.")
    if (fields.keys != setOf("x", "y")) reject(ToolRejection.INVALID_VALUE, "'$where' takes exactly 'x' and 'y'.")

    fun number(name: String) =
        (fields.getValue(name) as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
            ?: reject(ToolRejection.INVALID_VALUE, "'$where.$name' must be a number.")
    return PlanPoint(number("x"), number("y"))
}

private fun JsonObject.string(
    name: String,
    where: String,
): String =
    (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: reject(ToolRejection.MISSING_ARGUMENT, "'$where.$name' must be a string.")

/**
 * This interview with every question tied to the wall of [proposal] it was about: the wall whose two
 * ends lie closest to the question's stretch, within [PlanQuestionLimits.WALL_MATCH]. A question
 * about no stretch, or about one no proposed wall matches, is tied to none, and a length answered
 * for it then declares nothing instead of landing on a wall it was not about.
 */
fun PlanInterview.matchedTo(proposal: PlanProposal): PlanInterview =
    copy(
        exchanges =
            exchanges.map { exchange ->
                val stretch = exchange.question.wall
                val index =
                    stretch?.let {
                        proposal.walls
                            .withIndex()
                            .map { (index, wall) -> index to apart(it, wall.a, wall.b) }
                            .filter { (_, distance) -> distance <= PlanQuestionLimits.WALL_MATCH }
                            .minByOrNull { (_, distance) -> distance }
                            ?.first
                    }
                exchange.copy(question = exchange.question.copy(wallIndex = index))
            },
    )

/** How far the worse-matched end of the wall from [a] to [b] is from [stretch], whichever way round it runs. */
private fun apart(
    stretch: PlanSegment,
    a: PlanPoint,
    b: PlanPoint,
): Double {
    fun gap(
        p: PlanPoint,
        q: PlanPoint,
    ) = hypot(p.x - q.x, p.y - q.y)
    return min(
        max(gap(stretch.a, a), gap(stretch.b, b)),
        max(gap(stretch.a, b), gap(stretch.b, a)),
    )
}

/**
 * The questions asked so far and the owner's answers, as data for a model. An answer of "I don't
 * know" is spelled out as unknown, and a question still waiting says so.
 */
fun PlanInterview.briefForModel(): JsonArray =
    buildJsonArray {
        exchanges.forEach { exchange ->
            add(
                buildJsonObject {
                    put("question", exchange.question.text)
                    put("kind", exchange.question.kind.name)
                    exchange.question.wall?.let { wall ->
                        put(
                            "wall",
                            buildJsonArray {
                                listOf(wall.a, wall.b).forEach { end ->
                                    add(JsonArray(listOf(JsonPrimitive(end.x), JsonPrimitive(end.y))))
                                }
                            },
                        )
                    }
                    val answer = exchange.answer
                    when {
                        answer == null -> {
                            put("answer_state", "NOT_ANSWERED_YET")
                        }

                        answer.isUnknown -> {
                            put("answer_state", "OWNER_DOES_NOT_KNOW")
                        }

                        else -> {
                            put("answer_state", "ANSWERED")
                            put("owner_answer", answer.value)
                        }
                    }
                },
            )
        }
    }

private val QUESTION_FIELDS = setOf("text", "kind", "choices", "wall")
private val ROUND_ID = Regex("""r(\d{1,2})-q\d{1,2}""")

/** A number with a unit of length, as in "4 m", "3,5 metros" or "120 cm". */
private val STATED_LENGTH =
    Regex(
        """\d+(?:[.,]\d+)?\s*(?:m|mt|mts|cm|mm|metres?|meters?|metros?|cent[ií]metros?|feet|ft|pies)\b""",
        RegexOption.IGNORE_CASE,
    )
