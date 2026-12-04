package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** A test of a build: its timeline, its verdict, its stars, and that it is the same every time. */
class GameRunTest {
    private val everyRun =
        GameLevels.all.flatMap { level ->
            val played = GameSolutions.byLevel.getValue(level.id)
            listOf(played.naive, played.solution, played.best).map { level to it }
        }

    @Test
    fun theFixtureIsALongBeamThatBreaksUnderTheWeightAloneAndOneColumnFixesIt() {
        val run = GameFixtures.failingRun
        assertEquals(RunOutcome.COLLAPSES, run.outcome)
        assertEquals(CollapseKind.FLOOR_FELL, run.collapse)
        assertEquals(GameFixtures.BEAM_ID, run.firstBreak?.partId)
        assertEquals(BreakMode.BENDING, run.firstBreak?.mode)
        assertEquals(RunPhase.LIVE, run.firstBreak?.phase)
        // It stood under its own weight; it broke as the people came in.
        assertEquals(RunPhase.DEAD, run.steps.first().phase)
        val only = run.steps.last()
        assertEquals(RunPhase.LIVE, only.phase)
        assertEquals(run.firstBreak, only.broke)
        assertTrue(only.use.getValue(GameFixtures.BEAM_ID) > 1.0)
        assertEquals(0, run.stars)

        assertNull(checkEdit(GameFixtures.level, GameFixtures.failingBuild, GameFixtures.fix))
        val fixed = simulate(GameFixtures.level, GameFixtures.failingBuild.applying(GameFixtures.fix))
        assertEquals(RunOutcome.STANDS, fixed.outcome)
        assertTrue(fixed.breaks.isEmpty() && fixed.stars >= 1)
    }

    @Test
    fun theSameLevelAndBuildAlwaysGiveTheSameRun() {
        for ((level, build) in everyRun) assertEquals(simulate(level, build), simulate(level, build), level.id)
    }

    @Test
    fun everyStepIsASolvedStateAndTheTimelineHangsTogether() {
        for ((level, build) in everyRun) {
            val run = simulate(level, build)
            val ids = (level.given + build.parts).map { it.id }.toSet()
            val gone = mutableSetOf<String>()
            assertTrue(run.steps.isNotEmpty(), level.id)
            assertEquals(run.steps.indices.toList(), run.steps.map { it.index }, level.id)
            assertEquals(
                run.steps.map { it.loadStep }.sorted(),
                run.steps.map { it.loadStep },
                "${level.id}: steps in order",
            )
            assertEquals(run.steps.mapNotNull { it.broke }, run.breaks, level.id)
            for (step in run.steps) {
                assertEquals(step.loadStep == 0, step.phase == RunPhase.DEAD, level.id)
                assertEquals(step.phase == RunPhase.QUAKE, step.shake != 0.0, level.id)
                assertTrue(abs(step.shake) <= level.shake + 1e-12, level.id)
                // What broke earlier is no longer there; what is there has a use that is a number.
                assertEquals(ids - gone, step.use.keys, "${level.id} step ${step.index}")
                assertTrue(step.use.values.all { it.isFinite() && it >= 0.0 }, level.id)
                // Nothing that reaches a screen moved further than a cell: no state from a frame that is falling.
                assertTrue(step.shifts.all { abs(it.dx) <= GameLevel.CELL && abs(it.dy) <= GameLevel.CELL }, level.id)
                assertEquals(
                    step.shifts.size,
                    step.shifts
                        .map { it.at }
                        .toSet()
                        .size,
                    level.id,
                )
                val worst = step.use.maxByOrNull { it.value }
                val broke = step.broke
                if (broke == null) {
                    assertTrue(
                        worst == null || worst.value <= 1.0,
                        "${level.id}: nothing over its strength is left standing",
                    )
                } else {
                    assertTrue(step.use.getValue(broke.partId) > 1.0, level.id)
                    assertEquals(
                        worst?.value,
                        step.use.getValue(broke.partId),
                        "${level.id}: the hardest-worked part breaks",
                    )
                    assertEquals(step.loadStep, broke.loadStep, level.id)
                    gone += broke.partId
                }
            }
            // A run that goes on after a break solved the structure again without the broken part.
            assertEquals(run.outcome == RunOutcome.COLLAPSES, run.collapse != null, level.id)
            if (run.outcome == RunOutcome.STANDS) assertNull(run.steps.last().broke, level.id)
            assertEquals(run.cost, build.cost, level.id)
        }
    }

