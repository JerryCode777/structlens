package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text

/*
 * The story of the game: the player is a young structural engineer on their first days at a small,
 * made-up firm, and every level is a commission from a made-up client. The firm, its people and its
 * clients are invented; none stands for a real company, person or place. The story is words around
 * the levels and changes nothing in them: what a client asks for is what the level already is, and a
 * test holds each to that.
 */

/** The name of the made-up firm the player works for, in [language]: a beam and the sway it holds back. */
fun firmName(language: Language): String = language.text(english = "Beam & Sway", spanish = "Viga & Vaivén")

/** The part of the story a level belongs to. */
enum class Chapter(
    /** The levels of the chapter, by number. */
    val levels: IntRange,
) {
    FIRST_JOBS(1..8),
    TALLER_BUILDINGS(9..12),
    WALLS(13..15),

    /**
     * The wind or the ground shaking pushes along X and then along Y: one direction after the other, never both at
     * once.
     */
    WHOLE_BUILDINGS(16..19),
}

/** What a client asks for that makes a level what it is. Each is checked against the level (see [holdsFor]). */
enum class ClientDemand {
    /** Only the weight: no wind blows and the ground does not shake in this level. */
    WEIGHT_ONLY,

    /** The wind blows. */
    WINDY,

    /** The ground shakes. */
    SHAKING,

    /** The building may sway only so far. */
    LITTLE_SWAY,

    /** Part of the building must stay open. */
    KEEP_OPEN,

    /** Something heavy stands up high. */
    HEAVY_ON_TOP,

    /** The first storey is taller than the ones above. */
    TALL_FIRST_STOREY,

    /** The ground steps up on one side. */
    STEPPED_GROUND,

    /** No heavy columns. */
    NO_HEAVY_COLUMNS,

    /** Not enough money for the heaviest parts everywhere. */
    TIGHT_BUDGET,
    ;

    /** True when [level] is what this demand says it is. */
    fun holdsFor(level: GameLevel): Boolean =
        when (this) {
            WEIGHT_ONLY -> {
                level.shake == 0.0 && level.wind == 0.0
            }

            WINDY -> {
                level.wind > 0.0
            }

            SHAKING -> {
                level.shake > 0.0
            }

            LITTLE_SWAY -> {
                level.swayLimit != null
            }

            KEEP_OPEN -> {
                level.keepOpen.isNotEmpty()
            }

            HEAVY_ON_TOP -> {
                level.pointLoads.isNotEmpty()
            }

            TALL_FIRST_STOREY -> {
                val heights =
                    level.floors
                        .map { it.y }
                        .distinct()
                        .sorted()
                heights.size >= 2 && heights[0] > heights[1] - heights[0]
            }

            STEPPED_GROUND -> {
                level.foundations.any { it.y > 0 }
            }

            NO_HEAVY_COLUMNS -> {
                PartType.HEAVY_COLUMN !in level.allowed
            }

            // Heavy columns from every foundation to the top floor and heavy beams under every floor cost more than the budget.
            TIGHT_BUDGET -> {
                val top = level.floors.maxOfOrNull { it.y } ?: 0
                val columns = level.foundations.sumOf { (top - it.y).coerceAtLeast(0) }
                val beams = level.floors.sumOf { it.toX - it.fromX }
                level.budget < columns * PartType.HEAVY_COLUMN.costPerUnit + beams * PartType.HEAVY_BEAM.costPerUnit
            }
        }

    /** True when the building level [level] is what this demand says it is. */
    fun holdsFor(level: BuildingLevel): Boolean =
        when (this) {
            WEIGHT_ONLY -> level.shake == 0.0 && level.wind == 0.0
            WINDY -> level.wind > 0.0
            SHAKING -> level.shake > 0.0
            LITTLE_SWAY -> level.swayLimit != null
            KEEP_OPEN -> level.keepOpen.isNotEmpty()
            TALL_FIRST_STOREY -> level.grid.storeys.size >= 2 && level.grid.storeys[0] > level.grid.storeys[1]
            NO_HEAVY_COLUMNS -> PartType.HEAVY_COLUMN !in level.allowed
            HEAVY_ON_TOP -> level.loads.any { it.level == level.grid.levels && it.bays != null && it.dead > 0.0 }
            STEPPED_GROUND -> false
            TIGHT_BUDGET -> level.budget < heaviestFrameCostOf(level)
        }
}

