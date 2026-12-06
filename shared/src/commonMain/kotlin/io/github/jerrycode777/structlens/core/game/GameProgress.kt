package io.github.jerrycode777.structlens.core.game

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The best a player has done in one level: the most stars, and the cheapest build that stood. */
@Serializable
data class LevelRecord(
    val stars: Int,
    val bestCost: Int,
)

/**
 * How far a player has come in the game: a record for each level they have passed. It is the game's
 * own and has nothing to do with any assessment.
 */
@Serializable
data class GameProgress(
    val levels: Map<String, LevelRecord> = emptyMap(),
    /** True once the player has finished the tutorial, or chosen to skip it. Files from before the tutorial load as false. */
    val tutorialDone: Boolean = false,
    /**
     * The name the player gave, for the story's words (see [playerNameOf]). Kept on this device only:
     * it is never part of what is sent to an AI provider. Null until given; files from before it load as null.
     */
    val playerName: String? = null,
    /**
     * True once the guide to professional mode has been seen to its end or skipped. It is kept with
     * the tutorial's own mark; files from before the guide load as false.
     */
    val professionalGuideDone: Boolean = false,
    /**
     * True once the opening story has been seen to its end or skipped. A new player meets it before
     * the title; files from before the story load as false, and a player who has already played is
     * not shown it unasked (see the title).
     */
    val storySeen: Boolean = false,
) {
    /** The stars earned in the level with [levelId]; zero while it has not been passed. */
    fun starsOf(levelId: String): Int = levels[levelId]?.stars ?: 0

    /**
     * The stars earned in the campaign's levels ([BuildingLevels.all]), the ones the map shows. A record of a
     * level no longer in the campaign still loads but earns nothing here, so the title, the rank and the
     * free site's lock agree with the map.
     */
    val totalStars: Int get() = BuildingLevels.all.sumOf { starsOf(it.id) }

    /** True when [level] can be played: the first level always, any other once the one before it has been passed. */
    fun isUnlocked(level: GameLevel): Boolean {
        val before = GameLevels.all.firstOrNull { it.number == level.number - 1 } ?: return true
        return starsOf(before.id) > 0
    }

    /**
     * This progress after [run]. Only a run of one of the game's levels that stands counts; the most
     * stars and the lowest cost of a standing build are kept, each on its own.
     */
    fun after(run: GameRun): GameProgress {
        if (run.outcome != RunOutcome.STANDS || run.stars < 1 || GameLevels.byId(run.levelId) == null) return this
        val before = levels[run.levelId]
        val record =
            LevelRecord(
                stars = maxOf(run.stars.coerceAtMost(MAX_STARS), before?.stars ?: 0),
                bestCost = minOf(run.cost, before?.bestCost ?: run.cost),
            )
        return copy(levels = levels + (run.levelId to record))
    }

    /**
     * True when the campaign level [level] can be played: the first always, any other once the one
     * numbered before it in [BuildingLevels.all] has been passed. Stars earned in an elevation level
     * with the same id count, so a player who passed it there finds it passed here. A level already
     * passed stays open, even when a new level has since been put before it.
     */
    fun isUnlocked(level: BuildingLevel): Boolean {
        if (starsOf(level.id) > 0) return true
        val before = BuildingLevels.all.firstOrNull { it.number == level.number - 1 } ?: return true
        return starsOf(before.id) > 0
    }

    /** This progress after [run] of a building level, kept as for [after] of an elevation level. */
    fun after(run: BuildingRun): GameProgress {
        if (run.outcome != RunOutcome.STANDS || run.stars < 1 || BuildingLevels.byId(run.levelId) == null) return this
        val before = levels[run.levelId]
        val record =
            LevelRecord(
                stars = maxOf(run.stars.coerceAtMost(MAX_STARS), before?.stars ?: 0),
                bestCost = minOf(run.cost, before?.bestCost ?: run.cost),
            )
        return copy(levels = levels + (run.levelId to record))
    }

    /** This progress without what a file written by hand might hold: levels that do not exist, stars out of range. */
    fun normalized(): GameProgress =
        copy(
            playerName = playerNameOf(playerName),
            levels =
                levels
                    .filter { (id, record) ->
                        (GameLevels.byId(id) != null || BuildingLevels.byId(id) != null) &&
                            record.stars in 1..MAX_STARS &&
                            record.bestCost >= 0
                    },
        )

    companion object {
        const val MAX_STARS = 3
    }
}

