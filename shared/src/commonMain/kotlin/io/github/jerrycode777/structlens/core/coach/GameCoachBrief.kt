package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GridPoint
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.round

/**
 * One test of the game as data a model can read: the level, every part with its id, and the engine's
 * record of the test. It holds nothing but the game: no assessment, no profile, no photo, no name.
 *
 * The timeline keeps every step but, for each, only the parts that worked hardest, so a long test
 * stays a short request. Numbers are rounded to two decimals; they are game values in game units.
 */
fun gameCoachBrief(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
): JsonObject {
    fun number(value: Double) = JsonPrimitive(round(value * BRIEF_PRECISION) / BRIEF_PRECISION)

    fun point(point: GridPoint) = JsonArray(listOf(JsonPrimitive(point.x), JsonPrimitive(point.y)))

    fun part(
        part: GamePart,
        given: Boolean,
    ) = buildJsonObject {
        put("id", part.id)
        put("type", part.type.name)
        put("from", point(part.a))
        put("to", point(part.b))
        // A part of the level cannot be removed or changed by the player.
        if (given) put("given_by_level", true)
    }
    return buildJsonObject {
        put(
            "about",
            "A game. A made-up building on a grid: x cells to the right, y cells up from the ground. All " +
                "numbers are game values, not properties of real materials.",
        )
        putJsonObject("level") {
            put("width", level.width)
            put("height", level.height)
            put("foundations", JsonArray(level.foundations.map(::point)))
            put("footing", level.footing.name)
            putJsonArray("floors_to_carry") {
                level.floors.forEach { floor ->
                    add(
                        buildJsonObject {
                            put("y", floor.y)
                            put("from_x", floor.fromX)
                            put("to_x", floor.toX)
                            put("weight_per_cell", number(floor.weightPerCell))
                            put("people_per_cell", number(floor.peoplePerCell))
                        },
                    )
                }
            }
            putJsonArray("heavy_things") {
                level.pointLoads.forEach { load ->
                    add(
                        buildJsonObject {
                            put("at", point(load.at))
                            put("weight", number(load.weight))
                        },
                    )
                }
            }
            putJsonArray("keep_open") {
                level.keepOpen.forEach { area ->
                    add(JsonArray(listOf(point(area.lowerLeft), point(area.upperRight))))
                }
            }
            put("wind", number(level.wind))
            put("shake", number(level.shake))
            level.swayLimit?.let { put("sway_limit", number(it)) }
            put("budget", level.budget)
            putJsonArray("part_types_allowed") {
                level.allowed.forEach { type ->
                    add(
                        buildJsonObject {
                            put("type", type.name)
                            put("kind", type.kind.name)
                            put("cost_per_cell", type.costPerUnit)
                            put("longest", type.maxLength)
                        },
                    )
                }
            }
        }
        putJsonArray("parts") {
            level.given.forEach { add(part(it, given = true)) }
            build.parts.forEach { add(part(it, given = false)) }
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
                            put("load_step", broke.loadStep)
                        },
                    )
                }
            }
            put(
                "timeline_note",
                "Each entry is one solved state. The test runs in four phases, in this order: DEAD (its own " +
                    "weight and the furniture), LIVE (the people come in, live of them so far), WIND (the wind " +
                    "grows from the left, wind of the level's wind), QUAKE (the ground shakes, shake of the " +
                    "weight, one way and then the other). phase_step counts the steps of a phase, of " +
                    "phase_steps; load_step counts through all phases. " +
                    "use is the share of a part's strength in use, above 1 it breaks; only the hardest-working " +
                    "parts are listed. A part that broke is gone from the entries after it.",
            )
            putJsonArray("timeline") {
                run.steps.takeLast(MAX_BRIEF_STEPS).forEach { step ->
                    add(
                        buildJsonObject {
                            put("step", step.index)
                            put("load_step", step.loadStep)
                            put("phase", step.phase.name)
                            put("phase_step", step.phaseStep)
                            put("phase_steps", step.phaseSteps)
                            put("live", number(step.live))
                            put("wind", number(step.wind))
                            put("shake", number(step.shake))
                            putJsonObject("use") {
                                step.use.entries
                                    .sortedByDescending { it.value }
                                    .take(MAX_BRIEF_PARTS_PER_STEP)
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

private const val BRIEF_PRECISION = 100.0

/** Most steps of the timeline a brief carries: the last ones, where a test that fails ends. */
private const val MAX_BRIEF_STEPS = 30

/** How many parts are listed for each step, the hardest-working first. */
private const val MAX_BRIEF_PARTS_PER_STEP = 6
