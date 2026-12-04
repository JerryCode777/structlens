package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.Rejection
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolDefinition
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.agent.reject
import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.applying
import io.github.jerrycode777.structlens.core.game.checkEdit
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
    const val PROPOSE_GAME_CHANGE = "propose_game_change"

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
     * The tool for putting one change to the build before the player. It is offered only where the
     * screen can show such a change; see [proposeChange].
     */
    val CHANGE_DEFINITION: ToolDefinition =
        ToolDefinition(
            name = PROPOSE_GAME_CHANGE,
            description =
                "Optional, at most once, in the same reply as $GIVE_GAME_HINTS: put one change to the " +
                    "structure before the player. ADD one part, REMOVE one of the player's parts, or SWAP one " +
                    "for another. It must follow the level: a type it allows, on the grid, within the budget, " +
                    "not in an area kept open. The player decides whether to make it and the game then tests " +
                    "it; you do not know whether it will hold, so never say that it will.",
            parameters =
                obj(
                    required = listOf("action", "text"),
                    "action" to
                        buildJsonObject {
                            put("type", "string")
                            put("enum", buildJsonArray { ChangeAction.entries.forEach { add(JsonPrimitive(it.name)) } })
                        },
                    "remove" to text("For REMOVE and SWAP: the id of the player's part to take away."),
                    "add" to
                        obj(
                            required = listOf("type", "from", "to"),
                            "type" to
                                buildJsonObject {
                                    put("type", "string")
                                    put(
                                        "enum",
                                        buildJsonArray { PartType.entries.forEach { add(JsonPrimitive(it.name)) } },
                                    )
                                    put("description", "For ADD and SWAP: one of the level's part_types_allowed.")
                                },
                            "from" to pointSchema(),
                            "to" to pointSchema(),
                        ),
                    "text" to text("One short sentence saying why this is worth trying, no numbers, no promise."),
                ),
        )

    /** Every tool of a coaching turn in which a change may be proposed. */
    val DEFINITIONS_WITH_CHANGE: List<ToolDefinition> = DEFINITIONS + CHANGE_DEFINITION

    private enum class ChangeAction { ADD, REMOVE, SWAP }

    /**
     * Checks a proposed change against the level's own rules for an edit ([checkEdit]), each edit in
     * turn on the build as it would then be. An accepted call comes back as ordinary edits. Nothing
     * is applied and nothing is tested here: whether the structure holds with the change is not
     * known to anyone until the player makes it and the engine tests it.
     */
    fun proposeChange(
        call: ToolCall,
        level: GameLevel,
        build: GameBuild,
    ): Pair<ToolOutcome, GameChange?> =
        try {
            if (call.name != PROPOSE_GAME_CHANGE) {
                reject(ToolRejection.NOT_ALLOWED_IN_THIS_TURN, "Only $PROPOSE_GAME_CHANGE is checked here.")
            }
            val change = changeFrom(call.arguments, level, build)
            ToolOutcome.Accepted(call.id, call.name) to change
        } catch (rejection: Rejection) {
            ToolOutcome.Rejected(call.id, call.name, rejection.reason, rejection.detail) to null
        }

    private fun changeFrom(
        arguments: JsonObject,
        level: GameLevel,
        build: GameBuild,
    ): GameChange {
        arguments.keys.firstOrNull { it !in setOf("action", "remove", "add", "text") }?.let {
            reject(ToolRejection.UNKNOWN_ARGUMENT, "Unknown argument. The tool takes action, remove, add and text.")
        }
        val where = PROPOSE_GAME_CHANGE
        for (name in listOf("action", "text")) {
            if (name !in arguments) reject(ToolRejection.MISSING_ARGUMENT, "Missing argument '$name'.")
        }
        val named = arguments.string("action", where).trim().uppercase()
        val action =
            ChangeAction.entries.firstOrNull { it.name == named }
                ?: reject(
                    ToolRejection.INVALID_VALUE,
                    "'action' must be one of ${ChangeAction.entries.joinToString { it.name }}.",
                )
        val sentence = arguments.sentence(where)
        val edits = mutableListOf<BuildEdit>()
        if (action != ChangeAction.ADD) {
            if (arguments["remove"] == null) {
                reject(ToolRejection.MISSING_ARGUMENT, "'remove' is needed for ${action.name}.")
            }
            edits += BuildEdit.Remove(arguments.string("remove", where))
        } else if (arguments["remove"] != null && arguments["remove"] !is JsonNull) {
            reject(ToolRejection.INVALID_VALUE, "'remove' does not go with ADD. Use SWAP to replace a part.")
        }
        if (action != ChangeAction.REMOVE) {
            val add =
                (arguments["add"] ?: reject(ToolRejection.MISSING_ARGUMENT, "'add' is needed for ${action.name}."))
                    .fields("add", setOf("type", "from", "to"))
            val typeName = add.string("type", "add").trim().uppercase()
            val type =
                PartType.entries.firstOrNull { it.name == typeName }
                    ?: reject(ToolRejection.INVALID_VALUE, "'add.type' must be one of the level's part types.")
            // The id is the app's: a new one that no part of the level or the build has.
            val taken = (level.given + build.parts).map { it.id }.toSet()
            val id = generateSequence(1) { it + 1 }.map { "$NEW_PART_ID$it" }.first { it !in taken }
            edits += BuildEdit.Add(GamePart(id, add.gridPoint("from"), add.gridPoint("to"), type))
        } else if (arguments["add"] != null && arguments["add"] !is JsonNull) {
            reject(ToolRejection.INVALID_VALUE, "'add' does not go with REMOVE. Use SWAP to replace a part.")
        }
        // Each edit is checked on the build as it would be after the ones before it, by the level's own rules.
        var after = build
        for (edit in edits) {
            checkEdit(level, after, edit)?.let { refusal ->
                reject(
                    ToolRejection.INVALID_VALUE,
                    "The level does not allow that change: ${refusal.name}. Propose one that follows the level, " +
                        "or none.",
                )
            }
            after = after.applying(edit)
        }
        // Taking a part away and putting the same one back is no change.
        val removed = build.parts.firstOrNull { part -> edits.any { it is BuildEdit.Remove && it.partId == part.id } }
        val added = (edits.lastOrNull() as? BuildEdit.Add)?.part
        if (removed != null && added != null && removed.type == added.type &&
            setOf(removed.a, removed.b) == setOf(added.a, added.b)
        ) {
            reject(ToolRejection.INVALID_VALUE, "That swap puts back the same part. Propose a real change, or none.")
        }
        return GameChange(edits, sentence)
    }

    private fun JsonObject.gridPoint(name: String): GridPoint {
        val fields = getValue(name).fields("add.$name", setOf("x", "y"))

        fun whole(axis: String) =
            (fields.getValue(axis) as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
                ?: reject(ToolRejection.INVALID_VALUE, "'add.$name.$axis' must be a whole number of cells.")
        return GridPoint(whole("x"), whole("y"))
    }

    private fun pointSchema(): JsonObject =
        obj(
            required = listOf("x", "y"),
            "x" to buildJsonObject { put("type", "integer") },
            "y" to buildJsonObject { put("type", "integer") },
        )

    /**
     * Checks [call] against the test it is about. An accepted call comes back with what it says;
     * a refused one with the reason, worded for the model so that it can correct itself.
     */
    fun execute(
        call: ToolCall,
        level: GameLevel,
        build: GameBuild,
        run: GameRun,
    ): Pair<ToolOutcome, GameCoaching?> = execute(call, coachTestOf(level, build, run))

    /** The same check, against a test of either kind (see [CoachTest]). */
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

    /** The id given to a part the coach proposes to add, with the first number that is free. */
    const val NEW_PART_ID = "coach-"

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
