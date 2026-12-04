package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.PartBreak
import io.github.jerrycode777.structlens.core.game.RunOutcome
import kotlinx.serialization.json.JsonObject

/** One step of a test as the coach's checks see it: which parts were standing and how hard each worked, and what broke. */
class CoachStep(
    val index: Int,
    /** For every part still standing, by id: the share of its strength in use. */
    val use: Map<String, Double>,
    /** The part that broke at the end of this step, or null. */
    val brokeId: String?,
)

/**
 * One test the coach talks about, of either kind the game has: a level drawn as one frame, or a
 * whole building on a grid. It holds what the coach's checks hold a sentence against, the data the
 * model is shown, and the game's own reading, so the coach works the same for both. It is made only
 * from the game's data: the level, the build and the engine's record.
 */
class CoachTest internal constructor(
    /** Every part of the structure, the level's and the player's. */
    val partIds: Set<String>,
    val steps: List<CoachStep>,
    val breaks: List<PartBreak>,
    val outcome: RunOutcome,
    /** The level, the structure and the test, as data for a model. */
    val brief: JsonObject,
    private val readingOf: (Language) -> GameCoaching,
) {
    /** True when there is a record to talk about: a build that was not tested has none. */
    val tested: Boolean get() = outcome != RunOutcome.NOT_READY && steps.isNotEmpty()

    /** The game's own reading of this test, in [language]: no model, fixed words. */
    fun reading(language: Language): GameCoaching = readingOf(language)
}

/** The test [run] of [build] in a level drawn as one frame. */
fun coachTestOf(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
): CoachTest =
    CoachTest(
        partIds = (level.given + build.parts).map { it.id }.toSet(),
        steps = run.steps.map { CoachStep(it.index, it.use, it.broke?.partId) },
        breaks = run.breaks,
        outcome = run.outcome,
        brief = gameCoachBrief(level, build, run),
        readingOf = { gameReading(level, build, run, it) },
    )

/** The test [run] of [build] in a building level: a whole building on a grid, pushed along X and along Y. */
fun coachTestOf(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
): CoachTest =
    CoachTest(
        partIds = (level.given + build.parts).map { it.id }.toSet(),
        steps = run.steps.map { CoachStep(it.index, it.use, it.broke?.partId) },
        breaks = run.breaks,
        outcome = run.outcome,
        brief = buildingCoachBrief(level, build, run),
        readingOf = { buildingReading(level, build, run, it) },
    )
