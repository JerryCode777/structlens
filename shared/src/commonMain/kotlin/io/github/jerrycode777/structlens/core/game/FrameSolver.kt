package io.github.jerrycode777.structlens.core.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/*
 * A plane frame solved by the direct stiffness method: three unknowns at each joint (two movements
 * and a turn), a stiffness matrix assembled from the members, and one linear solve for each set of
 * loads. First order and linear elastic: movements are small, a member is as stiff under a large
 * load as under a small one, and nothing yields. It is the method of a first course in structural
 * analysis and is used here for a game; its inputs are game values.
 */

/** A joint of the frame at ([x], [y]), with the movements a support holds still. */
internal class FrameJoint(
    val x: Double,
    val y: Double,
    val fixX: Boolean = false,
    val fixY: Boolean = false,
    val fixTurn: Boolean = false,
)

/**
 * A straight member from joint [a] to joint [b]. With [pinned] it carries only a force along
 * itself, as a bar of a truss does; otherwise it is joined rigidly at both ends and bends.
 * [load] is a weight spread along it, per unit of length, pulling down; only a level member whose
 * [a] is its left end may carry one.
 */
internal class FrameMember(
    val a: Int,
    val b: Int,
    val axialStiffness: Double,
    val bendingStiffness: Double,
    val pinned: Boolean = false,
    val load: Double = 0.0,
)

/** The forces in one member under one set of loads. */
internal class MemberForces(
    /** The force along the member: pulling is positive, pushing negative. */
    val axial: Double,
    /** The largest bending anywhere along the member, as a size. */
    val bending: Double,
    /** The largest force across the member, as a size. It is largest at one of the ends. */
    val shear: Double = 0.0,
)

/**
 * The frame made of [joints] and [members], ready to be solved for any loads: its stiffness matrix
 * is assembled and factorised once. Build it with [frameSystemOf], which returns null for a frame
 * that cannot stand.
 */
internal class FrameSystem(
    private val joints: List<FrameJoint>,
    private val members: List<FrameMember>,
    /** For each of the three unknowns of each joint, its row among the free ones, or -1 when it is held. */
    private val row: IntArray,
    private val size: Int,
    /** The lower factor of the stiffness matrix, row by row. */
    private val factor: DoubleArray,
) {
    /**
     * The movements of every joint under [loads], three numbers for each joint: along x, along y
     * and the turn, anticlockwise. [loads] has the same shape: two forces and a moment at each joint.
     */
    fun solve(loads: DoubleArray): DoubleArray {
        val y = DoubleArray(size)
        for (unknown in row.indices) if (row[unknown] >= 0) y[row[unknown]] = loads[unknown]
        for (i in 0 until size) {
            var sum = y[i]
            for (k in 0 until i) sum -= factor[i * size + k] * y[k]
            y[i] = sum / factor[i * size + i]
        }
        for (i in size - 1 downTo 0) {
            var sum = y[i]
            for (k in i + 1 until size) sum -= factor[k * size + i] * y[k]
            y[i] = sum / factor[i * size + i]
        }
        return DoubleArray(row.size) { unknown -> if (row[unknown] >= 0) y[row[unknown]] else 0.0 }
    }

    /** The loads at the joints that stand for the weight spread along the members, in the shape [solve] takes. */
    fun spreadLoads(): DoubleArray = spreadLoadsOf { members[it].load }

    /** Like [spreadLoads], for the weight [spread] gives each member by its index instead of its own [FrameMember.load]. */
    fun spreadLoadsOf(spread: (Int) -> Double): DoubleArray {
        val loads = DoubleArray(row.size)
        members.forEachIndexed { index, member ->
            val w = spread(index)
            if (w == 0.0) return@forEachIndexed
            val length = lengthOf(member)
            loads[3 * member.a + 1] -= w * length / 2
            loads[3 * member.b + 1] -= w * length / 2
            loads[3 * member.a + 2] -= w * length * length / FIXED_END
            loads[3 * member.b + 2] += w * length * length / FIXED_END
        }
        return loads
    }

    /**
     * The forces at the two ends of member [index] for the movements [moved], along and across the
     * member: push, shear and moment at its start, then at its end. [withSpreadLoad] adds what the
     * weight spread along the member does while its ends are held.
     */
    fun endForces(
        index: Int,
        moved: DoubleArray,
        withSpreadLoad: Boolean,
    ): DoubleArray = endForces(index, moved, if (withSpreadLoad) members[index].load else 0.0)

    /** Like the other [endForces], with [spread] as the weight spread along the member while its ends are held. */
    fun endForces(
        index: Int,
        moved: DoubleArray,
        spread: Double,
    ): DoubleArray {
        val member = members[index]
        val length = lengthOf(member)
        val c = (joints[member.b].x - joints[member.a].x) / length
        val s = (joints[member.b].y - joints[member.a].y) / length
        val local = DoubleArray(DOFS)
        for (end in 0..1) {
            val joint = if (end == 0) member.a else member.b
            val ux = moved[3 * joint]
            val uy = moved[3 * joint + 1]
            local[3 * end] = c * ux + s * uy
            local[3 * end + 1] = -s * ux + c * uy
            local[3 * end + 2] = moved[3 * joint + 2]
        }
        val stiffness = localStiffness(member, length)
        val forces = DoubleArray(DOFS) { i -> (0 until DOFS).sumOf { j -> stiffness[i * DOFS + j] * local[j] } }
        if (spread != 0.0) {
            forces[1] += spread * length / 2
            forces[4] += spread * length / 2
            forces[2] += spread * length * length / FIXED_END
            forces[5] -= spread * length * length / FIXED_END
        }
        return forces
    }

    /**
     * What [endForces] mean inside member [index]: the force along it and the largest bending
     * anywhere on it. [spreadLoad] is the weight spread along it that the end forces include.
     */
    fun forcesIn(
        index: Int,
        ends: DoubleArray,
        spreadLoad: Double,
    ): MemberForces {
        val member = members[index]
        if (member.pinned) return MemberForces(ends[3], 0.0, 0.0)
        val length = lengthOf(member)

        // Sagging is positive: the moment at a distance from the start, from the forces at the start.
        fun momentAt(distance: Double) = -ends[2] + ends[1] * distance - spreadLoad * distance * distance / 2
        var bending = maxOf(abs(momentAt(0.0)), abs(momentAt(length)))
        if (spreadLoad != 0.0) {
            val turning = ends[1] / spreadLoad
            if (turning > 0.0 && turning < length) bending = maxOf(bending, abs(momentAt(turning)))
        }
        return MemberForces(ends[3], bending, maxOf(abs(ends[1]), abs(ends[4])))
    }

    fun lengthOf(member: FrameMember): Double =
        hypot(joints[member.b].x - joints[member.a].x, joints[member.b].y - joints[member.a].y)

    companion object {
        const val DOFS = 6
        const val FIXED_END = 12.0
    }
}

