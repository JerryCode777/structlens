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
        assertEquals(1, passed.starsOf(first.id))
        assertTrue(passed.isUnlocked(second))
        assertFalse(passed.isUnlocked(GameLevels.all[2]))
    }

    @Test
    fun aCampaignLevelPassedBeforeANewOneWasPutAheadOfItStaysOpen() {
        // Passed when the soft storey came straight after the sway lesson; the long shed now stands between them.
        val record = LevelRecord(stars = 2, bestCost = 1_400)
        val progress = GameProgress(levels = mapOf("too-much-sway" to record, "soft-storey" to record))
        val shed = BuildingLevels.byId("long-shed")!!
        val softStorey = BuildingLevels.byId("soft-storey")!!
        assertEquals(shed.number + 1, softStorey.number)
        assertEquals(0, progress.starsOf(shed.id))
        assertTrue(progress.experience < requiredXp(softStorey))
        assertTrue(progress.isUnlocked(softStorey), "what was passed stays open, whatever experience it needs")
        assertFalse(progress.isUnlocked(shed), "a level not passed waits for its experience")
        // With one star in each earlier level as well, the shed and what follows open by experience.
        val earlier = BuildingLevels.all.filter { it.number < shed.number && it.id != "too-much-sway" }
        val more = GameProgress(levels = progress.levels + earlier.associate { it.id to LevelRecord(1, 100) })
        assertTrue(more.isUnlocked(shed))
        // Ten stars in all: a hundred experience, enough for level 11 and not for level 12.
        assertEquals(100, more.experience)
        assertTrue(more.isUnlocked(BuildingLevels.all.first { it.number == 11 }))
        assertFalse(more.isUnlocked(BuildingLevels.all.first { it.number == 12 }))
    }

    @Test
    fun onlyTheCampaignsLevelsCountTowardsTheStarsSoTheTitleAgreesWithTheMap() {
        // A level of the first, elevation-only game that is not in the campaign: its record still loads.
        val gone = GameLevels.all.first { BuildingLevels.byId(it.id) == null }
        val kept = BuildingLevels.all.first()
        val progress =
            GameProgress(levels = mapOf(gone.id to LevelRecord(3, 100), kept.id to LevelRecord(1, 100)))
        assertEquals(3, progress.starsOf(gone.id), "the old record is kept")
        assertEquals(1, progress.totalStars, "but only the map's levels count")
        assertEquals(BuildingLevels.all.sumOf { progress.starsOf(it.id) }, progress.totalStars)
    }

    @Test
    fun theBestStarsAndTheLowestCostAreKeptEachOnItsOwn() {
        val cheap = run(first, played.solution)
        val best = run(first, played.best)
        // On the second level the three-star answer is the cheaper one; a dearer one earns fewer stars.
        val dear = run(second, GameSolutions.byLevel.getValue(second.id).solution)
        val neat = run(second, GameSolutions.byLevel.getValue(second.id).best)
        assertTrue(neat.cost < dear.cost && dear.stars < neat.stars)
        assertEquals(LevelRecord(dear.stars, dear.cost), GameProgress().after(dear).levels.getValue(second.id))
        assertEquals(
            LevelRecord(3, neat.cost),
            GameProgress()
                .after(dear)
                .after(neat)
                .after(dear)
                .levels
                .getValue(second.id),
        )
        assertTrue(cheap.stars < best.stars)
        val progress = GameProgress().after(best).after(cheap).after(best)
        // The most stars and the lowest cost of a build that stood, whichever run each came from.
        assertEquals(
            LevelRecord(stars = 3, bestCost = minOf(cheap.cost, best.cost)),
            progress.levels.getValue(first.id),
        )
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
            assertEquals(1, store.progress.value.starsOf(first.id))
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

    @Test
    fun theStoreCountsAWholeBuildingThatStandsAndOpensTheNextOne() =
        runTest {
            val folder = Path(SystemTemporaryDirectory, "structlens-game-${Random.nextLong().toString(16)}")
            val store = GameProgressStore(Path(folder, GameProgressStore.FILE_NAME))
            store.load()
            val rooms = BuildingLevels.byId("two-rooms")!!
            val plain = BuildingFixtures.frame(rooms)
            store.record(simulateBuilding(rooms, plain))
            assertEquals(0, store.progress.value.starsOf(rooms.id), "a building that fell earns nothing")

            store.record(simulateBuilding(rooms, BuildingFixtures.twoRoomsThatStand(rooms)))
            assertEquals(3, store.progress.value.starsOf(rooms.id))
            assertTrue(store.progress.value.isUnlocked(BuildingLevels.all.first { it.number == rooms.number + 1 }))
            val again = GameProgressStore(Path(folder, GameProgressStore.FILE_NAME))
            again.load()
            assertEquals(store.progress.value, again.progress.value)
        }
}
