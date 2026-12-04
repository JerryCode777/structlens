package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.calling
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failedRun
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failing
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.goodCall
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hint
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hints
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.level
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.scripted
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standing
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standingRun
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.story
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BreakMode
import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.breakSentence
import io.github.jerrycode777.structlens.core.game.runSentence
import io.github.jerrycode777.structlens.core.game.simulate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The coach of the building game: a model may only say sentences that point at parts, every sentence
 * is held against the engine's record of the test, and without a model the game reads the test itself.
 */
class GameCoachTest {
    private fun rejected(
        call: ToolCall,
        expected: ToolRejection,
    ): String {
        val (outcome, coaching) = GameCoachTools.execute(call, level, failing, failedRun)
        val refusal = assertIs<ToolOutcome.Rejected>(outcome, call.arguments.toString())
        assertEquals(expected, refusal.reason, refusal.detail)
        assertNull(coaching, "A refused call says nothing")
        return refusal.detail
    }

    private val happened = hint("WHAT_HAPPENED", "The beam under the floor was bent until it broke.", "beam")

    @Test
    fun theFixtureFailsTheWayTheTestsAssume() {
        assertEquals(RunOutcome.COLLAPSES, failedRun.outcome)
        assertEquals(CollapseKind.FLOOR_FELL, failedRun.collapse)
        assertEquals("beam", failedRun.firstBreak?.partId)
        assertEquals(BreakMode.BENDING, failedRun.firstBreak?.mode)
        assertEquals(0, failedRun.firstBreak?.loadStep)
        assertEquals(RunOutcome.STANDS, standingRun.outcome)
        // In this record the left column had little to do: a sentence about what happened may not blame it.
        assertTrue(failedRun.steps.all { (it.use["left"] ?: 0.0) < GameCoaching.WORKED_HARD })
        assertTrue(failedRun.steps.any { (it.use["right"] ?: 0.0) >= GameCoaching.WORKED_HARD })
    }

    @Test
    fun hintsAndAStoryThatMatchTheTestAreTakenAsTheyAre() {
        val (outcome, coaching) = GameCoachTools.execute(goodCall, level, failing, failedRun)

        assertIs<ToolOutcome.Accepted>(outcome)
        val said = assertNotNull(coaching)
        assertEquals(
            listOf(GameHintKind.WHAT_HAPPENED, GameHintKind.WHERE_TO_LOOK, GameHintKind.WHAT_TO_TRY),
            said.hints.map { it.kind },
        )
        assertEquals(listOf("beam"), said.hints.first().partIds)
        assertEquals(listOf("left", "right"), said.hints[1].partIds, "Where to look may point at any part")
        assertEquals(0, said.story.single().stepIndex)
        // A story is optional, and a sentence may point at nothing.
        val bare = hints(listOf(hint("WHAT_TO_TRY", "Try something under the middle of the floor.")))
        assertEquals(emptyList(), assertNotNull(GameCoachTools.execute(bare, level, failing, failedRun).second).story)
    }

    @Test
    fun aSentenceMustBeAboutThisStructureAndThisTest() {
        // A part that does not exist.
        val unknown =
            rejected(hints(listOf(hint("WHERE_TO_LOOK", "Look at the brace.", "brace-7"))), ToolRejection.INVALID_VALUE)
        assertTrue("'brace-7', which is not a part of this structure" in unknown, unknown)
        // A part that neither broke nor worked hard, blamed for what happened.
        val blamed =
            rejected(
                hints(listOf(hint("WHAT_HAPPENED", "The left column gave way.", "left"))),
                ToolRejection.INVALID_VALUE,
            )
        assertTrue("neither broke nor worked hard" in blamed, blamed)
        // A step the timeline does not have, and a story told backwards.
        val last = failedRun.steps.lastIndex
        val beyond =
            rejected(
                hints(listOf(happened), listOf(story(last + 5, "Then the roof fell."))),
                ToolRejection.OUT_OF_RANGE,
            )
        assertTrue("the timeline has steps 0 to $last" in beyond, beyond)
        rejected(hints(listOf(happened), listOf(story(-1, "Before the test it was fine."))), ToolRejection.OUT_OF_RANGE)
        // A part that was already gone at the step a sentence is about.
        val longer = simulate(level.copy(shake = 0.3), standing)
        if (longer.steps.size > 1 && longer.breaks.isNotEmpty()) {
            val gone = longer.breaks.first()
            val after = longer.steps.first { gone.partId !in it.use && it.broke?.partId != gone.partId }
            val call =
                hints(
                    listOf(hint("WHERE_TO_LOOK", "Look at the frame.")),
                    listOf(story(after.index, "It bent again.", gone.partId)),
                )
            assertIs<ToolOutcome.Rejected>(GameCoachTools.execute(call, level, standing, longer).first)
        }
    }

