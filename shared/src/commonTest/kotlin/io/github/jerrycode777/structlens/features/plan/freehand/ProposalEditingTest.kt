package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanValidation
import io.github.jerrycode777.structlens.core.domain.ProposedBeam
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.declaredLengthsOf
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.INSIDE_WALL
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.drawing
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The corrections an owner makes to a proposal: each is applied whole or not at all. */
class ProposalEditingTest {
    @Test
    fun theFixtureIsAValidPlan() {
        assertIs<PlanValidation.Valid>(proposal.validated())
    }

    @Test
    fun removingAWallTakesItsOpeningsAndKeepsTheOthersOnTheirWalls() {
        // The door is on wall 4. Removing wall 2 moves that wall to position 3.
        val withoutSecond = assertNotNull(proposal.withoutWall(2))
        assertEquals(proposal.walls.size - 1, withoutSecond.walls.size)
        assertEquals(listOf(ProposedOpening(3, 0.3, 0.6, OpeningKind.DOOR)), withoutSecond.openings)
        assertEquals(proposal.walls[4], withoutSecond.walls[3])

        // Removing the wall with the door removes the door.
        val withoutDoorWall = assertNotNull(proposal.withoutWall(4))
        assertEquals(emptyList(), withoutDoorWall.openings)
        assertNull(proposal.withoutWall(99))
    }

    @Test
    fun kindsAreChangedAndOpeningsAndColumnsRemoved() {
        assertEquals(
            WallKind.EXTERIOR,
            assertNotNull(proposal.withWallKind(INSIDE_WALL, WallKind.EXTERIOR)).walls[INSIDE_WALL].kind,
        )
        assertEquals(
            OpeningKind.WINDOW,
            assertNotNull(proposal.withOpeningKind(0, OpeningKind.WINDOW)).openings.single().kind,
        )
        assertEquals(emptyList(), assertNotNull(proposal.withoutOpening(0)).openings)
        assertEquals(emptyList(), assertNotNull(proposal.withoutColumn(0)).columns)
        assertNull(proposal.withoutOpening(3))
        assertNull(proposal.withoutColumn(1))
        assertNull(proposal.withWallKind(-1, WallKind.INTERIOR))
    }

    @Test
    fun aWallEndMovesInsideTheBuildingAndNotOutOfIt() {
        val moved = assertNotNull(proposal.withWallEnd(INSIDE_WALL, WallEnd.B, p(0.3, 0.5)))
        assertEquals(p(0.3, 0.5), moved.walls[INSIDE_WALL].b)
        assertEquals(proposal.walls[INSIDE_WALL].a, moved.walls[INSIDE_WALL].a)

        // The missing corner of the L is outside the building: a wall cannot end there.
        assertNull(proposal.withWallEnd(INSIDE_WALL, WallEnd.B, p(0.8, 0.8)))
        // Nor can it shrink to nothing.
        assertNull(proposal.withWallEnd(INSIDE_WALL, WallEnd.B, proposal.walls[INSIDE_WALL].a))
    }

    @Test
    fun aDraggedEndSnapsToACornerOrAnotherWallEndWithinReach() {
        assertEquals(p(0.5, 0.5), proposal.snappedTo(p(0.52, 0.47), reach = 0.05, exceptWall = INSIDE_WALL))
        assertEquals(p(0.3, 0.3), proposal.snappedTo(p(0.3, 0.3), reach = 0.05, exceptWall = INSIDE_WALL))
        // Its own other end is not a target.
        val own = proposal.walls[INSIDE_WALL].a
        assertEquals(own, proposal.snappedTo(own, reach = 0.01, exceptWall = INSIDE_WALL))
    }

    @Test
    fun whatIsUnderAFingerIsTheSmallestThingThere() {
        assertEquals(PlanElement.Column(0), proposal.elementAt(p(0.26, 0.24), reach = 0.04))
        assertEquals(PlanElement.Wall(INSIDE_WALL), proposal.elementAt(p(0.51, 0.25), reach = 0.04))
        // The door is on the bottom-left wall, which runs from (0.5, 1) to (0, 1): 0.3 to 0.6 along it.
        assertEquals(p(0.35, 1.0) to p(0.2, 1.0), proposal.openingEnds(0))
        assertEquals(PlanElement.Opening(0), proposal.elementAt(p(0.28, 0.99), reach = 0.04))
        assertEquals(PlanElement.Wall(4), proposal.elementAt(p(0.45, 0.99), reach = 0.04))
        assertNull(proposal.elementAt(p(0.75, 0.25), reach = 0.04), "The middle of a room is nothing")
    }

    @Test
    fun theEndOfAWallIsFoundOnlyNearThatEnd() {
        assertEquals(WallEnd.A, proposal.wallEndAt(INSIDE_WALL, p(0.5, 0.02), reach = 0.05))
        assertEquals(WallEnd.B, proposal.wallEndAt(INSIDE_WALL, p(0.52, 0.5), reach = 0.05))
        assertNull(proposal.wallEndAt(INSIDE_WALL, p(0.5, 0.25), reach = 0.05))
        assertNull(proposal.wallEndAt(42, p(0.5, 0.0), reach = 0.05))
    }

