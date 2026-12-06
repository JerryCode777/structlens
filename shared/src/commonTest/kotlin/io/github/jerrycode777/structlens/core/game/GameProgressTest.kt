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
    private val first = BuildingLevels.all[0]
    private val second = BuildingLevels.all[1]

    /** A test of [level] that stood, with [stars] and a build that cost [cost]. */
    private fun stood(
        level: BuildingLevel,
        stars: Int,
        cost: Int,
    ) = BuildingRun(level.id, RunOutcome.STANDS, cost = cost, stars = stars)

    private fun fell(level: BuildingLevel) =
        BuildingRun(level.id, RunOutcome.COLLAPSES, collapse = CollapseKind.FLOOR_FELL, cost = 60)

    @Test
    fun onlyARunThatStoodCountsAndItsStarsOpenTheNextLevel() {
        val start = GameProgress()
        assertTrue(start.isUnlocked(first))
        assertFalse(start.isUnlocked(second))
        assertEquals(0, start.totalStars)

        assertEquals(start, start.after(fell(first)), "a build that fell earns nothing")
        val passed = start.after(stood(first, stars = 1, cost = 80))
        assertEquals(1, passed.starsOf(first.id))
        assertTrue(passed.isUnlocked(second))
        assertFalse(passed.isUnlocked(BuildingLevels.all[2]))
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
        // The level of the first, elevation-only game that has no building version: its record still loads.
        val gone = "short-column"
        assertEquals(null, BuildingLevels.byId(gone))
        val kept = BuildingLevels.all.first()
        val progress = GameProgress(levels = mapOf(gone to LevelRecord(3, 100), kept.id to LevelRecord(1, 100)))
        assertEquals(progress, progress.normalized(), "the old record is kept")
        assertEquals(3, progress.starsOf(gone))
        assertEquals(1, progress.totalStars, "but only the map's levels count")
        assertEquals(BuildingLevels.all.sumOf { progress.starsOf(it.id) }, progress.totalStars)
    }

    @Test
    fun theBestStarsAndTheLowestCostAreKeptEachOnItsOwn() {
        val cheap = stood(first, stars = 1, cost = 80)
        val best = stood(first, stars = 3, cost = 120)
        val progress = GameProgress().after(best).after(cheap).after(best)
        // The most stars and the lowest cost of a build that stood, whichever run each came from.
        assertEquals(LevelRecord(stars = 3, bestCost = 80), progress.levels.getValue(first.id))
        assertEquals(3, progress.totalStars)
        // More stars than a level gives are kept as the most it gives.
        assertEquals(GameProgress.MAX_STARS, GameProgress().after(stood(second, 9, 100)).starsOf(second.id))
        // The free site and levels the game does not have are never recorded.
        val free = BuildingRun(BuildingLevels.FREE_SITE_ID, RunOutcome.STANDS, cost = 50, stars = 3)
        assertEquals(progress, progress.after(free))
        assertEquals(progress, progress.after(BuildingRun("no-such-level", RunOutcome.STANDS, cost = 1, stars = 3)))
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

            store.record(fell(first))
            assertFalse(SystemFileSystem.exists(file))
            store.record(stood(first, stars = 1, cost = 80))
            assertEquals(1, store.progress.value.starsOf(first.id))
            assertTrue(SystemFileSystem.exists(file))
            // The folder holds the game's file and nothing else: no assessment is written or read.
            assertEquals(listOf(GameProgressStore.FILE_NAME), SystemFileSystem.list(folder).map { it.name })

            val again = GameProgressStore(file)
            again.load()
            assertEquals(store.progress.value, again.progress.value)
            val text = SystemFileSystem.source(file).buffered().use { it.readString() }
            assertTrue(first.id in text && "assessment" !in text.lowercase())

            SystemFileSystem.sink(file).buffered().use { it.writeString("{ not json") }
            again.load()
            assertEquals(GameProgress(), again.progress.value)

            again.record(stood(first, stars = 3, cost = 120))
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
