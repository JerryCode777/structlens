package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.InspectionToolbox
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.calling
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.callingBoth
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.change
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failedRun
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.failing
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.goodCall
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hint
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hints
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.level
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.middleColumn
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.scripted
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standing
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.standingRun
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.story
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BreakMode
import io.github.jerrycode777.structlens.core.game.BuildEdit
import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.breakSentence
import io.github.jerrycode777.structlens.core.game.checkEdit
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
    /** A part to add, as a change names it: its type and its two ends on the grid. */
    private fun part(
        type: String,
        fromX: Int,
        fromY: Int,
        toX: Int,
        toY: Int,
    ) = Triple(type, GridPoint(fromX, fromY), GridPoint(toX, toY))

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
        // It breaks once the people come in, the first load after its own weight.
        assertEquals(RunPhase.LIVE, failedRun.firstBreak?.phase)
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
                hints(listOf(hint("WHAT_HAPPENED", "The left column was working at its limit.", "left"))),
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
            val wrong = hints(listOf(hint("WHAT_HAPPENED", "The left column was working at its limit.", "left")))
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

    @Test
    fun aSentenceThatSaysAPartBrokeMustPointAtOneThatDid() {
        // In the real test both columns worked hard and only the beam broke.
        val real = simulate(level, failing)

        fun refused(call: ToolCall): String {
            val outcome = GameCoachTools.execute(call, level, failing, real).first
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
            assertIs<ToolOutcome.Accepted>(GameCoachTools.execute(hints(listOf(fine)), level, failing, real).first)
        }
        // A test in which nothing broke has no sentence about a break, and a story step neither.
        val calm = hint("WHAT_HAPPENED", "The beam broke.", "beam")
        val nothing =
            assertIs<ToolOutcome.Rejected>(
                GameCoachTools.execute(hints(listOf(calm)), level, standing, standingRun).first,
            )
        assertTrue("nothing broke in this test" in nothing.detail, nothing.detail)
        val look = hint("WHERE_TO_LOOK", "Look at the beam.", "beam")
        val told = hints(listOf(look), listOf(story(0, "Here the beam broke.", "beam")))
        val noBreak = assertIs<ToolOutcome.Rejected>(GameCoachTools.execute(told, level, standing, standingRun).first)
        assertTrue("the timeline shows no break at that step" in noBreak.detail, noBreak.detail)
    }

    @Test
    fun aProposedChangeIsCheckedByTheLevelsOwnRulesAndComesBackAsOrdinaryEdits() {
        fun propose(call: ToolCall) = GameCoachTools.proposeChange(call, level, failing)

        fun refused(call: ToolCall): String =
            assertIs<ToolOutcome.Rejected>(propose(call).first, call.arguments.toString()).detail

        val (outcome, added) = propose(middleColumn)
        assertIs<ToolOutcome.Accepted>(outcome)
        val add = assertIs<BuildEdit.Add>(assertNotNull(added).edits.single())
        assertEquals(GameCoachTools.NEW_PART_ID + "1", add.part.id, "The id is the app's, and free")
        assertEquals(GridPoint(2, 0) to GridPoint(2, 2), add.part.a to add.part.b)
        assertNull(checkEdit(level, failing, add), "It is an edit the game itself would take")

        // A swap is a removal and then an addition, checked one after the other.
        val heavier = change("SWAP", remove = "beam", add = part("HEAVY_BEAM", 0, 2, 4, 2))
        val swap = assertNotNull(propose(heavier).second).edits
        assertEquals(BuildEdit.Remove("beam"), swap.first())
        assertEquals(PartType.HEAVY_BEAM, assertIs<BuildEdit.Add>(swap.last()).part.type)
        val removal = assertNotNull(propose(change("REMOVE", remove = "beam")).second)
        assertEquals(listOf(BuildEdit.Remove("beam")), removal.edits)

        // What the level does not allow is refused with the level's own reason.
        assertTrue("TYPE_NOT_ALLOWED" in refused(change("ADD", add = part("BRACE", 0, 0, 2, 2))))
        assertTrue("OUTSIDE_THE_GRID" in refused(change("ADD", add = part("LIGHT_COLUMN", 9, 0, 9, 2))))
        assertTrue("NOT_FOUND" in refused(change("REMOVE", remove = "no-such-part")))
        assertTrue("OVER_BUDGET" in refused(change("ADD", add = part("HEAVY_BEAM", 0, 1, 4, 1))))
        // A swap that puts the same part back, a missing half, a promise, a number, a field of its own.
        val same = change("SWAP", remove = "beam", add = part("LIGHT_BEAM", 4, 2, 0, 2))
        assertTrue("puts back the same part" in refused(same))
        refused(change("SWAP", remove = "beam"))
        refused(change("ADD", remove = "beam", add = part("LIGHT_COLUMN", 2, 0, 2, 2)))
        refused(change("ADD", text = "Add 1 column and it holds.", add = part("LIGHT_COLUMN", 2, 0, 2, 2)))
        val promised = JsonObject(middleColumn.arguments + ("will_stand" to JsonPrimitive(true)))
        refused(ToolCall("x", GameCoachTools.PROPOSE_GAME_CHANGE, promised))
        // Nothing was applied by any of it.
        assertEquals(3, failing.parts.size)
    }

    @Test
    fun aChangeIsAskedForOnlyWhereItCanBeShownAndNeverCostsAnotherCall() =
        runTest {
            // Not offered: the tool is not in the request, and a change sent anyway is not taken.
            val unasked = scripted(callingBoth(goodCall, middleColumn))
            val plain = assertIs<GameCoachOutcome.Advice>(GameCoach(unasked).advise(level, failing, failedRun))
            assertNull(plain.change)
            val offered =
                unasked.toolTurnRequests
                    .single()
                    .tools
                    .map { it.name }
            assertEquals(listOf(GameCoachTools.GIVE_GAME_HINTS), offered)

            // Offered: hints and one change in the same reply.
            val both = scripted(callingBoth(goodCall, middleColumn))
            val advice =
                assertIs<GameCoachOutcome.Advice>(
                    GameCoach(both).advise(level, failing, failedRun, offerChange = true),
                )
            assertEquals(
                2,
                both.toolTurnRequests
                    .single()
                    .tools.size,
            )
            assertIs<BuildEdit.Add>(assertNotNull(advice.change).edits.single())
            assertEquals(3, advice.coaching.hints.size)

            // A change the level refuses is dropped; the hints are kept and the model is not asked again.
            val bad = change("ADD", add = part("BRACE", 0, 0, 2, 2))
            val dropped = scripted(callingBoth(goodCall, bad))
            val kept =
                assertIs<GameCoachOutcome.Advice>(
                    GameCoach(dropped).advise(level, failing, failedRun, offerChange = true),
                )
            assertNull(kept.change)
            assertEquals(1, dropped.toolTurnRequests.size)

            // A change without hints is not shown by itself: the hints are what was asked for.
            val alone = scripted(calling(middleColumn))
            assertIs<GameCoachOutcome.Failed>(GameCoach(alone).advise(level, failing, failedRun, offerChange = true))
            assertTrue("never that it works" in GameCoachInstructions.TEXT)
        }

    @Test
    fun theBriefSaysInWhichPhaseOfTheTestEachStepAndEachBreakCame() {
        val brief = gameCoachBrief(level, failing, failedRun)
        val test = brief.getValue("test").jsonObject
        val broke =
            test
                .getValue("breaks")
                .jsonArray
                .single()
                .jsonObject
        val first = assertNotNull(failedRun.firstBreak)
        assertEquals("\"${first.phase.name}\"", broke.getValue("phase").toString())
        assertEquals(first.phaseStep.toString(), broke.getValue("phase_step").toString())
        val step =
            test
                .getValue("timeline")
                .jsonArray
                .first()
                .jsonObject
        for (field in listOf("phase", "phase_step", "phase_steps", "live", "wind", "shake")) {
            assertTrue(field in step, "Each step says $field")
        }
        assertTrue("four phases" in test.getValue("timeline_note").toString())
        assertTrue(
            "the people came in" in GameCoachInstructions.TEXT && "when the wind grew" in GameCoachInstructions.TEXT,
        )
    }

    @Test
    fun theCoachIsTheFirmsSeniorAndNeitherKnowsNorAsksThePlayersName() {
        val text = GameCoachInstructions.TEXT
        assertTrue("senior of a small made-up firm" in text && "as a mentor" in text, text.take(400))
        assertTrue("You do not know the player's name: never ask for one and never" in text)
        // What the coach is given holds nothing of the player: only the level, the build and the run.
        val data = gameCoachBrief(level, failing, failedRun).toString().lowercase()
        for (word in listOf("player_name", "playername", "colleague", "colega")) assertFalse(word in data, word)
    }
}
