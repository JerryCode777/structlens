package io.github.jerrycode777.structlens.core.game

import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a player has earned, and the file of its own it is kept in. */
class GameProgressTest {
    private val first = GameLevels.all[0]
    private val second = GameLevels.all[1]

    private fun run(
        level: GameLevel,
        build: GameBuild,
    ) = simulate(level, build)

    private val played = GameSolutions.byLevel.getValue(first.id)

    @Test
    fun onlyALevelThatWasPassedOpensTheNext() {
        val start = GameProgress()
        assertTrue(start.isUnlocked(first))
        assertFalse(start.isUnlocked(second))
        assertEquals(0, start.totalStars)

        val failed = start.after(run(first, played.naive))
        assertEquals(start, failed, "a build that fell earns nothing")
        val passed = start.after(run(first, played.solution))
        assertEquals(2, passed.starsOf(first.id))
        assertTrue(passed.isUnlocked(second))
        assertFalse(passed.isUnlocked(GameLevels.all[2]))
    }

    @Test
    fun theBestStarsAndTheLowestCostAreKeptEachOnItsOwn() {
        val cheap = run(first, played.solution)
        val best = run(first, played.best)
        assertTrue(cheap.cost < best.cost && cheap.stars < best.stars)
        val progress = GameProgress().after(best).after(cheap).after(best)
        // The stars of the dearer build and the cost of the cheaper one: each record is kept on its own.
        assertEquals(LevelRecord(stars = 3, bestCost = cheap.cost), progress.levels.getValue(first.id))
        assertEquals(3, progress.totalStars)
        // The sandbox and levels the game does not have are never recorded.
        val sandbox = GameLevels.sandbox(width = 4, height = 3, floorsAt = listOf(2), shake = 0.0)
        val free = simulate(sandbox, played.best)
        assertEquals(RunOutcome.STANDS, free.outcome)
        assertEquals(progress, progress.after(free))
    }

    @Test
    fun whatAFileMightHoldThatCouldNotBeEarnedIsDropped() {
        val odd =
            GameProgress(
                mapOf(
                    first.id to LevelRecord(stars = 2, bestCost = 90),
                    second.id to LevelRecord(stars = 9, bestCost = 1),
                    "no-such-level" to LevelRecord(stars = 3, bestCost = 1),
                ),
            )
        assertEquals(GameProgress(mapOf(first.id to LevelRecord(2, 90))), odd.normalized())
    }

    @Test
    fun theStoreKeepsItsOwnFileAndSurvivesAMissingOrBrokenOne() =
        runTest {
            val folder = Path(SystemTemporaryDirectory, "structlens-game-${Random.nextLong().toString(16)}")
            val file = Path(folder, GameProgressStore.FILE_NAME)
            val store = GameProgressStore(file)
            store.load()
            assertEquals(GameProgress(), store.progress.value)
            assertFalse(SystemFileSystem.exists(file), "nothing is written until something is earned")

            store.record(run(first, played.naive))
            assertFalse(SystemFileSystem.exists(file))
            store.record(run(first, played.solution))
            assertEquals(2, store.progress.value.starsOf(first.id))
            assertTrue(SystemFileSystem.exists(file))
            // The folder holds the game's file and nothing else: no assessment is written or read.
            assertEquals(listOf(GameProgressStore.FILE_NAME), SystemFileSystem.list(folder).map { it.name })

            val again = GameProgressStore(file)
            again.load()
            assertEquals(store.progress.value, again.progress.value)
            val text = SystemFileSystem.source(file).buffered().use { it.readString() }
            assertTrue("first-beam" in text && "assessment" !in text.lowercase())

            SystemFileSystem.sink(file).buffered().use { it.writeString("{ not json") }
            again.load()
            assertEquals(GameProgress(), again.progress.value)

            again.record(run(first, played.best))
            again.reset()
            assertEquals(GameProgress(), again.progress.value)
            val fresh = GameProgressStore(file)
            fresh.load()
            assertEquals(GameProgress(), fresh.progress.value)
        }
}
