package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.assessment.PlanSketches.block
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallAcross
import io.github.jerrycode777.structlens.core.assessment.PlanSketches.wallDown
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The same shape must read the same whether it was drawn on the grid or freehand and confirmed, at
 * any size: the rule sees only counts and shares.
 */
class PlanMeasuresTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private fun wall(
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
        kind: WallKind = WallKind.EXTERIOR,
    ) = ProposedWall(p(x1, y1), p(x2, y2), kind)

    private fun assertSame(
        expected: PlanMeasures,
        actual: PlanMeasures,
    ) {
        fun near(
            a: Double?,
            b: Double?,
            what: String,
        ) = assertTrue((a == null && b == null) || (a != null && b != null && abs(a - b) < 1e-9), "$what: $a and $b")
        assertEquals(expected.inwardCorners, actual.inwardCorners)
        assertEquals(expected.missingParts.size, actual.missingParts.size)
        expected.missingParts.zip(actual.missingParts).forEach { (a, b) ->
            near(a.widthShare, b.widthShare, "width of a missing part")
            near(a.depthShare, b.depthShare, "depth of a missing part")
        }
        near(expected.wallBalance, actual.wallBalance, "wall balance")
        assertEquals(expected.lessWallAlongFront, actual.lessWallAlongFront)
        near(expected.offsetOfWallsAlongFront, actual.offsetOfWallsAlongFront, "offset of walls along the front")
        near(expected.offsetOfWallsFrontToBack, actual.offsetOfWallsFrontToBack, "offset of walls front to back")
        assertEquals(expected.openShare.keys, actual.openShare.keys)
        for (facing in expected.openShare.keys) near(expected.openShare[facing], actual.openShare[facing], "$facing")
    }

    private fun measuresOf(sketch: PlanSketch) = assertNotNull(readPlan(sketch).measures())

    private fun measuresOf(
        proposal: PlanProposal,
        front: PlanPoint? = null,
    ) = assertNotNull(readConfirmedPlan(ConfirmedPlan(proposal, PlanProposer.LOCAL_TIDY, front))).measures

    // An L of eight by eight squares with its top-right quarter missing, walled all around, with
    // one wall inside along the front and none from front to back.
    private val gridL =
        PlanSketch(
            cells = block(0..7, 0..7) - block(4..7, 0..3),
            walls =
                wallAcross(0, 0..3) + wallDown(4, 0..3) + wallAcross(4, 4..7) + wallDown(8, 4..7) +
                    wallAcross(8, 0..7) + wallDown(0, 0..7) + wallAcross(6, 0..7),
        )
    private val drawnL =
        PlanProposal(
            outline = listOf(p(0.0, 0.0), p(0.5, 0.0), p(0.5, 0.5), p(1.0, 0.5), p(1.0, 1.0), p(0.0, 1.0)),
            walls =
                listOf(
                    wall(0.0, 0.0, 0.5, 0.0),
                    wall(0.5, 0.0, 0.5, 0.5),
                    wall(0.5, 0.5, 1.0, 0.5),
                    wall(1.0, 0.5, 1.0, 1.0),
                    wall(1.0, 1.0, 0.0, 1.0),
                    wall(0.0, 1.0, 0.0, 0.0),
                    wall(0.0, 0.75, 1.0, 0.75, WallKind.INTERIOR),
                ),
        )

    @Test
    fun anLReadsTheSameFromTheGridAndFromADrawnPlan() {
        val grid = measuresOf(gridL)

        assertEquals(1, grid.inwardCorners)
        assertEquals(listOf(MissingPart(0.5, 0.5)), grid.missingParts)
        assertEquals(PlanFacing.entries.associateWith { 0.0 }, grid.openShare)
        assertSame(grid, measuresOf(drawnL))
        // Listing the corners the other way round is the same outline.
        assertSame(grid, measuresOf(drawnL.copy(outline = drawnL.outline.reversed())))
    }

    @Test
    fun turningThePlanToAnotherFrontTurnsBothReadingsAlike() {
        for ((side, mark) in listOf(
            PlanSide.BOTTOM to p(0.5, 1.2),
            PlanSide.TOP to p(0.25, -0.2),
            PlanSide.LEFT to p(-0.2, 0.5),
            PlanSide.RIGHT to p(1.2, 0.75),
        )) {
            assertSame(measuresOf(gridL.copy(front = side)), measuresOf(drawnL, front = mark))
        }
        // Without a mark the bottom of the drawing is taken as the front, as on the grid.
        assertSame(measuresOf(gridL), measuresOf(drawnL, front = null))
    }

    @Test
    fun aPlanDrawnSmallerOrOfAnotherProportionReadsLikeItsGrid() {
        // Eight squares wide and four deep, with walls on three sides and the front left open.
        val grid =
            PlanSketch(
                cells = block(0..7, 0..3),
                walls = wallAcross(0, 0..7) + wallDown(0, 0..3) + wallDown(8, 0..3),
            )
        val threeSides = listOf(wall(0.0, 0.0, 1.0, 0.0), wall(0.0, 0.0, 0.0, 0.5), wall(1.0, 0.0, 1.0, 0.5))
        val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
        val drawn = PlanProposal(outline = outline, walls = threeSides)

        val measures = measuresOf(grid)
        assertEquals(1.0, measures.openShare[PlanFacing.FRONT])
        assertEquals(0.0, measures.openShare[PlanFacing.BACK])
        assertSame(measures, measuresOf(drawn))
        // The same plan with its front drawn as a wall that is one wide opening from end to end.
        val withOpening =
            drawn.copy(
                walls = threeSides + wall(0.0, 0.5, 1.0, 0.5),
                openings = listOf(ProposedOpening(3, 0.0, 1.0, OpeningKind.WIDE_OPENING)),
            )
        assertSame(measures, measuresOf(withOpening))

        // Drawn at a third of the size in a corner of the canvas: every share is the same.
        fun small(point: PlanPoint) = p(0.2 + point.x / 3, 0.1 + point.y / 3)
        val shrunk =
            PlanProposal(
                outline = outline.map(::small),
                walls = threeSides.map { it.copy(a = small(it.a), b = small(it.b)) },
            )
        assertSame(measures, measuresOf(shrunk))
    }

    @Test
    fun anOpeningIsTakenOutOfItsWallAndOnlyOutOfIt() {
        val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 1.0), p(0.0, 1.0))
        val around =
            listOf(
                wall(0.0, 0.0, 1.0, 0.0),
                wall(1.0, 0.0, 1.0, 1.0),
                wall(1.0, 1.0, 0.0, 1.0),
                wall(0.0, 1.0, 0.0, 0.0),
            )
        val closed = PlanProposal(outline = outline, walls = around)
        val doors =
            closed.copy(
                // Two openings on the front wall, which runs from right to left, and overlapping ones count once.
                openings =
                    listOf(
                        ProposedOpening(2, 0.1, 0.4, OpeningKind.DOOR),
                        ProposedOpening(2, 0.3, 0.5, OpeningKind.WINDOW),
                        ProposedOpening(2, 0.8, 0.9, OpeningKind.UNKNOWN),
                    ),
            )

        assertEquals(1.0, measuresOf(closed).wallBalance)
        val read = measuresOf(doors)
        assertTrue(abs(read.openShare.getValue(PlanFacing.FRONT) - 0.5) < 1e-9)
        assertEquals(0.0, read.openShare[PlanFacing.BACK])
        assertEquals(0.0, read.openShare[PlanFacing.LEFT])
        // Half of one of the two walls along the front is gone: 1.5 against 2.
        assertTrue(abs(assertNotNull(read.wallBalance) - 0.75) < 1e-9)
        assertEquals(true, read.lessWallAlongFront)
    }

    @Test
    fun onlyWhatThePlanStatesIsCounted() {
        val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))

        // An outline alone is a shape, not walls: nothing is said about walls or open sides.
        val shapeOnly =
            assertNotNull(readConfirmedPlan(ConfirmedPlan(PlanProposal(outline = outline), PlanProposer.AI_INFERENCE)))
        assertFalse(shapeOnly.hasWalls)
        assertNull(shapeOnly.measures.wallBalance)
        assertNull(shapeOnly.measures.offsetOfWallsAlongFront)
        assertTrue(shapeOnly.measures.openShare.isEmpty())
        assertFalse(shapeOnly.frontMarked)

        // Walls inside only: they are counted, and still nothing is known about the sides.
        val partitions = PlanProposal(outline = outline, walls = listOf(wall(0.5, 0.0, 0.5, 0.5, WallKind.INTERIOR)))
        val inside = assertNotNull(readConfirmedPlan(ConfirmedPlan(partitions, PlanProposer.AI_INFERENCE, p(0.5, 0.6))))
        assertTrue(inside.hasWalls && !inside.hasExteriorWalls && inside.frontMarked)
        assertEquals(0.0, inside.measures.wallBalance)
        assertTrue(inside.measures.openShare.isEmpty())
    }

    @Test
    fun aPlanThatIsNotOneIsNotRead() {
        assertNull(readConfirmedPlan(ConfirmedPlan(PlanProposal(unreadable = true), PlanProposer.LOCAL_TIDY)))
        assertNull(
            readConfirmedPlan(
                ConfirmedPlan(PlanProposal(outline = listOf(p(0.0, 0.0), p(1.0, 1.0))), PlanProposer.LOCAL_TIDY),
            ),
        )
    }

    // The rule on a confirmed plan

    private fun assessment(
        plan: ConfirmedPlan?,
        sketch: PlanSketch? = null,
    ) = BuildingAssessment(id = "a1", title = "Drawn", confirmedPlan = plan, planSketch = sketch)

    private fun ids(assessment: BuildingAssessment) = PlanSketchRule.evaluate(assessment).map { it.id }

    @Test
    fun theSameShapeGivesTheSameFindingsHoweverItWasDrawn() {
        val fromGrid = ids(assessment(null, gridL))
        val fromDrawing = ids(assessment(ConfirmedPlan(drawnL, PlanProposer.LOCAL_TIDY)))

        assertEquals(listOf(PlanSketchRule.INWARD_CORNERS_ID), fromGrid)
        assertEquals(fromGrid, fromDrawing)

        // Two more walls along the front, on both: now one direction has far less wall than the other.
        val moreGrid = gridL.copy(walls = gridL.walls + wallAcross(5, 0..7) + wallAcross(7, 0..7))
        val moreDrawn =
            drawnL.copy(
                walls =
                    drawnL.walls + wall(0.0, 0.625, 1.0, 0.625, WallKind.INTERIOR) +
                        wall(0.0, 0.875, 1.0, 0.875, WallKind.INTERIOR),
            )
        val both = listOf(PlanSketchRule.INWARD_CORNERS_ID, PlanSketchRule.WALL_BALANCE_ID)
        assertEquals(both, ids(assessment(null, moreGrid)))
        assertEquals(both, ids(assessment(ConfirmedPlan(moreDrawn, PlanProposer.LOCAL_TIDY))))
        val balance = PlanSketchRule.evaluate(assessment(ConfirmedPlan(moreDrawn, PlanProposer.LOCAL_TIDY))).last()
        assertEquals(
            "The plan has less wall from front to back than along the front. The direction with less has 40% of " +
                "the length of the other.",
            balance.description,
        )
    }

    @Test
    fun aSideThatIsMostlyOpenIsPointedOutFromEitherKindOfPlan() {
        val outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5))
        val walls =
            listOf(
                wall(0.0, 0.0, 1.0, 0.0),
                wall(0.0, 0.0, 0.0, 0.5),
                wall(1.0, 0.0, 1.0, 0.5),
                wall(0.0, 0.5, 1.0, 0.5),
            )

        fun withFrontOpening(share: Double) =
            ConfirmedPlan(
                PlanProposal(outline, walls, listOf(ProposedOpening(3, 0.0, share, OpeningKind.WIDE_OPENING))),
                PlanProposer.OWNER_EDIT,
                front = p(0.5, 0.6),
            )

        val open =
            PlanSketchRule.evaluate(assessment(withFrontOpening(0.6))).single {
                it.id ==
                    PlanSketchRule.OPEN_SIDE_ID
            }
        assertEquals("On the front, 60% of the outline has no wall.", open.description)
        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, open.priority)
        assertEquals(3, open.hypotheses.size)
        // Exactly half counts; a door in a wall does not.
        assertTrue(PlanSketchRule.OPEN_SIDE_ID in ids(assessment(withFrontOpening(PlanSketchRule.OPEN_SIDE_SHARE))))
        assertFalse(PlanSketchRule.OPEN_SIDE_ID in ids(assessment(withFrontOpening(0.2))))

        // The grid says it the same way: a front with no wall drawn on it.
        val grid = PlanSketch(block(0..7, 0..3), wallAcross(0, 0..7) + wallDown(0, 0..3) + wallDown(8, 0..3))
        val fromGrid = PlanSketchRule.evaluate(assessment(null, grid)).single { it.id == PlanSketchRule.OPEN_SIDE_ID }
        assertEquals("On the front, 100% of the outline has no wall.", fromGrid.description)
        // A sketch with no wall at all says nothing about its sides.
        assertFalse(PlanSketchRule.OPEN_SIDE_ID in ids(assessment(null, PlanSketch(block(0..7, 0..3)))))
    }

    @Test
    fun aFindingFromAConfirmedPlanSaysWhoReadTheDrawing() {
        for (proposer in PlanProposer.entries) {
            for (language in Language.entries) {
                val findings = PlanSketchRule.evaluate(assessment(ConfirmedPlan(drawnL, proposer)), language)
                assertEquals(1, findings.size)
                for (finding in findings) {
                    val declared = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE)
                    val expected =
                        if (proposer ==
                            PlanProposer.AI_INFERENCE
                        ) {
                            declared + InformationSource.AI_INFERENCE
                        } else {
                            declared
                        }
                    assertEquals(expected, finding.sources, proposer.name)
                    assertEquals(PlanSketchRule.id, finding.ruleId)
                    assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, finding.priority)
                    // No size in squares or metres: a freehand plan has no scale.
                    assertFalse("square" in finding.description || "cuadro" in finding.description, finding.description)
                    assertFalse(Regex("""\d m\b""").containsMatchIn(finding.description), finding.description)
                }
            }
        }
        val english = PlanSketchRule.evaluate(assessment(ConfirmedPlan(drawnL, PlanProposer.AI_INFERENCE))).first()
        assertTrue(
            english.limitations.any {
                "freehand" in it && "An AI model read the drawing" in it &&
                    "confirmed" in it
            },
        )
        assertTrue(english.missingInformation.any { "faces the street" in it })
        assertEquals(
            "The plan the owner drew is not a full rectangle. A part is missing from its outline: 50% of the width " +
                "and 50% of the depth of the plan. The outline has 1 inward corner(s).",
            english.description,
        )
        val tidy = PlanSketchRule.evaluate(assessment(ConfirmedPlan(drawnL, PlanProposer.LOCAL_TIDY))).first()
        assertTrue(tidy.limitations.any { "without any AI" in it })
    }

    @Test
    fun theConfirmedPlanIsReadBeforeTheGridAndAnUnusableOneFallsBackToIt() {
        val rectangle = PlanProposal(outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5)))

        // The owner confirmed a plain rectangle: the L on the old grid is no longer what the rule reads.
        assertEquals(emptyList(), ids(assessment(ConfirmedPlan(rectangle, PlanProposer.OWNER_EDIT), gridL)))
        // A stored plan that is not a plan is ignored, and the grid still counts.
        val broken = ConfirmedPlan(rectangle.copy(outline = rectangle.outline.take(2)), PlanProposer.AI_INFERENCE)
        assertEquals(ids(assessment(null, gridL)), ids(assessment(broken, gridL)))
        assertEquals(emptyList(), ids(assessment(broken)))
        assertEquals(emptyList(), ids(assessment(null)))
    }

    @Test
    fun theReportListsWhatAConfirmedPlanLeavesUnsaid() {
        val outlineOnly = assessment(ConfirmedPlan(PlanProposal(outline = drawnL.outline), PlanProposer.LOCAL_TIDY))
        val report = buildAssessmentReport(outlineOnly, StructuralRuleEngine().evaluate(outlineOnly))

        assertTrue(report.unknowns.any { "Which side of the drawn plan faces the street" in it })
        assertTrue(report.unknowns.any { "the drawn plan has an outline and no wall" in it })
        val spanish =
            buildAssessmentReport(
                outlineOnly,
                StructuralRuleEngine().evaluate(outlineOnly, Language.SPANISH),
                Language.SPANISH,
            )
        assertTrue(spanish.unknowns.any { "da a la calle" in it })
    }
}
