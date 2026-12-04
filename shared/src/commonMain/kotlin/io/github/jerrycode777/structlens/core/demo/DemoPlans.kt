package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.assessment.structuralSystemQuestion
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.PlanSymbol
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.abs
import kotlin.math.hypot

/*
 * The freehand plans of the demo cases that have one: the ink, the stamps and the measure lines
 * their imagined owner drew, the questions asked about the drawing with that owner's answers, and
 * the plan the owner confirmed. Synthetic like everything else in a demo case: no model asked these
 * questions and no person answered them. Each plan is the same shape as the grid plan the case
 * already had, so both ways of drawing tell the same story.
 */

/**
 * The home over a shop: a rectangle drawn with the rectangle tool, two walls from front to back
 * drawn with the line tool, a column stamped at each end of them on the street side, the stairs and
 * a window, and the street marked below. The owner typed 8 m on a measure line under the front and
 * drew another beside the building without a number.
 */
internal fun shopPlanDrawing(language: Language): PlanDrawing =
    PlanDrawing(
        strokes =
            listOf(
                PlanStroke(listOf(PlanPoint(60.0, 60.0), PlanPoint(380.0, 300.0)), PlanStrokeTool.RECT),
                PlanStroke(listOf(PlanPoint(140.0, 60.0), PlanPoint(140.0, 300.0)), PlanStrokeTool.LINE),
                PlanStroke(listOf(PlanPoint(300.0, 60.0), PlanPoint(300.0, 300.0)), PlanStrokeTool.LINE),
            ),
        labels =
            listOf(
                PlanLabel(language.text(english = "shop", spanish = "tienda"), PlanPoint(200.0, 180.0)),
                PlanLabel(language.text(english = "street", spanish = "calle"), PlanPoint(200.0, 330.0)),
            ),
        frontMarker = PlanPoint(220.0, 320.0),
        symbols =
            SHOP_FRONT_COLUMNS.map { PlanSymbol(PlanSymbolKind.COLUMN, PlanPoint(it, SHOP_FRONT)) } +
                PlanSymbol(PlanSymbolKind.STAIRS, PlanPoint(340.0, 100.0)) +
                PlanSymbol(PlanSymbolKind.WINDOW, PlanPoint(220.0, 60.0)),
        dimensions =
            listOf(
                PlanDimension(PlanPoint(60.0, 345.0), PlanPoint(380.0, 345.0), metres = 8.0),
                // Drawn and left without a number: the owner did not know it then.
                PlanDimension(PlanPoint(400.0, 60.0), PlanPoint(400.0, 300.0)),
            ),
    )

/**
 * The confirmed plan of [shopPlanDrawing]. The story: asked whether the front is open from side to
 * side, the owner said yes, so the plan has one wide opening there; asked how many columns stand
 * along it, four, where the stamps are; asked how long the side wall is, 6 m. The window at the back
 * is where the owner stamped it.
 */
internal fun shopConfirmedPlan(language: Language): ConfirmedPlan =
    demoConfirmedPlan(
        drawing = shopPlanDrawing(language),
        completion = { proposal ->
            val drawing = shopPlanDrawing(language)
            proposal
                .withAnOpenFront()
                .withTheStampedColumns(drawing)
                .withOpeningsAtTheStamps(drawing)
                .withStairsAtTheStamps(drawing)
                .withBeamsBetweenTheColumns()
                // The story is about the ground floor, the shop.
                .copy(storey = 1)
        },
        interview = { proposal ->
            val (side, stretch) = proposal.wallAlong { it.runsAlongX(proposal.outline.maxOf { point -> point.x }) }
            demoPlanInterview(
                PlanQuestion(
                    id = "open-front",
                    text =
                        language.text(
                            english = "Is the front of the shop open from side to side, with no wall?",
                            spanish = "¿El frente de la tienda está abierto de lado a lado, sin muro?",
                        ),
                    kind = PlanQuestionKind.YES_NO,
                ) to PlanAnswer.YES,
                PlanQuestion(
                    id = "front-columns",
                    text =
                        language.text(
                            english = "How many columns stand along that open front?",
                            spanish = "¿Cuántas columnas hay a lo largo de ese frente abierto?",
                        ),
                    kind = PlanQuestionKind.COUNT,
                ) to "4",
                PlanQuestion(
                    id = "side-wall",
                    text =
                        language.text(
                            english = "About how long is this side wall, from the street to the back?",
                            spanish = "¿Cuánto mide más o menos este muro lateral, de la calle al fondo?",
                        ),
                    kind = PlanQuestionKind.LENGTH_METRES,
                    wallIndex = side,
                    wall = stretch,
                ) to "6",
                PlanQuestion(
                    id = "what-holds-it-up",
                    text = structuralSystemQuestion(language),
                    kind = PlanQuestionKind.CHOICE,
                    choices = PlanQuestionSubject.STRUCTURAL_SYSTEM_CHOICES,
                    answers = PlanQuestionSubject.STRUCTURAL_SYSTEM,
                ) to StructuralSystem.BOTH.name,
            ).withTheSizes(SHOP_SIZES)
        },
    )

