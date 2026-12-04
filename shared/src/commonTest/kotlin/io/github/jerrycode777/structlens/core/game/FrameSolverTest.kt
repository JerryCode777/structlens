package io.github.jerrycode777.structlens.core.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The frame solver against cases whose answers are in every textbook of structural analysis. */
class FrameSolverTest {
    private fun near(
        expected: Double,
        actual: Double,
        what: String,
    ) = assertTrue(abs(expected - actual) <= 1e-7 * maxOf(1.0, abs(expected)), "$what: expected $expected, got $actual")

    private fun loads(
        joints: Int,
        vararg at: Pair<Int, Double>,
    ) = DoubleArray(3 * joints).also { for ((unknown, value) in at) it[unknown] = value }

    @Test
    fun aCantileverWithALoadAtItsTip() {
        val length = 4.0
        val ei = 100.0
        val load = 2.0
        val joints = listOf(FrameJoint(0.0, 0.0, fixX = true, fixY = true, fixTurn = true), FrameJoint(length, 0.0))
        val system = assertNotNull(frameSystemOf(joints, listOf(FrameMember(0, 1, 1_000.0, ei))))
        val moved = system.solve(loads(2, 4 to -load))

        near(-load * length * length * length / (3 * ei), moved[4], "tip deflection PL³/3EI")
        near(-load * length * length / (2 * ei), moved[5], "tip rotation PL²/2EI")
        val forces = system.forcesIn(0, system.endForces(0, moved, withSpreadLoad = true), 0.0)
        near(load * length, forces.bending, "moment at the support PL")
        near(0.0, forces.axial, "no force along it")
    }

    @Test
    fun aCantileverPulledAlongItselfStretchesByPLOverEA() {
        val joints = listOf(FrameJoint(0.0, 0.0, fixX = true, fixY = true, fixTurn = true), FrameJoint(0.0, 3.0))
        val system = assertNotNull(frameSystemOf(joints, listOf(FrameMember(0, 1, 600.0, 50.0))))
        val moved = system.solve(loads(2, 4 to 12.0))

        near(12.0 * 3.0 / 600.0, moved[4], "stretch PL/EA")
        near(12.0, system.forcesIn(0, system.endForces(0, moved, true), 0.0).axial, "tension P")
        val pushed = system.solve(loads(2, 4 to -12.0))
        near(-12.0, system.forcesIn(0, system.endForces(0, pushed, true), 0.0).axial, "compression is negative")
    }

    @Test
    fun aBeamOnTwoSupportsUnderASpreadLoad() {
        val span = 6.0
        val ei = 400.0
        val w = 2.0
        val joints =
            listOf(
                FrameJoint(0.0, 0.0, fixX = true, fixY = true),
                FrameJoint(span / 2, 0.0),
                FrameJoint(span, 0.0, fixY = true),
            )
        val members = listOf(FrameMember(0, 1, 1_000.0, ei, load = w), FrameMember(1, 2, 1_000.0, ei, load = w))
        val system = assertNotNull(frameSystemOf(joints, members))
        val moved = system.solve(system.spreadLoads())

        near(-5 * w * span * span * span * span / (384 * ei), moved[4], "midspan deflection 5wL⁴/384EI")
        for (member in members.indices) {
            val forces = system.forcesIn(member, system.endForces(member, moved, withSpreadLoad = true), w)
            near(w * span * span / 8, forces.bending, "largest moment wL²/8, member $member")
        }
        // As one member the largest moment is inside it, away from both ends.
        val whole = listOf(joints[0], joints[2])
        val single = assertNotNull(frameSystemOf(whole, listOf(FrameMember(0, 1, 1_000.0, ei, load = w))))
        val turned = single.solve(single.spreadLoads())
        near(w * span * span / 8, single.forcesIn(0, single.endForces(0, turned, true), w).bending, "wL²/8 inside")
        near(-w * span * span * span / (24 * ei), turned[2], "end rotation wL³/24EI")
    }

    @Test
    fun aBeamHeldAtBothEndsUnderASpreadLoad() {
        val span = 4.0
        val w = 3.0
        val held = { x: Double -> FrameJoint(x, 0.0, fixX = true, fixY = true, fixTurn = true) }
        val system =
            assertNotNull(frameSystemOf(listOf(held(0.0), held(span)), listOf(FrameMember(0, 1, 1e3, 1e2, load = w))))
        val moved = system.solve(system.spreadLoads())
        val ends = system.endForces(0, moved, withSpreadLoad = true)

        near(w * span / 2, ends[1], "each support carries half")
        near(w * span * span / 12, system.forcesIn(0, ends, w).bending, "moment at the ends wL²/12")
    }

    @Test
    fun aPortalFramePushedSidewaysWithABeamThatDoesNotBend() {
        val height = 3.0
        val ei = 200.0
        val push = 10.0
        val foot = { x: Double -> FrameJoint(x, 0.0, fixX = true, fixY = true, fixTurn = true) }
        val joints = listOf(foot(0.0), foot(5.0), FrameJoint(0.0, height), FrameJoint(5.0, height))
        val members =
            listOf(
                FrameMember(0, 2, 1e7, ei),
                FrameMember(1, 3, 1e7, ei),
                FrameMember(2, 3, 1e7, 1e7),
            )
        val system = assertNotNull(frameSystemOf(joints, members))
        val moved = system.solve(loads(4, 6 to push))

        val sway = push * height * height * height / (24 * ei)
        assertTrue(abs(moved[6] - sway) < 1e-3 * sway, "sway Hh³/24EI: ${moved[6]} against $sway")
        for (column in 0..1) {
            val bending = system.forcesIn(column, system.endForces(column, moved, true), 0.0).bending
            assertTrue(abs(bending - push * height / 4) < 1e-3 * push * height / 4, "column moment Hh/4: $bending")
        }
    }

