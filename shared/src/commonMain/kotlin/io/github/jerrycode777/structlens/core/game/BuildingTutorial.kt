package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/** What the player does in a step of the tutorial. */
@Serializable
enum class TutorialAction {
    /** Builds the parts of [BuildingTutorialStep.parts]. */
    BUILD,

    /** Presses Test, and the run ends with [BuildingTutorialStep.outcome]. */
    TEST,
}

/** What a step says: what to do, and what it shows once done. */
data class TutorialText(
    val ask: String,
    val shows: String,
)

/**
 * One step of the tutorial on [BuildingLevels.training]: what the player is asked to do, in which
 * [view], and what that shows. A screen moves on when the step [isDoneBy] the build: for
 * [TutorialAction.BUILD] once every one of [parts] is there, whatever ids the screen gave them; for
 * [TutorialAction.TEST] once a test ends with [outcome].
 */
@Serializable
data class BuildingTutorialStep(
    val id: String,
    val action: TutorialAction,
    /** Where the step is done; a screen may show it there. */
    val view: BuildingView? = null,
    /** The parts to build: their kind, place and type. Their ids are the ones a screen may give them. */
    val parts: List<BuildingPart> = emptyList(),
    /** How the test of this step ends. */
    val outcome: RunOutcome? = null,
    /** For a test that does not stand: the phase of the test in which the first part breaks. */
    val breaksIn: RunPhase? = null,
) {
    /** True when [built] is one of the parts this step asks for: the same kind and type in the same place. */
    fun matches(built: BuildingPart): Boolean = parts.any { it.samePartAs(built) }

    /** True when [build] has every part this step asks for. Always false for a test step. */
    fun isDoneBy(build: BuildingBuild): Boolean =
        action == TutorialAction.BUILD && parts.all { wanted -> build.parts.any { wanted.samePartAs(it) } }
}

/**
 * The tutorial on the building model: one room on four heavy columns, tested under its weight, the
 * people, the wind and an earthquake, in that order. Columns at the four corners; the front and back
 * beams drawn in the plan and the side beams put on in their frames (the two ways a beam is built); a
 * slab; a test that falls when the people come in, and heavier beams where it broke; a test the wind
 * breaks, and a brace in each frame along the wind; a test the earthquake breaks, shaking the other
 * way, and a wall in each frame along that; and a last test that stands. Every step is data, so a
 * screen walks it and a test proves how each test ends (see `BuildingTutorialTest`).
 */
object BuildingTutorial {
    val level: BuildingLevel get() = BuildingLevels.training

    private val front = FrameLine(Axis.X, 0)
    private val back = FrameLine(Axis.X, 1)
    private val left = FrameLine(Axis.Y, 0)
    private val right = FrameLine(Axis.Y, 1)

    private fun column(node: PlanNode) =
        BuildingPart.Column("column-${nodeLabel(node)}", node, storey = 0, type = PartType.HEAVY_COLUMN)

    private fun beam(
        line: FrameLine,
        type: PartType,
    ) = BuildingPart.Beam("beam-${lineLabel(line)}", line, bay = 0, level = 1, type = type)

    private fun brace(line: FrameLine) = BuildingPart.Brace("brace-${lineLabel(line)}", line, bay = 0, storey = 0)

    private fun wall(line: FrameLine) = BuildingPart.Wall("wall-${lineLabel(line)}", line, bay = 0, storey = 0)

