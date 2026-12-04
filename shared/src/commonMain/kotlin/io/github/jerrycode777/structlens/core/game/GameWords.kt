package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.roundToInt

/*
 * The game's own words, in English and Spanish: what each level is called and teaches, and a plain
 * account of how a test went, built from the run's data alone. They are the words a screen shows
 * when no AI coach is set up, and what a coach's account can be checked against.
 */

/** The sentence every screen of the game carries, in [language]. */
fun gameNotice(language: Language): String = language.text(english = GameNotice.ENGLISH, spanish = GameNotice.SPANISH)

/** What a level says about itself. */
data class LevelText(
    val title: String,
    /** What the player is asked to do. */
    val goal: String,
    /** The idea the level is about, in a sentence a player can keep. */
    val lesson: String,
    /** A nudge for a player who is stuck. It gives the idea, never a finished build. */
    val hint: String,
)

/** The texts of [level] in [language]. A level this game does not know gets the words of the free-build one. */
fun levelText(
    level: GameLevel,
    language: Language,
): LevelText {
    val words = LEVEL_WORDS[level.id] ?: FREE_BUILD
    return LevelText(
        title = language.text(words.title.first, words.title.second),
        goal = language.text(words.goal.first, words.goal.second),
        lesson = language.text(words.lesson.first, words.lesson.second),
        hint = language.text(words.hint.first, words.hint.second),
    )
}

/** One level's words, each as English and Spanish. */
private class LevelWords(
    val title: Pair<String, String>,
    val goal: Pair<String, String>,
    val lesson: Pair<String, String>,
    val hint: Pair<String, String>,
)

private val FREE_BUILD =
    LevelWords(
        title = "Free build" to "Construcción libre",
        goal =
            "Build anything and test it. Nothing is scored here." to
                "Construye lo que quieras y pruébalo. Aquí nada se puntúa.",
        lesson =
            "Try an idea, watch which part works hardest, and change one thing at a time." to
                "Prueba una idea, mira qué pieza trabaja más y cambia una cosa a la vez.",
        hint =
            "Every floor needs a beam under it before the test can start." to
                "Cada piso necesita una viga debajo antes de empezar la prueba.",
    )

