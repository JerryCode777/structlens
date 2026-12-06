package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.ToolCall
import io.github.jerrycode777.structlens.core.agent.ToolOutcome
import io.github.jerrycode777.structlens.core.agent.ToolRejection
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hint
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hints
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.story
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.StoreyLoad
import io.github.jerrycode777.structlens.core.game.buildingBreakSentence
import io.github.jerrycode777.structlens.core.game.buildingRunSentence
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.core.game.twistSentence
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The coach on a test of a whole building: the same checks, the building's words, its directions and its twist notes. */
class BuildingCoachTest {
    private val x0 = FrameLine(Axis.X, 0)
    private val x1 = FrameLine(Axis.X, 1)

    private fun levelOn(
        grid: BuildingGrid,
        dead: Double = 1.0,
        wind: Double = 0.0,
        windAlong: List<Axis> = listOf(Axis.X),
        shake: Double = 0.0,
        shakeAlong: List<Axis> = listOf(Axis.X, Axis.Y),
    ) = BuildingLevel(
        id = "test-building",
        number = 13,
        grid = grid,
        foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
        loads = (1..grid.levels).map { StoreyLoad(it, dead, people = 2.0) },
        allowed = PartType.entries.toSet(),
        budget = 10_000,
        wind = wind,
        windAlong = windAlong,
        shake = shake,
        shakeAlong = shakeAlong,
        stars = StarRule(thriftyCost = 10_000, calmUse = 0.9),
    )

    /** One bay 4 along X by 2 along Y, four columns, a beam on each X line, and its slab. */
    private val grid = BuildingGrid(listOf(0, 4), listOf(0, 2), listOf(3))

