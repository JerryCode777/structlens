package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.abs

/*
 * The hints the firm's senior gives a player stuck on a level, each more concrete than the one
 * before, as a puzzle game does: the idea of the level, then the place where the last test first
 * broke with the kind of change that helps there, then a 3-star solution from the studio. Every hint is
 * read from the level and the test's own data; none says more about structures than the game does.
 */

/** The hints in the order they are given. */
enum class HintStep {
    /** The level's lesson, which says what matters without saying where. */
    IDEA,

    /** Where the last failed test first broke, and what kind of change helps there. */
    PLACE,

    /** A 3-star solution from the studio, drawn faint on the plan and the frames (see [StudioSolutions]). */
    STUDIO,
}

/** The most stars a level gives on a visit where the player was shown the studio's solution. */
const val STUDIO_HINT_STARS = 1

/** True when a level offers hints: a scored level of the campaign. The training building and the free site do not. */
fun BuildingLevel.offersHints(): Boolean = scored && BuildingLevels.byId(id) != null

/** Hint 1: the idea of [level], its lesson in one sentence, without saying where. */
fun ideaHint(
    level: BuildingLevel,
    language: Language,
): String = buildingLevelText(level, language).lesson

/** What kind of change hint 2 suggests. */
enum class HintFix {
    /** A heavy beam where a light one broke under the weight. */
    HEAVIER_BEAM,

    /** A heavy column where a light one broke under the weight. */
    HEAVIER_COLUMN,

    /** Braces in the frames along the push, on the storey where it broke. */
    BRACES,

    /** Walls in the frames along the push, on the storey where it broke. */
    WALLS,

    /** No brace or wall fits there: heavier beams and columns in the frames along the push. */
    HEAVIER_FRAME,

    /** The part that broke cannot be made heavier here: more parts round it to share its load. */
    SHARE,

    /** Nothing broke before it fell: some part is held by nothing. */
    HOLD_IT,
}

/**
 * Hint 2, as data: [partId] the part where the test first broke, null when nothing broke; [line] the
 * frame to look at, null when one part says it all; [storey] the storey it is on (0 for the ground),
 * when there is one; [direction] the push it broke under, null for the weight; [fix] the kind of change.
 */
data class PlaceHint(
    val partId: String?,
    val line: FrameLine?,
    val storey: Int?,
    val direction: Axis?,
    val phase: RunPhase?,
    val fix: HintFix,
    /** True when the building did not break but swayed too far. */
    val swayed: Boolean = false,
)

/**
 * Hint 2 of [run], a failed test of [build] in [level]: where it first broke and what kind of change
 * helps, read from the test alone. Null when [run] passed or was never tested.
 */
fun placeHintOf(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
): PlaceHint? {
    if (run.outcome == RunOutcome.STANDS || run.outcome == RunOutcome.NOT_READY) return null
    val parts = level.given + build.parts
    val broke = run.firstBreak
    if (broke == null) {
        if (run.outcome != RunOutcome.SWAYS_TOO_FAR) return PlaceHint(null, null, null, null, null, HintFix.HOLD_IT)
        val (axis, node) = widestSwayOf(run) ?: return PlaceHint(null, null, null, null, null, HintFix.HOLD_IT)
        val line = FrameLine(axis, if (axis == Axis.X) node.j else node.i)
        val fix = sidewaysFix(level, build, axis, storeys = level.grid.storeys.indices)
        return PlaceHint(null, line, null, axis, null, fix, swayed = true)
    }
    val part = parts.firstOrNull { it.id == broke.partId }
    val sideways = broke.phase == RunPhase.WIND || broke.phase == RunPhase.QUAKE
    val axis = broke.direction.takeIf { sideways }
    val storey = part?.let { storeyOf(it) }
    if (part == null) return PlaceHint(broke.partId, null, null, axis, broke.phase, HintFix.SHARE)
    val line =
        when (part) {
            is BuildingPart.Beam -> part.line
            is BuildingPart.Wall -> part.line
            is BuildingPart.Brace -> part.line
            is BuildingPart.Column -> axis?.let { FrameLine(it, if (it == Axis.X) part.at.j else part.at.i) }
            is BuildingPart.Slab -> null
        }
    val fix =
        if (axis == null) {
            weightFix(level, part)
        } else {
            sidewaysFix(level, build, axis, storeys = listOfNotNull(storey)).let { fix ->
                // A part that only bends or is cut is helped by being heavier when nothing else fits.
                if (fix == HintFix.HEAVIER_FRAME && !level.hasHeavier()) HintFix.SHARE else fix
            }
        }
    return PlaceHint(part.id, line, storey, axis, broke.phase, fix)
}

