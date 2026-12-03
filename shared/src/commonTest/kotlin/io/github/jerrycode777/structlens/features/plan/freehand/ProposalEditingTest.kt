package io.github.jerrycode777.structlens.features.plan.freehand

import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanValidation
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.INSIDE_WALL
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.p
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures.proposal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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
}
