package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.bothColumnsHard
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.braceGoneTest
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.calling
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failedTest
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.goodCall
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hint
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hints
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.scripted
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standingTest
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.story
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.untestedTest
import io.github.jerrycode777.structlens.core.game.RunOutcome
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The coach of the building game: a model may only say sentences that point at parts, and every
 * sentence is held against the engine's record of the test (see [GameCoachFixtures] for the records).
 */
class GameCoachTest {
    private fun rejected(
        call: ToolCall,
        expected: ToolRejection,
    ): String {
        val (outcome, coaching) = GameCoachTools.execute(call, failedTest)
        val refusal = assertIs<ToolOutcome.Rejected>(outcome, call.arguments.toString())
        assertEquals(expected, refusal.reason, refusal.detail)
        assertNull(coaching, "A refused call says nothing")
        return refusal.detail
    }

    private val happened = hint("WHAT_HAPPENED", "The beam under the floor was bent until it broke.", "beam")

    @Test
    fun theFixturesAreWhatTheTestsAssume() {
        assertEquals(RunOutcome.COLLAPSES, failedTest.outcome)
        assertEquals(listOf("beam"), failedTest.breaks.map { it.partId })
        // In this record the left column had little to do: a sentence about what happened may not blame it.
        assertTrue(failedTest.steps.all { (it.use["left"] ?: 0.0) < GameCoaching.WORKED_HARD })
        assertTrue(failedTest.steps.any { (it.use["right"] ?: 0.0) >= GameCoaching.WORKED_HARD })
        assertTrue(bothColumnsHard.steps.any { (it.use["left"] ?: 0.0) >= GameCoaching.WORKED_HARD })
        assertEquals(RunOutcome.STANDS, standingTest.outcome)
        assertTrue(standingTest.breaks.isEmpty())
        assertFalse(untestedTest.tested)
    }

    @Test
    fun hintsAndAStoryThatMatchTheTestAreTakenAsTheyAre() {
        val (outcome, coaching) = GameCoachTools.execute(goodCall, failedTest)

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
        assertEquals(emptyList(), assertNotNull(GameCoachTools.execute(bare, failedTest).second).story)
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
                hints(listOf(hint("WHAT_HAPPENED", "The left column was working at its limit.", "left"))),
                ToolRejection.INVALID_VALUE,
            )
        assertTrue("neither broke nor worked hard" in blamed, blamed)
        // A step the timeline does not have, and a story told backwards.
        val last = failedTest.steps.lastIndex
        val beyond =
            rejected(
                hints(listOf(happened), listOf(story(last + 5, "Then the roof fell."))),
                ToolRejection.OUT_OF_RANGE,
            )
        assertTrue("the timeline has steps 0 to $last" in beyond, beyond)
        rejected(hints(listOf(happened), listOf(story(-1, "Before the test it was fine."))), ToolRejection.OUT_OF_RANGE)
        // A part that was already gone at the step a sentence is about.
        val call =
            hints(
                listOf(hint("WHERE_TO_LOOK", "Look at the frame.")),
                listOf(story(1, "It bent again.", "brace")),
            )
        val gone = assertIs<ToolOutcome.Rejected>(GameCoachTools.execute(call, braceGoneTest).first)
        assertTrue("no longer standing at step 1" in gone.detail, gone.detail)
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
            assertIs<ToolOutcome.Accepted>(GameCoachTools.execute(text(game), failedTest).first, game)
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
    fun theInstructionsAreTheGamesOwnAndNotTheScreenings() {
        val text = GameCoachInstructions.TEXT
        assertFalse("home owner" in text)
        assertTrue("Never write about a real building" in text)
        assertTrue("The engine decides everything" in text)
        assertTrue("the people came in" in text && "when the wind grew" in text)
        // The coach is the firm's senior, and neither knows nor asks the player's name.
        assertTrue("senior of a small made-up firm" in text && "as a mentor" in text, text.take(400))
        assertTrue("You do not know the player's name: never ask for one and never" in text)
    }