    @Test
    fun aSentenceIsOneShortLineWithoutNumbersAndNeverAboutARealBuilding() {
        fun text(value: String) = hints(listOf(hint("WHAT_TO_TRY", value, "beam")))
        assertTrue(
            "has a number in it" in rejected(text("Use a beam at least 30 strong."), ToolRejection.INVALID_VALUE),
        )
        rejected(text("x".repeat(GameCoaching.MAX_TEXT_LENGTH + 1)), ToolRejection.OUT_OF_RANGE)
        rejected(text("   "), ToolRejection.MISSING_ARGUMENT)
        for (real in listOf(
            "In your house the beams should be this strong too.",
            "A real building needs deeper beams than this.",
            "Ask an engineer about this beam.",
            "En tu casa las vigas también deben ser así.",
            "El reglamento pide una viga más fuerte.",
            "With this beam it would be safe to live in.",
        )) {
            val detail = rejected(text(real), ToolRejection.VERDICT_NOT_ALLOWED)
            assertTrue("This is a game" in detail, detail)
        }
        // Words of the game itself are not refused: a test has collapses and things that are unstable.
        for (game in listOf(
            "The frame is unstable sideways, so it could collapse when the ground shakes.",
            "La estructura es inestable hacia los lados y se cayó.",
        )) {
            assertIs<ToolOutcome.Accepted>(GameCoachTools.execute(text(game), level, failing, failedRun).first, game)
        }
    }

    @Test
    fun theToolHasNoFieldForAScoreAVerdictOrAnythingElseAndItsLimitsHold() {
        fun withField(
            name: String,
            value: JsonPrimitive,
        ) = ToolCall("x", GameCoachTools.GIVE_GAME_HINTS, JsonObject(goodCall.arguments + (name to value)))
        rejected(withField("stars", JsonPrimitive(3)), ToolRejection.UNKNOWN_ARGUMENT)
        rejected(withField("outcome", JsonPrimitive("STANDS")), ToolRejection.UNKNOWN_ARGUMENT)
        val scored = JsonObject(happened + ("will_stand" to JsonPrimitive(true)))
        rejected(hints(listOf(scored)), ToolRejection.UNKNOWN_ARGUMENT)
        rejected(
            hints(listOf(JsonObject(happened + ("kind" to JsonPrimitive("VERDICT"))))),
            ToolRejection.INVALID_VALUE,
        )

        rejected(hints(emptyList()), ToolRejection.MISSING_ARGUMENT)
        rejected(hints(List(GameCoaching.MAX_HINTS + 1) { happened }), ToolRejection.LIMIT_REACHED)
        val long = List(GameCoaching.MAX_STORY_STEPS + 1) { story(0, "The beam bent.", "beam") }
        rejected(hints(listOf(happened), long), ToolRejection.LIMIT_REACHED)
        // No tool of an assessment can be used from the game, and the game's tool is in no assessment turn.
        rejected(
            ToolCall("x", InspectionToolbox.REGISTER_OBSERVATION, goodCall.arguments),
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
        )
        val toolbox = InspectionToolbox()
        val everywhere =
            toolbox.definitions + toolbox.photoDefinitions + toolbox.planDefinitions + toolbox.drawingDefinitions
        assertTrue(everywhere.none { it.name == GameCoachTools.GIVE_GAME_HINTS })
        assertEquals(listOf(GameCoachTools.GIVE_GAME_HINTS), GameCoachTools.DEFINITIONS.map { it.name })
    }

