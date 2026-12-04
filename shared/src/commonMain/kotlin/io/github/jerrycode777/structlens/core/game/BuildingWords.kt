package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.roundToInt

/*
 * The words for a whole building, in English and Spanish, from its data alone. Lines are named as on
 * a structural drawing: the Y lines by letters from the left (A, B, C), the X lines by numbers from
 * the front (1, 2, 3), so a column stands at "B-2". Every screen and the coach use these labels.
 */

/** How [line] is labelled on a drawing: a letter for a Y line, a number for an X line. */
fun lineLabel(line: FrameLine): String =
    when (line.axis) {
        Axis.Y -> ('A' + line.index).toString()
        Axis.X -> (line.index + 1).toString()
    }

/** How [node] is labelled in plan: its Y line's letter and its X line's number, "B-2". */
fun nodeLabel(node: PlanNode): String =
    "${lineLabel(FrameLine(Axis.Y, node.i))}-${lineLabel(FrameLine(Axis.X, node.j))}"

/** A part of a building by what it is and where it is: "the column at B-2 of the first storey". Lower case. */
fun buildingPartName(
    part: BuildingPart,
    grid: BuildingGrid,
    language: Language,
): String {
    fun storey(s: Int) =
        language.text(
            english = "of the ${ordinal(s + 1, language)} storey",
            spanish = "del ${ordinal(s + 1, language)} nivel",
        )

    fun floor(k: Int) =
        language.text(english = "of the ${ordinal(k, language)} floor", spanish = "del ${ordinal(k, language)} piso")

    fun between(
        line: FrameLine,
        bay: Int,
    ): String {
        val (a, b) = grid.endsOf(line, bay)
        val crossing = if (line.axis == Axis.X) Axis.Y else Axis.X
        val from = lineLabel(FrameLine(crossing, if (crossing == Axis.Y) a.i else a.j))
        val to = lineLabel(FrameLine(crossing, if (crossing == Axis.Y) b.i else b.j))
        return language.text(
            english = "on axis ${lineLabel(line)} between $from and $to",
            spanish = "del eje ${lineLabel(line)} entre $from y $to",
        )
    }
    return when (part) {
        is BuildingPart.Column -> {
            language.text("the column at", "la columna en") +
                " ${nodeLabel(part.at)} ${storey(part.storey)}"
        }

        is BuildingPart.Beam -> {
            language.text("the beam", "la viga") +
                " ${between(part.line, part.bay)}, ${floor(part.level)}"
        }

        is BuildingPart.Wall -> {
            language.text("the wall", "el muro") +
                " ${between(part.line, part.bay)}, ${storey(part.storey)}"
        }

        is BuildingPart.Brace -> {
            language.text("the brace", "la diagonal") +
                " ${between(part.line, part.bay)}, ${storey(part.storey)}"
        }

        is BuildingPart.Slab -> {
            language.text("the slab", "la losa") +
                " ${bayLabel(part.bay, language)}, ${floor(part.level)}"
        }
    }
}

/** A bay by the lines around it: "between A–B and 1–2". */
private fun bayLabel(
    bay: PlanBay,
    language: Language,
): String {
    val across = "${lineLabel(FrameLine(Axis.Y, bay.i))}–${lineLabel(FrameLine(Axis.Y, bay.i + 1))}"
    val deep = "${lineLabel(FrameLine(Axis.X, bay.j))}–${lineLabel(FrameLine(Axis.X, bay.j + 1))}"
    return language.text(english = "between $across and $deep", spanish = "entre $across y $deep")
}

