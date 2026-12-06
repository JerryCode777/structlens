package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/** What the player does in a step of the tutorial. */
@Serializable
enum class TutorialAction {
    /** Builds [TutorialStep.part]. */
    BUILD,

    /** Presses Test, and the run ends with [TutorialStep.outcome]. */
    TEST,
}

/**
 * One step of the tutorial on [GameLevels.training]: what the player is asked to do and what that
 * shows. A screen moves on when the step is done: for [TutorialAction.BUILD] when a part is built
 * that [matches] [part]; for [TutorialAction.TEST] when a test ends with [outcome].
 */
@Serializable
data class TutorialStep(
    val id: String,
    val action: TutorialAction,
    /** The part to build: its type and where its ends go. Its id is the one a screen may give it. */
    val part: GamePart? = null,
    /** How the test of this step ends. */
    val outcome: RunOutcome? = null,
) {
    /** True when [built] is the part this step asks for: the same type between the same two points, either way round. */
    fun matches(built: GamePart): Boolean {
        val wanted = part ?: return false
        return built.type == wanted.type && setOf(built.a, built.b) == setOf(wanted.a, wanted.b)
    }
}

/** What a step says: what to do, and what it shows once done. */
data class TutorialText(
    val ask: String,
    val shows: String,
)

/**
 * The tutorial: a first structure built and tested on [GameLevels.training], seen to fail, and fixed
 * with one more part. Every step is data, so a screen walks it and a test proves it.
 */
object Tutorial {
    val level: GameLevel get() = GameLevels.training

    private fun part(
        id: String,
        ax: Int,
        ay: Int,
        bx: Int,
        by: Int,
        type: PartType,
    ) = GamePart(id, GridPoint(ax, ay), GridPoint(bx, by), type)

    val steps: List<TutorialStep> =
        listOf(
            TutorialStep("left-column", TutorialAction.BUILD, part("left", 0, 0, 0, 2, PartType.LIGHT_COLUMN)),
            TutorialStep("right-column", TutorialAction.BUILD, part("right", 2, 0, 2, 2, PartType.LIGHT_COLUMN)),
            TutorialStep("beam", TutorialAction.BUILD, part("beam", 0, 2, 2, 2, PartType.LIGHT_BEAM)),
            TutorialStep("first-test", TutorialAction.TEST, outcome = RunOutcome.COLLAPSES),
            TutorialStep("middle-column", TutorialAction.BUILD, part("middle", 1, 0, 1, 2, PartType.LIGHT_COLUMN)),
            TutorialStep("second-test", TutorialAction.TEST, outcome = RunOutcome.STANDS),
        )

    /** The parts every step up to and including the one at [index] has built, in order. */
    fun buildAfter(index: Int): GameBuild = GameBuild(steps.take(index + 1).mapNotNull { it.part })

    /** The words of [step] in [language]. */
    fun text(
        step: TutorialStep,
        language: Language,
    ): TutorialText =
        when (step.id) {
            "left-column" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Drag a column from the ground at the left up to the floor.",
                            spanish = "Arrastra una columna desde el suelo, a la izquierda, hasta el piso.",
                        ),
                    shows =
                        language.text(
                            english = "Columns stand on the foundations and carry the weight down to the ground.",
                            spanish = "Las columnas se apoyan en las cimentaciones y llevan el peso hasta el suelo.",
                        ),
                )
            }

            "right-column" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Now one at the right.",
                            spanish = "Ahora una a la derecha.",
                        ),
                    shows =
                        language.text(
                            english = "Two columns, one at each end of the floor.",
                            spanish = "Dos columnas, una en cada extremo del piso.",
                        ),
                )
            }

            "beam" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Drag a beam along the floor, from one column to the other.",
                            spanish = "Arrastra una viga a lo largo del piso, de una columna a la otra.",
                        ),
                    shows =
                        language.text(
                            english = "A floor needs a beam under it: the beam carries the floor to the columns.",
                            spanish = "Un piso necesita una viga debajo: la viga lleva el piso a las columnas.",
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
                            english = "The floor is heavy and the beam is long for it: it broke, and the floor fell.",
                            spanish = "El piso es pesado y la viga es larga para él: se rompió y el piso cayó.",
                        ),
                )
            }

            "middle-column" -> {
                TutorialText(
                    ask =
                        language.text(
                            english = "Add a column under the middle of the beam.",
                            spanish = "Agrega una columna bajo el centro de la viga.",
                        ),
                    shows =
                        language.text(
                            english = "Now the beam has half the span, and far less to carry between supports.",
                            spanish = "Ahora la viga tiene la mitad de la luz, y mucho menos que cargar entre apoyos.",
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
