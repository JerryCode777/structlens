package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.with
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Before a failed test, the senior's second hint says what to build first, read from the level's floors and core's checks. */
class FirstStepHintsTest {
    private val firstBeam = BuildingLevels.byId("first-beam")!!
    private val a = FrameLine(Axis.Y, 0)
    private val b = FrameLine(Axis.Y, 1)

    private fun columns(level: BuildingLevel) = frame(level).parts.filterIsInstance<BuildingPart.Column>()

    private fun beams(level: BuildingLevel) = frame(level).parts.filterIsInstance<BuildingPart.Beam>()

    @Test
    fun anEmptySiteStartsWithTheColumnsOfTheGroundStorey() {
        val hint = firstStepHintOf(firstBeam, BuildingBuild())
        assertEquals(FirstStepKind.COLUMNS, hint.kind)
        assertEquals(0, hint.storey)
        assertEquals(firstBeam.foundations.toSet(), hint.nodes.toSet())
        val words = firstStepHintSentence(hint, firstBeam, BuildingBuild(), Language.ENGLISH)
        assertTrue("storey 1 still needs columns at A-1" in words, words)
        val spanish = firstStepHintSentence(hint, firstBeam, BuildingBuild(), Language.SPANISH)
        assertTrue("al piso 1 aún le faltan columnas en A-1" in spanish, spanish)
    }

    @Test
    fun withTheColumnsUpTheBeamsAskedForAreOnlyTheOnesThatCarryTheSlab() {
        // The long room's slab spans its short way, onto the beams on axes A and B; the front and back carry nothing.
        val build = BuildingBuild(columns(firstBeam))
        val hint = firstStepHintOf(firstBeam, build)
        assertEquals(FirstStepKind.BEAMS, hint.kind)
        assertEquals(listOf(a to 0, b to 0), hint.beams)
        val words = firstStepHintSentence(hint, firstBeam, build, Language.ENGLISH)
        assertTrue("on top of storey 1: on axes A 1–2, B 1–2." in words, words)
        assertTrue("en los ejes A 1–2, B 1–2" in firstStepHintSentence(hint, firstBeam, build, Language.SPANISH))
    }

    @Test
    fun withTheBeamsUpTheFloorAsksForItsSlab() {
        val build = BuildingBuild(columns(firstBeam) + beams(firstBeam).filter { it.line.axis == Axis.Y })
        val hint = firstStepHintOf(firstBeam, build)
        assertEquals(FirstStepKind.SLAB, hint.kind)
        assertEquals(listOf(PlanBay(0, 0)), hint.bays)
        val words = firstStepHintSentence(hint, firstBeam, build, Language.ENGLISH)
        assertTrue("storey 1 still needs its slab on top between A–B and 1–2" in words, words)
    }

    @Test
    fun aMissingColumnHighUpIsAskedForInItsOwnStorey() {
        val level = BuildingLevels.byId("two-storeys")!!
        val build = frame(level).copy(parts = frame(level).parts.filterNot { it.id == "c-B-2-2" })
        val hint = firstStepHintOf(level, build)
        assertEquals(FirstStepKind.COLUMNS, hint.kind)
        assertEquals(2, hint.storey)
        assertEquals(listOf(PlanNode(1, 1)), hint.nodes)
    }

    @Test
    fun aPartThatBreaksARuleIsToBeFixedFirstInCoresOwnWords() {
        // A heavy column is not allowed on the first level: a build loaded from elsewhere may still hold one.
        val wrong = BuildingPart.Column("c-A-1-0", PlanNode(0, 0), 0, PartType.HEAVY_COLUMN)
        val build = frame(firstBeam).with(wrong)
        val hint = firstStepHintOf(firstBeam, build)
        assertEquals(FirstStepKind.FIX, hint.kind)
        assertEquals(BuildingGapKind.PART_REFUSED, hint.gap?.kind)
        assertEquals(
            "Fix this first: the column at A-1 of storey 1 breaks a rule of this level.",
            firstStepHintSentence(hint, firstBeam, build, Language.ENGLISH),
        )
    }

    @Test
    fun aCompleteFrameIsToBeTestedOnEveryLevel() {
        for (level in BuildingLevels.all) {
            val hint = firstStepHintOf(level, frame(level))
            assertEquals(FirstStepKind.TEST, hint.kind, level.id)
            assertTrue("Press Test" in firstStepHintSentence(hint, level, frame(level), Language.ENGLISH))
        }
    }

    @Test
    fun followingTheStepsOnEveryLevelLeadsToABuildingReadyToTest() {
        for (level in BuildingLevels.all) {
            val full = frame(level).parts
            var build = BuildingBuild()
            var steps = 0
            while (true) {
                val hint = firstStepHintOf(level, build)
                if (hint.kind == FirstStepKind.TEST) break
                assertTrue(hint.kind != FirstStepKind.FIX, "${level.id}: $hint")
                // The parts the hint names, taken from the full frame; every one is a real place on the level.
                val named =
                    full.filter { part ->
                        when (part) {
                            is BuildingPart.Column -> {
                                hint.kind == FirstStepKind.COLUMNS && part.storey == hint.storey &&
                                    part.at in hint.nodes
                            }

                            is BuildingPart.Beam -> {
                                hint.kind == FirstStepKind.BEAMS && part.level == hint.storey!! + 1 &&
                                    (part.line to part.bay) in hint.beams
                            }

                            is BuildingPart.Slab -> {
                                hint.kind == FirstStepKind.SLAB && part.level == hint.storey!! + 1 &&
                                    part.bay in hint.bays
                            }

                            else -> {
                                false
                            }
                        }
                    }
                assertTrue(named.isNotEmpty(), "${level.id}: $hint names nothing to build")
                build = BuildingBuild(build.parts + named)
                assertTrue(++steps < 50, level.id)
            }
            assertEquals(emptyList(), buildingGapsOf(level, build), level.id)
        }
    }
}