    val steps: List<BuildingTutorialStep> =
        listOf(
            BuildingTutorialStep(
                "columns",
                TutorialAction.BUILD,
                BuildingView.PLAN,
                parts = listOf(PlanNode(0, 0), PlanNode(1, 0), PlanNode(0, 1), PlanNode(1, 1)).map(::column),
            ),
            BuildingTutorialStep(
                "plan-beams",
                TutorialAction.BUILD,
                BuildingView.PLAN,
                parts = listOf(front, back).map { beam(it, PartType.LIGHT_BEAM) },
            ),
            BuildingTutorialStep(
                "frame-beams",
                TutorialAction.BUILD,
                BuildingView.ELEVATION,
                parts = listOf(left, right).map { beam(it, PartType.LIGHT_BEAM) },
            ),
            BuildingTutorialStep(
                "slab",
                TutorialAction.BUILD,
                BuildingView.PLAN,
                parts = listOf(BuildingPart.Slab("slab", PlanBay(0, 0), level = 1, type = SlabType.THIN_SLAB)),
            ),
            BuildingTutorialStep(
                "first-test",
                TutorialAction.TEST,
                outcome = RunOutcome.COLLAPSES,
                breaksIn = RunPhase.LIVE,
            ),
            BuildingTutorialStep(
                "heavier-beams",
                TutorialAction.BUILD,
                BuildingView.ELEVATION,
                parts = listOf(front, back).map { beam(it, PartType.HEAVY_BEAM) },
            ),
            BuildingTutorialStep(
                "wind-test",
                TutorialAction.TEST,
                outcome = RunOutcome.COLLAPSES,
                breaksIn = RunPhase.WIND,
            ),
            BuildingTutorialStep(
                "braces",
                TutorialAction.BUILD,
                BuildingView.ELEVATION,
                parts = listOf(left, right).map(::brace),
            ),
            BuildingTutorialStep(
                "quake-test",
                TutorialAction.TEST,
                outcome = RunOutcome.COLLAPSES,
                breaksIn = RunPhase.QUAKE,
            ),
            BuildingTutorialStep(
                "walls",
                TutorialAction.BUILD,
                BuildingView.ELEVATION,
                parts = listOf(front, back).map(::wall),
            ),
            BuildingTutorialStep("last-test", TutorialAction.TEST, outcome = RunOutcome.STANDS),
        )

    /**
     * The build once every step up to and including the one at [index] is done, as a screen following
     * it would have it: a part asked for in a later step takes the place of the one there before.
     */
    fun buildAfter(index: Int): BuildingBuild =
        BuildingBuild(
            steps.take(index + 1).flatMap { it.parts }.fold(emptyList()) { parts, part ->
                parts.filterNot { it.samePlaceAs(part) } + part
            },
        )

    /** The words of [step] in [language]. */
    fun text(
        step: BuildingTutorialStep,
        language: Language,
    ): TutorialText {
        val (ask, shows) = WORDS.getValue(step.id)
        return TutorialText(
            ask = language.text(english = ask.first, spanish = ask.second),
            shows = language.text(english = shows.first, spanish = shows.second),
        )
    }

