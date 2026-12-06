package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The tutorial on the training building, walked as a screen would walk it, and the free building site. */
class BuildingTutorialTest {
    private val level = BuildingTutorial.level

    @Test
    fun everyStepCanBeDoneInTurnAndEachTestEndsAsItSays() {
        val steps = BuildingTutorial.steps
        var build = BuildingBuild()
        steps.forEachIndexed { index, step ->
            when (step.action) {
                TutorialAction.BUILD -> {
                    assertTrue(step.parts.isNotEmpty(), step.id)
                    assertFalse(step.isDoneBy(build), "${step.id} is not done before it is built")
                    for (part in step.parts) {
                        assertTrue(part in step.parts && step.matches(part), step.id)
                        assertTrue(
                            step.view == null || step.view in part.editableIn,
                            "${step.id}: ${part.id} in ${step.view}",
                        )
                        // A part that takes the place of another, as a heavier beam does, replaces it.
                        val replaced = build.parts.filter { it.samePlaceAs(part) }
                        build = build.copy(parts = build.parts - replaced.toSet())
                        assertEquals(null, checkBuildingPart(level, build, part), "${step.id}: ${part.id}")
                        build = build.copy(parts = build.parts + part)
                    }
                    assertTrue(step.isDoneBy(build), step.id)
                }

                TutorialAction.TEST -> {
                    assertTrue(step.parts.isEmpty(), step.id)
                    assertFalse(step.isDoneBy(build), "${step.id}: a test step is done by a test, not a build")
                    val run = simulateBuilding(level, build)
                    assertEquals(step.outcome, run.outcome, "${step.id}: ${run.gaps} ${run.firstBreak}")
                    assertEquals(step.breaksIn, run.firstBreak?.phase, step.id)
                }
            }
            assertEquals(build.parts.toSet(), BuildingTutorial.buildAfter(index).parts.toSet(), step.id)
        }
        assertEquals(RunOutcome.STANDS, steps.last().outcome)
        assertEquals(RunOutcome.COLLAPSES, steps.first { it.action == TutorialAction.TEST }.outcome)
        // Short: a dozen steps at most, four of them tests.
        assertTrue(steps.size <= 11, "${steps.size} steps")
        assertEquals(4, steps.count { it.action == TutorialAction.TEST })
    }

    private fun runAt(id: String): BuildingRun =
        simulateBuilding(level, BuildingTutorial.buildAfter(BuildingTutorial.steps.indexOfFirst { it.id == id }))

    private fun idsOf(stepId: String) =
        BuildingTutorial.steps
            .single { it.id == stepId }
            .parts
            .map { it.id }

    @Test
    fun theTrainingBuildingMeetsItsWeightThePeopleTheWindAlongYAndAnEarthquakeAlongX() {
        assertEquals(listOf(Axis.Y), level.windAlong)
        assertTrue(level.wind > 0.0)
        assertEquals(listOf(Axis.X), level.shakeAlong)
        assertTrue(level.shake > 0.0)
        assertTrue(level.loads.all { it.dead > 0.0 && it.people > 0.0 })
        assertEquals(null, level.swayLimit, "every test ends in a break or stands, never in a sway limit")
        // The last test goes through every phase, the wind along Y and the shaking along X.
        val last = runAt("last-test")
        assertEquals(
            listOf(RunPhase.DEAD to null, RunPhase.LIVE to null, RunPhase.WIND to Axis.Y, RunPhase.QUAKE to Axis.X),
            last.steps.map { it.phase to it.direction }.distinct(),
        )
        assertEquals(emptyList(), last.twist, "both frames of each direction are braced alike, so no twist")
    }

    @Test
    fun theFirstTestBreaksALongBeamWhenThePeopleComeInAndTheFixMakesThemHeavy() {
        val fell = runAt("first-test")
        val broke = fell.firstBreak!!
        assertEquals(RunPhase.LIVE, broke.phase)
        assertEquals(BreakMode.BENDING, broke.mode)
        assertTrue(broke.partId in idsOf("heavier-beams"), "$broke")
        assertEquals(CollapseKind.FLOOR_FELL, fell.collapse)
        // The weight alone it held: nothing broke before the people.
        assertTrue(fell.steps.filter { it.phase == RunPhase.DEAD }.all { it.broke == null })
    }

