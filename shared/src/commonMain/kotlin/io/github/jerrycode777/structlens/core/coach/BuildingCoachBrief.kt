package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.buildingBreakSentence
import io.github.jerrycode777.structlens.core.game.buildingPartName
import io.github.jerrycode777.structlens.core.game.buildingRunSentence
import io.github.jerrycode777.structlens.core.game.lineLabel
import io.github.jerrycode777.structlens.core.game.nodesIn
import io.github.jerrycode777.structlens.core.game.twistSentence
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.round

/**
 * One test of a whole building as data a model can read: its grid with the lines named as on a
 * drawing, every part with its id, its kind, its lines and where it stands, the loads and the
 * directions the building is pushed in, and the engine's record of the test, with the direction of
 * every sideways step and break and the notes on twisting. Nothing but the game: no assessment, no
 * profile, no player.
 */
fun buildingCoachBrief(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
): JsonObject {
    val grid = level.grid

    fun number(value: Double) = JsonPrimitive(round(value * PRECISION) / PRECISION)
    return buildJsonObject {
        put(
            "about",
            "A game. A made-up building on a grid seen in plan: X lines are named 1, 2, 3 from the front, Y lines " +
                "A, B, C from the left; a column stands where two lines cross, as at B-2. Storeys are counted from " +
                "the ground. All numbers are game values, not properties of real materials.",
        )
        putJsonObject("level") {
            put("x_lines", JsonArray(grid.ys.indices.map { JsonPrimitive(lineLabel(FrameLine(Axis.X, it))) }))
            put("y_lines", JsonArray(grid.xs.indices.map { JsonPrimitive(lineLabel(FrameLine(Axis.Y, it))) }))
            put("storeys", grid.levels)
            putJsonArray("loads") {
                level.loads.forEach { load ->
                    add(
                        buildJsonObject {
                            put("floor", load.level)
                            put("furniture", number(load.dead))
                            put("people", number(load.people))
                            // A load on some bays only, each named by the lines around it; none means the whole floor.
                            load.bays?.let { bays ->
                                put(
                                    "only_on_bays",
                                    JsonArray(
                                        bays.map { bay ->
                                            JsonPrimitive(
                                                "${lineLabel(FrameLine(Axis.X, bay.j))}-${lineLabel(
                                                    FrameLine(
                                                        Axis.X,
                                                        bay.j + 1,
                                                    ),
                                                )} / " +
                                                    "${lineLabel(FrameLine(Axis.Y, bay.i))}-${lineLabel(
                                                        FrameLine(
                                                            Axis.Y,
                                                            bay.i + 1,
                                                        ),
                                                    )}",
                                            )
                                        },
                                    ),
                                )
                            }
                        },
                    )
                }
            }
            put("wind", number(level.wind))
            put("wind_along", JsonArray(level.windAlong.map { JsonPrimitive(it.name) }))
            put("shake", number(level.shake))
            put("shake_along", JsonArray(level.shakeAlong.map { JsonPrimitive(it.name) }))
            level.swayLimit?.let { put("sway_limit", number(it)) }
            put("budget", level.budget)
        }
        val given = level.given.map { it.id }.toSet()
        putJsonArray("parts") {
            (level.given + build.parts).forEach { part ->
                add(
                    buildJsonObject {
                        put("id", part.id)
                        put("kind", kindOf(part))
                        // How the game itself names it, so that the model can tell where it is.
                        put("where", buildingPartName(part, grid, Language.ENGLISH))
                        put("lines", JsonArray(linesOf(part).map { JsonPrimitive(lineLabel(it)) }))
                        put("nodes", part.nodesIn(grid).size)
                        if (part.id in given) put("given_by_level", true)
                        // Slabs carry the floor and move with it; the test gives them no share of strength.
                        if (part is BuildingPart.Slab) put("analysed", false)
                    },
                )
            }
        }
        putJsonObject("test") {
            put("outcome", run.outcome.name)
            run.collapse?.let { put("collapse", it.name) }
            put("cost", run.cost)
            put("stars", run.stars)
            run.hardestPartId?.let { put("hardest_part", it) }
            put("hardest_use", number(run.hardestUse))
            put("widest_sway", number(run.widestSway))
            putJsonArray("breaks") {
                run.breaks.forEach { broke ->
                    add(
                        buildJsonObject {
                            put("part", broke.partId)
                            put("how", broke.mode.name)
                            put("phase", broke.phase.name)
                            put("phase_step", broke.phaseStep)
                            broke.direction?.let { put("direction", it.name) }
                            put("load_step", broke.loadStep)
                        },
                    )
                }
            }
            putJsonArray("twist") {
                run.twist.forEach { note ->
                    add(
                        buildJsonObject {
                            put("storey", note.storey + 1)
                            put("along", note.along.name)
                            put("off_centre_share", number(note.share))
                        },
                    )
                }
            }
            put(
                "timeline_note",
                "Each entry is one solved state. The test runs in phases: DEAD (its own weight and the furniture), " +
                    "LIVE (the people come in), WIND and QUAKE, each sideways along the direction given. phase_step " +
                    "counts the steps of a phase, of phase_steps. use is the share of a part's strength in use, " +
                    "above 1 it breaks; only the hardest-working parts are listed, and slabs never are. A part that " +
                    "broke is gone from the entries after it. twist notes say a storey would also turn; the game " +
                    "does not simulate turning, and they never change the outcome.",
            )
            putJsonArray("timeline") {
                run.steps.takeLast(MAX_STEPS).forEach { step ->
                    add(
                        buildJsonObject {
                            put("step", step.index)
                            put("phase", step.phase.name)
                            step.direction?.let { put("direction", it.name) }
                            put("phase_step", step.phaseStep)
                            put("phase_steps", step.phaseSteps)
                            putJsonObject("use") {
                                step.use.entries
                                    .sortedByDescending { it.value }
                                    .take(MAX_PARTS_PER_STEP)
                                    .forEach { (id, share) -> put(id, number(share)) }
                            }
                            step.broke?.let { put("broke", it.partId) }
                        },
                    )
                }
            }
        }
    }
}

