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
                }
            }
            assertEquals(build.parts.toSet(), BuildingTutorial.buildAfter(index).parts.toSet(), step.id)
        }
        assertEquals(RunOutcome.STANDS, steps.last().outcome)
        assertEquals(RunOutcome.COLLAPSES, steps.first { it.action == TutorialAction.TEST }.outcome)
    }

    @Test
    fun theFirstTestBreaksTheBeamsTheFixMakesHeavy() {
        val fell =
            simulateBuilding(
                level,
                BuildingTutorial.buildAfter(
                    BuildingTutorial.steps.indexOfFirst {
                        it.id ==
                            "first-test"
                    },
                ),
            )
        val fixed =
            BuildingTutorial.steps
                .first { it.id == "heavier-beams" }
                .parts
                .map { it.id }
        assertTrue(fell.firstBreak!!.partId in fixed, "${fell.firstBreak}")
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
        assertFalse(columns.matches(wanted.copy(type = PartType.HEAVY_COLUMN)), "the type counts")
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