/**
 * The system of [joints] and [members], or null when it cannot stand: some part of it can move
 * without anything resisting, which the factorisation meets as a pivot that is not positive. A
 * joint no member reaches is left out; a joint only pinned members reach cannot be turned by them
 * and its turn is left out too.
 */
internal fun frameSystemOf(
    joints: List<FrameJoint>,
    members: List<FrameMember>,
): FrameSystem? {
    val reached = BooleanArray(joints.size)
    val bends = BooleanArray(joints.size)
    for (member in members) {
        reached[member.a] = true
        reached[member.b] = true
        if (!member.pinned) {
            bends[member.a] = true
            bends[member.b] = true
        }
    }
    val row = IntArray(3 * joints.size) { -1 }
    var size = 0
    joints.forEachIndexed { index, joint ->
        if (!reached[index]) return@forEachIndexed
        if (!joint.fixX) row[3 * index] = size++
        if (!joint.fixY) row[3 * index + 1] = size++
        if (!joint.fixTurn && bends[index]) row[3 * index + 2] = size++
    }
    val matrix = DoubleArray(size * size)
    for (member in members) {
        val length = hypot(joints[member.b].x - joints[member.a].x, joints[member.b].y - joints[member.a].y)
        if (length <= 0.0) return null
        val c = (joints[member.b].x - joints[member.a].x) / length
        val s = (joints[member.b].y - joints[member.a].y) / length
        val local = localStiffness(member, length)
        // The turn from the frame's directions to the member's own, for one end; both ends are alike.
        val turn = doubleArrayOf(c, s, 0.0, -s, c, 0.0, 0.0, 0.0, 1.0)
        val unknowns = IntArray(FrameSystem.DOFS) { if (it < 3) 3 * member.a + it else 3 * member.b + it - 3 }
        for (i in 0 until FrameSystem.DOFS) {
            val ri = row[unknowns[i]]
            if (ri < 0) continue
            for (j in 0 until FrameSystem.DOFS) {
                val rj = row[unknowns[j]]
                if (rj < 0) continue
                var value = 0.0
                for (p in 0 until 3) {
                    for (q in 0 until 3) {
                        val k = local[(3 * (i / 3) + p) * FrameSystem.DOFS + 3 * (j / 3) + q]
                        if (k != 0.0) value += turn[3 * p + i % 3] * k * turn[3 * q + j % 3]
                    }
                }
                matrix[ri * size + rj] += value
            }
        }
    }
    var largest = 0.0
    for (i in 0 until size) largest = maxOf(largest, matrix[i * size + i])
    // Cholesky: the matrix of a frame that stands is positive definite, and only such a matrix gets through.
    for (i in 0 until size) {
        for (j in 0..i) {
            var sum = matrix[i * size + j]
            for (k in 0 until j) sum -= matrix[i * size + k] * matrix[j * size + k]
            if (i == j) {
                if (sum <= largest * SINGULAR) return null
                matrix[i * size + i] = sqrt(sum)
            } else {
                matrix[i * size + j] = sum / matrix[j * size + j]
            }
        }
    }
    return FrameSystem(joints, members, row, size, matrix)
}

/** The stiffness of [member] in its own directions, six by six, row by row. */
private fun localStiffness(
    member: FrameMember,
    length: Double,
): DoubleArray {
    val k = DoubleArray(FrameSystem.DOFS * FrameSystem.DOFS)

    fun set(
        i: Int,
        j: Int,
        value: Double,
    ) {
        k[i * FrameSystem.DOFS + j] = value
        k[j * FrameSystem.DOFS + i] = value
    }
    val axial = member.axialStiffness / length
    set(0, 0, axial)
    set(3, 3, axial)
    set(0, 3, -axial)
    if (member.pinned) return k
    val ei = member.bendingStiffness
    val shear = 12 * ei / (length * length * length)
    val couple = 6 * ei / (length * length)
    set(1, 1, shear)
    set(4, 4, shear)
    set(1, 4, -shear)
    set(1, 2, couple)
    set(1, 5, couple)
    set(2, 4, -couple)
    set(4, 5, -couple)
    set(2, 2, 4 * ei / length)
    set(5, 5, 4 * ei / length)
    set(2, 5, 2 * ei / length)
    return k
}

/** A pivot smaller than this share of the largest stiffness is a part that can move freely. */
private const val SINGULAR = 1e-9