/**
 * The game's own reading of a building's test, written from the engine's record alone in the
 * building's own words: the first breaks, each pointing at its part, or how the test went when
 * nothing broke, the part that worked hardest, and a note for each storey that would twist.
 */
fun buildingReading(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
    language: Language,
): GameCoaching {
    val hints = mutableListOf<GameHint>()
    run.breaks.take(BREAKS_TOLD).forEachIndexed { index, broke ->
        hints +=
            GameHint(
                GameHintKind.WHAT_HAPPENED,
                listOf(broke.partId),
                buildingBreakSentence(level, build, broke, language, first = index == 0),
            )
    }
    if (hints.isEmpty()) {
        hints += GameHint(GameHintKind.WHAT_HAPPENED, emptyList(), buildingRunSentence(level, build, run, language))
    }
    val hardest = (level.given + build.parts).firstOrNull { it.id == run.hardestPartId }
    if (hardest != null && run.hardestUse >= GameCoaching.WORKED_HARD && hints.none { hardest.id in it.partIds }) {
        val name = buildingPartName(hardest, level.grid, language)
        hints +=
            GameHint(
                GameHintKind.WHERE_TO_LOOK,
                listOf(hardest.id),
                language.text(
                    english = "The part that worked hardest in the whole test was $name.",
                    spanish = "La pieza que más trabajó en toda la prueba fue $name.",
                ),
            )
    }
    run.twist.firstOrNull()?.let { note ->
        hints += GameHint(GameHintKind.WHERE_TO_LOOK, emptyList(), twistSentence(note, language))
    }
    return GameCoaching(hints.take(GameCoaching.MAX_HINTS))
}

private fun kindOf(part: BuildingPart): String =
    when (part) {
        is BuildingPart.Column -> "COLUMN:${part.type.name}"
        is BuildingPart.Beam -> "BEAM:${part.type.name}"
        is BuildingPart.Wall -> "WALL"
        is BuildingPart.Brace -> "BRACE"
        is BuildingPart.Slab -> "SLAB:${part.type.name}"
    }

/** The lines a part stands on, as a drawing names them: both lines through a column, the one line of anything else. */
private fun linesOf(part: BuildingPart): List<FrameLine> =
    when (part) {
        is BuildingPart.Column -> listOf(FrameLine(Axis.X, part.at.j), FrameLine(Axis.Y, part.at.i))
        is BuildingPart.Beam -> listOf(part.line)
        is BuildingPart.Wall -> listOf(part.line)
        is BuildingPart.Brace -> listOf(part.line)
        is BuildingPart.Slab -> emptyList()
    }

private const val PRECISION = 100.0
private const val MAX_STEPS = 40
private const val MAX_PARTS_PER_STEP = 6
private const val BREAKS_TOLD = 2