/**
 * What the heaviest columns [level] allows on every foundation through every storey and its heaviest
 * beams on every bay of every line and level would cost: the frame bought without thinking.
 */
internal fun heaviestFrameCostOf(level: BuildingLevel): Int {
    val grid = level.grid
    val column = if (PartType.HEAVY_COLUMN in level.allowed) PartType.HEAVY_COLUMN else PartType.LIGHT_COLUMN
    val beam = if (PartType.HEAVY_BEAM in level.allowed) PartType.HEAVY_BEAM else PartType.LIGHT_BEAM
    val columns = level.foundations.size * grid.storeys.sum() * column.costPerUnit
    val beams = grid.lines.sumOf { grid.along(it).last() } * grid.levels * beam.costPerUnit
    return columns + beams
}

/** The ranks of the player at the firm, earned by stars across the levels. */
enum class Rank(
    /** The stars it takes, in all. */
    val stars: Int,
) {
    JUNIOR(0),
    ENGINEER(10),
    SENIOR(22),
    PARTNER(33),
    ;

    companion object {
        /** The rank that [stars] earn. */
        fun of(stars: Int): Rank = entries.last { stars >= it.stars }
    }
}

/** One commission: a client, what they want, the demand that makes the level, and what they say after a test. */
data class Commission(
    val levelId: String,
    val chapter: Chapter,
    val demands: Set<ClientDemand>,
    private val words: CommissionWords,
) {
    /** The words of this commission in [language], with [playerName] where the player is named. */
    fun text(
        language: Language,
        playerName: String?,
    ): CommissionText {
        fun say(pair: Pair<String, String>) = named(language.text(pair.first, pair.second), language, playerName)
        return CommissionText(
            client = say(words.client),
            clientNote = say(words.clientNote),
            request = say(words.request),
            demand = say(words.demand),
            afterWin = say(words.afterWin),
            afterCollapse = say(words.afterCollapse),
        )
    }
}

/** A commission's words in one language. Every one is a sentence or two, to be read in a few seconds. */
data class CommissionText(
    /** Who the client is: a name. */
    val client: String,
    /** One line about them. */
    val clientNote: String,
    /** What they want built, and why. */
    val request: String,
    /** The one thing they insist on: the level's lesson, from their side. */
    val demand: String,
    /** What they say when it stands. */
    val afterWin: String,
    /** What they say when it falls. */
    val afterCollapse: String,
)

/** The words of a commission, each as English and Spanish. */
class CommissionWords(
    val client: Pair<String, String>,
    val clientNote: Pair<String, String>,
    val request: Pair<String, String>,
    val demand: Pair<String, String>,
    val afterWin: Pair<String, String>,
    val afterCollapse: Pair<String, String>,
)

/** A chapter card and the first day at the firm, in one language. */
data class StoryCard(
    val title: String,
    val line: String,
)

/** The campaign: the first day, the chapters and a commission for every level. */
object GameStory {
    /** Where the player's name goes in the story's words. */
    const val NAME = "{name}"

