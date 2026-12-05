package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.BuildingRunStep
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.GridNode
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.features.game.GamePlayback
import io.github.jerrycode777.structlens.features.game.PhaseMark
import kotlin.math.abs
import kotlin.math.max

/**
 * A building's test, step by step, as the screens draw it: every node's movement made larger by one
 * honest factor, the use of every part, and the parts already broken. The factor follows the same
 * rule as the elevation levels ([GamePlayback.exaggerationFor]): a building that works lightly is
 * drawn nearly still, and only one near its limit, or one that broke, is seen to move much.
 */
internal class BuildingPlayback(
    val run: BuildingRun,
) {
    val steps: List<BuildingRunStep> = run.steps

    /** How many times larger than solved the movements are drawn: a whole number, at least 1. */
    val exaggeration: Int =
        GamePlayback.exaggerationFor(
            widest =
                steps.maxOfOrNull { step ->
                    step.shifts.maxOfOrNull { max(abs(it.dx), max(abs(it.dy), abs(it.dz))) }
                        ?: 0.0
                }
                    ?: 0.0,
            hardestUse = run.hardestUse,
            broke = run.breaks.isNotEmpty(),
        )

    private val shiftsAt = steps.map { step -> step.shifts.associateBy { it.at } }

    /** The step at [index], clamped to the test. */
    fun step(index: Int): BuildingRunStep? = steps.getOrNull(index.coerceIn(0, steps.lastIndex.coerceAtLeast(0)))

    /**
     * Where [node] has moved at step [index], drawn on the frame of [line]: along the line and up, in
     * cells, already made larger. A movement across the line is not seen in its frame.
     */
    fun shiftOn(
        line: FrameLine,
        index: Int,
        node: GridNode,
    ): Pair<Float, Float> {
        val shift =
            shiftsAt.getOrNull(index.coerceIn(0, shiftsAt.lastIndex.coerceAtLeast(0)))?.get(node) ?: return 0f to 0f
        val along = if (line.axis == Axis.X) shift.dx else shift.dy
        return (along * exaggeration).toFloat() to (shift.dz * exaggeration).toFloat()
    }

    /** The share of its strength each part used at step [index]. */
    fun useAt(index: Int): Map<String, Double> = step(index)?.use.orEmpty()

    /** The parts broken by the end of step [index]. */
    fun brokenAt(index: Int): Set<String> {
        val loadStep = step(index)?.loadStep ?: return emptySet()
        return run.breaks
            .filter { it.loadStep <= loadStep }
            .map { it.partId }
            .toSet()
    }

    /** The direction a sideways load comes along at step [index], or null for the weight and the people. */
    fun directionAt(index: Int): Axis? =
        step(index)?.takeIf { it.phase == RunPhase.WIND || it.phase == RunPhase.QUAKE }?.direction

    /** The loads of the test in their order, each sideways one once along each way it came: the pictures of its strip. */
    val marks: List<PhaseMark> = steps.map { PhaseMark(it.phase, it.direction) }.distinct()

    /** Which of [marks] is under way at step [index]. */
    fun markAt(index: Int): Int = step(index)?.let { marks.indexOf(PhaseMark(it.phase, it.direction)) } ?: 0

    companion object {
        /** How long each step of a test is shown. */
        const val STEP_MILLIS = 450
    }
}