private val LEVEL_WORDS: Map<String, LevelWords> =
    mapOf(
        "training" to
            LevelWords(
                title = "Training site" to "Sitio de práctica",
                goal = "Build your first structure and test it." to "Construye tu primera estructura y pruébala.",
                lesson =
                    "A beam carries a floor to its columns; the further apart they are, the more it has to carry." to
                        "Una viga lleva el piso a sus columnas; cuanto más separadas están, más tiene que cargar.",
                hint =
                    "There is a foundation under the middle of the floor." to
                        "Hay una cimentación bajo el centro del piso.",
            ),
        "first-beam" to
            LevelWords(
                title = "A beam on two columns" to "Una viga sobre dos columnas",
                goal = "Hold the floor up." to "Sostén el piso.",
                lesson =
                    "The longer a beam is, the more it bends. A column in the middle or a deeper beam both help." to
                        "Cuanto más larga es una viga, más se dobla. Una columna " +
                        "al medio o una viga más robusta ayudan.",
                hint =
                    "There is a foundation under the middle of the floor." to
                        "Hay una cimentación bajo el centro del piso.",
            ),
        "two-storeys" to
            LevelWords(
                title = "Two storeys" to "Dos pisos",
                goal = "Hold both floors up." to "Sostén los dos pisos.",
                lesson =
                    "Weight adds up on the way down: the columns below carry every floor above them." to
                        "El peso se acumula al bajar: las columnas de abajo cargan todos los pisos que tienen encima.",
                hint =
                    "Look at which column is crushed first, and give that one more strength." to
                        "Mira qué columna se aplasta primero y dale más resistencia a esa.",
            ),
        "first-shake" to
            LevelWords(
                title = "The wind" to "El viento",
                goal =
                    "Hold the floor up while the wind blows harder and harder." to
                        "Sostén el piso mientras el viento sopla cada vez más fuerte.",
                lesson =
                    "Wind pushes a building sideways. A diagonal turns that push into a force along itself." to
                        "El viento empuja el edificio de lado. Una diagonal convierte " +
                        "ese empuje en una fuerza a lo largo de ella.",
                hint =
                    "Join one foot of the frame to the opposite corner. The wind comes from the left." to
                        "Une un pie del pórtico con la esquina opuesta. El viento viene de la izquierda.",
            ),
        "too-much-sway" to
            LevelWords(
                title = "Too much sway" to "Demasiado vaivén",
                goal =
                    "Keep the wind from swaying the building further than the limit." to
                        "Evita que el viento mueva el edificio de lado más que el límite.",
                lesson =
                    "Strong is not the same as stiff. A frame can hold without breaking and still move too far." to
                        "Resistente no es lo mismo que rígido. Un pórtico puede " +
                        "aguantar sin romperse y aun así moverse demasiado.",
                hint = "Brace every storey, and more than one bay." to "Arriostra todos los pisos, y más de un vano.",
            ),
        "soft-storey" to
            LevelWords(
                title = "The open ground floor" to "El primer piso abierto",
                goal =
                    "The shop front must stay open. Keep the building standing." to
                        "El frente de la tienda debe quedar abierto. Mantén el edificio en pie.",
                lesson =
                    "When the storeys above are stiff and the one below is " +
                        "open, almost all the movement happens below." to
                        "Cuando los pisos de arriba son rígidos y el de abajo está " +
                        "abierto, casi todo el movimiento ocurre abajo.",
                hint =
                    "One bay of the ground floor is not part of the shop front." to
                        "Un vano del primer piso no es parte del frente de la tienda.",
            ),
        "heavy-top" to
            LevelWords(
                title = "A tank on the roof" to "Un tanque en el techo",
                goal = "Carry the tank through the shaking." to "Sostén el tanque durante el temblor.",
                lesson =
                    "The push of the shaking grows with the weight. A heavy " +
                        "thing high up pushes hard, all the way down." to
                        "El empuje del temblor crece con el peso. Algo pesado en lo alto empuja fuerte, hasta abajo.",
                hint =
                    "Bracing only the top storey moves the trouble one storey down." to
                        "Arriostrar solo el piso de arriba pasa el problema al piso de abajo.",
            ),
        "tall-first-storey" to
            LevelWords(
                title = "A tall first storey" to "Un primer piso alto",
                goal =
                    "The first storey is taller than the one above. Keep it standing." to
                        "El primer piso es más alto que el de arriba. Mantenlo en pie.",
                lesson =
                    "A longer column bends more under the same push, so the tall storey moves most. Brace it." to
                        "Una columna más larga se dobla más con el mismo empuje, y el piso alto es el que " +
                        "más se mueve. Arriostra ese piso.",
                hint =
                    "The right-hand bay of the tall storey may be closed with diagonals." to
                        "El vano derecho del piso alto sí puede cerrarse con diagonales.",
            ),
        "short-column" to
            LevelWords(
                title = "The short column" to "La columna corta",
                goal =
                    "The ground steps up on one side. Keep the floor up." to
                        "El terreno sube en un lado. Sostén el piso.",
                lesson =
                    "The shortest column is the stiffest, so it takes most of the push, far more than its share." to
                        "La columna más corta es la más rígida, así que recibe la mayor " +
                        "parte del empuje, mucho más de lo que le toca.",
                hint =
                    "Either make the short column able to take it, or give the push another path." to
                        "O haces que la columna corta lo aguante, o le das otro camino al empuje.",
            ),
        "first-wall" to
            LevelWords(
                title = "The first wall" to "El primer muro",
                goal = "No heavy columns here. Use walls." to "Aquí no hay columnas robustas. Usa muros.",
                lesson =
                    "A wall that fills a bay is far stiffer than the frame round it and takes most of the push." to
                        "Un muro que llena un vano es mucho más rígido que el pórtico " +
                        "que lo rodea y recibe la mayor parte del empuje.",
                hint =
                    "A wall on the upper storey alone leaves the lower one to itself." to
                        "Un muro solo en el piso de arriba deja solo al de abajo.",
            ),
        "walls-to-the-ground" to
            LevelWords(
                title = "Walls down to the ground" to "Muros hasta el suelo",
                goal =
                    "Two bays of the ground floor must stay open. Place the walls." to
                        "Dos vanos del primer piso deben quedar abiertos. Ubica los muros.",
                lesson =
                    "A wall works when it goes all the way down. One that stops above " +
                        "an open storey hands its push to that storey." to
                        "Un muro funciona cuando llega hasta abajo. Uno que se corta " +
                        "sobre un piso abierto le pasa su empuje a ese piso.",
                hint =
                    "Stack the walls in the bay that is allowed to be closed at the ground." to
                        "Apila los muros en el vano que sí puede cerrarse en el primer piso.",
            ),
        "walls-and-frame" to
            LevelWords(
                title = "Walls and frame together" to "Muros y pórtico juntos",
                goal =
                    "A wide building with a tank on top and a hall in the middle that stays open on every storey. " +
                        "Keep it standing." to
                        "Un edificio ancho con un tanque arriba y un salón al centro que queda abierto en todos " +
                        "los pisos. Mantenlo en pie.",
                lesson =
                    "The frame carries the weight and the walls take the push. Walls at one end only leave the " +
                        "other end to the frame." to
                        "El pórtico carga el peso y los muros reciben el empuje. Muros en un solo extremo dejan " +
                        "el otro extremo al pórtico.",
                hint =
                    "Close both ends from the ground up, and look at what the tank does to the column under it." to
                        "Cierra los dos extremos desde el suelo, y mira qué le hace el tanque a la columna que tiene debajo.",
            ),
        "four-storeys" to
            LevelWords(
                title = "Four storeys" to "Cuatro pisos",
                goal =
                    "Everything is allowed and money is short. Keep four storeys standing." to
                        "Todo está permitido y el dinero es poco. Mantén cuatro pisos en pie.",
                lesson =
                    "Put strength where the forces are largest: at the bottom, and in what goes all the way down." to
                        "Pon la resistencia donde las fuerzas son mayores: abajo, y en lo que llega hasta el suelo.",
                hint =
                    "Watch which part works hardest in a build that almost stands, and spend there." to
                        "Mira qué pieza trabaja más en una construcción que casi aguanta, y gasta ahí.",
            ),
    )

