package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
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
        exchanges.maxOfOrNull { roundOf(it.question.id) } ?: 0

/** True when a model may still ask: nothing waits for the owner, and neither limit is reached. */
val PlanInterview.canAskMore: Boolean
    get() = isComplete && roundsAsked < PlanQuestionLimits.MAX_ROUNDS && exchanges.size < PlanInterview.MAX_EXCHANGES

/**
 * The questions of the round that is still being put together: the latest round, while none of its
 * questions has a reply. Some models send one call per question instead of one call with all of
 * them; those calls add to the same round, up to its limit. Empty once the owner has replied to any
 * of them, or when nothing waits.
 */
internal val PlanInterview.openRound: List<PlanQuestion>
    get() {
        val round = roundsAsked
        val ofRound = exchanges.filter { roundOf(it.question.id) == round }
        return if (ofRound.isNotEmpty() && ofRound.all { it.answer == null } && pending.size == ofRound.size) {
            ofRound.map { it.question }
        } else {
            emptyList()
        }
    }

private fun roundOf(id: String): Int =
    ROUND_ID
        .matchEntire(id)
        ?.groupValues
        ?.get(1)
        ?.toIntOrNull() ?: 1

/**
 * This interview with the questions in the arguments of `ask_about_plan` added as one more round.
 * Each question is a text, a kind from a closed list, choices for a choice, and optionally the
 * stretch of the drawing it is about; any other field is refused. The batch is taken whole or
 * refused with the reason: nothing is trimmed or repaired.
 *
 * A question is only a question. One that states a length, or reads as a conclusion about the
 * building, is refused: lengths and counts come from the owner's answer, never from the model.
 */
internal fun PlanInterview.asking(
    arguments: JsonObject,
    profileKnows: Map<PlanQuestionSubject, String> = emptyMap(),
    singleStorey: Boolean = false,
): PlanInterview {
    val items =
        arguments["questions"] as? JsonArray
            ?: reject(ToolRejection.MISSING_ARGUMENT, "Missing argument 'questions', a list.")
    if (items.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "Ask at least one question, or propose the plan.")
    // Calls made one after another in the same turn fill one round between them.
    val open = openRound
    if (open.size + items.size > PlanQuestionLimits.MAX_PER_ROUND) {
        reject(
            ToolRejection.LIMIT_REACHED,
            "At most ${PlanQuestionLimits.MAX_PER_ROUND} questions at a time, and ${open.size} already wait. " +
                "Stop now: the owner answers, and you are asked again.",
        )
    }
    if (exchanges.size + items.size > PlanInterview.MAX_EXCHANGES) {
        val left = PlanInterview.MAX_EXCHANGES - exchanges.size
        reject(ToolRejection.LIMIT_REACHED, "Only $left more questions may be asked in all.")
    }
    val round = if (open.isEmpty()) roundsAsked + 1 else roundsAsked
    var interview = this
    items.forEachIndexed { index, element ->
        val question = question(element, id = "r$round-q${open.size + index + 1}", where = "questions[$index]")
        val subject = question.answers
        if (subject != null && subject in profileKnows) {
            reject(
                ToolRejection.INVALID_VALUE,
                "questions[$index] asks for ${subject.name}, which the owner already declared " +
                    "(${profileKnows.getValue(subject)}). Do not ask it again.",
            )
        }
        if (subject == PlanQuestionSubject.STOREYS_ALIKE && singleStorey) {
            reject(
                ToolRejection.INVALID_VALUE,
                "questions[$index] asks whether the other storeys are alike, but the owner declared one storey.",
            )
        }
        if (subject != null && interview.exchanges.any { it.question.answers == subject }) {
            reject(ToolRejection.INVALID_VALUE, "questions[$index] asks for ${subject.name}, which was already asked.")
        }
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
    fields.keys.firstOrNull { it !in QUESTION_FIELDS }?.let { extra ->
        reject(
            ToolRejection.UNKNOWN_ARGUMENT,
            "Unknown field '${extra.take(
                MAX_NAME_ECHO,
            )}' in '$where'. A question takes text, kind, choices, wall and answers.",
        )
    }
    val text = fields.string("text", where).trim()
    val kind = enumValue<PlanQuestionKind>("$where.kind", fields.string("kind", where))
    val answers =
        when (val given = fields["answers"]) {
            null, JsonNull -> {
                null
            }

            else -> {
                val name =
                    (given as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                        ?: reject(ToolRejection.INVALID_VALUE, "'$where.answers' must be one of the listed names.")
                enumValue<PlanQuestionSubject>("$where.answers", name)
            }
        }
    if (answers != null && answers.kind != kind) {
        reject(ToolRejection.INVALID_VALUE, "'$where.answers' ${answers.name} goes with kind ${answers.kind.name}.")
    }
    val listed =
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
    // The roof is flat or sloped: the app offers those two, in the owner's language, whatever the
    // model listed. Their stored form is what the profile takes.
    val choices = answers?.choices?.takeIf { it.isNotEmpty() } ?: listed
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
    return PlanQuestion(id = id, text = text, kind = kind, choices = choices, wall = wall, answers = answers)
}

