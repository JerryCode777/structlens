package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.coach.gameCoachBrief
import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The story around the levels: a commission for each, true to the level, and the player's name kept at home. */
class GameStoryTest {
    private fun texts(
        language: Language,
        name: String?,
    ) = GameStory.commissions.map { it.text(language, name) }

    private fun CommissionText.lines() = listOf(client, clientNote, request, demand, afterWin, afterCollapse)

    @Test
    fun everyLevelHasOneCommissionInItsChapterAndNothingElseHasOne() {
        assertEquals(BuildingLevels.all.map { it.id }, GameStory.commissions.map { it.levelId })
        for (level in BuildingLevels.all) {
            val commission = assertNotNull(GameStory.commission(level.id), level.id)
            assertTrue(level.number in commission.chapter.levels, level.id)
        }
        assertEquals((1..BuildingLevels.all.size).toList(), Chapter.entries.flatMap { it.levels.toList() })
        assertNull(GameStory.commission(BuildingLevels.TRAINING_ID))
        assertNull(GameStory.commission(BuildingLevels.FREE_SITE_ID))
        assertNull(GameStory.commission("short-column"), "a level that is not on the map has no client")
    }

    @Test
    fun whatEachClientInsistsOnIsWhatTheLevelIs() {
        for (commission in GameStory.commissions) {
            val level = BuildingLevels.byId(commission.levelId)!!
            assertTrue(commission.demands.isNotEmpty(), level.id)
            for (demand in commission.demands) assertTrue(demand.holdsFor(level), "${level.id}: $demand")
            // A level that keeps something open, carries a tank or limits the sway has a client who says so.
            if (level.keepOpen.isNotEmpty()) assertTrue(ClientDemand.KEEP_OPEN in commission.demands, level.id)
            if (ClientDemand.HEAVY_ON_TOP.holdsFor(level)) {
                assertTrue(ClientDemand.HEAVY_ON_TOP in commission.demands, level.id)
            }
            if (level.swayLimit != null) assertTrue(ClientDemand.LITTLE_SWAY in commission.demands, level.id)
            // What pushes the building sideways is what the client talks about.
            if (level.shake > 0.0) assertTrue(ClientDemand.SHAKING in commission.demands, level.id)
            if (level.wind > 0.0 && level.shake == 0.0) assertTrue(ClientDemand.WINDY in commission.demands, level.id)
            if (level.wind == 0.0 && level.shake == 0.0) {
                assertTrue(ClientDemand.WEIGHT_ONLY in commission.demands, level.id)
            }
        }
        // And a demand never holds where it is not true.
        val firstBeam = BuildingLevels.byId("first-beam")!!
        assertFalse(ClientDemand.KEEP_OPEN.holdsFor(firstBeam))
        assertFalse(ClientDemand.HEAVY_ON_TOP.holdsFor(firstBeam))
        assertFalse(ClientDemand.TIGHT_BUDGET.holdsFor(firstBeam))
        assertFalse(ClientDemand.STEPPED_GROUND.holdsFor(firstBeam))
        assertTrue(ClientDemand.TALL_FIRST_STOREY.holdsFor(BuildingLevels.byId("tall-first-storey")!!))
        assertFalse(ClientDemand.TALL_FIRST_STOREY.holdsFor(BuildingLevels.byId("two-storeys")!!))
        // The elevation levels keep their own checks.
        assertFalse(ClientDemand.STEPPED_GROUND.holdsFor(GameLevels.byId("first-beam")!!))
        assertTrue(ClientDemand.STEPPED_GROUND.holdsFor(GameLevels.byId("short-column")!!))
    }

    @Test
    fun everyBeatIsShortInBothLanguagesAndTheNameLandsWhereItShould() {
        for (language in Language.entries) {
            for (text in texts(language, "Ada")) {
                for (line in text.lines()) {
                    assertTrue(line.isNotBlank() && GameStory.NAME !in line, line)
                    // Read in a few seconds: a sentence or two.
                    assertTrue(line.length <= MAX_BEAT, "${line.length}: $line")
                }
            }
            val named = texts(language, "Ada").flatMap { it.lines() }.count { "Ada" in it }
            assertTrue(named >= GameStory.commissions.size, "$language: the player is named in every commission")
            // Without a name the story speaks to a colleague, and never shows the placeholder.
            val nameless = texts(language, null).flatMap { it.lines() } + GameStory.firstDay(language, null).line
            assertTrue(nameless.none { GameStory.NAME in it })
            assertTrue(GameStory.firstDay(language, "Ada").line.contains("Ada"))
            assertTrue(firmName(language) in GameStory.firstDay(language, "Ada").line)
            for (chapter in Chapter.entries) {
                val card = GameStory.chapterCard(chapter, language)
                assertTrue(card.title.isNotBlank() && card.line.length <= MAX_BEAT)
            }
        }
        assertTrue(
            texts(Language.ENGLISH, "Ada").zip(texts(Language.SPANISH, "Ada")).all { (en, es) ->
                en.request !=
                    es.request
            },
        )
    }