    @Test
    fun theLoadsComeInOrderAndEachAddsToTheLast() {
        // A level with all four: the dead load, the people, the wind, then the ground shaking.
        val level = GameLevels.byId("four-storeys")!!
        val run = simulate(level, GameSolutions.byLevel.getValue(level.id).best)
        assertEquals(RunOutcome.STANDS, run.outcome)
        val phases =
            listOf(RunPhase.DEAD) + List(level.liveSteps) { RunPhase.LIVE } + List(level.windSteps) { RunPhase.WIND } +
                List(2 * level.shakeSteps) { RunPhase.QUAKE }
        assertEquals(phases, run.steps.map { it.phase })
        assertEquals(
            run.steps
                .map {
                    it.loadStep
                }.distinct(),
            (0..level.liveSteps + level.windSteps + level.shakeSteps).toList(),
        )
        for (step in run.steps) {
            val people =
                if (step.phase ==
                    RunPhase.LIVE
                ) {
                    step.phaseStep.toDouble() / level.liveSteps
                } else if (step.phase ==
                    RunPhase.DEAD
                ) {
                    0.0
                } else {
                    1.0
                }
            val wind =
                if (step.phase ==
                    RunPhase.WIND
                ) {
                    step.phaseStep.toDouble() / level.windSteps
                } else {
                    // The wind drops before the ground shakes: the two never act together.
                    0.0
                }
            assertTrue(abs(step.live - people) < 1e-12 && abs(step.wind - wind) < 1e-12, "step ${step.index}")
            assertEquals(if (step.phase == RunPhase.DEAD) 0 else step.phaseStep, step.phaseStep)
        }
        val quakes = run.steps.filter { it.phase == RunPhase.QUAKE }.map { it.shake }
        quakes.chunked(2).forEachIndexed { index, (right, left) ->
            assertTrue(abs(right - level.shake * (index + 1) / level.shakeSteps) < 1e-12)
            assertEquals(-right, left)
        }
        // People weigh: the hardest-working part works harder once they are in.
        val dead =
            run.steps
                .first()
                .use.values
                .max()
        val withPeople =
            run.steps
                .last { it.phase == RunPhase.LIVE }
                .use.values
                .max()
        assertTrue(withPeople > dead)
        // The wind comes from the left: the top moves right, more at every step.
        val top =
            run.steps
                .first()
                .shifts
                .filter { it.at.y == 8 }
                .map { it.at }
                .first()
        val drift = run.steps.filter { it.phase == RunPhase.WIND }.map { s -> s.shifts.single { it.at == top }.dx }
        assertTrue(drift.zipWithNext().all { (a, b) -> b > a } && drift.first() > 0.0)
        // With the wind gone the building comes back: shaken to the right and to the left, the top moves
        // the same distance either way from where the furniture and the people leave it.
        val (right, left) =
            run.steps.filter { it.phase == RunPhase.QUAKE }.takeLast(2).map { step ->
                step.shifts.single { it.at == top }.dx
            }
        val still =
            run.steps
                .last { it.phase == RunPhase.LIVE }
                .shifts
                .single { it.at == top }
                .dx
        assertTrue(
            right > still && left < still && abs((right - still) + (left - still)) < 1e-9,
            "$right, $left, $still",
        )
        // A level with only the dead load and the people has one step for each.
        val first = GameLevels.all.first()
        assertEquals(1 + first.liveSteps, simulate(first, GameSolutions.byLevel.getValue("first-beam").best).steps.size)
        // A free site with every phase switched off has one step: the dead load.
        val bare = GameLevels.freeSite(FreeSiteSize.SMALL, shake = 0.0, people = false, wind = 0.0)
        assertEquals(1, simulate(bare, GameSearch.plainFrame(bare)).steps.size)
    }

