package io.github.jerrycode777.structlens.features.plan

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.plan.freehand.FreehandPlan
import io.github.jerrycode777.structlens.features.plan.freehand.InkDrawing
import io.github.jerrycode777.structlens.features.plan.freehand.InkLabel
import io.github.jerrycode777.structlens.features.plan.freehand.InkPoint
import io.github.jerrycode777.structlens.features.plan.freehand.InkStroke
import io.github.jerrycode777.structlens.features.plan.freehand.PlanElement
import io.github.jerrycode777.structlens.features.plan.freehand.PlanReadOutcome
import io.github.jerrycode777.structlens.features.plan.freehand.PlanReadProblem
import io.github.jerrycode777.structlens.features.plan.freehand.PlanWhiteboard
import io.github.jerrycode777.structlens.features.plan.freehand.StrokeBuilder
import io.github.jerrycode777.structlens.features.plan.freehand.rectangle
import io.github.jerrycode777.structlens.features.plan.freehand.straightLine
import io.github.jerrycode777.structlens.features.plan.freehand.toPlanDrawing
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import java.io.File
import kotlin.math.sin
import kotlin.test.Test

/**
 * Draws the whiteboard to PNG files so that it can be looked at: a tablet upright and on its side,
 * both themes, empty and with a hand-drawn house. It runs only when STRUCTLENS_RENDER_DIR names a
 * folder and does nothing otherwise, so normal builds write no files.
 */