/**
 * How the test [run] of [build] in [level] went, in plain words of [language], from the run's data
 * alone: what broke first, how and when, and how it ended. One or two sentences.
 */
fun runSentence(
    level: GameLevel,
    build: GameBuild,
    run: GameRun,
    language: Language,
): String {
    val parts = (level.given + build.parts).associateBy { it.id }

    fun name(partId: String?): String =
        parts[partId]?.let { partName(level, it, language) }
            ?: language.text(english = "a part", spanish = "una pieza")
    val first = run.firstBreak?.let { breakSentence(level, build, it, language, first = true) }
    return when (run.outcome) {
        RunOutcome.NOT_READY -> {
            val gap = run.gaps.firstOrNull()?.kind
            language.text(
                english =
                    when (gap) {
                        BuildGapKind.FLOOR_NOT_CARRIED -> "Not tested yet: part of a floor has no beam under it."
                        BuildGapKind.LOAD_WITHOUT_A_JOINT -> "Not tested yet: nothing reaches the heavy load."
                        else -> "Not tested yet: a part breaks a rule of this level."
                    },
                spanish =
                    when (gap) {
                        BuildGapKind.FLOOR_NOT_CARRIED -> "Aún sin probar: una parte de un piso no tiene viga debajo."
                        BuildGapKind.LOAD_WITHOUT_A_JOINT -> "Aún sin probar: nada llega hasta la carga pesada."
                        else -> "Aún sin probar: una pieza rompe una regla de este nivel."
                    },
            )
        }

        RunOutcome.STANDS -> {
            val share = (run.hardestUse * PERCENT).roundToInt()
            val hardest = name(run.hardestPartId)
            if (first == null) {
                language.text(
                    english = "It stands. The part that worked hardest was $hardest, at $share% of its strength.",
                    spanish = "Aguanta. La pieza que más trabajó fue $hardest, al $share% de su resistencia.",
                )
            } else {
                language.text(
                    english = "It stands, but damaged. $first",
                    spanish = "Aguanta, pero dañado. $first",
                )
            }
        }

        RunOutcome.SWAYS_TOO_FAR -> {
            val moved = hundredths(run.widestSway, language)
            val limit = hundredths(level.swayLimit ?: 0.0, language)
            language.text(
                english = "Nothing broke, but it swayed too far: $moved of a cell, against a limit of $limit.",
                spanish = "Nada se rompió, pero se movió demasiado de lado: $moved de celda, con un límite de $limit.",
            )
        }

        RunOutcome.COLLAPSES -> {
            val ending =
                when (run.collapse) {
                    CollapseKind.FLOOR_FELL -> {
                        language.text(english = "The floor it carried fell.", spanish = "El piso que sostenía cayó.")
                    }

                    CollapseKind.LOAD_FELL -> {
                        language.text(
                            english = "Nothing was left under the heavy load.",
                            spanish = "No quedó nada bajo la carga pesada.",
                        )
                    }

                    CollapseKind.OVERWHELMED -> {
                        language.text(
                            english = "What was left could not take the load, and everything went at once.",
                            spanish = "Lo que quedaba no pudo con la carga, y todo se fue de golpe.",
                        )
                    }

                    CollapseKind.CANNOT_STAND, null -> {
                        language.text(
                            english = "What was left could not stand.",
                            spanish = "Lo que quedaba no podía sostenerse.",
                        )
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

/**
 * One break in plain words of [language]: which part, how, and when. "The beam of the first floor,
 * in the middle, broke: it was bent beyond its strength, under the weight alone." With [first] it
 * says that it broke first.
 */
fun breakSentence(
    level: GameLevel,
    build: GameBuild,
    broke: PartBreak,
    language: Language,
    first: Boolean = false,
): String {
    val part = (level.given + build.parts).firstOrNull { it.id == broke.partId }
    val name =
        (part?.let { partName(level, it, language) } ?: language.text(english = "a part", spanish = "una pieza"))
            .replaceFirstChar(Char::uppercase)
    val how = howItBroke(broke.mode, language)
    val step = broke.phaseStep
    val whenIt =
        when (broke.phase) {
            RunPhase.DEAD -> {
                language.text(
                    english = "under its own weight and furniture",
                    spanish = "solo con su propio peso y los muebles",
                )
            }

            RunPhase.LIVE -> {
                language.text(english = "once the people came in", spanish = "cuando llegó la gente")
            }

            RunPhase.WIND -> {
                language.text(
                    english = "when the wind grew stronger, at step $step of ${level.windSteps}",
                    spanish = "cuando el viento arreció, en el paso $step de ${level.windSteps}",
                )
            }

            RunPhase.QUAKE -> {
                language.text(
                    english = "at step $step of ${level.shakeSteps} of the shaking",
                    spanish = "en el paso $step de ${level.shakeSteps} del temblor",
                )
            }
        }
    val broken =
        if (first) {
            language.text(english = "broke first", spanish = "se rompió primero")
        } else {
            language.text(english = "broke", spanish = "se rompió")
        }
    return "$name, $broken: $how, $whenIt."
}

/** How a part broke, in plain words of [language]: "it was bent beyond its strength". */
internal fun howItBroke(
    mode: BreakMode,
    language: Language,
): String =
    when (mode) {
        BreakMode.BENDING -> {
            language.text(english = "it was bent beyond its strength", spanish = "se dobló más de lo que resiste")
        }

        BreakMode.SHEAR -> {
            language.text(
                english = "it was cut across: the force across it was more than it could take",
                spanish = "se cortó: la fuerza que la atraviesa fue más de lo que resiste",
            )
        }

        BreakMode.TENSION -> {
            language.text(english = "it was pulled apart", spanish = "se partió por tracción, al estirarse")
        }

        BreakMode.CRUSHING -> {
            language.text(english = "it was crushed", spanish = "se aplastó")
        }

        BreakMode.BUCKLING -> {
            language.text(
                english = "it was pushed until it bowed out sideways",
                spanish = "se pandeó: el empuje a lo largo hizo que se curvara de lado",
            )
        }
    }

/** A part by what it is and where it is: "the column of the first storey, on the left". Lower case. */
fun partName(
    level: GameLevel,
    part: GamePart,
    language: Language,
): String {
    val heights =
        level.floors
            .map { it.y }
            .distinct()
            .sorted()
    val low = minOf(part.a.y, part.b.y)
    val centre = (part.a.x + part.b.x) / 2.0
    val side =
        when {
            centre < level.width / THIRDS -> language.text(english = "on the left", spanish = "a la izquierda")
            centre > level.width * 2 / THIRDS -> language.text(english = "on the right", spanish = "a la derecha")
            else -> language.text(english = "in the middle", spanish = "al centro")
        }
    // A storey is the space under a floor: the first one stands on the ground.
    val storey = heights.count { it <= low } + 1
    val floor = heights.indexOf(part.a.y) + 1
    val place =
        if (part.type.kind == PartKind.BEAM && floor > 0) {
            language.text(
                english = "of the ${ordinal(floor, language)} floor",
                spanish = "del ${ordinal(floor, language)} piso",
            )
        } else {
            language.text(
                english = "of the ${ordinal(storey, language)} storey",
                spanish = "del ${ordinal(storey, language)} nivel",
            )
        }
    val kind =
        when (part.type.kind) {
            PartKind.COLUMN -> language.text(english = "the column", spanish = "la columna")
            PartKind.BEAM -> language.text(english = "the beam", spanish = "la viga")
            PartKind.BRACE -> language.text(english = "the brace", spanish = "la diagonal")
            PartKind.WALL -> language.text(english = "the wall", spanish = "el muro")
        }
    return "$kind $place, $side"
}

internal fun ordinal(
    number: Int,
    language: Language,
): String {
    val english = listOf("first", "second", "third", "fourth", "fifth", "sixth")
    val spanish = listOf("primer", "segundo", "tercer", "cuarto", "quinto", "sexto")
    return language.text(
        english = english.getOrNull(number - 1) ?: "${number}th",
        spanish = spanish.getOrNull(number - 1) ?: "$number.º",
    )
}

/** [value] to two decimals, with a decimal comma in Spanish. */
internal fun hundredths(
    value: Double,
    language: Language,
): String {
    val scaled = (value * PERCENT).roundToInt()
    val text = "${scaled / PERCENT}.${(scaled % PERCENT).toString().padStart(2, '0')}"
    return language.text(english = text, spanish = text.replace('.', ','))
}

private const val PERCENT = 100
private const val THIRDS = 3.0