/** The change that helps a part that broke under the weight: a heavier one of its kind, when the level has it. */
private fun weightFix(
    level: BuildingLevel,
    part: BuildingPart,
): HintFix =
    when {
        part is BuildingPart.Beam && part.type == PartType.LIGHT_BEAM && PartType.HEAVY_BEAM in level.allowed -> {
            HintFix.HEAVIER_BEAM
        }

        part is BuildingPart.Column && part.type == PartType.LIGHT_COLUMN && PartType.HEAVY_COLUMN in level.allowed -> {
            HintFix.HEAVIER_COLUMN
        }

        else -> {
            HintFix.SHARE
        }
    }

/**
 * The change that helps against a push along [axis] on [storeys]: walls where one still fits in a
 * frame along it, else braces, else heavier parts. Whether a part fits is core's own check, the
 * budget aside: a hint says what would help, and the player decides what to spend.
 */
private fun sidewaysFix(
    level: BuildingLevel,
    build: BuildingBuild,
    axis: Axis,
    storeys: Iterable<Int>,
): HintFix {
    val grid = level.grid
    val places =
        grid.lines.filter { it.axis == axis }.flatMap { line ->
            (0 until grid.baysOn(line)).flatMap { bay -> storeys.map { Triple(line, bay, it) } }
        }

    fun fits(part: BuildingPart) =
        checkBuildingPart(level, build, part).let {
            it == null || it == EditRefusal.OVER_BUDGET || it == EditRefusal.TOO_MANY_PARTS
        }
    val wallFits = places.any { (line, bay, s) -> fits(BuildingPart.Wall(HINT_ID, line, bay, s)) }
    val braceFits =
        places.any { (line, bay, s) ->
            fits(BuildingPart.Brace(HINT_ID, line, bay, s, rising = true)) ||
                fits(BuildingPart.Brace(HINT_ID, line, bay, s, rising = false))
        }
    return when {
        wallFits -> HintFix.WALLS
        braceFits -> HintFix.BRACES
        level.hasHeavier() -> HintFix.HEAVIER_FRAME
        else -> HintFix.SHARE
    }
}

private fun BuildingLevel.hasHeavier(): Boolean = PartType.HEAVY_BEAM in allowed || PartType.HEAVY_COLUMN in allowed

/** The storey a part stands in, from 0: a beam's or a slab's is the one it roofs. */
private fun storeyOf(part: BuildingPart): Int =
    when (part) {
        is BuildingPart.Column -> part.storey
        is BuildingPart.Beam -> part.level - 1
        is BuildingPart.Wall -> part.storey
        is BuildingPart.Brace -> part.storey
        is BuildingPart.Slab -> part.level - 1
    }

/** The direction and the plan node of the widest sideways movement in [run], or null when nothing moved. */
private fun widestSwayOf(run: BuildingRun): Pair<Axis, PlanNode>? =
    run.steps
        .flatMap { step -> step.shifts }
        .flatMap { listOf(Triple(Axis.X, it.at, abs(it.dx)), Triple(Axis.Y, it.at, abs(it.dy))) }
        .filter { it.third > 0.0 }
        .maxByOrNull { it.third }
        ?.let { (axis, node, _) -> axis to node.plan }