    @Test
    fun aBuildMirroredLeftToRightEndsTheSameWay() {
        // Wind blows from one side only, so only levels without it are the same mirrored.
        for (id in listOf("first-beam", "two-storeys", "heavy-top")) {
            val level = GameLevels.byId(id)!!
            val played = GameSolutions.byLevel.getValue(id)

            fun GridPoint.mirrored() = GridPoint(level.width - x, y)
            for (build in listOf(played.naive, played.solution)) {
                val mirrored = GameBuild(build.parts.map { it.copy(a = it.a.mirrored(), b = it.b.mirrored()) })
                val run = simulate(level, build)
                val other = simulate(level, mirrored)
                assertEquals(run.outcome, other.outcome, id)
                assertEquals(run.stars, other.stars, id)
                assertTrue(
                    abs(run.hardestUse - other.hardestUse) < 1e-6,
                    "$id: ${run.hardestUse} and ${other.hardestUse}",
                )
                assertTrue(abs(run.widestSway - other.widestSway) < 1e-6, id)
            }
        }
    }

    @Test
    fun partsThatAreJoinedToNothingCannotStandAndNothingIsSolved() {
        val level = GameLevels.all.first()
        // A beam under the floor with no column under it.
        val floating = GameBuild(listOf(GamePart("beam", GridPoint(0, 2), GridPoint(4, 2), PartType.HEAVY_BEAM)))
        val run = simulate(level, floating)
        assertEquals(RunOutcome.COLLAPSES, run.outcome)
        assertEquals(CollapseKind.CANNOT_STAND, run.collapse)
        assertTrue(run.steps.isEmpty() && run.breaks.isEmpty())
    }

    @Test
    fun aBuildThatIsNotReadyIsNotTestedAndSaysWhy() {
        val level = GameLevels.byId("heavy-top")!!
        val half =
            buildOf {
                column(0, 0, 2)
                column(2, 0, 2)
                beam(2, 0, 2)
            }
        val run = simulate(level, half)
        assertEquals(RunOutcome.NOT_READY, run.outcome)
        assertTrue(run.steps.isEmpty())
        assertEquals(
            setOf(BuildGapKind.FLOOR_NOT_CARRIED, BuildGapKind.LOAD_WITHOUT_A_JOINT),
            run.gaps.map { it.kind }.toSet(),
        )
        // The cells of floor that are not carried are named: two on the first floor, four on the second.
        assertEquals(6, run.gaps.count { it.kind == BuildGapKind.FLOOR_NOT_CARRIED })
        assertEquals(GridPoint(2, 4), run.gaps.single { it.kind == BuildGapKind.LOAD_WITHOUT_A_JOINT }.at)
    }

    @Test
    fun starsAreForStandingForThriftAndForCalm() {
        val level = GameLevels.all.first()
        val played = GameSolutions.byLevel.getValue(level.id)
        val first = simulate(level, played.solution)
        assertEquals(1, first.stars, "it stands, at a price, with its columns working hard")
        assertTrue(first.cost > level.stars.thriftyCost && first.hardestUse > level.stars.calmUse)
        val best = simulate(level, played.best)
        assertEquals(3, best.stars)
        assertTrue(best.cost <= level.stars.thriftyCost && best.hardestUse <= level.stars.calmUse)
        // The same build under other rules earns more or less, and a build that falls earns nothing.
        assertEquals(
            3,
            simulate(level.copy(stars = StarRule(thriftyCost = 500, calmUse = 0.99)), played.solution).stars,
        )
        assertEquals(2, simulate(level.copy(stars = StarRule(thriftyCost = 50, calmUse = 0.99)), played.solution).stars)
        assertEquals(0, simulate(level, played.naive).stars)
    }