/** What keeps a building from being tested, in plain words of [language]: one sentence about [gap]. */
fun buildingGapSentence(
    gap: BuildingGap,
    level: BuildingLevel,
    build: BuildingBuild,
    language: Language,
): String {
    val part = (level.given + build.parts).firstOrNull { it.id == gap.partId }
    val name =
        (part?.let { buildingPartName(it, level.grid, language) } ?: language.text("a part", "una pieza"))
            .replaceFirstChar(Char::uppercase)
    val what =
        when (gap.kind) {
            BuildingGapKind.PART_REFUSED -> {
                language.text(
                    "$name breaks a rule of this level.",
                    "$name rompe una regla de este nivel.",
                )
            }

            BuildingGapKind.COLUMN_HANGS -> {
                language.text(english = "$name has no column under it.", spanish = "$name no tiene columna debajo.")
            }

            BuildingGapKind.BEAM_HANGS -> {
                language.text(
                    english = "$name has no column under one of its ends.",
                    spanish = "$name no tiene columna bajo uno de sus extremos.",
                )
            }

            BuildingGapKind.BAY_NOT_FRAMED -> {
                language.text(
                    "$name needs a column at each side.",
                    "$name necesita una columna a cada lado.",
                )
            }

            BuildingGapKind.SLAB_HANGS -> {
                val edge = gap.edge?.let { lineLabel(it) } ?: "?"
                language.text(
                    english = "$name has no beam under its edge on axis $edge.",
                    spanish = "$name no tiene viga bajo su borde del eje $edge.",
                )
            }

            BuildingGapKind.FLOOR_MISSING -> {
                val bay = gap.bay?.let { bayLabel(it, language) }.orEmpty()
                val k = gap.level ?: 0
                language.text(
                    english = "The ${ordinal(k, language)} floor $bay has no slab.",
                    spanish = "El ${ordinal(k, language)} piso $bay no tiene losa.",
                )
            }
        }
    return language.text(english = "Not tested yet: ", spanish = "Aún sin probar: ") +
        what.replaceFirstChar(Char::lowercase)
}

/** One break in a building in plain words of [language]: which part, how, and under what, with its direction. */
fun buildingBreakSentence(
    level: BuildingLevel,
    build: BuildingBuild,
    broke: PartBreak,
    language: Language,
    first: Boolean = false,
): String {
    val part = (level.given + build.parts).firstOrNull { it.id == broke.partId }
    val name =
        (part?.let { buildingPartName(it, level.grid, language) } ?: language.text("a part", "una pieza"))
            .replaceFirstChar(Char::uppercase)
    val axis = broke.direction?.name ?: "X"
    val step = broke.phaseStep
    val whenIt =
        when (broke.phase) {
            RunPhase.DEAD -> {
                language.text(
                    "under its own weight and furniture",
                    "solo con su propio peso y los muebles",
                )
            }

            RunPhase.LIVE -> {
                language.text(english = "once the people came in", spanish = "cuando llegó la gente")
            }

            RunPhase.WIND -> {
                language.text(
                    english = "when the wind along $axis grew stronger, at step $step of ${level.windSteps}",
                    spanish = "cuando arreció el viento en $axis, en el paso $step de ${level.windSteps}",
                )
            }

            RunPhase.QUAKE -> {
                language.text(
                    english = "at step $step of ${level.shakeSteps} of the shaking along $axis",
                    spanish = "en el paso $step de ${level.shakeSteps} del temblor en $axis",
                )
            }
        }
    val broken = if (first) language.text("broke first", "se rompió primero") else language.text("broke", "se rompió")
    return "$name, $broken: ${howItBroke(broke.mode, language)}, $whenIt."
}

/**
 * How the test [run] of [build] in [level] went, in plain words of [language]: what broke first, how
 * and when, and how it ended. Twisting is told apart, by [twistSentence].
 */
