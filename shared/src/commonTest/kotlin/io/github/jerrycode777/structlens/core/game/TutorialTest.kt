package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The tutorial, played as written, and the free site. */
class TutorialTest {
    private val level = Tutorial.level

    @Test
    fun theTutorialPlaysAsWrittenStepByStep() {
        var build = GameBuild()
        Tutorial.steps.forEachIndexed { index, step ->
            when (step.action) {
                TutorialAction.BUILD -> {
                    val part = step.part!!
                    assertNull(checkPart(level, build, part), step.id)
                    assertTrue(
                        step.matches(part) && step.matches(part.copy(id = "any", a = part.b, b = part.a)),
                        step.id,
                    )
                    build = build.applying(BuildEdit.Add(part))
                }

                TutorialAction.TEST -> {
                    assertEquals(step.outcome, simulate(level, build).outcome, step.id)
                }
            }
            assertEquals(build, Tutorial.buildAfter(index), step.id)
        }
        assertEquals(TutorialAction.TEST, Tutorial.steps.last().action)
        assertEquals(RunOutcome.STANDS, Tutorial.steps.last().outcome)
    }

    @Test
    fun theFirstBuildFailsSmallAndClearlyUnderTheWeightAndOnePartFixesIt() {
        val first = simulate(level, Tutorial.buildAfter(2))
        assertEquals(RunOutcome.COLLAPSES, first.outcome)
        assertEquals(CollapseKind.FLOOR_FELL, first.collapse)
        // One part breaks, the beam, once the people come in; no wind and no shaking on this site.
        assertEquals(listOf("beam"), first.breaks.map { it.partId })
        assertEquals(RunPhase.LIVE, first.breaks.single().phase)
        assertEquals(0.0, level.shake)
        assertEquals(0.0, level.wind)
        // It stood under its own weight and furniture.
        assertTrue(first.steps.first().phase == RunPhase.DEAD && first.steps.first().broke == null)
        // Not by a hair: it still breaks with a tenth less weight.
        assertEquals(RunOutcome.COLLAPSES, simulate(GameSearch.easier(level), Tutorial.buildAfter(2)).outcome)

        val fixed = simulate(level, Tutorial.buildAfter(4))
        assertEquals(RunOutcome.STANDS, fixed.outcome)
        assertTrue(fixed.breaks.isEmpty() && fixed.stars == GameProgress.MAX_STARS)
        // The only single part that fixes it is the column under the middle.
        val fixes =
            listOf(GamePart("x", GridPoint(1, 0), GridPoint(1, 2), PartType.LIGHT_COLUMN))
                .filter { checkPart(level, Tutorial.buildAfter(2), it) == null }
                .filter {
                    simulate(level, Tutorial.buildAfter(2).applying(BuildEdit.Add(it))).outcome ==
                        RunOutcome.STANDS
                }
        assertEquals(1, fixes.size)
        assertFalse(PartType.HEAVY_BEAM in level.allowed || PartType.BRACE in level.allowed)
    }

    @Test
    fun theTrainingSiteIsNotALevelOfTheMapAndEarnsNoProgress() {
        assertNull(GameLevels.byId(GameLevels.TRAINING_ID))
        assertFalse(GameLevels.TRAINING_ID in GameLevels.all.map { it.id })
        val stood = simulate(level, Tutorial.buildAfter(4))
        assertEquals(GameProgress(), GameProgress().after(stood))
    }

    @Test
    fun everyStepHasItsWordsInBothLanguages() {
        for (language in Language.entries) {
            val texts = Tutorial.steps.map { Tutorial.text(it, language) }
            assertEquals(Tutorial.steps.size, texts.map { it.ask }.toSet().size, "$language")
            assertTrue(texts.all { it.ask.isNotBlank() && it.shows.isNotBlank() })
        }
        assertEquals("Training site", levelText(level, Language.ENGLISH).title)
        assertEquals("Sitio de práctica", levelText(level, Language.SPANISH).title)
    }

    @Test
    fun theTutorialIsRememberedAndOldProgressStillLoads() =
        runTest {
            assertFalse(GameProgress().tutorialDone)
            val old = """{"levels":{"first-beam":{"stars":2,"bestCost":100}}}"""
            val read = Json { ignoreUnknownKeys = true }.decodeFromString(GameProgress.serializer(), old)
            assertFalse(read.tutorialDone)
            assertEquals(2, read.starsOf("first-beam"))
            assertTrue(GameProgress(tutorialDone = true).normalized().tutorialDone)

            val folder = Path(SystemTemporaryDirectory, "structlens-tutorial-${Random.nextLong().toString(16)}")
            val file = Path(folder, GameProgressStore.FILE_NAME)
            SystemFileSystem.createDirectories(folder)
            SystemFileSystem.sink(file).buffered().use { it.writeString(old) }
            val store = GameProgressStore(file)
            store.load()
            assertFalse(store.progress.value.tutorialDone)
            assertEquals(2, store.progress.value.starsOf("first-beam"))
            store.markTutorialDone()
            val again = GameProgressStore(file)
            again.load()
            assertTrue(again.progress.value.tutorialDone)
            assertEquals(2, again.progress.value.starsOf("first-beam"), "the levels are kept")
            again.reset()
            assertFalse(again.progress.value.tutorialDone)
        }