    @Test
    fun aLevelWithALimitOnSwayFailsABuildThatHoldsButMovesTooFar() {
        val level = GameLevels.byId("too-much-sway")!!
        val played = GameSolutions.byLevel.getValue(level.id)
        val loose = simulate(level, played.naive)
        assertEquals(RunOutcome.SWAYS_TOO_FAR, loose.outcome)
        assertTrue(loose.breaks.isEmpty() && loose.widestSway > level.swayLimit!!)
        // Without the limit the same build simply stands: it is strong enough, only not stiff enough.
        assertEquals(RunOutcome.STANDS, simulate(level.copy(swayLimit = null), played.naive).outcome)
        val braced = simulate(level, played.solution)
        assertTrue(braced.widestSway < loose.widestSway && braced.widestSway <= level.swayLimit!!)
    }

    @Test
    fun theLessonsOfTheLevelsShowInTheNumbers() {
        // Two storeys: the column that goes first is a ground column, crushed.
        val two = simulate(GameLevels.byId("two-storeys")!!, GameSolutions.byLevel.getValue("two-storeys").naive)
        assertEquals(BreakMode.CRUSHING, two.firstBreak?.mode)
        // The short column is cut across, before anything else.
        val short = simulate(GameLevels.byId("short-column")!!, GameSolutions.byLevel.getValue("short-column").naive)
        assertEquals(BreakMode.SHEAR, short.firstBreak?.mode)
        assertEquals("c6-2", short.firstBreak?.partId)
        // A wall on the upper storey alone does not save the lower one; a wall on both does.
        val level = GameLevels.byId("first-wall")!!
        val frame = GameSolutions.byLevel.getValue("first-wall").naive
        val top = GameBuild(frame.parts + GamePart("w", GridPoint(2, 2), GridPoint(4, 4), PartType.WALL))
        assertEquals(RunOutcome.COLLAPSES, simulate(level, top).outcome)
        assertEquals(RunOutcome.STANDS, simulate(level, GameSolutions.byLevel.getValue("first-wall").solution).outcome)
        // Bracing only the storey under the tank moves the trouble down.
        val tank = GameLevels.byId("heavy-top")!!
        val topBraced =
            buildOf {
                frame(listOf(0, 2, 4), listOf(0, 2, 4))
                brace(0, 2, 2, 4)
                brace(4, 2, 2, 4)
            }
        assertEquals(RunOutcome.COLLAPSES, simulate(tank, topBraced).outcome)
    }

    @Test
    fun everythingAboutAGameCanBeWrittenDownAndReadBack() {
        val json = Json
        for ((level, build) in everyRun) {
            val run = simulate(level, build)
            assertEquals(
                run,
                json.decodeFromString(GameRun.serializer(), json.encodeToString(GameRun.serializer(), run)),
            )
            assertEquals(
                level,
                json.decodeFromString(GameLevel.serializer(), json.encodeToString(GameLevel.serializer(), level)),
            )
            assertEquals(
                build,
                json.decodeFromString(GameBuild.serializer(), json.encodeToString(GameBuild.serializer(), build)),
            )
        }
        val edits = listOf(GameFixtures.fix, BuildEdit.Remove("left"))
        for (edit in edits) {
            assertEquals(
                edit,
                json.decodeFromString(BuildEdit.serializer(), json.encodeToString(BuildEdit.serializer(), edit)),
            )
        }
    }