    @Test
    fun aRefusedAnswerIsToldWhyAndTheCorrectedOneIsTaken() =
        runTest {
            val wrong = hints(listOf(hint("WHAT_HAPPENED", "The left column was working at its limit.", "left")))
            val agent = scripted(calling(wrong), calling(goodCall))

            val outcome = GameCoach(agent).advise(failedTest)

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
            val refused = assertIs<GameCoachOutcome.Failed>(GameCoach(stubborn).advise(failedTest))
            assertEquals(AgentFailure.INVALID_RESPONSE, refused.kind)
            assertEquals(GameCoach.MAX_STEPS, stubborn.toolTurnRequests.size, "It is not asked for ever")

            val talker = scripted({ AgentReply.Proposal(message = "The beam broke, try a stronger one.") })
            val words = assertIs<GameCoachOutcome.Failed>(GameCoach(talker).advise(failedTest))
            assertEquals(GameCoach.ANSWERED_IN_WORDS, words.detail)
            assertEquals(2, talker.toolTurnRequests.size)
            assertTrue(talker.toolTurnRequests[1].remindToUseTools, "It was told once that only the tool counts")

            val down = scripted({ AgentReply.Failure(AgentFailure.NETWORK) })
            assertEquals(
                AgentFailure.NETWORK,
                assertIs<GameCoachOutcome.Failed>(GameCoach(down).advise(failedTest)).kind,
            )
            // A build that was never tested has nothing to coach from, and nothing is sent for it.
            val idle = scripted(calling(goodCall))
            assertIs<GameCoachOutcome.Failed>(GameCoach(idle).advise(untestedTest))
            assertTrue(idle.toolTurnRequests.isEmpty())
        }

    @Test
    fun theCoachSendsItsOwnRulesTheTestAndItsOneToolAndNothingOfTheScreening() =
        runTest {
            val agent = scripted(calling(goodCall))
            GameCoach(agent).advise(failedTest)

            val request = agent.toolTurnRequests.single()
            assertEquals(GameCoachInstructions.TEXT, request.instructions)
            assertEquals(listOf(GameCoachTools.GIVE_GAME_HINTS), request.tools.map { it.name })
            assertTrue(request.data.startsWith(GameCoach.DATA_INTRODUCTION))
            assertTrue("\"outcome\":\"COLLAPSES\"" in request.data && "\"id\":\"beam\"" in request.data)
            assertEquals(GameCoach.MAX_OUTPUT_TOKENS, request.maxOutputTokens)
        }

    @Test
    fun aSentenceThatSaysAPartBrokeMustPointAtOneThatDid() {
        fun refused(call: ToolCall): String {
            val outcome = GameCoachTools.execute(call, bothColumnsHard).first
            return assertIs<ToolOutcome.Rejected>(outcome, call.arguments.toString()).detail
        }
        val blamed = refused(hints(listOf(hint("WHAT_HAPPENED", "The left column gave way under the floor.", "left"))))
        assertTrue("points at 'left', which did not break" in blamed, blamed)
        assertTrue("The parts that broke are beam" in blamed, blamed)
        refused(hints(listOf(hint("WHAT_HAPPENED", "La columna izquierda se rompió.", "left"))))
        refused(hints(listOf(hint("WHAT_HAPPENED", "Something broke early on."))))
        // Saying that it worked hard is still true of the column, and saying the beam broke is true.
        for (fine in listOf(
            hint("WHAT_HAPPENED", "The left column was working close to its limit.", "left"),
            hint("WHAT_HAPPENED", "The beam broke under the floor.", "beam"),
            hint("WHAT_HAPPENED", "La viga se rompió bajo el piso.", "beam"),
        )) {
            assertIs<ToolOutcome.Accepted>(GameCoachTools.execute(hints(listOf(fine)), bothColumnsHard).first)
        }
        // A test in which nothing broke has no sentence about a break, and a story step neither.
        val calm = hint("WHAT_HAPPENED", "The beam broke.", "beam")
        val nothing = assertIs<ToolOutcome.Rejected>(GameCoachTools.execute(hints(listOf(calm)), standingTest).first)
        assertTrue("nothing broke in this test" in nothing.detail, nothing.detail)
        val look = hint("WHERE_TO_LOOK", "Look at the beam.", "beam")
        val told = hints(listOf(look), listOf(story(0, "Here the beam broke.", "beam")))
        val noBreak = assertIs<ToolOutcome.Rejected>(GameCoachTools.execute(told, standingTest).first)
        assertTrue("the timeline shows no break at that step" in noBreak.detail, noBreak.detail)
    }
}