class PlanWhiteboardRenderTest {
    @Test
    fun drawTheWhiteboardUprightAndOnItsSideInBothThemes() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        for ((width, height) in listOf(800 to 1280, 1280 to 800)) {
            for (dark in listOf(false, true)) {
                val name = "board-${width}x$height-${if (dark) "dark" else "light"}"
                val house = handDrawnHouse(offsetX = (width - 520) / 2f, offsetY = (height - 420) / 2f)
                val stored = house.toPlanDrawing()
                val proposal = handDrawnHousePlan()
                val confirmed = checkNotNull(confirmedPlanOf(stored, proposal, PlanProposer.AI_INFERENCE))
                File(folder, "$name-empty.png").writeBytes(render(width, height, dark) { Board(InkDrawing()) })
                File(folder, "$name-house.png").writeBytes(render(width, height, dark) { Board(house) })
                File(folder, "$name-proposal.png").writeBytes(
                    render(
                        width,
                        height,
                        dark,
                    ) { Plan(stored, null, PlanReadOutcome.Proposed(proposal, PlanProposer.AI_INFERENCE)) },
                )
                write(folder, "$name-confirmed.png", width, height, dark) { Plan(stored, confirmed, null) }
                val interview =
                    checkNotNull(
                        PlanInterview()
                            .asking(
                                PlanQuestion("r1-q1", "How many columns does the house have?", PlanQuestionKind.COUNT),
                            )?.asking(
                                PlanQuestion(
                                    "r1-q2",
                                    "How long is this wall, from corner to corner?",
                                    PlanQuestionKind.LENGTH_METRES,
                                    wall = PlanSegment(proposal.walls[0].a, proposal.walls[0].b),
                                ),
                            )?.asking(
                                PlanQuestion(
                                    "r1-q3",
                                    "What covers the house?",
                                    PlanQuestionKind.CHOICE,
                                    listOf("Slab", "Sheets"),
                                ),
                            ),
                    )
                write(folder, "$name-question-count.png", width, height, dark) { Asking(stored, interview) }
                val second = checkNotNull(interview.answering("r1-q1", "4"))
                write(folder, "$name-question-length.png", width, height, dark) { Asking(stored, second) }
                val third = checkNotNull(second.answering("r1-q2", null))
                write(folder, "$name-question-choice.png", width, height, dark) { Asking(stored, third) }
                val asked = PlanReadOutcome.Proposed(proposal, PlanProposer.AI_INFERENCE)
                write(folder, "$name-review-wall.png", width, height, dark) {
                    Plan(stored, null, asked, PlanElement.Wall(SELECTED_WALL))
                }
                write(folder, "$name-review-opening.png", width, height, dark) {
                    Plan(stored, null, asked, PlanElement.Opening(0))
                }
                val assessment =
                    BuildingAssessment(id = "a", title = "Home", planDrawing = stored, confirmedPlan = confirmed)
                val result = StructuralRuleEngine().evaluate(assessment)
                write(folder, "$name-payoff.png", width, height, dark) {
                    PlanConfirmedPayoff(assessment, result, onContinue = {}, animated = false)
                }
            }
        }
    }

    @Composable
    private fun Board(drawing: InkDrawing) {
        PlanWhiteboard(drawing = drawing, onDrawingChange = {}, modifier = Modifier.fillMaxSize())
    }

    @Composable
    private fun Plan(
        drawing: PlanDrawing,
        confirmed: ConfirmedPlan?,
        proposed: PlanReadOutcome.Proposed?,
        selected: PlanElement? = null,
    ) {
        FreehandPlan(
            drawing = drawing,
            confirmed = confirmed,
            stale = false,
            onDrawingChange = {},
            interpret = suspend { PlanReadOutcome.Unreadable },
            onConfirm = { _, _, _, _ -> },
            modifier = Modifier.fillMaxSize(),
            sendsToProvider = true,
            animated = false,
            startWith = proposed,
            startSelected = selected,
        )
    }

    /** The board on a narrow phone, where a long notice has the least room beside the tools. */
    @Test
    fun drawTheBoardsNoticesOnANarrowPhone() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val stored = handDrawnHouse(offsetX = 20f, offsetY = 120f).toPlanDrawing()
        val refused =
            PlanReadOutcome.Failed(
                AgentFailure.REQUEST_REJECTED,
                PlanReadProblem.MODEL_CANNOT_USE_TOOLS,
                details = "details",
            )
        for (language in listOf(AppLanguage.ENGLISH, AppLanguage.SPANISH)) {
            val name = "phone-400x800-dark-${language.name.lowercase()}"
            write(folder, "$name-no-key.png", PHONE_WIDTH, PHONE_HEIGHT, dark = true, language = language) {
                Notice(stored, hasModel = false, notice = null)
            }
            write(folder, "$name-failed.png", PHONE_WIDTH, PHONE_HEIGHT, dark = true, language = language) {
                Notice(stored, hasModel = true, notice = refused)
            }
        }
    }

    /** The app's question about a size, and a proposal with beams, one of them along a wall and selected. */
    @Test
    fun drawTheSizeCardAndAPlanWithBeams() {
        val folder = System.getenv("STRUCTLENS_RENDER_DIR")?.takeIf { it.isNotBlank() }?.let(::File) ?: return
        folder.mkdirs()
        val stored = handDrawnHouse(offsetX = 20f, offsetY = 120f).toPlanDrawing()
        val plan = handDrawnHousePlan()
        val inside = plan.walls[6]
        val framed =
            plan.copy(
                beams =
                    listOf(
                        ProposedBeam(inside.a, inside.b),
                        ProposedBeam(PlanPoint(0.0, 0.2), PlanPoint(inside.a.x, 0.2)),
                    ),
            )
        val proposed = PlanReadOutcome.Proposed(framed, PlanProposer.AI_INFERENCE)
        for (language in listOf(AppLanguage.ENGLISH, AppLanguage.SPANISH)) {
            val name = "phone-400x800-dark-${language.name.lowercase()}"
            write(folder, "$name-size-card.png", PHONE_WIDTH, PHONE_HEIGHT, dark = true, language = language) {
                FreehandPlan(
                    drawing = stored,
                    confirmed = null,
                    stale = false,
                    onDrawingChange = {},
                    interpret = suspend { proposed },
                    onConfirm = { _, _, _, _ -> },
                    modifier = Modifier.fillMaxSize(),
                    animated = false,
                    startWith = proposed,
                    startSizing = true,
                )
            }
            write(folder, "$name-beams.png", PHONE_WIDTH, PHONE_HEIGHT, dark = true, language = language) {
                Plan(stored, confirmed = null, proposed = proposed, selected = PlanElement.Beam(0))
            }
        }
        write(folder, "tablet-1280x800-light-beams.png", 1280, 800, dark = false) {
            Plan(stored, confirmed = null, proposed = proposed, selected = PlanElement.Beam(1))
        }
    }

    @Composable
    private fun Notice(
        drawing: PlanDrawing,
        hasModel: Boolean,
        notice: PlanReadOutcome?,
    ) {
        FreehandPlan(
            drawing = drawing,
            confirmed = null,
            stale = false,
            onDrawingChange = {},
            interpret = if (hasModel) suspend { PlanReadOutcome.Unreadable } else null,
            onConfirm = { _, _, _, _ -> },
            modifier = Modifier.fillMaxSize(),
            sendsToProvider = hasModel,
            animated = false,
            onOpenSettings = {},
            startNotice = notice,
        )
    }

    @Composable
    private fun Asking(
        drawing: PlanDrawing,
        interview: PlanInterview,
    ) {
        FreehandPlan(
            drawing = drawing,
            confirmed = null,
            stale = false,
            onDrawingChange = {},
            interpret = suspend { PlanReadOutcome.Unreadable },
            onConfirm = { _, _, _, _ -> },
            animated = false,
            interview = interview,
            startAsking = true,
        )
    }

    private fun write(
        folder: File,
        name: String,
        width: Int,
        height: Int,
        dark: Boolean,
        language: AppLanguage = AppLanguage.ENGLISH,
        content: @Composable () -> Unit,
    ) {
        File(folder, name).writeBytes(render(width, height, dark, language, content))
    }

    private fun render(
        width: Int,
        height: Int,
        dark: Boolean,
        language: AppLanguage = AppLanguage.ENGLISH,
        content: @Composable () -> Unit,
    ): ByteArray {
        val scene =
            ImageComposeScene(width * SCALE, height * SCALE, Density(SCALE.toFloat())) {
                LocalizedContent(language) {
                    StructLensTheme(darkTheme = dark) {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxSize(),
                            content = content,
                        )
                    }
                }
            }
        try {
            var image = scene.render(0)
            repeat(FRAMES) { frame -> image = scene.render((frame + 1) * FRAME_NANOS) }
            return checkNotNull(image.encodeToData()).bytes
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val SCALE = 2
        const val PHONE_WIDTH = 400
        const val PHONE_HEIGHT = 800

        /** An inside wall of the hand-drawn house's plan. */
        const val SELECTED_WALL = 6
        const val FRAMES = 4
        const val FRAME_NANOS = 100_000_000L
    }
}

