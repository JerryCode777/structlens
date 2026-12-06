package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingFixtures.frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The senior's hints are read from the level and from the failed test, and the studio's solution caps the stars. */
class LevelHintsTest {
    private fun level(id: String) = BuildingLevels.byId(id)!!

    private fun hintOfPlainFrame(id: String): Pair<PlaceHint, String> {
        val level = level(id)
        val build = frame(level)
        val run = simulateBuilding(level, build)
        val hint = assertNotNull(placeHintOf(level, build, run), id)
        return hint to placeHintSentence(hint, level, build, Language.ENGLISH)
    }

    @Test
    fun theFirstHintIsTheLessonOfTheLevel() {
        val level = level("two-rooms")
        assertEquals(buildingLevelText(level, Language.ENGLISH).lesson, ideaHint(level, Language.ENGLISH))
        assertEquals(buildingLevelText(level, Language.SPANISH).lesson, ideaHint(level, Language.SPANISH))
    }

    @Test
    fun aBeamThatBreaksUnderTheWeightAsksForAHeavyBeamOnItsLine() {
        val (hint, words) = hintOfPlainFrame("first-beam")
        assertEquals(HintFix.HEAVIER_BEAM, hint.fix)
        val line = assertNotNull(hint.line)
        assertEquals(Axis.Y, line.axis, "a long side beam: $hint")
        assertEquals(0, hint.storey)
        assertNull(hint.direction)
        assertTrue("axis ${lineLabel(line)}" in words && "heavy beam" in words, words)
    }

    @Test
    fun aGroundColumnCrushedByTheFloorsAboveAsksForAHeavyColumn() {
        val (hint, words) = hintOfPlainFrame("two-storeys")
        assertEquals(HintFix.HEAVIER_COLUMN, hint.fix)
        assertEquals(0, hint.storey)
        assertTrue("column" in words && "heavy column" in words, words)
    }

    @Test
    fun aBreakInTheWindAsksForBracesWhereTheLevelHasNoWalls() {
        val (hint, words) = hintOfPlainFrame("first-shake")
        assertEquals(Axis.X, hint.direction)
        assertEquals(RunPhase.WIND, hint.phase)
        assertEquals(HintFix.BRACES, hint.fix)
        assertTrue("braces in the frames along X" in words, words)
    }

    @Test
    fun aBreakInTheShakingAsksForWallsWhereTheyFit() {
        val (hint, _) = hintOfPlainFrame("first-wall")
        assertEquals(HintFix.WALLS, hint.fix)
        assertEquals(Axis.X, hint.direction)
    }

    @Test
    fun whereNoBraceFitsAlongThePushTheFramesAlongItAreMadeHeavier() {
        // The long shed with strong frames in the middle only: it carries the weight, and the wind along Y
        // breaks an end frame, which is too deep for a brace.
        val level = level("long-shed")
        val plain = frame(level)
        val build =
            plain.copy(
                parts =
                    plain.parts.map { part ->
                        when {
                            part is BuildingPart.Beam && part.line.axis == Axis.Y && part.line.index in 1..3 -> {
                                part.copy(type = PartType.HEAVY_BEAM)
                            }

                            part is BuildingPart.Column && part.at.i in 1..3 -> {
                                part.copy(type = PartType.HEAVY_COLUMN)
                            }

                            else -> {
                                part
                            }
                        }
                    },
            )
        val hint = assertNotNull(placeHintOf(level, build, simulateBuilding(level, build)))
        assertEquals(Axis.Y, hint.direction, "$hint")
        assertEquals(HintFix.HEAVIER_FRAME, hint.fix)
    }

    @Test
    fun aBuildingThatSwaysTooFarIsToldWhichWayAndOnWhichAxis() {
        val (hint, words) = hintOfPlainFrame("too-much-sway")
        assertTrue(hint.swayed)
        assertNull(hint.partId)
        assertEquals(Axis.X, hint.direction)
        assertEquals(Axis.X, hint.line?.axis)
        assertEquals(HintFix.BRACES, hint.fix)
        assertTrue("swayed too far along X" in words, words)
    }

    @Test
    fun thePlaceHintSpeaksSpanish() {
        val level = level("first-beam")
        val build = frame(level)
        val hint = assertNotNull(placeHintOf(level, build, simulateBuilding(level, build)))
        val words = placeHintSentence(hint, level, build, Language.SPANISH)
        assertTrue("viga gruesa" in words && "eje" in words, words)
    }

    @Test
    fun aPassedOrUntestedBuildGetsNoPlaceHint() {
        val level = level("first-beam")
        val solution = StudioSolutions.of(level.id)!!
        assertNull(placeHintOf(level, solution, simulateBuilding(level, solution)))
        val empty = BuildingBuild()
        assertNull(placeHintOf(level, empty, simulateBuilding(level, empty)))
    }

    @Test
    fun seeingTheStudioSolutionCapsAPassAtOneStar() {
        val level = level("first-beam")
        val run = simulateBuilding(level, StudioSolutions.of(level.id)!!)
        assertEquals(3, run.stars)
        assertEquals(STUDIO_HINT_STARS, run.cappedAfterStudioHint(studioSeen = true).stars)
        assertEquals(3, run.cappedAfterStudioHint(studioSeen = false).stars)
        val failed = simulateBuilding(level, frame(level))
        assertEquals(0, failed.cappedAfterStudioHint(studioSeen = true).stars)
        // Stars earned on an earlier visit stay.
        val before = GameProgress().after(run)
        assertEquals(3, before.after(run.cappedAfterStudioHint(studioSeen = true)).starsOf(level.id))
    }

    @Test
    fun onlyTheScoredLevelsOfTheCampaignOfferHints() {
        assertTrue(BuildingLevels.all.all { it.offersHints() })
        assertFalse(BuildingLevels.training.offersHints())
        assertFalse(BuildingLevels.freeSite(FreeSiteSize.entries.first()).offersHints())
    }

    @Test
    fun aPassIsComparedWithTheStudiosCost() {
        assertEquals(StudioComparison.YOURS_CHEAPER, compareWithStudio(yours = 400, studio = 500))
        assertEquals(StudioComparison.SAME, compareWithStudio(yours = 500, studio = 500))
        assertEquals(StudioComparison.STUDIO_CHEAPER, compareWithStudio(yours = 510, studio = 500))
    }
}