    @Test
    fun theWindTestBreaksASideBeamAfterTheFloorHeldAndTheBracesGoInTheFramesAlongTheWind() {
        val run = runAt("wind-test")
        val broke = run.firstBreak!!
        assertEquals(RunPhase.WIND, broke.phase)
        assertEquals(Axis.Y, broke.direction)
        assertTrue(broke.partId in idsOf("frame-beams"), "a side beam: $broke")
        // The weight and the people it carried.
        assertTrue(
            run.steps.filter { it.phase != RunPhase.WIND }.all {
                it.broke == null &&
                    it.use.values.all { u -> u <= 1.0 }
            },
        )
        // The braces stand in the frames along the wind.
        val braces = BuildingTutorial.steps.single { it.id == "braces" }.parts
        assertTrue(braces.all { it is BuildingPart.Brace && it.line.axis == Axis.Y }, "$braces")
    }

    @Test
    fun theQuakeTestShakesTheOtherWayTheBracesDoNotHelpAndTheWallsGoInTheFramesAlongTheShaking() {
        val run = runAt("quake-test")
        val broke = run.firstBreak!!
        assertEquals(RunPhase.QUAKE, broke.phase)
        assertEquals(Axis.X, broke.direction)
        assertTrue(broke.partId in idsOf("heavier-beams"), "a front or back beam: $broke")
        // The wind it held, with the braces.
        assertTrue(run.steps.filter { it.phase == RunPhase.WIND }.all { it.broke == null })
        // What broke stands in a frame along X, where no brace is.
        val brokeOn =
            BuildingTutorial.steps
                .single { it.id == "heavier-beams" }
                .parts
                .single { it.id == broke.partId }
        assertEquals(Axis.X, (brokeOn as BuildingPart.Beam).line.axis)
        assertTrue(idsOf("braces").none { id -> run.breaks.any { it.partId == id } }, "${run.breaks}")
        val walls = BuildingTutorial.steps.single { it.id == "walls" }.parts
        assertTrue(walls.all { it is BuildingPart.Wall && it.line.axis == Axis.X }, "$walls")
    }

    @Test
    fun eachDirectionNeedsItsOwnTheLastBuildFallsWithoutEitherTheBracesOrTheWalls() {
        val last = BuildingTutorial.buildAfter(BuildingTutorial.steps.lastIndex)
        val stands = simulateBuilding(level, last)
        assertEquals(RunOutcome.STANDS, stands.outcome)
        assertTrue(stands.hardestUse < 0.8, "it stands with room to spare: ${stands.hardestUse}")
        val noBraces = simulateBuilding(level, last.copy(parts = last.parts.filterNot { it.id in idsOf("braces") }))
        assertEquals(RunPhase.WIND, noBraces.firstBreak?.phase, "the walls do nothing against the wind along Y")
        val noWalls = simulateBuilding(level, last.copy(parts = last.parts.filterNot { it.id in idsOf("walls") }))
        assertEquals(RunPhase.QUAKE, noWalls.firstBreak?.phase, "the braces do nothing against the shaking along X")
    }

    @Test
    fun aBraceCountsWhicheverDiagonalItTakesAndTheBuildingStandsEitherWay() {
        val braces = BuildingTutorial.steps.single { it.id == "braces" }
        val other = braces.parts.map { (it as BuildingPart.Brace).copy(id = "tapped", rising = false) }
        assertTrue(other.all { braces.matches(it) })
        val last = BuildingTutorial.buildAfter(BuildingTutorial.steps.lastIndex)
        val flipped =
            last.copy(
                parts =
                    last.parts.filterNot { it is BuildingPart.Brace } +
                        other.mapIndexed { i, b -> b.copy(id = "tapped-$i") },
            )
        assertEquals(RunOutcome.STANDS, simulateBuilding(level, flipped).outcome)
        val noWalls = flipped.copy(parts = flipped.parts.filterNot { it is BuildingPart.Wall })
        assertEquals(RunOutcome.COLLAPSES, simulateBuilding(level, noWalls).outcome)
    }

    @Test
    fun eachFailingTestBreaksTheBeamItsWordsName() {
        // The front beam (line 1) when the people come in; the side beam on line A in the wind along Y; the
        // front beam again in the earthquake along X.
        assertEquals("beam-1", runAt("first-test").firstBreak?.partId)
        assertEquals("beam-A", runAt("wind-test").firstBreak?.partId)
        assertEquals("beam-1", runAt("quake-test").firstBreak?.partId)
    }