fun buildingRunSentence(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun,
    language: Language,
): String {
    val first = run.firstBreak?.let { buildingBreakSentence(level, build, it, language, first = true) }
    return when (run.outcome) {
        RunOutcome.NOT_READY -> {
            run.gaps.firstOrNull()?.let { buildingGapSentence(it, level, build, language) }
                ?: language.text("Not tested yet.", "Aún sin probar.")
        }

        RunOutcome.STANDS -> {
            val share = (run.hardestUse * PERCENT).roundToInt()
            val hardest =
                (level.given + build.parts)
                    .firstOrNull { it.id == run.hardestPartId }
                    ?.let { buildingPartName(it, level.grid, language) }
                    ?: language.text("a part", "una pieza")
            if (first == null) {
                language.text(
                    english = "It stands. The part that worked hardest was $hardest, at $share% of its strength.",
                    spanish = "Aguanta. La pieza que más trabajó fue $hardest, al $share% de su resistencia.",
                )
            } else {
                language.text(english = "It stands, but damaged. $first", spanish = "Aguanta, pero dañado. $first")
            }
        }

        RunOutcome.SWAYS_TOO_FAR -> {
            val moved = hundredths(run.widestSway, language)
            val limit = hundredths(level.swayLimit ?: 0.0, language)
            language.text(
                english = "Nothing broke, but it swayed too far: $moved of a cell, against a limit of $limit.",
                spanish =
                    "Nada se rompió, pero se movió demasiado de lado: $moved de celda, " +
                        "con un límite de $limit.",
            )
        }

        RunOutcome.COLLAPSES -> {
            val ending =
                when (run.collapse) {
                    CollapseKind.FLOOR_FELL -> {
                        language.text(
                            "A slab lost a beam under it, and that floor fell.",
                            "Una losa perdió una viga, y ese piso cayó.",
                        )
                    }

                    CollapseKind.OVERWHELMED -> {
                        language.text(
                            "What was left could not take the load, and everything went at once.",
                            "Lo que quedaba no pudo con la carga, y todo se fue de golpe.",
                        )
                    }

                    CollapseKind.LOAD_FELL, CollapseKind.CANNOT_STAND, null -> {
                        language.text("What was left could not stand.", "Lo que quedaba no podía sostenerse.")
                    }
                }
            if (first == null) {
                language.text(
                    english = "It could not stand even before anything broke: some part is not held by anything.",
                    spanish =
                        "No podía sostenerse ni antes de que algo se rompiera: " +
                            "alguna pieza no está sujeta por nada.",
                )
            } else {
                "$first $ending"
            }
        }
    }
}

/** The texts of the building level [level] in [language]: its title, goal, lesson and hint. */
fun buildingLevelText(
    level: BuildingLevel,
    language: Language,
): LevelText {
    val words = BUILDING_LEVEL_WORDS[level.id] ?: BUILDING_LEVEL_WORDS.getValue("two-rooms")
    return LevelText(
        title = language.text(words[0].first, words[0].second),
        goal = language.text(words[1].first, words[1].second),
        lesson = language.text(words[2].first, words[2].second),
        hint = language.text(words[3].first, words[3].second),
    )
}

/** For each building level: its title, goal, lesson and hint, each as English and Spanish. */
private val BUILDING_LEVEL_WORDS: Map<String, List<Pair<String, String>>> =
    mapOf(
        "two-rooms" to
            listOf(
                "Two rooms" to "Dos salas",
                "Give two rooms side by side a floor that holds when both are full." to
                    "Dale a dos salas contiguas un piso que aguante cuando las dos se llenan.",
                "The line between two rooms carries a share of both: its columns and its beam work hardest." to
                    "El eje entre dos salas carga parte de ambas: sus columnas y su viga son las que más trabajan.",
                "Look at the plan: which line do the slabs of both rooms share?" to
                    "Mira la planta: ¿qué eje comparten las losas de las dos salas?",
            ),
        "wind-from-two-sides" to
            listOf(
                "Wind from two sides" to "Viento de dos lados",
                "Keep a three-storey tower from swaying too far in the wind along X and along Y." to
                    "Evita que una torre de tres pisos se mueva demasiado con el viento en X y en Y.",
                "A wall only resists a push along its own line, so each direction needs its own walls; " +
                    "and the columns beside a wall carry more." to
                    "Un muro solo resiste el empuje a lo largo de su propio eje, así que cada dirección necesita " +
                    "sus muros; y las columnas junto a un muro cargan más.",
                "In the plan, count the walls that run along Y." to
                    "En la planta, cuenta los muros que van en Y.",
            ),
        "corner-shop" to
            listOf(
                "Corner shop" to "Tienda de esquina",
                "Hold a shop with an open front and a flat above through shaking along X and along Y." to
                    "Sostén una tienda con el frente abierto y una vivienda arriba durante un temblor en X y en Y.",
                "When the walls can only stand at the back, the stiffness sits off the middle of the weight " +
                    "and a real building would twist. This game does not simulate the twist; it only warns you." to
                    "Cuando los muros solo pueden ir al fondo, la rigidez queda lejos del centro del peso y un " +
                    "edificio real se torcería. Este juego no simula la torsión; solo te avisa.",
                "The front cannot take walls; the back and the sides can. And the middle line carries two bays." to
                    "El frente no admite muros; el fondo y los lados sí. Y el eje del medio carga dos paños.",
            ),
    )

private const val PERCENT = 100
