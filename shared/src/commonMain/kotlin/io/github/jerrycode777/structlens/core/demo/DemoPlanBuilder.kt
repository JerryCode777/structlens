package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.PlanSymbol
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.domain.text

/** An opening of a [DemoHome]: the wall it is in, where along it as fractions of its length, and what it is. */
internal class DemoOpening(
    val wall: Int,
    val from: Double,
    val to: Double,
    val kind: OpeningKind,
)

/**
 * The floor plan of a demo home, written once in metres and turned into both things an owner would
 * have: the ink they drew and the plan they confirmed. x runs to the right and y from the back of
 * the home to the street, so the street side is the one with the largest y.
 *
 * The ink is the outline (in one go with the pen, or with the rectangle tool when [withRectangleTool]),
 * a straight line per inside wall, a stamp on every door, window and column and on the stairs
 * (which are part of the plan unless they are steps outside the walls), the
 * street mark and a measure line under the front with the width typed on it. The plan has a wall on
 * every side of the outline, numbered like its corners, then the inside walls in order (see
 * [insideWall]). Nothing is read from the ink: the plan is written here to match it, and no model
 * runs. Metres are only how the plan is written down; the drawing has no scale of its own.
 */
internal class DemoHome(
    private val corners: List<Pair<Double, Double>>,
    private val insideWalls: List<Pair<Pair<Double, Double>, Pair<Double, Double>>> = emptyList(),
    private val openings: List<DemoOpening> = emptyList(),
    private val columns: List<Pair<Double, Double>> = emptyList(),
    private val stairs: Pair<Double, Double>? = null,
    /** True when [stairs] are steps outside the walls: stamped on the drawing, and not part of the plan. */
    private val stairsOutside: Boolean = false,
    private val withRectangleTool: Boolean = false,
    private val extraMeasureLines: List<PlanDimension> = emptyList(),
) {
    private val width = corners.maxOf { it.first }
    private val depth = corners.maxOf { it.second }

    /** The index, among the plan's walls, of the inside wall at [position] of the list given. */
    fun insideWall(position: Int): Int = corners.size + position

    private val walls: List<Pair<Pair<Double, Double>, Pair<Double, Double>>> =
        corners.indices.map { corners[it] to corners[(it + 1) % corners.size] } + insideWalls

    /** The ink, with the word "street" under the front in [language] and [labels] where they are given, in metres. */
    fun drawing(
        language: Language,
        labels: List<Pair<String, Pair<Double, Double>>> = emptyList(),
    ): PlanDrawing {
        val outline =
            if (withRectangleTool) {
                PlanStroke(listOf(demoCanvasPoint(0.0 to 0.0), demoCanvasPoint(width to depth)), PlanStrokeTool.RECT)
            } else {
                drawnByHand(*(corners + corners.first()).map(::demoCanvasPoint).toTypedArray())
            }
        val lines =
            insideWalls.map { (a, b) ->
                PlanStroke(listOf(demoCanvasPoint(a), demoCanvasPoint(b)), PlanStrokeTool.LINE)
            }
        val stamps =
            openings.mapNotNull { opening ->
                val kind =
                    when (opening.kind) {
                        OpeningKind.DOOR -> PlanSymbolKind.DOOR
                        OpeningKind.WINDOW -> PlanSymbolKind.WINDOW
                        OpeningKind.WIDE_OPENING, OpeningKind.UNKNOWN -> return@mapNotNull null
                    }
                val (a, b) = walls[opening.wall]
                val middle = (opening.from + opening.to) / 2
                val at = a.first + middle * (b.first - a.first) to a.second + middle * (b.second - a.second)
                PlanSymbol(kind, demoCanvasPoint(at))
            } + columns.map { PlanSymbol(PlanSymbolKind.COLUMN, demoCanvasPoint(it)) } +
                listOfNotNull(stairs?.let { PlanSymbol(PlanSymbolKind.STAIRS, demoCanvasPoint(it)) })
        val street = language.text(english = "street", spanish = "calle")
        return PlanDrawing(
            strokes = listOf(outline) + lines,
            labels =
                labels.map { (text, at) -> PlanLabel(text, demoCanvasPoint(at)) } +
                    PlanLabel(street, demoCanvasPoint(width / 2 to depth + STREET_LABEL)),
            frontMarker = demoCanvasPoint(width / 2 to depth + STREET_MARK),
            symbols = stamps,
            dimensions =
                listOf(
                    PlanDimension(
                        demoCanvasPoint(0.0 to depth + MEASURE_LINE),
                        demoCanvasPoint(width to depth + MEASURE_LINE),
                        width,
                    ),
                ) +
                    extraMeasureLines,
        )
    }

    /** The plan of [drawing], in the drawing's own normalised coordinates. */
    fun proposal(
        drawing: PlanDrawing,
        storey: Int? = GROUND_STOREY,
    ): PlanProposal {
        val box = checkNotNull(drawing.normalisedBox()) { "A demo home must have ink" }

        fun point(metres: Pair<Double, Double>) = box.toNormalised(demoCanvasPoint(metres))
        return PlanProposal(
            outline = corners.map(::point),
            walls =
                walls.mapIndexed { index, (a, b) ->
                    ProposedWall(point(a), point(b), if (index < corners.size) WallKind.EXTERIOR else WallKind.INTERIOR)
                },
            openings = openings.map { ProposedOpening(it.wall, it.from, it.to, it.kind) },
            columns = columns.map(::point),
            stairs = listOfNotNull(stairs?.takeUnless { stairsOutside }?.let(::point)),
            storey = storey,
        )
    }

    /**
     * The plan the imagined owner confirmed: [drawing] read as [proposal], after the synthetic
     * questions and answers that [interview] builds. It is marked as a model's proposal because
     * that is what the flow shows; no model ran, and the case is labelled synthetic.
     */
    fun confirmed(
        language: Language,
        labels: List<Pair<String, Pair<Double, Double>>> = emptyList(),
        storey: Int? = GROUND_STOREY,
        interview: (PlanProposal) -> List<Pair<PlanQuestion, String?>> = { emptyList() },
    ): ConfirmedPlan {
        val drawing = drawing(language, labels)
        val proposal = proposal(drawing, storey)
        val asked = interview(proposal).takeIf { it.isNotEmpty() }?.let { demoPlanInterview(*it.toTypedArray()) }
        return checkNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, asked)) {
            "A demo home must be a plan that can be confirmed"
        }
    }

    private companion object {
        /** The storey every one of these drawings shows: the one at the ground, which is what their stories are about. */
        const val GROUND_STOREY = 1

        /** How far under the front, in metres, the street mark, the measure line and the word sit. */
        const val STREET_MARK = 0.5
        const val MEASURE_LINE = 1.1
        const val STREET_LABEL = 1.6
    }
}

/** A point of a demo home given in metres, in the canvas units of its drawing. */
internal fun demoCanvasPoint(point: Pair<Double, Double>): PlanPoint =
    PlanPoint(DEMO_MARGIN + point.first * DEMO_UNITS_PER_METRE, DEMO_MARGIN + point.second * DEMO_UNITS_PER_METRE)

/** Canvas units per metre of a written demo plan, and the blank border around it. */
private const val DEMO_UNITS_PER_METRE = 40.0
private const val DEMO_MARGIN = 60.0

/** A demo question in [language], about the wall [wall] of [proposal] when one is given. */
internal fun demoQuestion(
    language: Language,
    id: String,
    kind: PlanQuestionKind,
    english: String,
    spanish: String,
    proposal: PlanProposal? = null,
    wall: Int? = null,
    choices: List<String> = emptyList(),
    answers: PlanQuestionSubject? = null,
): PlanQuestion {
    val stretch = wall?.let { checkNotNull(proposal).walls[it] }
    return PlanQuestion(
        id = id,
        text = language.text(english = english, spanish = spanish),
        kind = kind,
        choices = choices,
        wallIndex = wall,
        wall = stretch?.let { PlanSegment(it.a, it.b) },
        answers = answers,
    )
}