    @Test
    fun theBeamsAreTaughtBothWaysTheFrontAndBackInThePlanTheSidesInTheirFrames() {
        val inPlan = BuildingTutorial.steps.single { it.id == "plan-beams" }
        val inFrames = BuildingTutorial.steps.single { it.id == "frame-beams" }
        assertEquals(BuildingView.PLAN, inPlan.view)
        assertEquals(BuildingView.ELEVATION, inFrames.view)
        val lines = { step: BuildingTutorialStep -> step.parts.map { (it as BuildingPart.Beam).line.axis } }
        assertEquals(listOf(Axis.X, Axis.X), lines(inPlan))
        assertEquals(listOf(Axis.Y, Axis.Y), lines(inFrames))
        // One right after the other, so the second is "another way" to do the same thing.
        assertEquals(BuildingTutorial.steps.indexOf(inPlan) + 1, BuildingTutorial.steps.indexOf(inFrames))
        assertTrue(BuildingTutorial.text(inFrames, Language.ENGLISH).ask.startsWith("Another way"))
        assertTrue(BuildingTutorial.text(inFrames, Language.SPANISH).ask.startsWith("Otra forma"))
        // A step is done by its parts, wherever they were built: the side beams from the plan count too.
        assertTrue(
            inFrames.isDoneBy(BuildingBuild(inFrames.parts.map { (it as BuildingPart.Beam).copy(id = "dragged") })),
        )
    }

    @Test
    fun aStepMatchesWhatAScreenBuiltWhateverIdItGaveIt() {
        val columns = BuildingTutorial.steps.first()
        val wanted = columns.parts.first() as BuildingPart.Column
        assertTrue(columns.matches(wanted.copy(id = "my-own-id")))
        assertFalse(columns.matches(wanted.copy(type = PartType.LIGHT_COLUMN)), "the type counts")
        assertFalse(
            columns.matches(wanted.copy(at = PlanNode(1, 1), storey = 0).copy(at = PlanNode(5, 5))),
            "the place counts",
        )
        val built =
            BuildingBuild(
                columns.parts.mapIndexed {
                    i,
                    part,
                    ->
                    (part as BuildingPart.Column).copy(id = "c$i")
                },
            )
        assertTrue(columns.isDoneBy(built))
        assertFalse(columns.isDoneBy(BuildingBuild(built.parts.drop(1))))
    }

    @Test
    fun everyStepIsWordedInBothLanguages() {
        for (language in Language.entries) {
            val texts = BuildingTutorial.steps.map { BuildingTutorial.text(it, language) }
            assertEquals(BuildingTutorial.steps.size, texts.map { it.ask }.toSet().size, "$language")
            for (text in texts) assertTrue(text.ask.isNotBlank() && text.shows.isNotBlank())
        }
    }

    @Test
    fun theFreeBuildingSiteHasNoLessonAndEveryPhaseCanBeSwitched() {
        for (size in FreeSiteSize.entries) {
            val site = BuildingLevels.freeSite(size)
            assertFalse(site.scored)
            assertTrue(site.grid.isWellFormed, "$size")
            val full = BuildingFixtures.frame(site)
            val walls =
                site.grid.lines.flatMap { line ->
                    (0 until site.grid.baysOn(line)).flatMap { bay ->
                        site.grid.storeys.indices.map { storey ->
                            BuildingPart.Wall("w-${line.id}-$bay-$storey", line, bay, storey)
                        }
                    }
                }
            assertTrue(
                full.parts.size + walls.size <= BuildingLevel.MAX_PARTS,
                "$size: ${full.parts.size + walls.size}",
            )
            assertEquals(emptyList(), buildingGapsOf(site, full.copy(parts = full.parts + walls)), "$size")
        }
        val calm = BuildingLevels.freeSite(FreeSiteSize.SMALL, shake = 0.0, people = false)
        assertEquals(0.0, calm.shake)
        assertTrue(calm.loads.all { it.people == 0.0 })
        assertEquals(
            BuildingLevels.FREE_SHAKE.endInclusive,
            BuildingLevels.freeSite(FreeSiteSize.SMALL, shake = 9.0).shake,
        )
        assertEquals(
            BuildingLevels.FREE_DEFAULT_SHAKE,
            BuildingLevels.freeSite(FreeSiteSize.SMALL, shake = Double.NaN).shake,
        )
        val windy = BuildingLevels.freeSite(FreeSiteSize.MEDIUM, wind = 99.0, windAlong = listOf(Axis.Y, Axis.Y))
        assertEquals(BuildingLevels.FREE_WIND.endInclusive, windy.wind)
        assertEquals(listOf(Axis.Y), windy.windAlong)
        assertEquals(listOf(Axis.X), BuildingLevels.freeSite(FreeSiteSize.SMALL, shakeAlong = emptyList()).shakeAlong)
        // Shaken harder, the same frame works harder.
        val frame =
            BuildingFixtures.frame(
                BuildingLevels.freeSite(FreeSiteSize.SMALL),
                PartType.HEAVY_COLUMN,
                PartType.HEAVY_BEAM,
            )
        val uses =
            listOf(0.05, 0.1, 0.15).map {
                simulateBuilding(BuildingLevels.freeSite(FreeSiteSize.SMALL, it), frame).hardestUse
            }
        assertTrue(uses.zipWithNext().all { (a, b) -> a < b }, "$uses")
    }
}