/**
 * The sizes the imagined owner of the shop gave when the app asked: the columns and the beam over
 * the front as they measured them, and the walls not known. Synthetic, like everything in a demo.
 */
internal val SHOP_SIZES: List<Pair<MemberKind, String?>> =
    listOf(MemberKind.COLUMN to "25x25", MemberKind.BEAM to "25x40", MemberKind.WALL to null)

/** This plan with a beam from each column to the next one along the front. */
private fun PlanProposal.withBeamsBetweenTheColumns(): PlanProposal {
    val alongTheFront = columns.sortedBy { it.x }
    return copy(beams = alongTheFront.zipWithNext { from, to -> ProposedBeam(from, to) })
}

/** This plan with one wide opening along most of the side that is lowest on the drawing. */
private fun PlanProposal.withAnOpenFront(): PlanProposal {
    val lowest = outline.maxOf { it.y }
    val front = walls.indexOfFirst { it.a.y == lowest && it.b.y == lowest }
    if (front < 0) return this
    return copy(openings = openings + ProposedOpening(front, OPEN_FRONT_FROM, OPEN_FRONT_TO, OpeningKind.WIDE_OPENING))
}

/** This plan with a column wherever [drawing] has a column stamp. */
private fun PlanProposal.withTheStampedColumns(drawing: PlanDrawing): PlanProposal {
    val box = drawing.normalisedBox() ?: return this
    return copy(columns = drawing.symbols.filter { it.kind == PlanSymbolKind.COLUMN }.map { box.toNormalised(it.at) })
}

/** This plan with a door or a window in the wall nearest each door or window stamp of [drawing], centred on it. */
private fun PlanProposal.withOpeningsAtTheStamps(drawing: PlanDrawing): PlanProposal {
    val box = drawing.normalisedBox() ?: return this
    val added =
        drawing.symbols.mapNotNull { stamp ->
            val kind =
                when (stamp.kind) {
                    PlanSymbolKind.DOOR -> OpeningKind.DOOR
                    PlanSymbolKind.WINDOW -> OpeningKind.WINDOW
                    PlanSymbolKind.COLUMN, PlanSymbolKind.STAIRS -> return@mapNotNull null
                }
            val at = box.toNormalised(stamp.at)
            // Where along each wall the stamp falls, and how far from the wall it is.
            val nearest =
                walls
                    .mapIndexed { index, wall ->
                        val dx = wall.b.x - wall.a.x
                        val dy = wall.b.y - wall.a.y
                        val along =
                            (((at.x - wall.a.x) * dx + (at.y - wall.a.y) * dy) / (dx * dx + dy * dy)).coerceIn(
                                0.0,
                                1.0,
                            )
                        val away = hypot(at.x - (wall.a.x + along * dx), at.y - (wall.a.y + along * dy))
                        Triple(index, along, away)
                    }.minByOrNull { it.third } ?: return@mapNotNull null
            val half = STAMPED_OPENING / 2
            val middle = nearest.second.coerceIn(half, 1.0 - half)
            ProposedOpening(nearest.first, middle - half, middle + half, kind)
        }
    return copy(openings = openings + added)
}