    /** For each step: what it asks and what it shows, each as English and Spanish. */
    private val WORDS: Map<String, Pair<Pair<String, String>, Pair<String, String>>> =
        mapOf(
            "columns" to
                Pair(
                    "In the plan, put a heavy column on each of the four corners." to
                        "En la planta, pon una columna gruesa en cada una de las cuatro esquinas.",
                    "Columns stand where two lines of the grid cross, and carry the weight down to the ground." to
                        "Las columnas van donde se cruzan dos ejes, y llevan el peso hasta el suelo.",
                ),
            "plan-beams" to
                Pair(
                    "In the plan, drag from one column to the next: a beam appears along that side. " +
                        "Do the front and the back." to
                        "En la planta, arrastra de una columna a la siguiente: aparece una viga a lo largo " +
                        "de ese lado. Haz la del frente y la del fondo.",
                    "The plan shows where the beams go: along the lines, from column to column." to
                        "La planta muestra dónde van las vigas: sobre los ejes, de columna a columna.",
                ),
            "frame-beams" to
                Pair(
                    "Another way: open the left and right sides as frames and put the beam on top, " +
                        "from column to column." to
                        "Otra forma: abre los lados izquierdo y derecho como pórticos y pon la viga arriba, " +
                        "de columna a columna.",
                    "Every line of the plan is a frame: it shows how high the beam sits and the " +
                        "columns that hold it." to
                        "Cada eje de la planta es un pórtico: muestra a qué altura va la viga y las " +
                        "columnas que la sostienen.",
                ),
            "slab" to
                Pair(
                    "Back in the plan, lay a slab on the bay." to
                        "De vuelta en la planta, pon una losa en el vano.",
                    "The room is twice as wide as it is deep, so the slab rests on the long beams, " +
                        "front and back." to
                        "El ambiente es el doble de ancho que de fondo, así que la losa se apoya en las " +
                        "vigas largas, la del frente y la del fondo.",
                ),
            "first-test" to
                Pair(
                    "Press Test it and watch: first the weight, then the people, the wind and an earthquake." to
                        "Pulsa Probar y mira: primero el peso, luego la gente, el viento y un sismo.",
                    "The long beams carry the whole slab, and when the people came in, they broke." to
                        "Las vigas largas cargan toda la losa, y cuando entró la gente se rompieron.",
                ),
            "heavier-beams" to
                Pair(
                    "Make the front and back beams heavy." to
                        "Cambia las vigas del frente y del fondo por vigas gruesas.",
                    "Strength goes where the weight goes: the side beams carry almost nothing." to
                        "La resistencia va donde va el peso: las vigas de los lados casi no cargan.",
                ),
            "wind-test" to
                Pair(
                    "Test it again, and watch the wind." to
                        "Pruébalo otra vez y mira el viento.",
                    "The floor held. But the wind pushed on the long side, the frames along it leaned, " +
                        "and a side beam broke." to
                        "El piso aguantó. Pero el viento empujó el lado largo, los pórticos en esa dirección " +
                        "se inclinaron y se rompió una viga de un lado.",
                ),
            "braces" to
                Pair(
                    "Open the left and right frames and put a brace in each, from corner to corner." to
                        "Abre los pórticos izquierdo y derecho y pon una diagonal en cada uno, de esquina a esquina.",
                    "A brace keeps a frame from leaning. The wind pushes along the sides, so the braces go " +
                        "in the frames along it." to
                        "Una diagonal evita que el pórtico se incline. El viento empuja a lo largo de los " +
                        "lados, así que las diagonales van en los pórticos en esa dirección.",
                ),
            "quake-test" to
                Pair(
                    "Test it again, and watch the earthquake." to
                        "Pruébalo otra vez y mira el sismo.",
                    "The wind is held now. But the earthquake shook it the other way, side to side: the " +
                        "braces stand across that and do not help, the front and back frames leaned, and " +
                        "a beam broke." to
                        "El viento ya no lo mueve. Pero el sismo lo sacudió en la otra dirección, de lado a " +
                        "lado: las diagonales quedan de través y no ayudan, los pórticos del frente y del " +
                        "fondo se inclinaron y se rompió una viga.",
                ),
            "walls" to
                Pair(
                    "Open the front and back frames and put a wall in each." to
                        "Abre los pórticos del frente y del fondo y pon un muro en cada uno.",
                    "Each direction needs its own: braces for the wind along the sides, walls for the " +
                        "shaking along the front." to
                        "Cada dirección necesita lo suyo: diagonales para el viento a lo largo de los lados, " +
                        "muros para el sismo a lo largo del frente.",
                ),
            "last-test" to
                Pair(
                    "Test it one last time." to
                        "Pruébalo una última vez.",
                    "It stands: the weight, the people, the wind and the earthquake. That is the game: " +
                        "build, test, see what broke, change one thing." to
                        "Aguanta: el peso, la gente, el viento y el sismo. Así es el juego: construye, " +
                        "prueba, mira qué se rompió, cambia una cosa.",
                ),
        )
}

/**
 * True when this part and [other] are the same kind of part of the same type in the same place, whatever
 * their ids. A brace counts whichever diagonal of its bay it takes: a bay holds one brace.
 */
fun BuildingPart.samePartAs(other: BuildingPart): Boolean = withoutId() == other.withoutId()

/** True when this part and [other] are the same kind of part in the same place, whatever their types, slants and ids. */
internal fun BuildingPart.samePlaceAs(other: BuildingPart): Boolean = placeOf(this) == placeOf(other)

private fun BuildingPart.withoutId(): BuildingPart =
    when (this) {
        is BuildingPart.Column -> copy(id = "")
        is BuildingPart.Beam -> copy(id = "")
        is BuildingPart.Wall -> copy(id = "")
        is BuildingPart.Brace -> copy(id = "", rising = true)
        is BuildingPart.Slab -> copy(id = "")
    }

private fun placeOf(part: BuildingPart): Any =
    when (part) {
        is BuildingPart.Column -> Triple("column", part.at, part.storey)
        is BuildingPart.Beam -> Triple("beam", part.line, part.bay to part.level)
        is BuildingPart.Wall -> Triple("wall", part.line, part.bay to part.storey)
        is BuildingPart.Brace -> Triple("brace", part.line, part.bay to part.storey)
        is BuildingPart.Slab -> Triple("slab", part.bay, part.level)
    }