    @Test
    fun theEnglishStoryNeverMixesInSpanish() {
        assertEquals("Beam & Sway", firmName(Language.ENGLISH))
        assertEquals("Viga & Vaivén", firmName(Language.SPANISH))
        val english =
            texts(Language.ENGLISH, "Ada").flatMap { it.lines() } +
                Chapter.entries.flatMap {
                    GameStory.chapterCard(it, Language.ENGLISH).let { c ->
                        listOf(c.title, c.line)
                    }
                } +
                GameStory.firstDay(Language.ENGLISH, "Ada").let { listOf(it.title, it.line) } +
                Rank.entries.map { GameStory.rankTitle(it, Language.ENGLISH) } +
                BuildingLevels.all.flatMap { level ->
                    buildingLevelText(level, Language.ENGLISH).let { listOf(it.title, it.goal, it.lesson, it.hint) } +
                        listOfNotNull(levelLessonShort(level.id, Language.ENGLISH))
                }
        // "Café" is an English word too; Spanish honorifics and letters are not.
        for (line in english) assertFalse(SPANISH_IN_ENGLISH.containsMatchIn(line.replace("café", "cafe")), line)
        // And the Spanish clients keep their honorifics.
        val spanishClients = texts(Language.SPANISH, "Ada").map { it.client }
        assertTrue("Doña Petronila" in spanishClients && "Don Faustino" in spanishClients)
    }

    @Test
    fun theStoryNeverSpeaksOfARealBuildingOrOfSafety() {
        val banned =
            Regex(
                "\\b(safe|safety|seguro|segura|seguridad|code|norma|reglamento|certif\\w*|E\\.0\\d0|your home|tu casa|real)\\b",
                RegexOption.IGNORE_CASE,
            )
        for (language in Language.entries) {
            val all =
                texts(language, "Ada").flatMap { it.lines() } +
                    Chapter.entries.flatMap {
                        GameStory.chapterCard(it, language).let { c ->
                            listOf(c.title, c.line)
                        }
                    } +
                    GameStory.firstDay(language, "Ada").let { listOf(it.title, it.line) } +
                    Rank.entries.map { GameStory.rankTitle(it, language) }
            for (line in all) assertFalse(banned.containsMatchIn(line), line)
        }
    }

    @Test
    fun ranksFollowTheStars() {
        assertEquals(Rank.JUNIOR, Rank.of(0))
        assertEquals(Rank.ENGINEER, Rank.of(10))
        assertEquals(Rank.SENIOR, Rank.of(22))
        assertEquals(Rank.PARTNER, Rank.of(GameLevels.all.size * GameProgress.MAX_STARS))
        assertTrue(Rank.entries.zipWithNext().all { (a, b) -> a.stars < b.stars })
        assertTrue(Rank.PARTNER.stars <= GameLevels.all.size * GameProgress.MAX_STARS, "the last rank can be reached")
        // Every stored three-star build, played through, makes the player a partner.
        var progress = GameProgress()
        for (level in GameLevels.all) {
            progress =
                progress.after(simulate(level, GameSolutions.byLevel.getValue(level.id).best))
        }
        assertEquals(Rank.PARTNER, GameStory.rankOf(progress))
    }

    @Test
    fun theNameIsCleanedKeptAtHomeAndOldFilesStillLoad() =
        runTest {
            assertEquals("Ada Quispe", playerNameOf("  Ada \n  Quispe\t"))
            assertNull(playerNameOf("   "))
            assertNull(playerNameOf(null))
            assertEquals(MAX_PLAYER_NAME, playerNameOf("x".repeat(100))!!.length)
            assertEquals(GameProgress(playerName = "Ada"), GameProgress(playerName = "  Ada ").normalized())

            val old = """{"levels":{},"tutorialDone":true}"""
            val read = Json { ignoreUnknownKeys = true }.decodeFromString(GameProgress.serializer(), old)
            assertNull(read.playerName)
            assertTrue(read.tutorialDone)

            val folder = Path(SystemTemporaryDirectory, "structlens-name-${Random.nextLong().toString(16)}")
            val store = GameProgressStore(Path(folder, GameProgressStore.FILE_NAME))
            store.load()
            store.setPlayerName("  Zyxwv Qmarker ")
            val again = GameProgressStore(Path(folder, GameProgressStore.FILE_NAME))
            again.load()
            assertEquals("Zyxwv Qmarker", again.progress.value.playerName)

            // What the coach sends to an AI provider is the level, the build and the test: never the name.
            for (level in GameLevels.all) {
                val build = GameSolutions.byLevel.getValue(level.id).naive
                val brief = gameCoachBrief(level, build, simulate(level, build)).toString()
                assertFalse("Zyxwv" in brief || "Qmarker" in brief, level.id)
            }
            again.setPlayerName(null)
            assertNull(again.progress.value.playerName)
        }

    private companion object {
        const val MAX_BEAT = 140

        /** Spanish letters, marks and honorifics, none of which belongs in an English line. */
        val SPANISH_IN_ENGLISH =
            Regex(
                "[áéíóúñÁÉÍÓÚÑ¿¡]|\\b(Doña|Señora|Señorita|Señor|Profesor|Maestra|Maestro|Ferretería|Cooperativa)\\b|\\bDon [A-Z]",
            )
    }
}