    @Test
    fun theModelIsShownTheGameAndNothingElse() {
        val brief = gameCoachBrief(level, failing, failedRun)

        val parts = brief.getValue("parts").jsonArray.map { it.jsonObject.getValue("id").toString() }
        assertEquals(listOf("\"left\"", "\"right\"", "\"beam\""), parts)
        val test = brief.getValue("test").jsonObject
        assertEquals("\"COLLAPSES\"", test.getValue("outcome").toString())
        assertEquals(
            "\"beam\"",
            test
                .getValue("breaks")
                .jsonArray
                .single()
                .jsonObject
                .getValue("part")
                .toString(),
        )
        assertEquals(failedRun.steps.size, test.getValue("timeline").jsonArray.size)
        assertTrue("A game." in brief.getValue("about").toString())
        val text = brief.toString()
        for (foreign in listOf("assessment", "profile", "evidence", "owner", "photo")) {
            assertFalse(foreign in text.lowercase(), "The brief carries nothing of an assessment: $foreign")
        }
        // The instructions are the game's own: they do not start from the rules of the screening.
        assertFalse("home owner" in GameCoachInstructions.TEXT)
        assertTrue("Never write about a real building" in GameCoachInstructions.TEXT)
        assertTrue("The engine decides everything" in GameCoachInstructions.TEXT)
    }

    @Test
    fun aRefusedAnswerIsToldWhyAndTheCorrectedOneIsTaken() =
        runTest {
            val wrong = hints(listOf(hint("WHAT_HAPPENED", "The left column gave way.", "left")))
            val agent = scripted(calling(wrong), calling(goodCall))

            val outcome = GameCoach(agent).advise(level, failing, failedRun)

            val advice = assertIs<GameCoachOutcome.Advice>(outcome)
            assertEquals(3, advice.coaching.hints.size)
            assertTrue(advice.isSynthetic, "A scripted agent's coaching is marked as such")
            assertEquals(2, agent.toolTurnRequests.size)
            val told =
                assertIs<ToolOutcome.Rejected>(
                    agent.toolTurnRequests[1]
                        .steps
                        .single()
                        .outcomes
                        .single(),
                )
            assertTrue("neither broke nor worked hard" in told.detail)
            assertEquals(
                listOf(GameCoachTools.GIVE_GAME_HINTS),
                agent.toolTurnRequests
                    .first()
                    .tools
                    .map { it.name },
            )
        }

    @Test
    fun aModelThatNeverGetsItRightOrAnswersInWordsLeavesTheGameAsItWas() =
        runTest {
            val wrong = hints(listOf(hint("WHERE_TO_LOOK", "Look at the brace.", "no-such-part")))
            val stubborn = scripted(calling(wrong))
            val refused = assertIs<GameCoachOutcome.Failed>(GameCoach(stubborn).advise(level, failing, failedRun))
            assertEquals(AgentFailure.INVALID_RESPONSE, refused.kind)
            assertEquals(GameCoach.MAX_STEPS, stubborn.toolTurnRequests.size, "It is not asked for ever")

            val talker = scripted({ AgentReply.Proposal(message = "The beam broke, try a stronger one.") })
            val words = assertIs<GameCoachOutcome.Failed>(GameCoach(talker).advise(level, failing, failedRun))
            assertEquals(GameCoach.ANSWERED_IN_WORDS, words.detail)
            assertEquals(2, talker.toolTurnRequests.size)
            assertTrue(talker.toolTurnRequests[1].remindToUseTools, "It was told once that only the tool counts")

            val down = scripted({ AgentReply.Failure(AgentFailure.NETWORK) })
            assertEquals(
                AgentFailure.NETWORK,
                assertIs<GameCoachOutcome.Failed>(GameCoach(down).advise(level, failing, failedRun)).kind,
            )
            // A build that was never tested has nothing to coach from, and nothing is sent for it.
            val untested = simulate(level, GameBuild())
            val idle = scripted(calling(goodCall))
            assertIs<GameCoachOutcome.Failed>(GameCoach(idle).advise(level, GameBuild(), untested))
            assertTrue(idle.toolTurnRequests.isEmpty())
        }