/** Hint 2 in plain words of [language]: what broke first, where, and the kind of change that helps. */
fun placeHintSentence(
    hint: PlaceHint,
    level: BuildingLevel,
    build: BuildingBuild,
    language: Language,
): String {
    val part = (level.given + build.parts).firstOrNull { it.id == hint.partId }
    val name =
        (part?.let { buildingPartName(it, level.grid, language) } ?: language.text("a part", "una pieza"))
            .replaceFirstChar(Char::uppercase)
    val axis = hint.direction?.name ?: "X"
    val storey = (hint.storey ?: 0) + 1
    val push =
        when (hint.phase) {
            RunPhase.WIND -> language.text("the wind along $axis", "el viento en $axis")
            RunPhase.QUAKE -> language.text("the shaking along $axis", "el temblor en $axis")
            else -> language.text("the push along $axis", "el empuje en $axis")
        }
    if (hint.swayed) {
        val line = hint.line?.let { lineLabel(it) } ?: "?"
        val change =
            when (hint.fix) {
                HintFix.WALLS -> language.text("walls", "muros")
                HintFix.BRACES -> language.text("braces", "diagonales")
                else -> language.text("heavier beams and columns", "vigas y columnas más gruesas")
            }
        return language.text(
            english =
                "Nothing broke, but it swayed too far along $axis, most on axis $line. " +
                    "Stiffen the frames along $axis: try $change in more bays, in every storey.",
            spanish =
                "Nada se rompió, pero se movió demasiado en $axis, sobre todo en el eje $line. " +
                    "Rigidiza los pórticos en $axis: prueba $change en más vanos, en todos los pisos.",
        )
    }
    return when (hint.fix) {
        HintFix.HEAVIER_BEAM -> {
            language.text(
                english = "$name could not carry its load: try a heavy beam there.",
                spanish = "$name no pudo con su carga: prueba una viga gruesa ahí.",
            )
        }

        HintFix.HEAVIER_COLUMN -> {
            language.text(
                english = "$name could not carry its load: try a heavy column there.",
                spanish = "$name no pudo con su carga: prueba una columna gruesa ahí.",
            )
        }

        HintFix.BRACES -> {
            language.text(
                english = "$name broke first, under $push: put braces in the frames along $axis, on storey $storey.",
                spanish =
                    "$name se rompió primero, con $push: pon diagonales en los pórticos en $axis, " +
                        "en el piso $storey.",
            )
        }

        HintFix.WALLS -> {
            language.text(
                english = "$name broke first, under $push: put walls in the frames along $axis, on storey $storey.",
                spanish =
                    "$name se rompió primero, con $push: pon muros en los pórticos en $axis, en el piso $storey.",
            )
        }

        HintFix.HEAVIER_FRAME -> {
            language.text(
                english =
                    "$name broke first, under $push, and no brace or wall fits there: " +
                        "make the beams and columns of the frames along $axis heavier.",
                spanish =
                    "$name se rompió primero, con $push, y ahí no cabe diagonal ni muro: " +
                        "haz más gruesas las vigas y columnas de los pórticos en $axis.",
            )
        }

        HintFix.SHARE -> {
            language.text(
                english = "$name broke first: give it help from more parts around it.",
                spanish = "$name se rompió primero: dale ayuda con más piezas a su alrededor.",
            )
        }

        HintFix.HOLD_IT -> {
            language.text(
                english =
                    "It fell before anything broke: some part is held by nothing. Look at the frames one by one.",
                spanish =
                    "Cayó antes de que algo se rompiera: alguna pieza no está sujeta. " +
                        "Revisa los pórticos uno por uno.",
            )
        }
    }
}

/**
 * [run] as it counts on a visit where the player was shown the studio's solution ([studioSeen]): at
 * most [STUDIO_HINT_STARS] stars. Stars earned on an earlier visit are kept by [GameProgress.after].
 */
fun BuildingRun.cappedAfterStudioHint(studioSeen: Boolean): BuildingRun =
    if (studioSeen && stars > STUDIO_HINT_STARS) copy(stars = STUDIO_HINT_STARS) else this

/** How a passed build's cost compares with the studio's solution. */
enum class StudioComparison { YOURS_CHEAPER, SAME, STUDIO_CHEAPER }

/** How [yours] compares with the cost of the studio's solution, [studio]. */
fun compareWithStudio(
    yours: Int,
    studio: Int,
): StudioComparison =
    when {
        yours < studio -> StudioComparison.YOURS_CHEAPER
        yours == studio -> StudioComparison.SAME
        else -> StudioComparison.STUDIO_CHEAPER
    }

private const val HINT_ID = "hint-probe"