    @Test
    fun theOwnerAddsAnOpeningWhereTheWallWasTappedAndWidensItIntoAnOpenFront() {
        // The top wall runs from (0, 0) to (1, 0); the owner taps it a third of the way along.
        val added = assertNotNull(proposal.withOpening(0, around = 0.33))
        val opening = added.openings.last()
        assertEquals(0, opening.wallIndex)
        assertEquals(OpeningKind.UNKNOWN, opening.kind)
        assertEquals(0.33 - OPENING_SHARE / 2, opening.from, 1e-9)
        assertEquals(0.33 + OPENING_SHARE / 2, opening.to, 1e-9)
        assertEquals(proposal.openings, added.openings.dropLast(1), "The openings already there are untouched")

        // Near an end it is pushed inside the wall instead of hanging over it.
        val atEnd = assertNotNull(proposal.withOpening(0, around = 0.0)).openings.last()
        assertEquals(0.02, atEnd.from, 1e-9)
        assertNull(proposal.withOpening(99, 0.5))

        // Widened step by step it becomes the whole side, and no more than that.
        var open = added
        repeat(20) { open = open.withOpeningResized(open.openings.lastIndex, OPENING_STEP) ?: open }
        assertEquals(0.0, open.openings.last().from, 1e-9)
        assertEquals(1.0, open.openings.last().to, 1e-9)
        assertEquals(
            OpeningKind.WIDE_OPENING,
            assertNotNull(open.withOpeningKind(open.openings.lastIndex, OpeningKind.WIDE_OPENING)).openings.last().kind,
        )

        // Narrowed, it never shrinks to nothing.
        var narrow = added
        repeat(20) { narrow = narrow.withOpeningResized(narrow.openings.lastIndex, -OPENING_STEP) ?: narrow }
        assertTrue(narrow.openings.last().to - narrow.openings.last().from >= 0.06)
    }

    @Test
    fun aTapIsPlacedAlongItsWall() {
        assertEquals(0.25, proposal.shareAlongWall(0, p(0.25, 0.03)), 1e-9)
        // The inside wall runs downwards from (0.5, 0).
        assertEquals(0.8, proposal.shareAlongWall(INSIDE_WALL, p(0.52, 0.4)), 1e-9)
        assertEquals(1.0, proposal.shareAlongWall(0, p(1.4, 0.0)), 1e-9)
    }

    @Test
    fun aWallAndAColumnAreAddedInsideTheBuildingAndRefusedOutsideIt() {
        val withWall = assertNotNull(proposal.withWall(p(0.0, 0.25), p(0.5, 0.25)))
        assertEquals(WallKind.INTERIOR, withWall.walls.last().kind)
        assertEquals(proposal.walls.size + 1, withWall.walls.size)
        assertEquals(proposal.openings, withWall.openings, "Openings keep pointing at their walls")
        // Across the missing corner of the L, or with no length: not a wall of this building.
        assertNull(proposal.withWall(p(0.25, 0.75), p(0.9, 0.9)))
        assertNull(proposal.withWall(p(0.3, 0.3), p(0.3, 0.3)))

        assertEquals(p(0.75, 0.25), assertNotNull(proposal.withColumn(p(0.75, 0.25))).columns.last())
        assertNull(proposal.withColumn(p(0.75, 0.75)), "The missing corner is outside")
    }

    @Test
    fun movingACornerOfTheOutlineTakesTheWallsOnItAlong() {
        // The inward corner of the L, pulled a little towards the middle.
        val moved = assertNotNull(proposal.withOutlineCorner(3, p(0.55, 0.55)))

        assertEquals(p(0.55, 0.55), moved.outline[3])
        // The two outside walls that met at that corner still meet there.
        assertEquals(p(0.55, 0.55), moved.walls[2].b)
        assertEquals(p(0.55, 0.55), moved.walls[3].a)
        // And so does the inside wall that ended on it.
        assertEquals(p(0.55, 0.55), moved.walls[INSIDE_WALL].b)
        assertEquals(proposal.walls[0], moved.walls[0])

        // A corner dragged across another side would make the outline cross itself.
        assertNull(proposal.withOutlineCorner(3, p(1.2, 0.2)))
        assertNull(proposal.withOutlineCorner(0, p(0.9, 0.9)))
        assertNull(proposal.withOutlineCorner(42, p(0.5, 0.5)))
    }

    @Test
    fun aCornerIsFoundUnderAFingerAndANewWallLandsOnWhatItIsAimedAt() {
        assertEquals(3, proposal.outlineCornerAt(p(0.52, 0.48), reach = 0.05))
        assertNull(proposal.outlineCornerAt(p(0.75, 0.25), reach = 0.05))

        // Near a corner: the corner. Near a side but no corner: the nearest place on that side.
        assertEquals(p(1.0, 0.0), proposal.snappedTo(p(0.97, 0.03), reach = 0.05))
        assertEquals(p(0.25, 0.0), proposal.snappedTo(p(0.25, 0.03), reach = 0.05))
        // Near the inside wall: on it.
        assertEquals(p(0.5, 0.3), proposal.snappedTo(p(0.47, 0.3), reach = 0.05))
        assertEquals(p(0.25, 0.3), proposal.snappedTo(p(0.25, 0.3), reach = 0.05), "In the open, a point stays put")
    }

