package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanLabel
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.PlanSymbol

/*
 * The whiteboard draws with its own small types; what is stored is the domain's PlanDrawing. The
 * two differ in one thing only: the domain keeps a rectangle as two opposite corners, and the
 * whiteboard keeps all four so that it can draw and erase it side by side.
 */

internal fun InkPoint.toPlanPoint() = PlanPoint(x.toDouble(), y.toDouble())

internal fun PlanPoint.toInkPoint() = InkPoint(x.toFloat(), y.toFloat())

/** What is drawn on the whiteboard as the drawing the assessment stores. */
fun InkDrawing.toPlanDrawing(): PlanDrawing =
    PlanDrawing(
        strokes =
            strokes.map { stroke ->
                when (stroke.tool) {
                    InkTool.PEN -> {
                        PlanStroke(stroke.points.map { it.toPlanPoint() }, PlanStrokeTool.PEN)
                    }

                    InkTool.LINE -> {
                        PlanStroke(stroke.points.map { it.toPlanPoint() }, PlanStrokeTool.LINE)
                    }

                    // Top left and bottom right: the two opposite corners the domain asks for.
                    InkTool.RECT -> {
                        PlanStroke(
                            listOf(stroke.points[0].toPlanPoint(), stroke.points[2].toPlanPoint()),
                            PlanStrokeTool.RECT,
                        )
                    }
                }
            },
        labels = labels.map { PlanLabel(it.text, it.at.toPlanPoint()) },
        frontMarker = front?.toPlanPoint(),
        symbols = symbols.map { PlanSymbol(it.kind, it.at.toPlanPoint()) },
        dimensions = measures.map { PlanDimension(it.a.toPlanPoint(), it.b.toPlanPoint(), it.metres) },
    )

/** A stored drawing as the whiteboard shows it. */
fun PlanDrawing.toInkDrawing(): InkDrawing =
    InkDrawing(
        strokes =
            strokes.mapNotNull { stroke ->
                val points = stroke.points.map { it.toInkPoint() }
                when {
                    points.size < 2 -> null
                    stroke.tool == PlanStrokeTool.PEN -> InkStroke(points, InkTool.PEN)
                    stroke.tool == PlanStrokeTool.LINE -> InkStroke(listOf(points.first(), points.last()), InkTool.LINE)
                    else -> rectangle(points.first(), points.last())
                }
            },
        labels = labels.map { InkLabel(it.text, it.at.toInkPoint()) },
        front = frontMarker?.toInkPoint(),
        symbols = symbols.map { InkSymbol(it.kind, it.at.toInkPoint()) },
        measures = dimensions.map { InkMeasure(it.a.toInkPoint(), it.b.toInkPoint(), it.metres) },
    )

/** True when the drawing can be stored whole. A drawing past the limits would lose ink when saved. */
fun InkDrawing.fitsThePage(): Boolean = toPlanDrawing().isWithinLimits
