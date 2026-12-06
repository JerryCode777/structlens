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
) {
    /** True when [built] is one of the parts this step asks for: the same kind and type in the same place. */
    fun matches(built: BuildingPart): Boolean = parts.any { it.samePartAs(built) }

    /** True when [build] has every part this step asks for. Always false for a test step. */
    fun isDoneBy(build: BuildingBuild): Boolean =
        action == TutorialAction.BUILD && parts.all { wanted -> build.parts.any { wanted.samePartAs(it) } }
}

/**
 * The tutorial on the building model: columns at the four corners, the front and back beams drawn in
 * the plan, the side beams put on in their frames (the two ways a beam is built), a slab on the bay,
 * a test that falls, heavier beams where it broke, and a test that stands. Every step is data, so a
 * screen walks it and a test proves it.
 */
object BuildingTutorial {
    val level: BuildingLevel get() = BuildingLevels.training

    private val front = FrameLine(Axis.X, 0)
    private val back = FrameLine(Axis.X, 1)
    private val left = FrameLine(Axis.Y, 0)
    private val right = FrameLine(Axis.Y, 1)

    private fun column(node: PlanNode) =
        BuildingPart.Column("column-${nodeLabel(node)}", node, storey = 0, type = PartType.LIGHT_COLUMN)

    private fun beam(
        line: FrameLine,
        type: PartType,
    ) = BuildingPart.Beam("beam-${lineLabel(line)}", line, bay = 0, level = 1, type = type)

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
            BuildingTutorialStep("first-test", TutorialAction.TEST, outcome = RunOutcome.COLLAPSES),
            BuildingTutorialStep(
                "heavier-beams",
                TutorialAction.BUILD,
                BuildingView.ELEVATION,
                parts = listOf(front, back).map { beam(it, PartType.HEAVY_BEAM) },
            ),
            BuildingTutorialStep("second-test", TutorialAction.TEST, outcome = RunOutcome.STANDS),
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
    ): TutorialText =
        when (step.id) {
            "columns" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "In the plan, put a column on each of the four corners.",
                            spanish = "En la planta, pon una columna en cada una de las cuatro esquinas.",
                        ),
                    shows =
                        language.text(
                            english =
                                "Columns stand where two lines of the grid cross, and carry the weight down to the ground.",
                            spanish =
                                "Las columnas van donde se cruzan dos ejes, y llevan el peso hasta el suelo.",
                        ),
                )
            }

            "plan-beams" -> {
                TutorialText(
                    ask =
                        language.text(
                            english =
                                "In the plan, drag from one column to the next: a beam appears along that side. " +
                                    "Do the front and the back.",
                            spanish =
                                "En la planta, arrastra de una columna a la siguiente: aparece una viga a lo largo " +
                                    "de ese lado. Haz la del frente y la del fondo.",
                        ),
                    shows =
                        language.text(
                            english = "The plan shows where the beams go: along the lines, from column to column.",
                            spanish = "La planta muestra dónde van las vigas: sobre los ejes, de columna a columna.",
                        ),
                )
            }

            "frame-beams" -> {
                TutorialText(
                    ask =
                        language.text(
                            english =
                                "Another way: open the left and right sides as frames and put the beam on top, " +
                                    "from column to column.",
                            spanish =
                                "Otra forma: abre los lados izquierdo y derecho como pórticos y pon la viga arriba, " +
                                    "de columna a columna.",
                        ),
                    shows =
                        language.text(
                            english =
                                "Every line of the plan is a frame: it shows how high the beam sits and the " +
                                    "columns that hold it.",
                            spanish =
                                "Cada eje de la planta es un pórtico: muestra a qué altura va la viga y las " +
                                    "columnas que la sostienen.",
                        ),
                )
            }

            "slab" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Back in the plan, lay a slab on the bay.",
                            spanish = "De vuelta en la planta, pon una losa en el vano.",
                        ),
                    shows =
                        language.text(
                            english =
                                "The room is twice as wide as it is deep, so the slab rests on the long beams, " +
                                    "front and back.",
                            spanish =
                                "El ambiente es el doble de ancho que de fondo, así que la losa se apoya en las " +
                                    "vigas largas, la del frente y la del fondo.",
                        ),
                )
            }

            "first-test" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Press Test it and watch.",
                            spanish = "Pulsa Probar y mira.",
                        ),
                    shows =
                        language.text(
                            english = "The long beams carry the whole slab, and they broke.",
                            spanish = "Las vigas largas cargan toda la losa, y se rompieron.",
                        ),
                )
            }

            "heavier-beams" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Make the front and back beams heavy.",
                            spanish = "Cambia las vigas del frente y del fondo por vigas gruesas.",
                        ),
                    shows =
                        language.text(
                            english = "Strength goes where the weight goes: the side beams carry almost nothing.",
                            spanish = "La resistencia va donde va el peso: las vigas de los lados casi no cargan.",
                        ),
                )
            }

            else -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Test it again.",
                            spanish = "Pruébalo otra vez.",
                        ),
                    shows =
                        language.text(
                            english = "It stands. That is the game: build, test, see what broke, change one thing.",
                            spanish =
                                "Aguanta. Así es el juego: construye, prueba, mira qué se rompió, cambia una cosa.",
                        ),
                )
            }
        }
}

/** True when this part and [other] are the same kind of part of the same type in the same place, whatever their ids. */
fun BuildingPart.samePartAs(other: BuildingPart): Boolean = withoutId() == other.withoutId()

/** True when this part and [other] are the same kind of part in the same place, whatever their types and ids. */
internal fun BuildingPart.samePlaceAs(other: BuildingPart): Boolean = placeOf(this) == placeOf(other)

private fun BuildingPart.withoutId(): BuildingPart =
    when (this) {
        is BuildingPart.Column -> copy(id = "")
        is BuildingPart.Beam -> copy(id = "")
        is BuildingPart.Wall -> copy(id = "")
        is BuildingPart.Brace -> copy(id = "")
        is BuildingPart.Slab -> copy(id = "")
    }

private fun placeOf(part: BuildingPart): Any =
    when (part) {
        is BuildingPart.Column -> Triple("column", part.at, part.storey)
        is BuildingPart.Beam -> Triple("beam", part.line, part.bay to part.level)
        is BuildingPart.Wall -> Triple("wall", part.line, part.bay to part.storey)
        is BuildingPart.Brace -> Triple("brace", part.line, Triple(part.bay, part.storey, part.rising))
        is BuildingPart.Slab -> Triple("slab", part.bay, part.level)
    }