/** This plan with a flight of stairs wherever [drawing] has a stairs stamp. */
private fun PlanProposal.withStairsAtTheStamps(drawing: PlanDrawing): PlanProposal {
    val box = drawing.normalisedBox() ?: return this
    return copy(stairs = drawing.symbols.filter { it.kind == PlanSymbolKind.STAIRS }.map { box.toNormalised(it.at) })
}

/** How much of its wall an opening placed at a stamp takes. */
private const val STAMPED_OPENING = 0.2

/** True for a wall that runs up and down the drawing at [x], give or take a slip of the hand. */
private fun ProposedWall.runsAlongX(x: Double): Boolean = abs(a.x - x) < SAME_SIDE && abs(b.x - x) < SAME_SIDE

private const val SAME_SIDE = 0.05
private const val SHOP_FRONT = 300.0
private val SHOP_FRONT_COLUMNS = listOf(60.0, 140.0, 300.0, 380.0)

private const val OPEN_FRONT_FROM = 0.1
private const val OPEN_FRONT_TO = 0.9

/**
 * The home on the slope: an L drawn in one go with the pen, not quite straight and not quite
 * closed, with the street marked below, a door stamped on the street side, a window and the
 * stairs. The owner typed 9 m on a measure line under the front.
 */
internal fun slopePlanDrawing(language: Language): PlanDrawing =
    PlanDrawing(
        strokes =
            listOf(
                drawnByHand(
                    PlanPoint(80.0, 60.0),
                    PlanPoint(200.0, 60.0),
                    PlanPoint(200.0, 180.0),
                    PlanPoint(320.0, 180.0),
                    PlanPoint(320.0, 300.0),
                    PlanPoint(80.0, 300.0),
                    PlanPoint(81.0, 63.0),
                ),
            ),
        labels = listOf(PlanLabel(language.text(english = "street", spanish = "calle"), PlanPoint(200.0, 335.0))),
        frontMarker = PlanPoint(200.0, 322.0),
        symbols =
            listOf(
                PlanSymbol(PlanSymbolKind.DOOR, PlanPoint(200.0, 300.0)),
                PlanSymbol(PlanSymbolKind.WINDOW, PlanPoint(80.0, 180.0)),
                PlanSymbol(PlanSymbolKind.STAIRS, PlanPoint(260.0, 240.0)),
            ),
        dimensions = listOf(PlanDimension(PlanPoint(80.0, 345.0), PlanPoint(320.0, 345.0), metres = 9.0)),
    )

/**
 * The confirmed plan of [slopePlanDrawing]: the outline exactly as the geometric pre-reading finds
 * it in the ink, with a door and a window where the owner stamped them. The story: asked how long the left wall is, the owner did not know, and that stays
 * unknown; asked what the corner the outline leaves out is, a patio.
 */
internal fun slopeConfirmedPlan(language: Language): ConfirmedPlan =
    demoConfirmedPlan(
        drawing = slopePlanDrawing(language),
        // Which of the three storeys the drawing shows is something this owner did not say.
        completion = { proposal ->
            val drawing = slopePlanDrawing(language)
            proposal.withOpeningsAtTheStamps(drawing).withStairsAtTheStamps(drawing)
        },
        interview = { proposal ->
            val (left, stretch) = proposal.wallAlong { it.runsAlongX(proposal.outline.minOf { point -> point.x }) }
            val patio = language.text(english = "A patio", spanish = "Un patio")
            demoPlanInterview(
                PlanQuestion(
                    id = "left-wall",
                    text =
                        language.text(
                            english = "About how long is this wall on the left, from the street to the back?",
                            spanish = "¿Cuánto mide más o menos este muro de la izquierda, de la calle al fondo?",
                        ),
                    kind = PlanQuestionKind.LENGTH_METRES,
                    wallIndex = left,
                    wall = stretch,
                ) to null,
                PlanQuestion(
                    id = "empty-corner",
                    text =
                        language.text(
                            english = "What is in the corner at the back that the outline leaves out?",
                            spanish = "¿Qué hay en la esquina del fondo que el contorno deja fuera?",
                        ),
                    kind = PlanQuestionKind.CHOICE,
                    choices =
                        listOf(
                            patio,
                            language.text(english = "Another building", spanish = "Otra construcción"),
                            language.text(english = "Nothing is built there", spanish = "No hay nada construido"),
                        ),
                ) to patio,
            )
        },
    )