    @Test
    fun removingAWallNeverLeavesAnAnsweredLengthOnAnotherWall() {
        fun about(
            id: String,
            wall: Int,
        ) = PlanQuestion(id, "How long is this wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = wall)
        val interview =
            assertNotNull(
                PlanInterview()
                    .asking(about("first", 0))
                    ?.asking(about("removed", 2))
                    ?.asking(about("inside", INSIDE_WALL))
                    ?.asking(PlanQuestion("columns", "How many columns?", PlanQuestionKind.COUNT))
                    ?.answering("first", "8")
                    ?.answering("removed", "4")
                    ?.answering("inside", "3"),
            )
        val before = proposal
        val after = assertNotNull(before.withoutWall(2))

        val kept = interview.afterEdit(before, after)

        assertEquals(listOf(0, null, INSIDE_WALL - 1, null), kept.exchanges.map { it.question.wallIndex })
        // Each length is still declared for the very wall it was given for; the removed wall's is for none.
        val was = declaredLengthsOf(drawing, before, interview).associate { it.questionId to setOf(it.a, it.b) }
        val now = declaredLengthsOf(drawing, after, kept).associate { it.questionId to setOf(it.a, it.b) }
        assertEquals(was.getValue("first"), now.getValue("first"))
        assertEquals(was.getValue("inside"), now.getValue("inside"))
        assertFalse("removed" in now)
        // Edits that keep every wall in its place change nothing: a new wall, a kind, a moved end.
        val added = assertNotNull(before.withWall(p(0.0, 0.25), p(0.5, 0.25)))
        assertEquals(interview, interview.afterEdit(before, added))
        assertEquals(interview, interview.afterEdit(before, assertNotNull(before.withWallKind(0, WallKind.INTERIOR))))
    }

    @Test
    fun aBeamIsAddedMovedAndRemovedAndOneOutOfTheBuildingIsRefused() {
        // Along the inside wall: a wall with a beam on top is two things at one place.
        val inside = proposal.walls[INSIDE_WALL]
        val withBeam = assertNotNull(proposal.withBeam(inside.a, inside.b))
        assertEquals(listOf(ProposedBeam(inside.a, inside.b)), withBeam.beams)
        assertEquals(proposal.walls, withBeam.walls, "A beam changes no wall")
        assertEquals(proposal.openings, withBeam.openings)

        val moved = assertNotNull(withBeam.withBeamEnd(0, WallEnd.B, p(0.25, 0.25)))
        assertEquals(p(0.25, 0.25), moved.beams.single().b)
        assertEquals(WallEnd.B, moved.beamEndAt(0, p(0.26, 0.26), 0.05))
        assertNull(moved.beamEndAt(0, p(0.9, 0.9), 0.05))

        // The L has no building in its lower right quarter, and a beam needs a length.
        assertNull(withBeam.withBeamEnd(0, WallEnd.B, p(0.9, 0.9)))
        assertNull(proposal.withBeam(p(0.2, 0.2), p(0.2, 0.2)))
        assertNull(withBeam.withBeamEnd(5, WallEnd.A, p(0.1, 0.1)))

        assertEquals(emptyList(), assertNotNull(withBeam.withoutBeam(0)).beams)
        assertNull(withBeam.withoutBeam(3))
        // The end of a beam lands on a column when one is near, which is where beams go.
        assertEquals(p(0.25, 0.25), proposal.snappedTo(p(0.27, 0.24), 0.05, toColumns = true))
    }

    @Test
    fun whereABeamRunsAlongAWallTappingAgainGoesFromOneToTheOther() {
        val inside = proposal.walls[INSIDE_WALL]
        val both = assertNotNull(proposal.withBeam(inside.a, inside.b))
        val on = p(0.5, 0.3)

        val first = both.elementAt(on, 0.03)
        assertEquals(PlanElement.Wall(INSIDE_WALL), first)
        assertEquals(PlanElement.Beam(0), both.elementAt(on, 0.03, current = first))
        assertEquals(PlanElement.Wall(INSIDE_WALL), both.elementAt(on, 0.03, current = PlanElement.Beam(0)))

        // A beam by itself is found like a wall, and a question's tie to a wall does not follow beams.
        val alone = assertNotNull(proposal.withBeam(p(0.1, 0.8), p(0.4, 0.8)))
        assertEquals(PlanElement.Beam(0), alone.elementAt(p(0.2, 0.81), 0.03))
        val interview =
            assertNotNull(
                PlanInterview().asking(
                    PlanQuestion(
                        "r1-q1",
                        "How long is this wall?",
                        PlanQuestionKind.LENGTH_METRES,
                        wallIndex = INSIDE_WALL,
                    ),
                ),
            )
        assertEquals(interview, interview.afterEdit(both, assertNotNull(both.withoutBeam(0))))
    }
}
