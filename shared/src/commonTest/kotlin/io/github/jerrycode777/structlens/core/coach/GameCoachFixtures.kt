package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolTurnRequest
import io.github.jerrycode777.structlens.core.game.BreakMode
import io.github.jerrycode777.structlens.core.game.PartBreak
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Records of tests for the coach's checks, written out by hand so that each holds exactly what a check
 * is tried against, and helpers to write a model's calls. The structure is a beam on two columns.
 */
object GameCoachFixtures {
    /**
     * The beam is bent beyond its strength once the people come in, and the floor falls. In this record
     * the left column had little to do: a sentence about what happened may not blame it.
     */
    val failedTest: CoachTest =
        testOf(
            partIds = setOf("left", "right", "beam"),
            steps =
                listOf(
                    CoachStep(0, mapOf("left" to 0.2, "right" to 0.7, "beam" to 0.9), brokeId = null),
                    CoachStep(1, mapOf("left" to 0.2, "right" to 0.9, "beam" to 1.4), brokeId = "beam"),
                ),
            breaks = listOf(PartBreak("beam", BreakMode.BENDING, loadStep = 1, phase = RunPhase.LIVE, phaseStep = 1)),
            outcome = RunOutcome.COLLAPSES,
        )

    /** The same failure with both columns working hard: only the beam broke. */
    val bothColumnsHard: CoachTest =
        testOf(
            partIds = failedTest.partIds,
            steps =
                listOf(
                    CoachStep(0, mapOf("left" to 0.7, "right" to 0.7, "beam" to 0.9), brokeId = null),
                    CoachStep(1, mapOf("left" to 0.9, "right" to 0.9, "beam" to 1.4), brokeId = "beam"),
                ),
            breaks = failedTest.breaks,
            outcome = RunOutcome.COLLAPSES,
        )

    /** The beam with a column under its middle: it stands, and nothing breaks. */
    val standingTest: CoachTest =
        testOf(
            partIds = setOf("left", "right", "beam", "middle"),
            steps =
                listOf(
                    CoachStep(0, mapOf("left" to 0.3, "right" to 0.3, "beam" to 0.4, "middle" to 0.5), brokeId = null),
                    CoachStep(1, mapOf("left" to 0.4, "right" to 0.4, "beam" to 0.5, "middle" to 0.7), brokeId = null),
                ),
            breaks = emptyList(),
            outcome = RunOutcome.STANDS,
        )

    /** A brace breaks at the end of the first step and is gone from the second; the rest stands. */
    val braceGoneTest: CoachTest =
        testOf(
            partIds = setOf("left", "right", "beam", "brace"),
            steps =
                listOf(
                    CoachStep(
                        0,
                        mapOf("left" to 0.3, "right" to 0.3, "beam" to 0.4, "brace" to 1.2),
                        brokeId = "brace",
                    ),
                    CoachStep(1, mapOf("left" to 0.5, "right" to 0.5, "beam" to 0.4), brokeId = null),
                ),
            breaks =
                listOf(
                    PartBreak("brace", BreakMode.BUCKLING, loadStep = 1, phase = RunPhase.QUAKE, phaseStep = 1),
                ),
            outcome = RunOutcome.STANDS,
        )

    /** A build that was not tested: there is no record to coach from. */
    val untestedTest: CoachTest =
        testOf(partIds = emptySet(), steps = emptyList(), breaks = emptyList(), outcome = RunOutcome.NOT_READY)

    private fun testOf(
        partIds: Set<String>,
        steps: List<CoachStep>,
        breaks: List<PartBreak>,
        outcome: RunOutcome,
    ) = CoachTest(
        partIds = partIds,
        steps = steps,
        breaks = breaks,
        outcome = outcome,
        brief =
            buildJsonObject {
                put("outcome", outcome.name)
                put("parts", buildJsonArray { partIds.forEach { id -> add(buildJsonObject { put("id", id) }) } })
            },
        readingOf = { GameCoaching(hints = emptyList()) },
    )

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

    /** A scripted agent that answers each coaching request with the next of [replies], repeating the last. */
    fun scripted(vararg replies: (ToolTurnRequest) -> AgentReply): ScriptedVisionAgent {
        var at = 0
        return ScriptedVisionAgent(toolTurnScript = { request -> replies[minOf(at++, replies.lastIndex)](request) })
    }

    fun calling(call: ToolCall): (ToolTurnRequest) -> AgentReply = { AgentReply.Proposal(listOf(call)) }
}