    @Test
    fun aPortalFrameIsSofterWithABeamThatBendsAndStatesItsForcesInBalance() {
        val foot = { x: Double -> FrameJoint(x, 0.0, fixX = true, fixY = true, fixTurn = true) }
        val joints = listOf(foot(0.0), foot(4.0), FrameJoint(0.0, 3.0), FrameJoint(4.0, 3.0))

        fun sway(beam: Double): Double {
            val members =
                listOf(FrameMember(0, 2, 1e5, 200.0), FrameMember(1, 3, 1e5, 200.0), FrameMember(2, 3, 1e5, beam))
            return assertNotNull(frameSystemOf(joints, members)).solve(loads(4, 6 to 10.0))[6]
        }
        assertTrue(sway(50.0) > sway(200.0) && sway(200.0) > sway(1e6))

        val members =
            listOf(FrameMember(0, 2, 1e5, 200.0), FrameMember(1, 3, 1e5, 200.0), FrameMember(2, 3, 1e5, 200.0))
        val system = assertNotNull(frameSystemOf(joints, members))
        val moved = system.solve(loads(4, 6 to 10.0))
        // The two columns share the whole push between them, and lift and press by the same amount.
        val ends = (0..1).map { system.endForces(it, moved, true) }
        near(10.0, abs(ends[0][1]) + abs(ends[1][1]), "the shears of the columns add up to the push")
        near(0.0, ends[0][0] + ends[1][0], "one column is pulled as much as the other is pushed")
    }

    @Test
    fun aSquareOfPinnedBarsCannotStandUntilADiagonalBracesIt() {
        val pin = { x: Double -> FrameJoint(x, 0.0, fixX = true, fixY = true) }
        val joints = listOf(pin(0.0), pin(4.0), FrameJoint(0.0, 3.0), FrameJoint(4.0, 3.0))
        val bars =
            listOf(
                FrameMember(0, 2, 1e4, 0.0, pinned = true),
                FrameMember(1, 3, 1e4, 0.0, pinned = true),
                FrameMember(2, 3, 1e4, 0.0, pinned = true),
            )
        assertNull(frameSystemOf(joints, bars), "four pinned bars are a mechanism")

        val braced = bars + FrameMember(0, 3, 1e4, 0.0, pinned = true)
        val system = assertNotNull(frameSystemOf(joints, braced))
        val moved = system.solve(loads(4, 6 to 8.0))
        // The diagonal takes the whole push, as a pull along itself: H over the cosine of its slope.
        val diagonal = system.forcesIn(3, system.endForces(3, moved, true), 0.0)
        near(8.0 * hypot(4.0, 3.0) / 4.0, diagonal.axial, "diagonal H/cos")
        near(0.0, diagonal.bending, "a pinned bar does not bend")
    }

    @Test
    fun whatCannotStandIsRefusedAndNeverSolved() {
        val foot = FrameJoint(0.0, 0.0, fixX = true, fixY = true, fixTurn = true)
        // A column pinned at its foot with nothing else: it can fall over.
        val pinned = FrameJoint(0.0, 0.0, fixX = true, fixY = true)
        assertNull(frameSystemOf(listOf(pinned, FrameJoint(0.0, 3.0)), listOf(FrameMember(0, 1, 1e3, 1e2))))
        assertNotNull(frameSystemOf(listOf(foot, FrameJoint(0.0, 3.0)), listOf(FrameMember(0, 1, 1e3, 1e2))))
        // A beam in the air, joined to nothing that stands.
        val floating =
            listOf(foot, FrameJoint(0.0, 3.0), FrameJoint(2.0, 5.0), FrameJoint(4.0, 5.0))
        assertNull(frameSystemOf(floating, listOf(FrameMember(0, 1, 1e3, 1e2), FrameMember(2, 3, 1e3, 1e2))))
        // A joint nothing reaches is simply not part of the frame.
        val spare = listOf(foot, FrameJoint(0.0, 3.0), FrameJoint(9.0, 9.0))
        val system = assertNotNull(frameSystemOf(spare, listOf(FrameMember(0, 1, 1e3, 1e2))))
        assertEquals(0.0, system.solve(loads(3, 3 to 1.0))[6])
    }

    @Test
    fun aSlantedMemberGivesTheSameAnswerAsALevelOne() {
        // The same cantilever turned by a 3-4-5 slope: the tip moves across the member by PL³/3EI.
        val joints = listOf(FrameJoint(0.0, 0.0, fixX = true, fixY = true, fixTurn = true), FrameJoint(3.0, 4.0))
        val system = assertNotNull(frameSystemOf(joints, listOf(FrameMember(0, 1, 1e4, 100.0))))
        // A unit load across the member: (-4/5, 3/5).
        val moved = system.solve(loads(2, 3 to -0.8, 4 to 0.6))
        val across = -0.8 * moved[3] + 0.6 * moved[4]
        near(125.0 / 300.0, across, "deflection across the member")
        near(0.0, 0.6 * moved[3] + 0.8 * moved[4], "nothing along it")
    }
}