private fun segment(
    element: JsonElement,
    where: String,
): PlanSegment {
    val fields = element as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be an object.")
    if (fields.keys != setOf("a", "b")) reject(ToolRejection.INVALID_VALUE, "'$where' takes exactly 'a' and 'b'.")
    val segment = PlanSegment(point(fields.getValue("a"), "$where.a"), point(fields.getValue("b"), "$where.b"))
    if (!segment.isDrawable) {
        val largest = listOf(segment.a.x, segment.a.y, segment.b.x, segment.b.y).maxOf { kotlin.math.abs(it) }
        reject(
            ToolRejection.OUT_OF_RANGE,
            "'$where' must be two different points on the drawing. " + expectedRange(largest),
        )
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

private val QUESTION_FIELDS = setOf("text", "kind", "choices", "wall", "answers")
private const val MAX_NAME_ECHO = 40

/**
 * What to tell a model whose coordinates are off the drawing: the range that is expected, and, when
 * the numbers look like percentages or pixels, that they have to be scaled down. The model can then
 * correct them in its next call.
 */
internal fun expectedRange(largest: Double): String {
    val base =
        "Every coordinate is a fraction from 0 to 1 over the drawing, the same as the strokes you were given: " +
            "0,0 is the top left and 1,1 the bottom right."
    val sent = largest.takeIf { it.isFinite() }?.toInt()
    return when {
        sent == null -> base
        largest > PIXEL_LIKE -> "$base You sent values up to $sent, which look like pixels: send fractions instead."
        largest > 1.0 + PlanSegment.MARGIN -> "$base You sent up to $sent: divide by 100 if they are percentages."
        else -> base
    }
}

private const val PIXEL_LIKE = 100.0
private val ROUND_ID = Regex("""r(\d{1,2})-q\d{1,2}""")

/** A number with a unit of length, as in "4 m", "3,5 metros" or "120 cm". */
private val STATED_LENGTH =
    Regex(
        """\d+(?:[.,]\d+)?\s*(?:m|mt|mts|cm|mm|metres?|meters?|metros?|cent[ií]metros?|feet|ft|pies)\b""",
        RegexOption.IGNORE_CASE,
    )

/**
 * What the owner's details already say about the facts a question about the drawing can settle, in
 * the form an answer is compared in. A model is told these so that it does not ask them again, and
 * a question that asks one anyway is refused.
 */
fun BuildingProfile.knownPlanSubjects(): Map<PlanQuestionSubject, String> =
    buildMap {
        storeys?.let { put(PlanQuestionSubject.STOREYS, it.toString()) }
        roofShape.takeIf { it != RoofShape.UNKNOWN }?.let { put(PlanQuestionSubject.ROOF_SHAPE, it.name) }
        storeysAlike.takeIf { it != Answer.UNKNOWN }?.let { put(PlanQuestionSubject.STOREYS_ALIKE, it.name) }
        structuralSystem
            .takeIf { it != StructuralSystem.UNKNOWN }
            ?.let { put(PlanQuestionSubject.STRUCTURAL_SYSTEM, it.name) }
    }

/**
 * True when asking whether the other storeys are like the one drawn makes sense for this building:
 * it does not once the owner has said the building has a single storey.
 */
internal val BuildingProfile.hasOtherStoreysToAskAbout: Boolean get() = storeys != 1
