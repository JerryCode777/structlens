package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.CollapseKind
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GameRun
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.RunPhase
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * A test of the game played back as a film: where every joint is at a moment, how hard every part
 * works, which parts have broken, and, after a structure that could not stand, its fall.
 *
 * What comes from the test is shown as the test found it, except that movements are drawn LARGER
 * than solved, by [GamePlayback.exaggeration], which the screen states: a structure that holds
 * moves too little to be seen. The fall, the dust and the shake of the picture are decoration.
 *
 * The film is plain arrays advanced by [GamePlayback.advance]; nothing is allocated per frame.
 */
class GamePlayback(
    val level: GameLevel,
    val parts: List<GamePart>,
    val run: GameRun,
    /** True to leave out what only decorates: the shake of the picture, the dust and the fall. */
    private val calm: Boolean = false,
) {
    /** Every joint of the structure, in the order of the arrays below. */
    val joints: List<GridPoint> = parts.flatMap { it.shownCorners() }.distinct()
    private val jointIndex = joints.withIndex().associate { (index, joint) -> joint to index }
    private val partIndex = parts.withIndex().associate { (index, part) -> part.id to index }
    private val stepCount = run.steps.size

    private val stepDx = Array(stepCount) { FloatArray(joints.size) }
    private val stepDy = Array(stepCount) { FloatArray(joints.size) }
    private val stepUse = Array(stepCount) { FloatArray(parts.size) }

    /** For each part, the step at whose end it broke, or -1. */
    private val brokeAtStep = IntArray(parts.size) { -1 }

    /**
     * How many times larger than solved the movements are drawn: a whole number, at least 1, chosen
     * so that the widest movement of the test is about [SHOWN_MOVE] of a cell on screen.
     */
    val exaggeration: Int

    /** Where each joint is now, as a movement from its place on the grid, in cells, already exaggerated. */
    val dx = FloatArray(joints.size)
    val dy = FloatArray(joints.size)

    /** How hard each part works now, as a share of its strength; meaningless once it has broken. */
    val use = FloatArray(parts.size)

    /** For each part, the seconds since it broke, or a negative number while it is whole. */
    val brokenFor = FloatArray(parts.size) { -1f }

    var millis = 0f
        private set

    /** The step of the timeline on screen, from 0; the last one once the film is past its end. */
    var step = 0
        private set

    /** True while the step on screen is one of the ground shaking. */
    val shaking: Boolean get() = stepCount > 0 && run.steps[step].phase == RunPhase.SHAKE

    /** How far the ground is drawn to the side now, in cells: the shaking of the level, for the eye only. */
    var groundShift = 0f
        private set

    /** How far the whole picture is thrown off now, in cells: the jolt of a break. Decoration. */
    var joltX = 0f
        private set
    var joltY = 0f
        private set

    /** The fall, once a structure that could not stand has begun to fall. Decoration: see GameFall.kt. */
    var fall: FallSimulation? = null
        private set

    /** The dust thrown up by a break. Decoration. */
    val dust = GameDust(seedOf(level, parts))

    private var joltFor = -1f
    private var fallSeconds = 0f
    private var fallOwed = 0f

    /** True once there is nothing more to show: the result can be told. */
    var finished = false
        private set

    private val collapses = run.outcome == RunOutcome.COLLAPSES
    private val endMillis = stepCount * GameRun.STEP_MILLIS.toFloat()

    init {
        var widest = 0.0
        run.steps.forEachIndexed { s, runStep ->
            for (shift in runStep.shifts) {
                val joint = jointIndex[shift.at] ?: continue
                stepDx[s][joint] = shift.dx.toFloat()
                stepDy[s][joint] = shift.dy.toFloat()
                widest = max(widest, max(abs(shift.dx), abs(shift.dy)))
            }
            for ((id, share) in runStep.use) partIndex[id]?.let { stepUse[s][it] = share.toFloat() }
            runStep.broke?.let { broke ->
                partIndex[broke.partId]?.let {
                    if (brokeAtStep[it] <
                        0
                    ) {
                        brokeAtStep[it] = s
                    }
                }
            }
        }
        exaggeration = if (widest <= 0.0) 1 else (SHOWN_MOVE / widest).roundToInt().coerceIn(1, MOST_EXAGGERATION)
        if (stepCount == 0) finished = true
    }

    /** The place of [joint] in [dx] and [dy], or -1 when the structure has no such joint. */
    fun indexOf(joint: GridPoint): Int = jointIndex[joint] ?: -1

    /** Moves the film on by [deltaMillis]. */
    fun advance(deltaMillis: Float) {
        if (finished || deltaMillis <= 0f) return
        val before = millis
        millis += deltaMillis
        val seconds = deltaMillis / MILLIS
        if (millis < endMillis || before < endMillis) pose(before)
        for (i in brokenFor.indices) if (brokenFor[i] >= 0f) brokenFor[i] += seconds
        jolt(seconds)
        dust.step(seconds)
        if (millis >= endMillis) afterTheTest(seconds)
    }

    /** Runs the film to its end at once, as when the player skips it or asked for less motion. */
    fun skipToEnd() {
        var guard = 0
        while (!finished && guard++ < SKIP_LIMIT) advance(SKIP_STEP_MILLIS)
    }

    private fun pose(before: Float) {
        val at = (millis / GameRun.STEP_MILLIS).toInt().coerceAtMost(stepCount - 1)
        val into = ((millis - at * GameRun.STEP_MILLIS) / GameRun.STEP_MILLIS).coerceIn(0f, 1f)
        // Each step is reached in the first part of its time and then held, so a break is seen to follow it.
        val t = eased((into / MOVE_SHARE).coerceAtMost(1f))
        step = at
        for (j in dx.indices) {
            val fromX = if (at == 0) 0f else stepDx[at - 1][j]
            val fromY = if (at == 0) 0f else stepDy[at - 1][j]
            dx[j] = (fromX + (stepDx[at][j] - fromX) * t) * exaggeration
            dy[j] = (fromY + (stepDy[at][j] - fromY) * t) * exaggeration
        }
        for (p in use.indices) {
            val from = if (at == 0) 0f else stepUse[at - 1][p]
            use[p] = from + (stepUse[at][p] - from) * t
        }
        val shake = run.steps[at].shake.toFloat()
        groundShift = if (calm) 0f else -shake * GROUND_SWING * sin(into * TURN)
        // The steps whose end was passed since the last frame: their breaks happen now.
        val firstEnded = (before / GameRun.STEP_MILLIS).toInt()
        val lastEnded = (millis / GameRun.STEP_MILLIS).toInt().coerceAtMost(stepCount)
        for (ended in firstEnded until lastEnded) breakAtEndOf(ended)
    }

    private fun breakAtEndOf(ended: Int) {
        for (p in brokeAtStep.indices) {
            if (brokeAtStep[p] != ended || brokenFor[p] >= 0f) continue
            brokenFor[p] = 0f
            if (calm) continue
            joltFor = 0f
            val part = parts[p]
            val a = indexOf(part.a)
            val b = indexOf(part.b)
            dust.burst((part.a.x + dx[a] + part.b.x + dx[b]) / 2f, (part.a.y + dy[a] + part.b.y + dy[b]) / 2f)
        }
    }

    private fun jolt(seconds: Float) {
        if (joltFor < 0f) return
        joltFor += seconds
        val fade = exp(-joltFor * JOLT_FADE)
        joltX = JOLT_SIZE * fade * sin(joltFor * JOLT_RATE)
        joltY = JOLT_SIZE * HALF * fade * cos(joltFor * JOLT_RATE * JOLT_SKEW)
        if (fade < JOLT_END) {
            joltFor = -1f
            joltX = 0f
            joltY = 0f
        }
    }

    private fun afterTheTest(seconds: Float) {
        groundShift = 0f
        if (!collapses || calm) {
            // A structure that held is looked at for a moment; one that fell, without the fall, likewise.
            if (millis >= endMillis + HOLD_MILLIS && joltFor < 0f) finished = true
            return
        }
        val falling = fall ?: startFall()
        fallOwed += seconds
        while (fallOwed >= FALL_STEP_SECONDS) {
            falling.step()
            fallOwed -= FALL_STEP_SECONDS
        }
        fallSeconds += seconds
        val still = falling.unrest < AT_REST && fallSeconds > LEAST_FALL_SECONDS
        if (still || fallSeconds > MOST_FALL_SECONDS) finished = true
    }

    private fun startFall(): FallSimulation {
        val broken = run.breaks.mapTo(HashSet()) { it.partId }
        val whole = run.collapse == CollapseKind.OVERWHELMED
        val started = fallOf(level, parts, run.steps.lastOrNull(), broken, exaggeration.toFloat(), whole)
        fall = started
        joltFor = 0f
        return started
    }

    private fun eased(t: Float): Float = t * t * (3f - 2f * t)

    companion object {
        /** The widest movement of a test, as it is drawn, in cells. */
        const val SHOWN_MOVE = 0.4
        private const val MOST_EXAGGERATION = 40
        private const val MOVE_SHARE = 0.7f
        private const val MILLIS = 1000f
        private const val TURN = 6.2831855f
        private const val GROUND_SWING = 0.5f
        private const val HOLD_MILLIS = 700f
        private const val JOLT_SIZE = 0.12f
        private const val JOLT_FADE = 9f
        private const val JOLT_RATE = 55f
        private const val JOLT_SKEW = 1.3f
        private const val JOLT_END = 0.03f
        private const val HALF = 0.5f
        private const val AT_REST = 0.002f
        private const val LEAST_FALL_SECONDS = 1.2f
        private const val MOST_FALL_SECONDS = 4f
        private const val SKIP_STEP_MILLIS = 16f
        private const val SKIP_LIMIT = 4_000

        private fun seedOf(
            level: GameLevel,
            parts: List<GamePart>,
        ): Int =
            parts.fold(level.id.hashCode()) { seed, part ->
                seed * 31 + part.id.hashCode() + part.a.x * 7 +
                    part.b.y
            }
    }
}

