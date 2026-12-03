package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.text

/*
 * The freehand plans of the demo cases that have one: the ink their imagined owner drew, and the
 * plan that owner confirmed from it. Synthetic like everything else in a demo case. Each is the
 * same shape as the grid plan the case already had, so both ways of drawing tell the same story.
 */

/**
 * The home over a shop: a rectangle drawn with the rectangle tool, two walls from front to back
 * drawn with the line tool, and the street marked below. The tidy reads the outline and the two
 * walls; that the front is one wide opening is something its owner added by hand before confirming.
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
    )

/** The confirmed plan of [shopPlanDrawing]: the tidy's reading, with the open front its owner added. */
internal fun shopConfirmedPlan(language: Language): ConfirmedPlan =
    demoConfirmedPlan(shopPlanDrawing(language), PlanProposer.OWNER_EDIT) { proposal -> proposal.withAnOpenFront() }

/** This plan with one wide opening along most of the side that is lowest on the drawing. */
private fun PlanProposal.withAnOpenFront(): PlanProposal {
    val lowest = outline.maxOf { it.y }
    val front = walls.indexOfFirst { it.a.y == lowest && it.b.y == lowest }
    if (front < 0) return this
    return copy(openings = openings + ProposedOpening(front, OPEN_FRONT_FROM, OPEN_FRONT_TO, OpeningKind.WIDE_OPENING))
}

private const val OPEN_FRONT_FROM = 0.1
private const val OPEN_FRONT_TO = 0.9

/**
 * The home on the slope: an L drawn in one go with the pen, not quite straight and not quite
 * closed, with the street marked below. Its plan is what the tidy reads, confirmed as it is.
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
    )

/** The confirmed plan of [slopePlanDrawing], exactly as the app's tidy reads the ink. */
internal fun slopeConfirmedPlan(language: Language): ConfirmedPlan = demoConfirmedPlan(slopePlanDrawing(language))