/**
 * Keeps the [GameProgress] in one file of its own, [file], beside the app's other data and apart
 * from the assessments. Screens observe [progress]; call [load] once before showing it.
 */
class GameProgressStore(
    private val file: Path,
    private val fileSystem: FileSystem = SystemFileSystem,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val state = MutableStateFlow(GameProgress())
    private val writing = Mutex()

    val progress: StateFlow<GameProgress> = state.asStateFlow()

    /** Reads the file. A missing or unreadable file is no progress, never an error. */
    suspend fun load() {
        state.value =
            withContext(dispatcher) {
                try {
                    if (!fileSystem.exists(file)) return@withContext GameProgress()
                    val text = fileSystem.source(file).buffered().use { it.readString() }
                    JSON.decodeFromString(GameProgress.serializer(), text).normalized()
                } catch (_: IOException) {
                    GameProgress()
                } catch (_: SerializationException) {
                    GameProgress()
                } catch (_: IllegalArgumentException) {
                    GameProgress()
                }
            }
    }

    /** Counts [run] towards the progress and saves it when it changed anything. */
    suspend fun record(run: GameRun) {
        writing.withLock {
            val next = state.value.after(run)
            if (next != state.value) save(next)
        }
    }

    /** Counts [run] of a whole building towards the progress and saves it when it changed anything. */
    suspend fun record(run: BuildingRun) {
        writing.withLock {
            val next = state.value.after(run)
            if (next != state.value) save(next)
        }
    }

    /** Keeps [raw] as the player's name, cleaned by [playerNameOf]; null or blank forgets it. */
    suspend fun setPlayerName(raw: String?) {
        writing.withLock {
            val name = playerNameOf(raw)
            if (name != state.value.playerName) save(state.value.copy(playerName = name))
        }
    }

    /** Records that the tutorial was finished or skipped, and saves it when that is new. */
    suspend fun markTutorialDone() {
        writing.withLock {
            if (!state.value.tutorialDone) save(state.value.copy(tutorialDone = true))
        }
    }

    /** Records that the guide to professional mode was seen or skipped, and saves it when that is new. */
    suspend fun markProfessionalGuideDone() {
        writing.withLock {
            if (!state.value.professionalGuideDone) save(state.value.copy(professionalGuideDone = true))
        }
    }

    /** Records that the opening story was seen to its end or skipped, and saves it when that is new. */
    suspend fun markStorySeen() {
        writing.withLock {
            if (!state.value.storySeen) save(state.value.copy(storySeen = true))
        }
    }

    /**
     * Forgets all progress, the tutorial and the opening story included. The guide to professional mode is not the game's
     * progress, so having seen it is kept.
     */
    suspend fun reset() {
        writing.withLock { save(GameProgress(professionalGuideDone = state.value.professionalGuideDone)) }
    }

    private suspend fun save(progress: GameProgress) {
        withContext(dispatcher) {
            file.parent?.let(fileSystem::createDirectories)
            // Written beside the file and moved over it, so an interrupted save leaves the last good one.
            val pending = Path(file.parent ?: Path("."), file.name + ".saving")
            fileSystem
                .sink(
                    pending,
                ).buffered()
                .use { it.writeString(JSON.encodeToString(GameProgress.serializer(), progress)) }
            fileSystem.atomicMove(pending, file)
        }
        state.value = progress
    }

    companion object {
        /** The name of the file the progress is kept in. */
        const val FILE_NAME = "game-progress.json"

        private val JSON = Json { ignoreUnknownKeys = true }
    }
}
