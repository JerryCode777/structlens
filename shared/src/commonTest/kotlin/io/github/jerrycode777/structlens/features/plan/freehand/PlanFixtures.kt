package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.PlanStrokeTool
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind

/** A freehand L-shaped house and the plan it shows, shared by the tests of the freehand plan. */
internal object PlanFixtures {
    fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    /** An L drawn as one closed stroke, 400 by 400 canvas units from (100, 100), with one inner wall. */
    val drawing =
        PlanDrawing(
            strokes =
                listOf(
                    PlanStroke(
                        listOf(
                            p(100.0, 100.0),
                            p(500.0, 100.0),
                            p(500.0, 300.0),
                            p(300.0, 300.0),
                            p(300.0, 500.0),
                            p(100.0, 500.0),
                            p(100.0, 100.0),
                        ),
                    ),
                    PlanStroke(listOf(p(300.0, 100.0), p(300.0, 300.0)), PlanStrokeTool.LINE),
                ),
            frontMarker = p(200.0, 540.0),
        )

    val lShape = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.5, 0.5), p(0.5, 1.0), p(0.0, 1.0))

    /** The same L as a plan: its six outside walls, one inside wall, a door in the front and a column. */
    val proposal =
        PlanProposal(
            outline = lShape,
            walls =
                (lShape + lShape.first()).zipWithNext { a, b -> ProposedWall(a, b, WallKind.EXTERIOR) } +
                    ProposedWall(p(0.5, 0.0), p(0.5, 0.5), WallKind.INTERIOR),
            openings = listOf(ProposedOpening(4, 0.3, 0.6, OpeningKind.DOOR)),
            columns = listOf(p(0.25, 0.25)),
        )

    /** Position of the inside wall in [proposal]. */
    const val INSIDE_WALL = 6
}