/**
 * An L-shaped house as a hand would draw it: the outline in one go with a trembling pen, two inner
 * walls, a room drawn with the rectangle tool, a straight wall, two words and the street marker.
 * Every pen stroke goes through the same smoothing as a real one.
 */
internal fun handDrawnHouse(
    offsetX: Float = 0f,
    offsetY: Float = 0f,
): InkDrawing {
    fun p(
        x: Number,
        y: Number,
    ) = InkPoint(x.toFloat() + offsetX, y.toFloat() + offsetY)

    fun pen(
        vararg corners: InkPoint,
        tremble: Float = 2.2f,
    ): InkStroke {
        var time = 0L
        val builder = StrokeBuilder(corners.first(), time)
        corners.toList().zipWithNext().forEachIndexed { side, (from, to) ->
            val length = from.distanceTo(to)
            val steps = (length / 6f).toInt().coerceAtLeast(2)
            val nx = -(to.y - from.y) / length
            val ny = (to.x - from.x) / length
            for (step in 1..steps) {
                val along = step / steps.toFloat()
                val wobble = sin((side * 31 + step) * 0.9f) * tremble
                time += 12
                val x = from.x + (to.x - from.x) * along + nx * wobble
                val y = from.y + (to.y - from.y) * along + ny * wobble
                builder.add(InkPoint(x, y), time)
            }
        }
        return builder.finish()
    }
    return InkDrawing(
        strokes =
            listOf(
                // The outline, not quite closed, as a hand leaves it.
                pen(p(0, 0), p(520, 4), p(516, 210), p(300, 214), p(304, 420), p(4, 416), p(2, 8)),
                pen(p(300, 6), p(296, 212)),
                pen(p(6, 214), p(298, 210)),
                rectangle(p(360, 40), p(480, 150)),
                straightLine(p(150, 214), p(150, 416)),
            ),
        labels = listOf(InkLabel("kitchen", p(420, 95)), InkLabel("living room", p(150, 110))),
        front = p(150, 470),
    )
}

/** What the hand-drawn house shows, as a model or the tidy would propose it: the L, its walls, a door and a column. */
internal fun handDrawnHousePlan(): PlanProposal {
    fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)
    // The house is 520 wide and 420 deep, so the box is 520 on a side and the depth runs to 0.81.
    val depth = 420.0 / 520.0
    val half = 210.0 / 520.0
    val inner = 300.0 / 520.0
    val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, half), p(inner, half), p(inner, depth), p(0.0, depth))
    return PlanProposal(
        outline = outline,
        walls =
            (outline + outline.first()).zipWithNext { a, b -> ProposedWall(a, b, WallKind.EXTERIOR) } +
                listOf(
                    ProposedWall(p(inner, 0.0), p(inner, half), WallKind.INTERIOR),
                    ProposedWall(p(0.0, half), p(inner, half), WallKind.INTERIOR),
                    ProposedWall(p(150.0 / 520.0, half), p(150.0 / 520.0, depth), WallKind.INTERIOR),
                ),
        openings =
            listOf(
                ProposedOpening(4, 0.35, 0.6, OpeningKind.DOOR),
                ProposedOpening(0, 0.15, 0.3, OpeningKind.WINDOW),
            ),
        columns = listOf(p(inner, half)),
        stairs = listOf(p(inner / 2, half / 2)),
    )
}