/** The corners a part is drawn between: its two ends, or the four corners of a wall. */
internal fun GamePart.shownCorners(): List<GridPoint> =
    if (type.kind == PartKind.WALL) listOf(a, GridPoint(b.x, a.y), b, GridPoint(a.x, b.y)) else listOf(a, b)

/**
 * A fixed pool of specks of dust, in cells with y up. Decoration. Where they fly is drawn from a
 * sequence that starts at [seed], so the same test always throws the same dust.
 */
class GameDust(
    seed: Int,
) {
    val x = FloatArray(SPECKS)
    val y = FloatArray(SPECKS)
    private val vx = FloatArray(SPECKS)
    private val vy = FloatArray(SPECKS)

    /** How much of each speck is left, from 1 down to 0, where it is gone. */
    val life = FloatArray(SPECKS)
    private var next = 0
    private var state = seed

    /** Throws a handful from ([atX], [atY]). */
    fun burst(
        atX: Float,
        atY: Float,
    ) {
        repeat(HANDFUL) {
            val i = next
            next = (next + 1) % SPECKS
            x[i] = atX
            y[i] = atY
            vx[i] = (random() - HALF) * SPREAD
            vy[i] = random() * RISE
            life[i] = 1f
        }
    }

    fun step(seconds: Float) {
        for (i in life.indices) {
            if (life[i] <= 0f) continue
            x[i] += vx[i] * seconds
            y[i] += vy[i] * seconds
            vy[i] -= SETTLE * seconds
            if (y[i] < 0f) y[i] = 0f
            life[i] -= seconds / SECONDS_OF_LIFE
        }
    }

    /** The next number between 0 and 1 of a fixed sequence. */
    private fun random(): Float {
        state = state * LCG_A + LCG_C
        return ((state ushr SHIFT) and MASK) / (MASK + 1).toFloat()
    }

    companion object {
        const val SPECKS = 64
        private const val HANDFUL = 9
        private const val HALF = 0.5f
        private const val SPREAD = 3.2f
        private const val RISE = 2.4f
        private const val SETTLE = 5f
        private const val SECONDS_OF_LIFE = 0.9f
        private const val LCG_A = 1_103_515_245
        private const val LCG_C = 12_345
        private const val SHIFT = 8
        private const val MASK = 0xFFFF
    }
}
