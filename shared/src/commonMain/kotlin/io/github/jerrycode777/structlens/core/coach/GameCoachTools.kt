package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.Rejection
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolDefinition
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.agent.reject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * The one tool a model has while it coaches a game, and the check every call goes through.
 *
 * The tool can only say something: there is no field for a score, for stars, for whether the
 * structure stands, and nothing here can reach an assessment. What it says is held against the
 * engine's record of the test: a part it names must be in the structure, a step it tells must be in
 * the timeline, and a sentence about what happened may only point at parts that broke or worked hard.
 * That makes a hint be about this test. It does not make it good advice: the next test says that.
 */
object GameCoachTools {
    const val GIVE_GAME_HINTS = "give_game_hints"

    val DEFINITIONS: List<ToolDefinition> =
        listOf(
            ToolDefinition(
                name = GIVE_GAME_HINTS,
                description =
                    "Tell the player about the test of their structure in this game: a few hints that point " +
                        "at parts by id, and optionally the story of the test step by step. Every sentence is " +
                        "one short plain sentence without numbers; the game shows the numbers itself. Say " +
                        "only what the test record shows. This is a game about a made-up building: never " +
                        "write about a real building, a home, safety, codes or an engineer.",
                parameters =
                    obj(
                        required = listOf("hints"),
                        "hints" to
                            list(
                                "One to ${GameCoaching.MAX_HINTS} hints, the most useful first.",
                                obj(
                                    required = listOf("kind", "parts", "text"),
                                    "kind" to
                                        buildJsonObject {
                                            put("type", "string")
                                            put(
                                                "enum",
                                                buildJsonArray {
                                                    GameHintKind.entries.forEach {
                                                        add(
                                                            JsonPrimitive(it.name),
                                                        )
                                                    }
                                                },
                                            )
                                            put(
                                                "description",
                                                "WHAT_HAPPENED: what the test showed, pointing only at parts that " +
                                                    "broke or worked hard. WHERE_TO_LOOK: where in the structure to " +
                                                    "look. WHAT_TO_TRY: something to try next; the next test decides.",
                                            )
                                        },
                                    "parts" to partsSchema(),
                                    "text" to text("One short sentence for the player, in their language, no numbers."),
                                ),
                            ),
                        "story" to
                            list(
                                "Optional. Why the test ended as it did, in the order it happened: at most " +
                                    "${GameCoaching.MAX_STORY_STEPS} sentences, each about one step of the timeline.",
                                obj(
                                    required = listOf("step", "parts", "text"),
                                    "step" to
                                        buildJsonObject {
                                            put("type", "integer")
                                            put(
                                                "description",
                                                "The \"step\" of the timeline entry this sentence is about.",
                                            )
                                        },
                                    "parts" to partsSchema(),
                                    "text" to text("One short sentence about what happened at that step, no numbers."),
                                ),
                            ),
                    ),
            ),
        )

