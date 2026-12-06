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

/**
 * A part of a building by what it is and where it is: "the column at B-2 of storey 1". Lower case. Storeys are
 * numbered from the ground, the first being 1 ("piso 1" in Spanish); a beam or a slab belongs to the storey it
 * roofs.
 */
fun buildingPartName(
    part: BuildingPart,
    grid: BuildingGrid,
    language: Language,
): String {
    fun storey(s: Int) = storeyOf(s + 1, language)

    fun floor(k: Int) = storeyOf(k, language)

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

/** "of storey [number]", the storey counted from the ground, the first being 1. */
internal fun storeyOf(
    number: Int,
    language: Language,
): String = language.text(english = "of storey $number", spanish = "del piso $number")

/** A bay by the lines around it: "between A–B and 1–2". */
internal fun bayLabel(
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
): String =
    language.text(english = "Not tested yet: ", spanish = "Aún sin probar: ") +
        buildingGapWhat(gap, level, build, language).replaceFirstChar(Char::lowercase)

/** What [gap] is, in one sentence of [language] that starts with a capital. */
internal fun buildingGapWhat(
    gap: BuildingGap,
    level: BuildingLevel,
    build: BuildingBuild,
    language: Language,
): String {
    val part = (level.given + build.parts).firstOrNull { it.id == gap.partId }
    val name =
        (part?.let { buildingPartName(it, level.grid, language) } ?: language.text("a part", "una pieza"))
            .replaceFirstChar(Char::uppercase)
    return when (gap.kind) {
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
                english = "Storey $k has no slab on top $bay.",
                spanish = "El piso $k no tiene losa de techo $bay.",
            )
        }
    }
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
    val words = BUILDING_LEVEL_WORDS[level.id] ?: BUILDING_LEVEL_WORDS.getValue(BuildingLevels.FREE_SITE_ID)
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
        "training" to
            listOf(
                "Your first day" to
                    "Tu primer día",
                "Build your first building and test it." to
                    "Construye tu primer edificio y pruébalo.",
                "A slab rests on the beams it spans between; a push from the side needs a brace or a wall " +
                    "in the frames along it, in each direction." to
                    "Una losa se apoya en las vigas entre las que se extiende; un empuje de lado necesita una " +
                    "diagonal o un muro en los pórticos en esa dirección, en cada dirección.",
                "Look at the plan: which way is the room shorter?" to
                    "Mira la planta: ¿en qué sentido es más corto el ambiente?",
            ),
        "sandbox" to
            listOf(
                "Free site" to
                    "Obra libre",
                "Build what you like and test it. There are no stars here." to
                    "Construye lo que quieras y pruébalo. Aquí no hay estrellas.",
                "Every line of the plan is a frame, and the floors tie them together." to
                    "Cada eje de la planta es un pórtico, y las losas los unen.",
                "Change the building or the test to see what each one asks of the structure." to
                    "Cambia el edificio o la prueba para ver qué le pide cada uno a la estructura.",
            ),
        "first-beam" to
            listOf(
                "A long room" to
                    "Un ambiente largo",
                "Hold the floor up under the books." to
                    "Sostén el piso bajo los libros.",
                "A slab spans its short way and rests on the beams along its long sides. " +
                    "They carry it all, so they are the ones to make deeper." to
                    "Una losa trabaja en su sentido corto y se apoya en las vigas de sus lados largos. Ellas la cargan toda, así que son las que hay que reforzar.",
                "Look at the plan: the room is narrow from left to right. Open the side frames." to
                    "Mira la planta: el ambiente es angosto de izquierda a derecha. Abre los pórticos de los lados.",
            ),
        "two-storeys" to
            listOf(
                "Floors on floors" to
                    "Pisos sobre pisos",
                "Hold all three floors up." to
                    "Sostén los tres pisos.",
                "Weight adds up on the way down: the columns below carry every floor above them." to
                    "El peso se acumula al bajar: las columnas de abajo cargan todos los pisos que tienen encima.",
                "Look at which storey's columns are crushed first, and give those more strength." to
                    "Mira las columnas de qué piso se aplastan primero y dales más resistencia a esas.",
            ),
        "first-shake" to
            listOf(
                "The wind" to
                    "El viento",
                "Hold the kiosk up while the wind blows along X, harder and harder." to
                    "Sostén el quiosco mientras el viento sopla en X, cada vez más fuerte.",
                "Wind pushes a building sideways. A diagonal turns that push into a force along " +
                    "itself; the frames along the wind take it." to
                    "El viento empuja el edificio de lado. Una diagonal convierte ese empuje en una fuerza a lo largo de ella; lo reciben los pórticos en la dirección del viento.",
                "The floor moves as one piece, so the push is shared by the front frame and the back frame." to
                    "La losa se mueve como una sola pieza, así que el empuje se reparte entre el pórtico del frente y el del fondo.",
            ),
        "too-much-sway" to
            listOf(
                "Too much sway" to
                    "Demasiado vaivén",
                "Keep the wind from swaying the building further than the limit." to
                    "Evita que el viento mueva el edificio de lado más que el límite.",
                "Strong is not the same as stiff. A frame can hold without breaking and still move too far." to
                    "Resistente no es lo mismo que rígido. Un pórtico puede aguantar sin romperse y aun así moverse demasiado.",
                "Brace every storey, and more than one bay." to
                    "Pon diagonales en todos los pisos, y en más de un vano.",
            ),
        "soft-storey" to
            listOf(
                "The open ground storey" to
                    "El primer piso abierto",
                "The shop front must stay open. Keep the building standing." to
                    "El frente de la tienda debe quedar abierto. Mantén el edificio en pie.",
                "When the storeys above are stiff and the one below is open, almost all the movement happens below." to
                    "Cuando los pisos de arriba son rígidos y el de abajo está abierto, casi todo el movimiento ocurre abajo.",
                "Only one bay of the ground storey is the shop front. Look at the back frame too." to
                    "Solo un vano del primer piso es el frente de la tienda. Mira también el pórtico del fondo.",
            ),
        "heavy-top" to
            listOf(
                "A tank on the roof" to
                    "Un tanque en el techo",
                "Carry the tank through the shaking." to
                    "Sostén el tanque durante el temblor.",
                "The push of the shaking grows with the weight. A heavy thing high up pushes hard, all the way down." to
                    "El empuje del temblor crece con el peso. Algo pesado en lo alto empuja fuerte, hasta abajo.",
                "Bracing only the ground storey leaves the tank's storey to itself." to
                    "Poner diagonales solo en el primer piso deja solo al piso del tanque.",
            ),
        "tall-first-storey" to
            listOf(
                "A tall ground storey" to
                    "Un primer piso alto",
                "The ground storey is taller than the one above. Keep it standing." to
                    "El primer piso es más alto que el de arriba. Mantenlo en pie.",
                "A longer column bends more under the same push, so the tall storey moves most. Brace it." to
                    "Una columna más larga se dobla más con el mismo empuje, y el piso alto es el que más se mueve. Ponle diagonales a ese piso.",
                "Only the bus door must stay clear. The other bays of the tall storey may be closed with diagonals." to
                    "Solo la puerta del bus debe quedar libre. Los otros vanos del piso alto sí pueden cerrarse con diagonales.",
            ),
        "first-wall" to
            listOf(
                "The first wall" to
                    "El primer muro",
                "No heavy columns here. Use walls." to
                    "Aquí no hay columnas gruesas. Usa muros.",
                "A wall that fills a bay is far stiffer than the frame round it and takes most of the push." to
                    "Un muro que llena un vano es mucho más rígido que el pórtico que lo rodea y recibe la mayor parte del empuje.",
                "A wall on the upper storey alone leaves the lower one to itself." to
                    "Un muro solo en el piso de arriba deja solo al de abajo.",
            ),
        "walls-to-the-ground" to
            listOf(
                "Walls down to the ground" to
                    "Muros hasta el suelo",
                "Two bays of the ground storey must stay open. Place the walls." to
                    "Dos vanos del primer piso deben quedar abiertos. Ubica los muros.",
                "A wall works when it goes all the way down. One that stops above an open " +
                    "storey hands its push to that storey." to
                    "Un muro funciona cuando llega hasta abajo. Uno que se corta sobre un piso abierto le pasa su empuje a ese piso.",
                "Stack the walls in the bays that are allowed to be closed at the ground." to
                    "Apila los muros en los vanos que sí pueden cerrarse en el primer piso.",
            ),
        "walls-and-frame" to
            listOf(
                "Walls and frame together" to
                    "Muros y pórtico juntos",
                "A building with a tank on top and a hall in the middle that stays open " +
                    "on every storey. Keep it standing." to
                    "Un edificio con un tanque arriba y un salón al centro que queda abierto en todos los pisos. Mantenlo en pie.",
                "The frame carries the weight and the walls take the push. Walls alone leave the tank to the frame." to
                    "El pórtico carga el peso y los muros reciben el empuje. Los muros solos dejan el tanque al pórtico.",
                "Close both ends from the ground up, and look at what the tank does to " +
                    "the beams and columns under it." to
                    "Cierra los dos extremos desde el suelo, y mira qué les hace el tanque a las vigas y columnas que tiene debajo.",
            ),
        "four-storeys" to
            listOf(
                "Four storeys" to
                    "Cuatro pisos",
                "Everything is allowed and money is short. Keep four storeys standing through shaking both ways." to
                    "Todo está permitido y el dinero es poco. Mantén cuatro pisos en pie durante un temblor en las dos direcciones.",
                "Put strength where the forces are largest: at the bottom, and in what goes " +
                    "all the way down, in each direction." to
                    "Pon la resistencia donde las fuerzas son mayores: abajo, y en lo que llega hasta el suelo, en cada dirección.",
                "Watch which part works hardest in a build that almost stands, and spend there." to
                    "Mira qué pieza trabaja más en una construcción que casi aguanta, y gasta ahí.",
            ),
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
        "long-rooms" to
            listOf(
                "Long rooms" to
                    "Ambientes largos",
                "Hold the three workshops up." to
                    "Sostén los tres talleres.",
                "A slab spans its short way. In a room twice as deep as it is wide it rests only on the " +
                    "long beams at its sides; the beams across the front carry none of it." to
                    "Una losa trabaja en su sentido corto. En un ambiente el doble de profundo que de ancho se apoya solo en las vigas largas de sus lados; las vigas del frente no cargan nada.",
                "Find the beams the slabs rest on, and the columns at their ends." to
                    "Busca las vigas en las que se apoyan las losas, y las columnas en sus extremos.",
            ),
        "big-room" to
            listOf(
                "A big room" to
                    "Un salón grande",
                "Roof the office and the big room." to
                    "Techa la oficina y el salón grande.",
                "A thin slab reaches 4 cells and a thick one 6, but the thick one weighs " +
                    "much more: the beams and columns around it carry that weight." to
                    "Una losa delgada alcanza 4 celdas y una gruesa 6, pero la gruesa pesa mucho más: las vigas y columnas a su alrededor cargan ese peso.",
                "Use the thick slab only where the thin one cannot reach." to
                    "Usa la losa gruesa solo donde la delgada no alcanza.",
            ),
        "long-shed" to
            listOf(
                "A long shed" to
                    "Un galpón largo",
                "Hold the shed up with the wind on its long side." to
                    "Sostén el galpón con el viento en su lado largo.",
                "The wind along Y pushes the frames across the shed. They are too deep for a brace, so their " +
                    "own beams and columns must resist it, at the ends as much as in the middle." to
                    "El viento en Y empuja los pórticos transversales del galpón. Son muy profundos para una diagonal, así que sus vigas y columnas deben resistir, en los extremos tanto como al medio.",
                "A brace along the long side does nothing against a push across it." to
                    "Una diagonal en el lado largo no sirve contra un empuje transversal.",
            ),
        "narrow-tower" to
            listOf(
                "A narrow tower" to
                    "Una torre angosta",
                "Keep the tower still in the wind from both sides." to
                    "Mantén quieta la torre con viento de ambos lados.",
                "A tall, narrow building bends as a whole. Braces in every storey both ways stiffen " +
                    "it, and the columns at its foot are pulled and squashed the hardest." to
                    "Un edificio alto y angosto se flexiona entero. Las diagonales en cada piso y en ambos sentidos lo rigidizan, y las columnas de abajo son las más estiradas y aplastadas.",
                "Look at which column breaks first, and in which storey." to
                    "Mira qué columna se rompe primero, y en qué piso.",
            ),
        "row-houses" to
            listOf(
                "Row houses" to
                    "Casas en hilera",
                "Hold four shops and the flats above through shaking along X and along Y." to
                    "Sostén cuatro tiendas y las viviendas de arriba durante un temblor en X y en Y.",
                "The slabs span front to back, onto the lines between the houses. With every shop front " +
                    "open, the push along X goes into walls at the back, " +
                    "and the push along Y into walls at both ends." to
                    "Las losas trabajan de frente a fondo, sobre los ejes entre las casas. Con todas las vitrinas abiertas, el empuje en X va a muros en el fondo, y el empuje en Y a muros en ambos extremos.",
                "One wall in the middle of the back is not enough: put them at its two ends." to
                    "Un muro al medio del fondo no basta: ponlos en sus dos extremos.",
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
                    "El frente no admite muros; el fondo y los lados sí. Y el eje del medio carga dos vanos.",
            ),
    )

private const val PERCENT = 100