    @Test
    fun theGuideToProfessionalModeIsSeenOnceAndOutlivesAResetOfTheGame() =
        runTest {
            // A file from before the guide: it has not been seen.
            val old = """{"levels":{"first-beam":{"stars":2,"bestCost":100}},"tutorialDone":true}"""
            val folder = Path(SystemTemporaryDirectory, "structlens-pro-guide-${Random.nextLong().toString(16)}")
            val file = Path(folder, GameProgressStore.FILE_NAME)
            SystemFileSystem.createDirectories(folder)
            SystemFileSystem.sink(file).buffered().use { it.writeString(old) }
            val store = GameProgressStore(file)
            store.load()
            assertFalse(store.progress.value.professionalGuideDone)
            store.markProfessionalGuideDone()
            val again = GameProgressStore(file)
            again.load()
            assertTrue(again.progress.value.professionalGuideDone)
            assertTrue(again.progress.value.tutorialDone, "the tutorial's mark is kept")
            assertEquals(2, again.progress.value.starsOf("first-beam"), "the levels are kept")
            // Starting the game over does not bring the guide back.
            again.reset()
            assertFalse(again.progress.value.tutorialDone)
            assertTrue(again.progress.value.professionalGuideDone)
        }

    @Test
    fun theOpeningStoryIsSeenOnceAndComesBackWhenTheGameStartsOver() =
        runTest {
            // A file from before the story: it has not been seen.
            val old = """{"levels":{},"tutorialDone":false,"professionalGuideDone":true}"""
            val folder = Path(SystemTemporaryDirectory, "structlens-story-${Random.nextLong().toString(16)}")
            val file = Path(folder, GameProgressStore.FILE_NAME)
            SystemFileSystem.createDirectories(folder)
            SystemFileSystem.sink(file).buffered().use { it.writeString(old) }
            val store = GameProgressStore(file)
            store.load()
            assertFalse(store.progress.value.storySeen)
            store.markStorySeen()
            val again = GameProgressStore(file)
            again.load()
            assertTrue(again.progress.value.storySeen)
            assertTrue(again.progress.value.professionalGuideDone, "the guide's mark is kept")
            // Starting the game over is starting as a new player: the story is told again.
            again.reset()
            assertFalse(again.progress.value.storySeen)
        }

    @Test
    fun aFreeSiteComesInThreeSizesTakesAnyShakingAndGivesNoStars() {
        for (size in FreeSiteSize.entries) {
            val site = GameLevels.freeSite(size)
            assertTrue(site.width <= GameLevel.MAX_SIDE && site.height <= GameLevel.MAX_SIDE, "$size")
            assertEquals(PartType.entries.toSet(), site.allowed)
            assertFalse(site.scored)
            val frame = GameSearch.plainFrame(site)
            assertTrue(gapsOf(site, frame).isEmpty(), "$size")
            // A full frame with walls in every storey of one bay still fits the limit of parts.
            val walled =
                GameBuild(
                    frame.parts +
                        size.floorsAt.mapIndexed { i, y ->
                            GamePart("w$i", GridPoint(0, y - 2), GridPoint(2, y), PartType.WALL)
                        },
                )
            assertTrue(walled.parts.size <= GameLevel.MAX_PARTS, "$size")
            val run = simulate(site, walled)
            assertEquals(0, run.stars, "$size")
            assertFalse(run.outcome == RunOutcome.NOT_READY, "$size")
        }
        // The shaking is a parameter: clamped to its range, and zero tests the weight alone.
        assertEquals(GameLevels.FREE_SHAKE.endInclusive, GameLevels.freeSite(FreeSiteSize.SMALL, shake = 9.0).shake)
        assertEquals(0.0, GameLevels.freeSite(FreeSiteSize.SMALL, shake = -1.0).shake)
        assertEquals(FreeSiteSize.DEFAULT_SHAKE, GameLevels.freeSite(FreeSiteSize.SMALL, shake = Double.NaN).shake)
        val calm = GameLevels.freeSite(FreeSiteSize.MEDIUM, shake = 0.0)
        assertEquals(1 + calm.liveSteps, simulate(calm, GameSearch.plainFrame(calm)).steps.size)
        // Each phase can be switched: no people, some wind, clamped like the shaking.
        val windy = GameLevels.freeSite(FreeSiteSize.MEDIUM, shake = 0.0, people = false, wind = 99.0)
        assertEquals(GameLevels.FREE_WIND.endInclusive, windy.wind)
        assertTrue(windy.floors.all { it.peoplePerCell == 0.0 })
        val phases = simulate(windy, GameSearch.plainFrame(windy)).steps.map { it.phase }.toSet()
        assertTrue(RunPhase.LIVE !in phases && RunPhase.QUAKE !in phases && RunPhase.WIND in phases)
        // The same build fares worse as the ground shakes harder.
        val frame = GameSearch.plainFrame(GameLevels.freeSite(FreeSiteSize.MEDIUM))
        val uses =
            listOf(0.2, 0.4, 0.6).map { simulate(GameLevels.freeSite(FreeSiteSize.MEDIUM, it), frame).hardestUse }
        assertEquals(uses.sorted(), uses)
    }
}
