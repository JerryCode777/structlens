package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolTurnRequest
import io.github.jerrycode777.structlens.core.game.GameFixtures
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.applying
import io.github.jerrycode777.structlens.core.game.simulate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The game's own fixture level with its failing build, the build that stands, and helpers to write a model's calls. */
object GameCoachFixtures {
    val level = GameFixtures.level

    /** Its light beam is bent beyond its strength by the floor, and the floor falls. */
    val failing = GameFixtures.failingBuild

    /** The same with a column under the middle of the beam. */
    val standing = failing.applying(GameFixtures.fix)

    /**
     * The test of [failing], with the left column made to have had little to do. In the real run both
     * columns work hard; a record in which one did not is what the checks on blame are tried against.
     */
    val failedRun =
        simulate(level, failing).let { run ->
            run.copy(steps = run.steps.map { it.copy(use = it.use + ("left" to 0.2)) })
        }
    val standingRun = simulate(level, standing)

    fun hint(
        kind: String,
        text: String,
        vararg parts: String,
    ): JsonObject =
        buildJsonObject {
            put("kind", kind)
            put("parts", JsonArray(parts.map(::JsonPrimitive)))
            put("text", text)
        }

    fun story(
        step: Int,
        text: String,
        vararg parts: String,
    ): JsonObject =
        buildJsonObject {
            put("step", step)
            put("parts", JsonArray(parts.map(::JsonPrimitive)))
            put("text", text)
        }

    fun hints(
        hints: List<JsonObject>,
        story: List<JsonObject>? = null,
    ) = ToolCall(
        "hints",
        GameCoachTools.GIVE_GAME_HINTS,
        buildJsonObject {
            put("hints", JsonArray(hints))
            if (story != null) put("story", JsonArray(story))
        },
    )

    /** What a model that read the failed test well would send. */
    val goodCall =
        hints(
            listOf(
                hint("WHAT_HAPPENED", "The beam under the floor was bent until it broke.", "beam"),
                hint(
                    "WHERE_TO_LOOK",
                    "Look at how far the beam has to reach between its two columns.",
                    "left",
                    "right",
                ),
                hint("WHAT_TO_TRY", "Try a stronger beam, or something under its middle.", "beam"),
            ),
            listOf(story(0, "Under the weight alone the beam was already past what it can take.", "beam")),
        )

    /** A change as the arguments of `propose_game_change`, the way a model would send it. */
    fun change(
        action: String,
        text: String = "A support under the middle shortens how far the beam has to reach.",
        remove: String? = null,
        add: Triple<String, GridPoint, GridPoint>? = null,
    ) = ToolCall(
        "change",
        GameCoachTools.PROPOSE_GAME_CHANGE,
        buildJsonObject {
            put("action", action)
            if (remove != null) put("remove", remove)
            if (add != null) {
                put(
                    "add",
                    buildJsonObject {
                        put("type", add.first)
                        for ((name, point) in listOf("from" to add.second, "to" to add.third)) {
                            put(
                                name,
                                buildJsonObject {
                                    put("x", point.x)
                                    put("y", point.y)
                                },
                            )
                        }
                    },
                )
            }
            put("text", text)
        },
    )

    /** The change that makes the fixture stand, as a model would propose it: a column under the middle. */
    val middleColumn = change("ADD", add = Triple("LIGHT_COLUMN", GridPoint(2, 0), GridPoint(2, 2)))

    fun callingBoth(
        first: ToolCall,
        second: ToolCall,
    ): (ToolTurnRequest) -> AgentReply = { AgentReply.Proposal(listOf(first, second)) }

    /** A scripted agent that answers each coaching request with the next of [replies], repeating the last. */
    fun scripted(vararg replies: (ToolTurnRequest) -> AgentReply): ScriptedVisionAgent {
        var at = 0
        return ScriptedVisionAgent(toolTurnScript = { request -> replies[minOf(at++, replies.lastIndex)](request) })
    }

    fun calling(call: ToolCall): (ToolTurnRequest) -> AgentReply = { AgentReply.Proposal(listOf(call)) }
}
