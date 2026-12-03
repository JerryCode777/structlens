package io.github.jerrycode777.structlens.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What makes a proposal a valid plan, and how a confirmed plan remembers the drawing it came from. */
class PlanProposalTest {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val rectangle = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.6), p(0.0, 0.6))
    private val lShape = listOf(p(0.0, 0.0), p(0.5, 0.0), p(0.5, 0.5), p(1.0, 0.5), p(1.0, 1.0), p(0.0, 1.0))
    private val front = ProposedWall(p(0.0, 0.6), p(1.0, 0.6), WallKind.EXTERIOR)
    private val partition = ProposedWall(p(0.5, 0.0), p(0.5, 0.6), WallKind.INTERIOR)
    private val good =
        PlanProposal(
            outline = rectangle,
            walls = listOf(front, partition),
            openings = listOf(ProposedOpening(0, 0.2, 0.4, OpeningKind.DOOR)),
            columns = listOf(p(0.0, 0.0), p(0.5, 0.3)),
            storey = 1,
        )

    private fun failuresOf(proposal: PlanProposal): List<PlanFailure> =
        when (val result = proposal.validated()) {
            is PlanValidation.Valid -> emptyList()
            is PlanValidation.Invalid -> result.failures
        }

    private fun kindsOf(proposal: PlanProposal) = failuresOf(proposal).map { it.kind }

    @Test
    fun aRectangleAndAnLShapeWithWallsOpeningsAndColumnsAreValid() {
        assertEquals(good, assertIs<PlanValidation.Valid>(good.validated()).proposal)
        assertIs<PlanValidation.Valid>(PlanProposal(outline = lShape).validated())
        // Clockwise or anticlockwise is the same outline.
        assertIs<PlanValidation.Valid>(PlanProposal(outline = lShape.reversed()).validated())
    }

    @Test
    fun anUnreadableProposalIsValidOnlyWhenItProposesNothing() {
        assertIs<PlanValidation.Valid>(PlanProposal(unreadable = true).validated())
        assertEquals(listOf(PlanFailureKind.UNREADABLE_WITH_CONTENT), kindsOf(good.copy(unreadable = true)))
        val onlyAStorey = PlanProposal(unreadable = true, storey = 2)
        assertEquals(listOf(PlanFailureKind.UNREADABLE_WITH_CONTENT), kindsOf(onlyAStorey))
    }

    @Test
    fun theOutlineMustBeClosedAndMustNotCrossItself() {
        assertEquals(listOf(PlanFailureKind.OUTLINE_NOT_CLOSED), kindsOf(PlanProposal()))
        assertEquals(listOf(PlanFailureKind.OUTLINE_NOT_CLOSED), kindsOf(PlanProposal(outline = rectangle.take(2))))
        // Three points on one line enclose nothing.
        val flat = listOf(p(0.0, 0.0), p(0.5, 0.0), p(1.0, 0.0))
        assertEquals(listOf(PlanFailureKind.OUTLINE_NOT_CLOSED), kindsOf(PlanProposal(outline = flat)))
        // A bow tie: two of its sides cross.
        val bowTie = listOf(p(0.0, 0.0), p(1.0, 0.6), p(1.0, 0.0), p(0.0, 1.0))
        assertTrue(PlanFailureKind.OUTLINE_CROSSES_ITSELF in kindsOf(PlanProposal(outline = bowTie)))
        val repeated = rectangle + rectangle.first()
        assertEquals(listOf(PlanFailureKind.OUTLINE_CROSSES_ITSELF), kindsOf(PlanProposal(outline = repeated)))
    }

    @Test
    fun everyPointMustBeANumberWithinTheBox() {
        for (bad in listOf(p(1.2, 0.0), p(-0.1, 0.5), p(Double.NaN, 0.0), p(0.0, Double.POSITIVE_INFINITY))) {
            val outOfRange = listOf(PlanFailureKind.POINT_OUT_OF_RANGE)
            assertEquals(outOfRange, kindsOf(good.copy(outline = rectangle + bad)), "$bad")
            assertEquals(listOf(PlanFailureKind.POINT_OUT_OF_RANGE), kindsOf(good.copy(columns = listOf(bad))), "$bad")
            assertEquals(
                listOf(PlanFailureKind.POINT_OUT_OF_RANGE),
                kindsOf(
                    good.copy(
                        walls = listOf(ProposedWall(p(0.0, 0.0), bad, WallKind.INTERIOR)),
                        openings = emptyList(),
                    ),
                ),
                "$bad",
            )
        }
    }

    @Test
    fun wallsAndColumnsStayInsideTheOutlineOrOnIt() {
        // In the notch of the L, outside the building.
        val inTheNotch = ProposedWall(p(0.7, 0.1), p(0.9, 0.3), WallKind.INTERIOR)
        val acrossTheNotch = ProposedWall(p(0.25, 0.25), p(0.75, 0.75), WallKind.INTERIOR)
        val inside = ProposedWall(p(0.1, 0.6), p(0.9, 0.6), WallKind.INTERIOR)
        val proposal = PlanProposal(outline = lShape, walls = listOf(inTheNotch, inside, acrossTheNotch))

        assertEquals(
            listOf(PlanFailure(PlanFailureKind.WALL_OUTSIDE_OUTLINE, 0)),
            failuresOf(proposal.copy(walls = listOf(inTheNotch, inside))),
        )
        // A wall that only cuts the corner of the notch is still inside: the corner itself is on the outline.
        assertTrue(PlanFailure(PlanFailureKind.WALL_OUTSIDE_OUTLINE, 0) in failuresOf(proposal))
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.WALL_WITHOUT_LENGTH, 0)),
            failuresOf(
                PlanProposal(
                    outline = lShape,
                    walls = listOf(ProposedWall(p(0.2, 0.2), p(0.2, 0.2), WallKind.INTERIOR)),
                ),
            ),
        )
        assertEquals(
            listOf(PlanFailure(PlanFailureKind.COLUMN_OUTSIDE_OUTLINE, 1)),
            failuresOf(PlanProposal(outline = lShape, columns = listOf(p(0.25, 0.25), p(0.8, 0.2)))),
        )
        // A point drawn a hair outside a wall line is on it.
        assertIs<PlanValidation.Valid>(PlanProposal(outline = rectangle, columns = listOf(p(0.5, 0.61))).validated())
    }

    @Test
    fun anOpeningBelongsToAWallThatExistsAndRunsForwardsWithinIt() {
        fun with(opening: ProposedOpening) = failuresOf(good.copy(openings = listOf(opening)))

        assertEquals(listOf(PlanFailure(PlanFailureKind.OPENING_WITHOUT_WALL, 0)), with(ProposedOpening(2, 0.1, 0.2)))
        assertEquals(listOf(PlanFailure(PlanFailureKind.OPENING_WITHOUT_WALL, 0)), with(ProposedOpening(-1, 0.1, 0.2)))
        for ((from, to) in listOf(0.5 to 0.5, 0.6 to 0.4, -0.1 to 0.3, 0.5 to 1.1, Double.NaN to 0.5)) {
            assertEquals(
                listOf(PlanFailure(PlanFailureKind.OPENING_OUT_OF_ITS_WALL, 0)),
                with(ProposedOpening(0, from, to)),
                "$from..$to",
            )
        }
        assertEquals(emptyList(), with(ProposedOpening(0, 0.0, 1.0, OpeningKind.WIDE_OPENING)))
    }

    @Test
    fun theStoreyIsOneABuildingCanHaveOrUnknown() {
        assertIs<PlanValidation.Valid>(good.copy(storey = null).validated())
        assertIs<PlanValidation.Valid>(good.copy(storey = BuildingProfile.STOREYS_RANGE.last).validated())
        assertEquals(listOf(PlanFailureKind.STOREY_OUT_OF_RANGE), kindsOf(good.copy(storey = 0)))
        assertEquals(listOf(PlanFailureKind.STOREY_OUT_OF_RANGE), kindsOf(good.copy(storey = 99)))
    }

    @Test
    fun aProposalWithMoreItemsThanAllowedIsRefusedWithoutLookingFurther() {
        val column = p(0.5, 0.3)
        assertEquals(
            listOf(PlanFailureKind.TOO_MANY_ITEMS),
            kindsOf(good.copy(columns = List(PlanProposal.MAX_COLUMNS + 1) { column })),
        )
        assertEquals(
            listOf(PlanFailureKind.TOO_MANY_ITEMS),
            kindsOf(good.copy(walls = List(PlanProposal.MAX_WALLS + 1) { partition })),
        )
        assertEquals(
            listOf(PlanFailureKind.TOO_MANY_ITEMS),
            kindsOf(good.copy(openings = List(PlanProposal.MAX_OPENINGS + 1) { ProposedOpening(0, 0.1, 0.2) })),
        )
        assertEquals(
            listOf(PlanFailureKind.TOO_MANY_ITEMS),
            kindsOf(PlanProposal(outline = List(PlanProposal.MAX_OUTLINE_POINTS + 1) { p(it / 100.0, 0.0) })),
        )
        assertIs<PlanValidation.Valid>(good.copy(columns = List(PlanProposal.MAX_COLUMNS) { column }).validated())
    }

    @Test
    fun everyFailureIsReportedNotOnlyTheFirst() {
        val bad =
            good.copy(
                walls = listOf(front, ProposedWall(p(0.2, 0.8), p(0.8, 0.9), WallKind.INTERIOR)),
                openings = listOf(ProposedOpening(7, 0.1, 0.2), ProposedOpening(0, 0.9, 0.1)),
                storey = 40,
            )

        assertEquals(
            listOf(
                PlanFailure(PlanFailureKind.WALL_OUTSIDE_OUTLINE, 1),
                PlanFailure(PlanFailureKind.OPENING_WITHOUT_WALL, 0),
                PlanFailure(PlanFailureKind.OPENING_OUT_OF_ITS_WALL, 1),
                PlanFailure(PlanFailureKind.STOREY_OUT_OF_RANGE),
            ),
            failuresOf(bad),
        )
    }

    // The confirmed plan

    private val drawing =
        PlanDrawing(
            strokes =
                listOf(
                    PlanStroke(
                        listOf(p(100.0, 100.0), p(300.0, 100.0), p(300.0, 220.0), p(100.0, 220.0), p(100.0, 100.0)),
                    ),
                ),
            frontMarker = p(200.0, 240.0),
        )

    @Test
    fun confirmingKeepsWhoProposedThePlanWhereTheFrontIsAndWhichDrawingItCameFrom() {
        val plan = assertNotNull(confirmedPlanOf(drawing, good, PlanProposer.AI_INFERENCE))

        assertEquals(good, plan.proposal)
        assertEquals(PlanProposer.AI_INFERENCE, plan.proposedBy)
        // The mark is 200 units wide of a 200-unit box: halfway across, a little below the outline.
        assertEquals(p(0.5, 0.7), plan.front)
        assertEquals(drawing.fingerprint(), plan.drawingFingerprint)
        assertTrue(plan.isUsable)
        val unmarked = drawing.copy(frontMarker = null)
        assertNull(assertNotNull(confirmedPlanOf(unmarked, good, PlanProposer.LOCAL_TIDY)).front)
    }

    @Test
    fun onlyAReadableValidProposalOfADrawingCanBeConfirmed() {
        assertNull(confirmedPlanOf(PlanDrawing(), good, PlanProposer.LOCAL_TIDY))
        assertNull(confirmedPlanOf(drawing, PlanProposal(unreadable = true), PlanProposer.LOCAL_TIDY))
        assertNull(confirmedPlanOf(drawing, good.copy(storey = 40), PlanProposer.AI_INFERENCE))
        assertFalse(ConfirmedPlan(good.copy(storey = 40), PlanProposer.OWNER_EDIT).isUsable)
    }

    @Test
    fun aConfirmedPlanIsStaleOnceItsDrawingChanges() {
        val plan = assertNotNull(confirmedPlanOf(drawing, good, PlanProposer.OWNER_EDIT))
        val assessment = BuildingAssessment(id = "a1", title = "Drawn", planDrawing = drawing, confirmedPlan = plan)

        assertFalse(isConfirmedPlanStale(assessment))
        // A label is not ink: writing one does not change what the plan was read from.
        val labelled = drawing.copy(labels = listOf(PlanLabel("kitchen", p(150.0, 150.0))))
        assertFalse(isConfirmedPlanStale(assessment.copy(planDrawing = labelled)))

        val more = drawing.copy(strokes = drawing.strokes + PlanStroke(listOf(p(200.0, 100.0), p(200.0, 220.0))))
        assertTrue(isConfirmedPlanStale(assessment.copy(planDrawing = more)))
        assertTrue(isConfirmedPlanStale(assessment.copy(planDrawing = drawing.copy(frontMarker = null))))
        assertTrue(isConfirmedPlanStale(assessment.copy(planDrawing = null)))
        // The plan itself is untouched by any of that.
        assertEquals(plan, assessment.copy(planDrawing = more).confirmedPlan)

        // Nothing confirmed, or a plan that does not say where it came from: nothing to be stale.
        assertFalse(isConfirmedPlanStale(assessment.copy(confirmedPlan = null)))
        val fromNowhere = ConfirmedPlan(good, PlanProposer.AI_INFERENCE)
        assertFalse(isConfirmedPlanStale(assessment.copy(confirmedPlan = fromNowhere)))
    }
}