    @Test
    fun theLargestLevelIsTestedInFarLessThanASecond() {
        val level = GameLevels.all.maxBy { it.width * it.height }
        val played = GameSolutions.byLevel.getValue(level.id)
        repeat(3) { simulate(level, played.naive) }
        val mark = TimeSource.Monotonic.markNow()
        val runs = 10
        repeat(runs) {
            simulate(level, played.naive)
            simulate(level, played.solution)
        }
        val each = mark.elapsedNow().inWholeMilliseconds / (2.0 * runs)
        assertTrue(each < 250.0, "a test of ${level.id} took $each ms")
        // A sandbox filled to the limit of parts is still quick.
        val sandbox = GameLevels.sandbox(width = 10, height = 12, floorsAt = listOf(2, 4, 6, 8, 10, 12))
        val full =
            buildOf {
                frame((0..10 step 2).toList(), listOf(0, 2, 4, 6, 8, 10, 12))
                for (y in 0 until 12 step 2) wall(0, y, 2, y + 2)
            }
        assertTrue(full.parts.size in 60..GameLevel.MAX_PARTS)
        val started = TimeSource.Monotonic.markNow()
        val run = simulate(sandbox, full)
        val took = started.elapsedNow().inWholeMilliseconds
        assertFalse(run.outcome == RunOutcome.NOT_READY, "${run.gaps.take(2)}")
        assertTrue(took < 1000, "a full sandbox took $took ms")
    }

    @Test
    fun aRunIsToldInPlainWordsFromItsDataAlone() {
        val english =
            runSentence(GameFixtures.level, GameFixtures.failingBuild, GameFixtures.failingRun, Language.ENGLISH)
        assertEquals(
            "The beam of the first floor, in the middle, broke first: it was bent beyond its strength, " +
                "once the people came in. The floor it carried fell.",
            english,
        )
        val spanish =
            runSentence(GameFixtures.level, GameFixtures.failingBuild, GameFixtures.failingRun, Language.SPANISH)
        assertEquals(
            "La viga del primer piso, al centro, se rompió primero: se dobló más de lo que resiste, " +
                "cuando llegó la gente. El piso que sostenía cayó.",
            spanish,
        )
        for (language in Language.entries) {
            for ((level, build) in everyRun) {
                val run = simulate(level, build)
                val told = runSentence(level, build, run, language)
                assertTrue(told.isNotBlank() && told.endsWith("."), "${level.id}: $told")
                // Stored names and ids are never shown.
                assertFalse(Regex("[A-Z]{3,}_|\\bp\\d+\\b|null").containsMatchIn(told), "${level.id}: $told")
            }
            val level = GameLevels.byId("too-much-sway")!!
            val loose = GameSolutions.byLevel.getValue(level.id).naive
            val told = runSentence(level, loose, simulate(level, loose), language)
            assertTrue(
                if (language ==
                    Language.ENGLISH
                ) {
                    "swayed too far" in told
                } else {
                    "demasiado de lado" in told
                },
                told,
            )
            assertTrue(gameNotice(language).isNotBlank())
        }
        assertEquals(
            "A game with simplified physics. It says nothing about a real building.",
            gameNotice(Language.ENGLISH),
        )
    }

    @Test
    fun everyLevelHasItsWordsInBothLanguages() {
        for (level in GameLevels.all + GameLevels.sandbox()) {
            val english = levelText(level, Language.ENGLISH)
            val spanish = levelText(level, Language.SPANISH)
            for (text in listOf(
                english.title,
                english.goal,
                english.lesson,
                english.hint,
            )) {
                assertTrue(text.isNotBlank(), level.id)
            }
            assertTrue(english.title != spanish.title && english.lesson != spanish.lesson, level.id)
        }
        assertEquals(
            GameLevels.all.size,
            GameLevels.all
                .map { levelText(it, Language.ENGLISH).title }
                .toSet()
                .size,
        )
        // No level's words promise anything about a real building or name a building code.
        val all = Language.entries.flatMap { language -> GameLevels.all.map { levelText(it, language) } }
        val banned = Regex("\\b(safe|seguro|segura|code|norma|E\\.0\\d0|certif\\w*)\\b", RegexOption.IGNORE_CASE)
        for (text in all) {
            for (line in listOf(
                text.title,
                text.goal,
                text.lesson,
                text.hint,
            )) {
                assertFalse(banned.containsMatchIn(line), line)
            }
        }
    }
}