    private fun build(beams: PartType) =
        BuildingBuild(
            listOf(
                BuildingPart.Column("c00", PlanNode(0, 0), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c10", PlanNode(1, 0), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c01", PlanNode(0, 1), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c11", PlanNode(1, 1), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Beam("front", x0, 0, 1, beams),
                BuildingPart.Beam("back", x1, 0, 1, beams),
                BuildingPart.Slab("slab", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            ),
        )

    private val heavy = levelOn(grid, dead = 30.0)
    private val falling = build(PartType.LIGHT_BEAM)
    private val fell = simulateBuilding(heavy, falling)
    private val windy = levelOn(grid, wind = 1.0, windAlong = listOf(Axis.X, Axis.Y))
    private val standing = build(PartType.HEAVY_BEAM)
    private val stood = simulateBuilding(windy, standing)

    @Test
    fun theFixturesAreWhatTheTestsAssume() {
        assertEquals(RunOutcome.COLLAPSES, fell.outcome)
        assertEquals(CollapseKind.FLOOR_FELL, fell.collapse)
        assertTrue(fell.firstBreak!!.partId in setOf("front", "back"))
        assertEquals(RunOutcome.STANDS, stood.outcome)
        assertTrue(stood.steps.any { it.direction == Axis.Y }, "The wind pushes along Y too")
    }

    @Test
    fun theModelIsShownTheBuildingWithItsLinesItsPartsAndTheDirectionOfEveryPush() {
        val brief = buildingCoachBrief(windy, standing, stood)
        val level = brief.getValue("level").jsonObject
        assertEquals("[\"1\",\"2\"]", level.getValue("x_lines").toString())
        assertEquals("[\"A\",\"B\"]", level.getValue("y_lines").toString())
        assertEquals("[\"X\",\"Y\"]", level.getValue("wind_along").toString())
        val parts = brief.getValue("parts").jsonArray.map { it.jsonObject }
        assertEquals(7, parts.size)
        val front = parts.single { it.getValue("id").toString() == "\"front\"" }
        assertEquals("[\"1\"]", front.getValue("lines").toString())
        assertTrue("analysed" in parts.single { it.getValue("id").toString() == "\"slab\"" })
        val timeline =
            brief
                .getValue("test")
                .jsonObject
                .getValue("timeline")
                .jsonArray
                .map { it.jsonObject }
        assertTrue(timeline.any { it["direction"]?.toString() == "\"Y\"" })
        for (foreign in listOf("assessment", "profile", "evidence", "owner", "photo", "player")) {
            assertFalse(foreign in brief.toString().lowercase(), foreign)
        }
    }

    @Test
    fun withoutAModelTheBuildingIsReadInItsOwnWords() {
        val reading = buildingReading(heavy, falling, fell, Language.ENGLISH)
        val first = fell.firstBreak!!
        assertEquals(
            buildingBreakSentence(heavy, falling, first, Language.ENGLISH, first = true),
            reading.hints.first().text,
        )
        assertEquals(listOf(first.partId), reading.hints.first().partIds)

        val calm = buildingReading(windy, standing, stood, Language.SPANISH)
        assertEquals(buildingRunSentence(windy, standing, stood, Language.SPANISH), calm.hints.first().text)
    }

    @Test
    fun aStoreyThatWouldTwistIsToldInTheGamesOwnWordsAndNeverChangesAnything() {
        val wide = BuildingGrid(listOf(0, 4), listOf(0, 3, 6), listOf(3))
        val x2 = FrameLine(Axis.X, 2)
        val frame =
            (0..1).flatMap { i ->
                (0..2).map { j -> BuildingPart.Column("c$i$j", PlanNode(i, j), 0, PartType.LIGHT_COLUMN) }
            } +
                listOf(x0, x1, x2).map { BuildingPart.Beam("b${it.id}", it, 0, 1, PartType.LIGHT_BEAM) } +
                (0..1).map { BuildingPart.Slab("s$it", PlanBay(0, it), 1, SlabType.THIN_SLAB) } +
                (0..1).flatMap { i ->
                    (0..1).map { bay ->
                        BuildingPart.Beam("y$i$bay", FrameLine(Axis.Y, i), bay, 1, PartType.LIGHT_BEAM)
                    }
                } +
                BuildingPart.Wall("w", x0, 0, 0)
        val level = levelOn(wide, shake = 0.1, shakeAlong = listOf(Axis.X))
        val run = simulateBuilding(level, BuildingBuild(frame))
        val note = run.twist.single()

        val reading = buildingReading(level, BuildingBuild(frame), run, Language.ENGLISH)
        assertTrue(reading.hints.any { it.text == twistSentence(note, Language.ENGLISH) })
        val twist = buildingCoachBrief(level, BuildingBuild(frame), run).getValue("test").jsonObject.getValue("twist")
        assertEquals(1, twist.jsonArray.size)
    }

    @Test
    fun theCoachsAnswerIsHeldAgainstTheBuildingsRecord() {
        val test = coachTestOf(heavy, falling, fell)
        val broke = fell.firstBreak!!.partId

        fun check(call: ToolCall) = GameCoachTools.execute(call, test).first

        assertIs<ToolOutcome.Accepted>(
            check(hints(listOf(hint("WHAT_HAPPENED", "The beam under the floor gave way.", broke)))),
        )
        // A part that is not in this building, and a slab blamed for working hard: slabs are never analysed.
        assertIs<ToolOutcome.Rejected>(check(hints(listOf(hint("WHERE_TO_LOOK", "Look at the brace.", "brace")))))
        val slab =
            assertIs<ToolOutcome.Rejected>(
                check(hints(listOf(hint("WHAT_HAPPENED", "The slab was overloaded.", "slab")))),
            )
        assertEquals(ToolRejection.INVALID_VALUE, slab.reason)
        // A step the record does not hold.
        val told =
            hints(
                listOf(hint("WHERE_TO_LOOK", "Look at the front.", "front")),
                listOf(story(fell.steps.size + 3, "Then it fell.")),
            )
        assertIs<ToolOutcome.Rejected>(check(told))
    }

    @Test
    fun theCoachIsAskedAboutABuildingWithItsOwnDataAndNoChangeToPropose() =
        runTest {
            val broke = fell.firstBreak!!.partId
            val call = hints(listOf(hint("WHAT_HAPPENED", "The beam under the floor gave way.", broke)))
            val agent = ScriptedVisionAgent(toolTurnScript = { AgentReply.Proposal(listOf(call)) })

            val outcome = GameCoach(agent).advise(heavy, falling, fell)

            val advice = assertIs<GameCoachOutcome.Advice>(outcome)
            assertEquals(
                listOf(broke),
                advice.coaching.hints
                    .single()
                    .partIds,
            )
            val request = agent.toolTurnRequests.single()
            assertEquals(listOf(GameCoachTools.GIVE_GAME_HINTS), request.tools.map { it.name })
            assertTrue("\"x_lines\"" in request.data)
            // The size of a request, for the note on cost: the instructions, the building and its test, the tool.
            val size =
                request.instructions.length + request.data.length +
                    request.tools.sumOf { it.parameters.toString().length }
            assertTrue(size < 12_000, "A coaching request stays small: $size characters")
            assertTrue("whole building" in GameCoachInstructions.TEXT)
            assertTrue("never that the twist was tested, counted or penalised" in GameCoachInstructions.TEXT)
            assertTrue("the game does not simulate twisting" in GameCoachInstructions.TEXT)
            // A build that was not tested sends nothing.
            val empty = BuildingBuild()
            val untested = simulateBuilding(heavy, empty)
            val idle = ScriptedVisionAgent(toolTurnScript = { AgentReply.Proposal(listOf(call)) })
            assertIs<GameCoachOutcome.Failed>(GameCoach(idle).advise(heavy, empty, untested))
            assertTrue(idle.toolTurnRequests.isEmpty())
            assertNotNull(untested)
        }

    @Test
    fun aLoadOnOneBayIsShownAsSuchAndAWholeFloorLoadNamesNoBays() {
        val top = BuildingLevels.byId("heavy-top")!!
        val partial = top.loads.single { it.bays != null }
        val brief = buildingCoachBrief(top, BuildingBuild(), simulateBuilding(top, BuildingBuild()))
        val loads =
            brief
                .getValue("level")
                .jsonObject
                .getValue("loads")
                .jsonArray
                .map { it.jsonObject }
        val named = loads.single { "only_on_bays" in it }
        assertEquals(partial.level.toString(), named.getValue("floor").toString())
        assertEquals(partial.bays!!.size, named.getValue("only_on_bays").jsonArray.size)
        assertTrue(loads.filter { "only_on_bays" !in it }.size == top.loads.count { it.bays == null })
    }
}