    /** The first day at the firm, which is the tutorial. */
    fun firstDay(
        language: Language,
        playerName: String?,
    ): StoryCard =
        StoryCard(
            title = named(language.text("Your first day", "Tu primer día"), language, playerName),
            line =
                named(
                    language.text(
                        english =
                            "Welcome to ${firmName(
                                language,
                            )}, {name}! Before any client walks in, let's see you hold up " +
                                "one floor. Just the one.",
                        spanish =
                            "¡Te damos la bienvenida a ${firmName(
                                language,
                            )}, {name}! Antes de que llegue algún cliente, " +
                                "veamos cómo sostienes un piso. Solo uno.",
                    ),
                    language,
                    playerName,
                ),
        )

    /** The card that opens [chapter]. */
    fun chapterCard(
        chapter: Chapter,
        language: Language,
    ): StoryCard =
        when (chapter) {
            Chapter.FIRST_JOBS -> {
                StoryCard(
                    language.text("First jobs", "Primeros encargos"),
                    language.text(
                        "Small buildings, big opinions. Every client thinks theirs is the easy one.",
                        "Edificios pequeños, opiniones grandes. Cada cliente cree que el suyo es el fácil.",
                    ),
                )
            }

            Chapter.TALLER_BUILDINGS -> {
                StoryCard(
                    language.text("Taller buildings", "Edificios más altos"),
                    language.text(
                        "Word got around. Now the clients want more storeys, and now the ground shakes.",
                        "Se corrió la voz. Ahora los clientes quieren más pisos, y ahora el suelo tiembla.",
                    ),
                )
            }

            Chapter.WHOLE_BUILDINGS -> {
                StoryCard(
                    language.text("Whole buildings", "Edificios completos"),
                    language.text(
                        "Now the push comes along X, then along Y. Every line of the plan is a frame, and each " +
                            "direction needs frames of its own.",
                        "Ahora el empuje llega en X y luego en Y. Cada eje de la planta es un pórtico, y cada " +
                            "dirección necesita sus propios pórticos.",
                    ),
                )
            }

            Chapter.WALLS -> {
                StoryCard(
                    language.text("Walls", "Muros"),
                    language.text(
                        "The firm's new favourite tool: a good wall in the right place. Not just anywhere.",
                        "La nueva herramienta favorita del estudio: un buen muro en el lugar justo. No en cualquiera.",
                    ),
                )
            }
        }

    /** The commission of the level with [levelId], or null for a level without one (the training site, a free site). */
    fun commission(levelId: String): Commission? = commissions.firstOrNull { it.levelId == levelId }

    /** The rank of a player with [progress]. */
    fun rankOf(progress: GameProgress): Rank = Rank.of(progress.totalStars)

    /** [rank] as the title of the player, in [language]. */
    fun rankTitle(
        rank: Rank,
        language: Language,
    ): String =
        when (rank) {
            Rank.JUNIOR -> language.text("Junior engineer", "Junior del estudio")
            Rank.ENGINEER -> language.text("Engineer", "Equipo del estudio")
            Rank.SENIOR -> language.text("Senior engineer", "Sénior del estudio")
            Rank.PARTNER -> language.text("Partner of the firm", "Dirección del estudio")
        }

    /**
     * A commission for every level of the campaign, in its order (see [BuildingLevels]). The levels
     * that keep the id of an elevation level keep its client too.
     */
    val commissions: List<Commission> =
        listOf(
            Commission(
                "first-beam",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WEIGHT_ONLY),
                CommissionWords(
                    client = "Mrs. Petronila" to "Doña Petronila",
                    clientNote =
                        "Retired librarian. Owns too many books." to "Bibliotecaria jubilada. Tiene demasiados libros.",
                    request =
                        "A reading room over my garden, {name}. One storey, wall to wall with books." to
                            "Una sala de lectura sobre mi jardín, {name}. Un piso, lleno de libros de pared a pared.",
                    demand =
                        "The ground here never shakes. The books, though, are very heavy." to
                            "Aquí el suelo nunca tiembla. Los libros, en cambio, pesan muchísimo.",
                    afterWin =
                        "Not a single page has moved. I shall dedicate a shelf to you." to
                            "No se ha movido ni una página. Te dedicaré un estante.",
                    afterCollapse =
                        "My encyclopaedias are in the garden now. Shall we try again?" to
                            "Mis enciclopedias están ahora en el jardín. ¿Lo intentamos otra vez?",
                ),
            ),
            Commission(
                "two-storeys",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WEIGHT_ONLY),
                CommissionWords(
                    client = "The Quispe twins" to "Los mellizos Quispe",
                    clientNote =
                        "Two pianists who never practise at the same time." to
                            "Dos pianistas que nunca ensayan a la vez.",
                    request =
                        (
                            "Three storeys: one piano each, and one for our teacher. " +
                                "We have tried sharing; it did not go well."
                        ) to
                            "Tres pisos: un piano cada uno, y otro para nuestra profesora. Probamos compartir; no salió bien.",
                    demand =
                        "Everything upstairs rests on what is downstairs, pianos included." to
                            "Todo lo de arriba descansa en lo de abajo, pianos incluidos.",
                    afterWin =
                        "Three storeys, three pianos, no wobble. A trio in your honour, {name}." to
                            "Tres pisos, tres pianos, nada se mueve. Un trío en tu honor, {name}.",
                    afterCollapse =
                        "That was not the chord we were hoping for." to "Ese no era el acorde que esperábamos.",
                ),
            ),
            Commission(
                "two-rooms",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WEIGHT_ONLY),
                CommissionWords(
                    client = "Mrs. Ccori and her son" to "La señora Ccori y su hijo",
                    clientNote =
                        "She runs a café; he teaches salsa. They share everything except the music." to
                            "Ella tiene un café; él enseña salsa. Comparten todo menos la música.",
                    request =
                        "Two rooms side by side, {name}: my café and his dance studio, under one roof." to
                            "Dos salas lado a lado, {name}: mi café y su academia de baile, bajo un mismo techo.",
                    demand =
                        "The ground is calm here. But on Saturday nights both rooms are full at once." to
                            "Aquí el suelo está tranquilo. Pero los sábados por la noche las dos salas se llenan a la vez.",
                    afterWin =
                        "Saturday came, both rooms danced, and nothing moved. Coffee is on us, {name}." to
                            "Llegó el sábado, las dos salas bailaron y nada se movió. El café corre por nuestra cuenta, {name}.",
                    afterCollapse =
                        "Well, the middle gave way. That is where both crowds meet." to
                            "Bueno, cedió el medio. Justo donde se juntan las dos multitudes.",
                ),
            ),
            Commission(
                "long-rooms",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WEIGHT_ONLY),
                CommissionWords(
                    client = "The Mamani sisters" to "Las hermanas Mamani",
                    clientNote =
                        "A potter, a weaver and a printer. Each one is sure her trade is the heaviest." to
                            "Una ceramista, una tejedora y una impresora. Cada una jura que su oficio es el más pesado.",
                    request =
                        "Three workshops in a row, {name}, one each. Narrow and deep, like the old ones." to
                            "Tres talleres en fila, {name}, uno para cada una. Angostos y profundos, como los de antes.",
                    demand =
                        "The ground is calm here. Kilns, looms and presses are not light." to
                            "Aquí el suelo está tranquilo. Hornos, telares y prensas no son livianos.",
                    afterWin =
                        "Not one crack, and three gifts coming your way, {name}." to
                            "Ni una grieta, y tres regalos van en camino, {name}.",
                    afterCollapse =
                        "It gave way on the line between two of us. Of course it did." to
                            "Cedió en el eje entre dos de nosotras. Cómo no.",
                ),
            ),
            Commission(
                "big-room",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WEIGHT_ONLY),
                CommissionWords(
                    client = "Professor Ugarte" to "El profesor Ugarte",
                    clientNote =
                        "Runs the chess club. Thinks twelve moves ahead, and about the roof too." to
                            "Dirige el club de ajedrez. Piensa doce jugadas adelante, y también en el techo.",
                    request =
                        (
                            "A small office and one big room for the tournament, " +
                                "{name}. No column in the middle of my boards."
                        ) to
                            "Una oficina pequeña y un salón grande para el torneo, {name}. Ninguna columna en medio de mis tableros.",
                    demand =
                        "Only the weight here: sixty players, sixty boards, and the roof over them." to
                            "Aquí solo el peso: sesenta jugadores, sesenta tableros y el techo encima.",
                    afterWin =
                        "Sixty games, one room, not a piece out of place. Checkmate, {name}." to
                            "Sesenta partidas, un salón, ni una pieza fuera de lugar. Jaque mate, {name}.",
                    afterCollapse =
                        "The roof made the first move. A bad one." to
                            "El techo hizo la primera jugada. Una mala.",
                ),
            ),
            Commission(
                "first-shake",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WINDY),
                CommissionWords(
                    client = "Mr. Anselmo" to "Don Anselmo",
                    clientNote =
                        "Sells newspapers and opinions, both at full volume." to
                            "Vende periódicos y opiniones, las dos cosas a todo volumen.",
                    request =
                        "A little kiosk with a roof I can stand on and shout the headlines from." to
                            "Un quiosco pequeño con un techo donde pararme a gritar los titulares.",
                    demand =
                        "The wind up on this hill never stops. My kiosk must not go with it." to
                            "En esta loma el viento nunca para. Mi quiosco no debe irse con él.",
                    afterWin =
                        "It blew, I shouted, nothing flew. Front page news, {name}!" to
                            "Sopló, grité, nada salió volando. ¡Noticia de primera plana, {name}!",
                    afterCollapse =
                        "Extra, extra: kiosk lies down. Not the headline I wanted." to
                            "Última hora: el quiosco se acostó. No era el titular que quería.",
                ),
            ),
            Commission(
                "too-much-sway",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WINDY, ClientDemand.LITTLE_SWAY),
                CommissionWords(
                    client = "Madame Ticotac" to "Madame Ticotac",
                    clientNote = "Mends clocks. Hears every second go by." to "Repara relojes. Oye pasar cada segundo.",
                    request =
                        "A two-storey workshop, {name}. Upstairs the clocks, downstairs the customers." to
                            "Un taller de dos pisos, {name}. Arriba los relojes, abajo los clientes.",
                    demand =
                        "Standing is not enough. If the wind sways it, my pendulums lose their minds." to
                            "No basta con que aguante. Si el viento lo mece, mis péndulos pierden la cabeza.",
                    afterWin =
                        "Not one pendulum out of step. You have perfect timing, {name}." to
                            "Ni un péndulo fuera de compás. Tienes un sentido del tiempo perfecto, {name}.",
                    afterCollapse =
                        "It held, but every clock is now telling a different time." to
                            "Aguantó, pero ahora cada reloj marca una hora distinta.",
                ),
            ),
            Commission(
                "long-shed",
                Chapter.FIRST_JOBS,
                setOf(ClientDemand.WINDY),
                CommissionWords(
                    client = "Mrs. Eulalia" to "Doña Eulalia",
                    clientNote =
                        "Grows potatoes of every colour. Has names for most of them." to
                            "Cultiva papas de todos los colores. A casi todas les tiene nombre.",
                    request =
                        "A long shed for the harvest, {name}, its long side facing down the valley." to
                            "Un galpón largo para la cosecha, {name}, con el lado largo mirando al valle.",
                    demand =
                        "Every afternoon the wind comes up the valley and hits the long side." to
                            "Cada tarde el viento sube por el valle y golpea el lado largo.",
                    afterWin =
                        "The wind huffed all afternoon. My potatoes never noticed. Thank you, {name}." to
                            "El viento resopló toda la tarde. Mis papas ni se enteraron. Gracias, {name}.",
                    afterCollapse =
                        "Mashed potatoes. Not what I ordered." to
                            "Puré de papas. No es lo que pedí.",
                ),
            ),
            Commission(
                "soft-storey",
                Chapter.TALLER_BUILDINGS,
                setOf(ClientDemand.SHAKING, ClientDemand.KEEP_OPEN),
                CommissionWords(
                    client = "Mrs. Migas" to "Señora Migas",
                    clientNote =
                        "Bakes before dawn. Never stops smiling, never stops kneading." to
                            "Hornea antes del amanecer. Nunca deja de sonreír ni de amasar.",
                    request =
                        "Three storeys: my family upstairs, my bakery on the ground storey." to
                            "Tres pisos: mi familia arriba, mi panadería en el primero.",
                    demand =
                        "The shop front on the left of the ground storey stays open: people need to see the bread." to
                            "El frente de la tienda, a la izquierda del primer piso, queda abierto: la gente tiene que ver el pan.",
                    afterWin =
                        "The bread is out, the building is up. First loaf is yours, {name}." to
                            "El pan está listo y el edificio en pie. El primer pan es tuyo, {name}.",
                    afterCollapse =
                        "Everything upstairs ended up in the bakery. That is not a recipe." to
                            "Todo lo de arriba terminó en la panadería. Esa no es una receta.",
                ),
            ),
            Commission(
                "heavy-top",
                Chapter.TALLER_BUILDINGS,
                setOf(ClientDemand.SHAKING, ClientDemand.HEAVY_ON_TOP),
                CommissionWords(
                    client = "Mister Burbuja" to "Míster Burbuja",
                    clientNote =
                        "Takes very long showers and is not sorry." to
                            "Se da duchas larguísimas y no se arrepiente.",
                    request =
                        "Two storeys and a big water tank on the roof. A very big one." to
                            "Dos pisos y un tanque de agua en el techo. Uno muy grande.",
                    demand =
                        "The tank goes up top, full. I am not negotiating on water pressure." to
                            "El tanque va arriba, lleno. La presión del agua no se negocia.",
                    afterWin =
                        "Full tank, steady house, hot shower. You saved my mornings, {name}." to
                            "Tanque lleno, casa firme, ducha caliente. Me salvaste las mañanas, {name}.",
                    afterCollapse =
                        "I wanted a strong shower, not a waterfall through the living room." to
                            "Quería una ducha fuerte, no una cascada por la sala.",
                ),
            ),
            Commission(
                "tall-first-storey",
                Chapter.TALLER_BUILDINGS,
                setOf(ClientDemand.SHAKING, ClientDemand.TALL_FIRST_STOREY, ClientDemand.KEEP_OPEN),
                CommissionWords(
                    client = "Captain Llanta" to "Capitana Llanta",
                    clientNote =
                        "Drives the tallest bus in the valley. Proud of it." to
                            "Maneja el bus más alto del valle. Y presume de ello.",
                    request =
                        "A garage tall enough for my bus, and a flat above it for me." to
                            "Un garaje con altura para mi bus, y un departamento encima para mí.",
                    demand =
                        "The ground storey is tall, and the bus door on the left stays clear." to
                            "El primer piso es alto, y la puerta del bus, a la izquierda, queda libre.",
                    afterWin =
                        "Bus in, me up, nothing swaying. Hop on any time, {name}." to
                            "El bus adentro, yo arriba, nada se mece. Súbete cuando quieras, {name}.",
                    afterCollapse =
                        "The bus is fine. Everything on top of it, less so." to
                            "El bus está bien. Todo lo que tenía encima, no tanto.",
                ),
            ),
            Commission(
                "narrow-tower",
                Chapter.TALLER_BUILDINGS,
                setOf(ClientDemand.WINDY, ClientDemand.LITTLE_SWAY),
                CommissionWords(
                    client = "Miss Celeste" to "La señorita Celeste",
                    clientNote =
                        "Watches the stars every clear night. Sleeps through the mornings." to
                            "Mira las estrellas cada noche despejada. Duerme todas las mañanas.",
                    request =
                        "A thin tower for my telescope, {name}: four storeys, one small room each." to
                            "Una torre delgada para mi telescopio, {name}: cuatro pisos, un cuartito en cada uno.",
                    demand =
                        "Up there the wind blows from every side, and the telescope must not wobble." to
                            "Allá arriba el viento sopla por todos lados, y el telescopio no debe temblar.",
                    afterWin =
                        "The stars stood still all night, and so did the tower. Well done, {name}." to
                            "Las estrellas no se movieron en toda la noche, y la torre tampoco. Bien hecho, {name}.",
                    afterCollapse =
                        "I wanted to get closer to the stars, not to the ground." to
                            "Quería acercarme a las estrellas, no al suelo.",
                ),
            ),
            Commission(
                "first-wall",
                Chapter.WALLS,
                setOf(ClientDemand.SHAKING, ClientDemand.NO_HEAVY_COLUMNS),
                CommissionWords(
                    client = "Teacher Loto" to "Maestra Loto",
                    clientNote =
                        "Teaches yoga. Breathes very calmly about everything." to
                            "Enseña yoga. Respira con mucha calma ante todo.",
                    request =
                        "A two-storey studio where nothing gets in the way of a good stretch." to
                            "Un estudio de dos pisos donde nada estorbe un buen estiramiento.",
                    demand =
                        "No chunky columns, please. They block the light and the energy." to
                            "Nada de columnas gruesas, por favor. Tapan la luz y la energía.",
                    afterWin =
                        "Calm walls, calm floors, calm me. Namaste, {name}." to
                            "Muros en calma, pisos en calma, yo en calma. Namasté, {name}.",
                    afterCollapse =
                        "Let us breathe in, breathe out, and build it again." to
                            "Inhalemos, exhalemos, y volvamos a construirlo.",
                ),
            ),
            Commission(
                "walls-to-the-ground",
                Chapter.WALLS,
                setOf(ClientDemand.SHAKING, ClientDemand.KEEP_OPEN),
                CommissionWords(
                    client = "The Vitrina sisters" to "Las hermanas Vitrina",
                    clientNote =
                        "Run a shoe shop and a hat shop, side by side, in friendly war." to
                            "Tienen una zapatería y una sombrerería, lado a lado, en guerra amistosa.",
                    request =
                        "Two storeys: our two shops below, our flats above." to
                            "Dos pisos: nuestras dos tiendas abajo, nuestros departamentos arriba.",
                    demand =
                        "Both shop fronts stay open to the street. Only the corner bay can be closed." to
                            "Las dos vitrinas quedan abiertas a la calle. Solo el vano de la esquina puede cerrarse.",
                    afterWin =
                        "Shoes, hats and a building that stays put. A matching set, {name}." to
                            "Zapatos, sombreros y un edificio que no se mueve. Un conjunto perfecto, {name}.",
                    afterCollapse =
                        "We agree on something at last: that was a disaster." to
                            "Por fin estamos de acuerdo en algo: eso fue un desastre.",
                ),
            ),
            Commission(
                "walls-and-frame",
                Chapter.WALLS,
                setOf(ClientDemand.SHAKING, ClientDemand.KEEP_OPEN, ClientDemand.HEAVY_ON_TOP),
                CommissionWords(
                    client = "Master Telon" to "Maestro Telón",
                    clientNote =
                        "Runs a puppet theatre. Dramatic about everything." to
                            "Dirige un teatro de títeres. Dramático con todo.",
                    request =
                        "A theatre with a hall open from floor to roof, and a water tank for the rain scenes." to
                            "Un teatro con una sala abierta del suelo al techo, y un tanque para las escenas de lluvia.",
                    demand =
                        "The middle stays open on every floor. The audience must see everything." to
                            "El centro queda abierto en todos los pisos. El público debe verlo todo.",
                    afterWin =
                        "Bravo! The house stands, the curtain rises. Take a bow, {name}." to
                            "¡Bravo! La sala aguanta y sube el telón. Haz una reverencia, {name}.",
                    afterCollapse =
                        "A tragedy in one act. Not the kind I had in mind." to
                            "Una tragedia en un acto. No del tipo que yo tenía en mente.",
                ),
            ),
            Commission(
                "wind-from-two-sides",
                Chapter.WHOLE_BUILDINGS,
                setOf(ClientDemand.WINDY, ClientDemand.LITTLE_SWAY),
                CommissionWords(
                    client = "Mr. Faustino" to "Don Faustino",
                    clientNote =
                        "Watches birds. Has strong views on binoculars." to
                            "Observa aves. Tiene opiniones firmes sobre los binoculares.",
                    request =
                        "A lookout tower on the hill, {name}, three storeys, glass on every side." to
                            "Un mirador en el cerro, {name}, de tres pisos, con vidrio por todos lados.",
                    demand =
                        (
                            "The wind comes from the sea in the morning and from the valley at night. " +
                                "My binoculars must not shake."
                        ) to
                            "El viento viene del mar en la mañana y del valle en la noche. Mis binoculares no deben temblar.",
                    afterWin =
                        "Steady as a rock, from both sides. I saw a condor today, {name}." to
                            "Firme como una roca, de los dos lados. Hoy vi un cóndor, {name}.",
                    afterCollapse =
                        "It swayed like a reed. The birds were laughing at me." to
                            "Se mecía como un junco. Las aves se reían de mí.",
                ),
            ),
            Commission(
                "corner-shop",
                Chapter.WHOLE_BUILDINGS,
                setOf(ClientDemand.SHAKING, ClientDemand.KEEP_OPEN),
                CommissionWords(
                    client = "The Happy Screw hardware shop" to "Ferretería El Tornillo Feliz",
                    clientNote =
                        "A hardware shop that sells everything, run by three cousins." to
                            "Una ferretería que vende de todo, atendida por tres primos.",
                    request =
                        "The shop downstairs and our flat above, {name}, on the corner where everyone passes." to
                            "La tienda abajo y nuestra vivienda arriba, {name}, en la esquina por donde pasa todo el mundo.",
                    demand =
                        "The whole shop front is glass. No wall there, ever. And yes, the ground shakes here." to
                            "Todo el frente de la tienda es vidrio. Ahí nunca va un muro. Y sí, aquí tiembla.",
                    afterWin =
                        "Not a single screw fell off the shelves. The cousins agree, for once: thank you, {name}." to
                            "No se cayó ni un tornillo de los estantes. Los primos están de acuerdo, por una vez: gracias, {name}.",
                    afterCollapse =
                        "Everything is on the floor now, which is not how we sell it." to
                            "Ahora todo está en el suelo, y no es así como lo vendemos.",
                ),
            ),
            Commission(
                "row-houses",
                Chapter.WHOLE_BUILDINGS,
                setOf(ClientDemand.SHAKING, ClientDemand.KEEP_OPEN),
                CommissionWords(
                    client = "The Torres cousins" to "Los primos Torres",
                    clientNote =
                        "Four cousins, four shops, one family table every Sunday." to
                            "Cuatro primos, cuatro tiendas, una sola mesa familiar cada domingo.",
                    request =
                        "Four shops in a row with our flats above, {name}. Shop fronts all along the street." to
                            "Cuatro tiendas en fila con nuestras viviendas encima, {name}. Vitrinas a lo largo de la calle.",
                    demand =
                        "Every front stays open for the shops, and here the ground shakes both ways." to
                            "Cada frente queda abierto para las tiendas, y aquí el suelo tiembla en los dos sentidos.",
                    afterWin =
                        "It shook, the shops stayed open, the flats stayed up. Sunday lunch is on us, {name}." to
                            "Tembló, las tiendas siguieron abiertas y las viviendas en pie. El almuerzo del domingo lo invitamos, {name}.",
                    afterCollapse =
                        "Four shops, one pile. The family will talk about this for years." to
                            "Cuatro tiendas, un montón. La familia hablará de esto por años.",
                ),
            ),
            Commission(
                "four-storeys",
                Chapter.WHOLE_BUILDINGS,
                setOf(ClientDemand.SHAKING, ClientDemand.KEEP_OPEN, ClientDemand.TIGHT_BUDGET),
                CommissionWords(
                    client = "The Happy Savings co-op" to "Cooperativa Ahorro Feliz",
                    clientNote =
                        "Twelve neighbours, one bank account, many opinions." to
                            "Doce vecinos, una cuenta, muchas opiniones.",
                    request =
                        "Four storeys of flats for all of us, and a gate to the courtyard downstairs." to
                            "Cuatro pisos de departamentos para todos, y un portón al patio abajo.",
                    demand =
                        "We voted, and the money is what it is. Spend it where it counts." to
                            "Votamos, y el dinero es el que es. Gástalo donde importa.",
                    afterWin =
                        "Twelve votes in favour, none against. A first for us. Thank you, {name}." to
                            "Doce votos a favor, ninguno en contra. Es la primera vez. Gracias, {name}.",
                    afterCollapse =
                        "We are calling an emergency meeting. Bring a new plan." to
                            "Convocamos una asamblea de emergencia. Trae un plan nuevo.",
                ),
            ),
        )
}

/** [text] with the player's name where [GameStory.NAME] is, or a word for a colleague when there is none. */
private fun named(
    text: String,
    language: Language,
    playerName: String?,
): String =
    text.replace(
        GameStory.NAME,
        playerName?.takeIf { it.isNotBlank() } ?: language.text(english = "colleague", spanish = "colega"),
    )

/**
 * [raw] as a name the game can keep and show: one line, trimmed, at most [MAX_PLAYER_NAME] characters,
 * or null when nothing is left. It is kept on this device only and never sent anywhere.
 */
fun playerNameOf(raw: String?): String? =
    raw
        ?.filterNot { it.isISOControl() }
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.take(MAX_PLAYER_NAME)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

/** The longest name a player may give. */
const val MAX_PLAYER_NAME = 24