    /**
     * Checks [call] against [test], the test it is about. An accepted call comes back with what it says;
     * a refused one with the reason, worded for the model so that it can correct itself.
     */
    fun execute(
        call: ToolCall,
        test: CoachTest,
    ): Pair<ToolOutcome, GameCoaching?> =
        try {
            if (call.name != GIVE_GAME_HINTS) {
                reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "Only $GIVE_GAME_HINTS can be used here.")
            }
            val coaching = coachingFrom(call.arguments, test)
            ToolOutcome.Accepted(call.id, call.name) to coaching
        } catch (rejection: Rejection) {
            ToolOutcome.Rejected(call.id, call.name, rejection.reason, rejection.detail) to null
        }

    private fun coachingFrom(
        arguments: JsonObject,
        test: CoachTest,
    ): GameCoaching {
        arguments.keys.firstOrNull { it !in setOf("hints", "story") }?.let {
            reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown argument. The tool takes hints and story.")
        }
        val known = test.partIds
        val workedHard =
            test.breaks.map { it.partId }.toSet() +
                test.steps.flatMap { step -> step.use.filterValues { it >= GameCoaching.WORKED_HARD }.keys }

        val hints =
            arguments.items("hints").mapIndexed { index, element ->
                val where = "hints[$index]"
                val fields = element.fields(where, setOf("kind", "parts", "text"))
                val name = fields.string("kind", where)
                val kind =
                    GameHintKind.entries.firstOrNull { it.name == name.trim().uppercase() }
                        ?: reject(
                            ToolRejection.INVALID_VALUE,
                            "'$where.kind' must be one of ${GameHintKind.entries.joinToString { it.name }}.",
                        )
                val parts = fields.parts(where, known)
                val sentence = fields.sentence(where)
                if (kind == GameHintKind.WHAT_HAPPENED) {
                    // "It broke" is said only of what the record shows breaking: working hard is not giving way.
                    if (SAYS_BROKE.containsMatchIn(sentence.lowercase())) {
                        val broken = test.breaks.map { it.partId }.toSet()
                        if (broken.isEmpty()) {
                            reject(
                                ToolRejection.INVALID_VALUE,
                                "'$where' says something broke, but nothing broke in this test. Say what the record " +
                                    "shows.",
                            )
                        }
                        (parts.firstOrNull { it !in broken } ?: "".takeIf { parts.isEmpty() })?.let { whole ->
                            val pointedAt =
                                if (whole.isEmpty()) "points at none" else "points at '$whole', which did not break"
                            reject(
                                ToolRejection.INVALID_VALUE,
                                "'$where' says a part broke but " +
                                    pointedAt +
                                    ". The parts that broke are ${broken.joinToString()}; a part that only " +
                                    "worked hard did not give way.",
                            )
                        }
                    }
                    parts.firstOrNull { it !in workedHard }?.let { idle ->
                        reject(
                            ToolRejection.INVALID_VALUE,
                            "'$where' says what happened but points at '$idle', which neither broke nor worked hard " +
                                "in this test. Point at parts the timeline shows breaking or in heavy use.",
                        )
                    }
                }
                GameHint(kind, parts, sentence)
            }
        if (hints.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "Give at least one hint.")
        if (hints.size > GameCoaching.MAX_HINTS) {
            reject(ToolRejection.LIMIT_REACHED, "At most ${GameCoaching.MAX_HINTS} hints.")
        }

        val told =
            when (val given = arguments["story"]) {
                null, JsonNull -> emptyList()
                is JsonArray -> given.toList()
                else -> reject(ToolRejection.INVALID_VALUE, "'story' must be a list.")
            }
        if (told.size > GameCoaching.MAX_STORY_STEPS) {
            reject(ToolRejection.LIMIT_REACHED, "At most ${GameCoaching.MAX_STORY_STEPS} sentences in the story.")
        }
        var last = -1
        val story =
            told.mapIndexed { index, element ->
                val where = "story[$index]"
                val fields = element.fields(where, setOf("step", "parts", "text"))
                val at =
                    (fields.getValue("step") as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
                        ?: reject(ToolRejection.INVALID_VALUE, "'$where.step' must be a whole number.")
                val step =
                    test.steps.getOrNull(at)
                        ?: reject(
                            ToolRejection.OUT_OF_RANGE,
                            "'$where.step' is $at, but the timeline has steps 0 to ${test.steps.lastIndex}. " +
                                "Tell only what the timeline holds.",
                        )
                if (at <
                    last
                ) {
                    reject(ToolRejection.INVALID_VALUE, "'$where' goes back in time. Tell the steps in order.")
                }
                last = at
                val parts = fields.parts(where, known)
                // A part that had already broken and gone is not part of what happens at a later step.
                parts.firstOrNull { it !in step.use && it != step.brokeId }?.let { gone ->
                    reject(
                        ToolRejection.INVALID_VALUE,
                        "'$where' points at '$gone', which was no longer standing at step $at.",
                    )
                }
                val sentence = fields.sentence(where)
                if (step.brokeId == null && SAYS_BROKE.containsMatchIn(sentence.lowercase())) {
                    reject(
                        ToolRejection.INVALID_VALUE,
                        "'$where' says something broke at step $at, but the timeline shows no break at that step.",
                    )
                }
                GameStoryStep(at, parts, sentence)
            }
        return GameCoaching(hints, story)
    }

    private fun JsonObject.items(name: String): List<JsonElement> {
        val element = this[name]
        if (element == null || element is JsonNull) reject(ToolRejection.MISSING_ARGUMENT, "Missing argument '$name'.")
        return (element as? JsonArray)?.toList() ?: reject(ToolRejection.INVALID_VALUE, "'$name' must be a list.")
    }

    private fun JsonElement.fields(
        where: String,
        allowed: Set<String>,
    ): JsonObject {
        val fields = this as? JsonObject ?: reject(ToolRejection.INVALID_VALUE, "'$where' must be an object.")
        if (fields.keys.any { it !in allowed }) {
            reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown field in '$where'. It takes ${allowed.joinToString()}.")
        }
        allowed.firstOrNull { it !in fields }?.let {
            reject(
                ToolRejection.MISSING_ARGUMENT,
                "Missing '$it' in '$where'.",
            )
        }
        return fields
    }

    private fun JsonObject.string(
        name: String,
        where: String,
    ): String =
        (getValue(name) as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: reject(ToolRejection.INVALID_VALUE, "'$where.$name' must be a string.")

    /** The ids a sentence points at: each a part of this structure, each once. */
    private fun JsonObject.parts(
        where: String,
        known: Set<String>,
    ): List<String> {
        val listed =
            (getValue("parts") as? JsonArray)?.map {
                (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
                    ?: reject(ToolRejection.INVALID_VALUE, "'$where.parts' must be a list of part ids.")
            } ?: reject(ToolRejection.INVALID_VALUE, "'$where.parts' must be a list of part ids.")
        if (listed.size > GameCoaching.MAX_PARTS_PER_SENTENCE) {
            reject(
                ToolRejection.LIMIT_REACHED,
                "'$where.parts' names more than ${GameCoaching.MAX_PARTS_PER_SENTENCE}.",
            )
        }
        listed.firstOrNull { it !in known }?.let { unknown ->
            reject(
                ToolRejection.INVALID_VALUE,
                "'$where.parts' names '${unknown.take(MAX_ID_ECHO)}', which is not a part of this structure. Use the " +
                    "ids you were given.",
            )
        }
        return listed.distinct()
    }

    /** One sentence for the player: a single line within the limit, without numbers and about the game only. */
    private fun JsonObject.sentence(where: String): String {
        val text = string("text", where).replace(CONTROL_OR_SPACE, " ").trim()
        if (text.isEmpty()) reject(ToolRejection.MISSING_ARGUMENT, "'$where.text' is empty.")
        if (text.length > GameCoaching.MAX_TEXT_LENGTH) {
            reject(
                ToolRejection.OUT_OF_RANGE,
                "'$where.text' is longer than ${GameCoaching.MAX_TEXT_LENGTH} characters. One short sentence.",
            )
        }
        if (text.any(Char::isDigit)) {
            reject(
                ToolRejection.INVALID_VALUE,
                "'$where.text' has a number in it. Write no numbers: the game shows the ones the test measured.",
            )
        }
        if (REAL_WORLD.containsMatchIn(text.lowercase())) {
            reject(
                ToolRejection.VERDICT_NOT_ALLOWED,
                "'$where.text' reads as being about a real building. This is a game: speak only of the parts " +
                    "of this structure and of this test.",
            )
        }
        return text
    }

    private fun obj(
        required: List<String>,
        vararg properties: Pair<String, JsonObject>,
    ): JsonObject =
        buildJsonObject {
            put("type", "object")
            put("properties", JsonObject(properties.toMap()))
            put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
            put("additionalProperties", false)
        }

    private fun list(
        description: String,
        items: JsonObject,
    ): JsonObject =
        buildJsonObject {
            put("type", "array")
            put("description", description)
            put("items", items)
        }

    private fun text(description: String): JsonObject =
        buildJsonObject {
            put("type", "string")
            put("description", description)
        }

    private fun partsSchema(): JsonObject =
        list(
            "The ids of the parts this sentence is about, exactly as given, at most " +
                "${GameCoaching.MAX_PARTS_PER_SENTENCE}. May be empty.",
            buildJsonObject { put("type", "string") },
        )

    private val CONTROL_OR_SPACE = Regex("[\\s\\p{Cntrl}]+")

    /** Wording that says a part gave way, in English and Spanish. Working hard is not among it. */
    private val SAYS_BROKE =
        Regex(
            "\\b(broke|broken|breaks|snapped|snaps|gave way|gives way|failed|fails)\\b" +
                "|\\b(se rompi|se rompe|rot[oa]s?(?!\\w)|se quebr|se parti)" +
                "|\\b(cedi[oó]|cede|fall[oó])(?!\\w)",
        )
    private const val MAX_ID_ECHO = 40

    /**
     * Wording that takes a sentence out of the game and into the real world: the player's own home,
     * a real building, a code, an engineer, safety to live somewhere. Words such as "collapse" or
     * "unstable" are not here on purpose: in the game they are plain events of a test.
     */
    private val REAL_WORLD =
        Regex(
            "\\b(your|my|tu|su|mi) (own )?(home|house|building|casa|vivienda|edificio|hogar)\\b" +
                "|\\b(real|actual|existing) (building|house|home|structure)s?\\b" +
                "|\\b(edificio|casa|vivienda|estructura)s? (real|reales|existente|de verdad)\\b" +
                "|\\bin (real life|reality)\\b|\\ben la (vida real|realidad)\\b" +
                "|\\b(engineer|ingenier[oa]|architect|arquitect[oa])s?\\b" +
                "|\\b(building code|código|codigo|norma|reglamento|standard)s?\\b" +
                "|\\bsafe to (live|occupy|stay|inhabit)\\b|\\bsegur[oa] para (vivir|habitar)\\b" +
                "|\\b(habitable|inhabitable|earthquake-proof|sismorresistente|antisísmic[oa])\\b",
        )
}