    @Test
    fun withoutAModelTheGameReadsTheTestItselfInTheGamesOwnWordsAndPointsAtTheSameParts() {
        val broke = assertNotNull(failedRun.firstBreak)
        val english = gameReading(level, failing, failedRun, Language.ENGLISH)

        // The sentence is the game's own, not one written here: one vocabulary for the whole game.
        assertEquals(breakSentence(level, failing, broke, Language.ENGLISH, first = true), english.hints.first().text)
        assertTrue("broke first" in english.hints.first().text, english.hints.first().text)
        assertEquals(listOf("beam"), english.hints.first().partIds)
        assertTrue(english.hints.none { it.kind == GameHintKind.WHAT_TO_TRY }, "Only the coach offers something to try")
        assertTrue(english.story.isEmpty())
        // The same test always reads the same.
        assertEquals(english, gameReading(level, failing, failedRun, Language.ENGLISH))

        val spanish = gameReading(level, failing, failedRun, Language.SPANISH)
        assertEquals(breakSentence(level, failing, broke, Language.SPANISH, first = true), spanish.hints.first().text)
        assertTrue("se rompió primero" in spanish.hints.first().text)
        assertEquals(english.hints.map { it.partIds }, spanish.hints.map { it.partIds })

        // Nothing broke: how the test went, whole, and then the part that worked hardest, by name.
        val stood = gameReading(level, standing, standingRun, Language.ENGLISH)
        assertEquals(runSentence(level, standing, standingRun, Language.ENGLISH), stood.hints.first().text)
        assertEquals(emptyList(), stood.hints.first().partIds)
        val ids = (level.given + standing.parts).map { it.id }.toSet()
        assertTrue(stood.hints.flatMap { it.partIds }.all { it in ids })
        stood.hints.filter { it.kind == GameHintKind.WHERE_TO_LOOK }.forEach { look ->
            assertEquals(listOf(standingRun.hardestPartId), look.partIds)
            assertTrue("worked hardest" in look.text)
        }
        // A reading passes the checks a model's hints go through, but for the digits a name may hold.
        assertTrue(english.hints.size <= GameCoaching.MAX_HINTS)
    }

    @Test
    fun theCoachSendsItsOwnRulesTheTestAndItsOneToolAndNothingOfTheScreening() =
        runTest {
            val agent = scripted(calling(goodCall))
            GameCoach(agent).advise(level, failing, failedRun)

            val request = agent.toolTurnRequests.single()
            assertEquals(GameCoachInstructions.TEXT, request.instructions)
            assertEquals(listOf(GameCoachTools.GIVE_GAME_HINTS), request.tools.map { it.name })
            assertTrue(request.data.startsWith(GameCoach.DATA_INTRODUCTION))
            assertTrue("\"outcome\":\"COLLAPSES\"" in request.data && "\"id\":\"beam\"" in request.data)
            assertEquals(GameCoach.MAX_OUTPUT_TOKENS, request.maxOutputTokens)
            // The size of a request, for the note on cost: the level, three parts and a one-step test.
            val size =
                request.instructions.length + request.data.length +
                    request.tools.sumOf { it.parameters.toString().length }
            assertTrue(size < 12_000, "A coaching request stays small: $size characters")
        }
}
