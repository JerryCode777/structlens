package io.github.jerrycode777.structlens.features.game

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
import kotlin.math.floor
import kotlin.math.max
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
    /** True to leave out what only decorates: the shake of the picture, the dust, the people, the wind and the fall. */
    val calm: Boolean = false,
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
     * How many times larger than solved the movements are drawn: a whole number, at least 1. It is
     * chosen so the drawing tells the truth about danger: a structure whose hardest part worked
     * lightly barely moves on screen, and the widest movement grows towards [SHOWN_MOST] of a cell
     * only as the hardest part nears its strength. A standing building is never drawn bent into a
     * shape that looks failed.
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

    /** The share of the people who have come in now, 0 to 1, as the test has them. */
    var live = 0f
        private set

    /** The share of the level's wind blowing now, 0 to 1, as the test has it. */
    var wind = 0f
        private set

    /**
     * The people of the test, one for each place on a floor that carries people: on which floor and
     * where on it they stand, in the order they come in. Decoration: the engine knows only how many.
     */
    val people: List<Visitor> = visitorsOf(level)

    /** For each person, the millis of the film when they came in, or a negative number while they have not. */
    val cameIn = FloatArray(people.size) { -1f }

    /** How far the people have got in leaving before a fall, from 0 to 1. */
    var fled = 0f
        private set

    /** The step of the timeline on screen, from 0; the last one once the film is past its end. */
    var step = 0
        private set

    /** True while the step on screen is one of the ground shaking. */
    val shaking: Boolean get() = stepCount > 0 && run.steps[step].phase == RunPhase.QUAKE

    /** How far the ground is drawn to the side now, in cells: the shaking of the level, for the eye only. */
    var groundShift = 0f
        private set

    /**
     * How far the whole scene sways with the shaking ground now, in cells: a share of [groundShift],
     * so it grows as the shaking does. Decoration.
     */
    val cameraShift: Float get() = groundShift * CAMERA_SHARE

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
    private var fallOwed = 0f
    private var restedFor = 0f
    private var joltsLeft = LANDING_JOLTS

    /** How long the fall has gone on, in seconds: what fell fades a little as it lies there. */
    var fallSeconds = 0f
        private set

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
        exaggeration = exaggerationFor(widest, run.hardestUse, broke = run.breaks.isNotEmpty())
        // A test with nothing to show is over at once, unless it ends in a fall, which is still to be seen.
        if (stepCount == 0 && run.outcome != RunOutcome.COLLAPSES) finished = true
    }

    /** The part with [id], or null. */
    fun partOf(id: String?): GamePart? = partIndex[id]?.let { parts[it] }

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
        val here = run.steps[at]
        val before0 = if (at == 0) null else run.steps[at - 1]
        live = ((before0?.live ?: 0.0) + (here.live - (before0?.live ?: 0.0)) * t).toFloat()
        wind = ((before0?.wind ?: 0.0) + (here.wind - (before0?.wind ?: 0.0)) * t).toFloat()
        // The people the share has let in so far, each once, at the moment they first count.
        val inside = (live * people.size + PEOPLE_SLACK).toInt().coerceAtMost(people.size)
        for (k in 0 until inside) if (cameIn[k] < 0f) cameIn[k] = millis
        val shake = here.shake.toFloat()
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
            if (!collapses && !calm) settle()
            // A structure that held is looked at for a moment; one that fell, without the fall, likewise.
            if (millis >= endMillis + HOLD_MILLIS && joltFor < 0f) finished = true
            return
        }
        // Before a building comes down the people on it leave it, running to the nearer side.
        if (fall == null && people.isNotEmpty() && cameIn.any { it >= 0f } && fled < 1f) {
            fled = (fled + seconds / FLEE_SECONDS).coerceAtMost(1f)
            return
        }
        val falling = fall ?: startFall()
        fallOwed += seconds
        while (fallOwed >= FALL_STEP_SECONDS) {
            falling.step()
            fallOwed -= FALL_STEP_SECONDS
            for (i in 0 until falling.impacts) landed(falling.impactX[i], falling.impactY[i], falling.impactSpeed[i])
        }
        fallSeconds += seconds
        if (falling.finished) {
            restedFor += seconds
            // What fell is looked at for a moment before the result is told.
            if (restedFor >= REST_SECONDS && joltFor < 0f) finished = true
        }
    }

    /** Something hit the ground: dust along it, and for the first hard landings a jolt of the picture. */
    private fun landed(
        atX: Float,
        atY: Float,
        speed: Float,
    ) {
        dust.puff(atX, atY, speed)
        if (speed >= HARD_LANDING && joltsLeft > 0 && joltFor < 0f) {
            joltsLeft--
            joltFor = 0f
        }
    }

    /**
     * A structure that held comes back from the last push of the test to where its weight alone
     * leaves it, swinging a little less each time: the moment before the stars. Decoration: the
     * test solved no such movement.
     */
    private fun settle() {
        if (stepCount == 0) return
        val since = (millis - endMillis) / SETTLE_MILLIS
        val t = since.coerceIn(0f, 1f)
        // From the last pose to the first, with a swing that dies out.
        val swing = exp(-t * SETTLE_FADE) * cos(t * SETTLE_TURNS * TURN)
        val last = stepCount - 1
        for (j in dx.indices) {
            dx[j] = (stepDx[0][j] + (stepDx[last][j] - stepDx[0][j]) * swing) * exaggeration
            dy[j] = (stepDy[0][j] + (stepDy[last][j] - stepDy[0][j]) * swing) * exaggeration
        }
        for (p in use.indices) use[p] = stepUse[0][p] + (stepUse[last][p] - stepUse[0][p]) * (1f - t).coerceAtLeast(0f)
    }

    private fun startFall(): FallSimulation {
        val broken = run.breaks.mapTo(HashSet()) { it.partId }
        val started = fallOf(level, parts, run.steps.lastOrNull(), broken, run.collapse, exaggeration.toFloat())
        fall = started
        joltFor = 0f
        return started
    }

    private fun eased(t: Float): Float = t * t * (3f - 2f * t)

    companion object {
        /** The widest a movement is drawn, in cells, for a part at its strength or one that broke. */
        const val SHOWN_MOST = 0.33

        /** The widest a movement is drawn, in cells, for a structure whose parts hardly work. */
        const val SHOWN_LEAST = 0.03
        private const val MOST_EXAGGERATION = 40

        /**
         * The factor for a test whose widest solved movement is [widest] cells and whose hardest
         * part reached [hardestUse] of its strength: the drawn movement grows with the square of the
         * use, so light work looks still and only work near the limit is seen to move much.
         */
        fun exaggerationFor(
            widest: Double,
            hardestUse: Double,
            broke: Boolean,
        ): Int {
            if (widest <= 0.0) return 1
            val use = if (broke) 1.0 else hardestUse.coerceIn(0.0, 1.0)
            val shown = SHOWN_LEAST + (SHOWN_MOST - SHOWN_LEAST) * use * use
            return floor(shown / widest).toInt().coerceIn(1, MOST_EXAGGERATION)
        }

        private const val MOVE_SHARE = 0.7f
        private const val MILLIS = 1000f
        private const val TURN = 6.2831855f
        private const val GROUND_SWING = 0.5f
        private const val PEOPLE_SLACK = 1e-3f
        private const val FLEE_SECONDS = 0.7f
        private const val CAMERA_SHARE = 0.45f
        private const val HOLD_MILLIS = 1_100f
        private const val SETTLE_MILLIS = 900f
        private const val SETTLE_FADE = 4.5f
        private const val SETTLE_TURNS = 2.5f
        private const val REST_SECONDS = 0.6f
        private const val HARD_LANDING = 0.12f
        private const val LANDING_JOLTS = 2
        private const val JOLT_SIZE = 0.12f
        private const val JOLT_FADE = 9f
        private const val JOLT_RATE = 55f
        private const val JOLT_SKEW = 1.3f
        private const val JOLT_END = 0.03f
        private const val HALF = 0.5f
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

    /**
     * A low cloud along the ground at ([atX], [atY]) where something landed with [speed]: it spreads and hardly rises.
     */
    fun puff(
        atX: Float,
        atY: Float,
        speed: Float,
    ) {
        val count = (speed * PUFF_PER_SPEED).toInt().coerceIn(2, PUFF_MOST)
        repeat(count) {
            val i = next
            next = (next + 1) % SPECKS
            x[i] = atX + (random() - HALF) * PUFF_WIDTH
            y[i] = atY
            vx[i] = (random() - HALF) * PUFF_SPREAD
            vy[i] = random() * PUFF_RISE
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
        const val SPECKS = 192
        private const val PUFF_PER_SPEED = 40f
        private const val PUFF_MOST = 7
        private const val PUFF_WIDTH = 0.5f
        private const val PUFF_SPREAD = 4.2f
        private const val PUFF_RISE = 1.1f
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

/** A person of the test: the floor they stand on, at height [y], their place [x] on it, and the end they come in from. */
class Visitor(
    val x: Float,
    val y: Int,
    val fromX: Int,
    val toX: Int,
    val seed: Int,
)

/** Two people for each cell of a floor that carries people, in an order that spreads them over the floors. */
internal fun visitorsOf(level: GameLevel): List<Visitor> {
    val places = ArrayList<Visitor>()
    for (floor in level.floors) {
        if (floor.peoplePerCell <= 0.0) continue
        for (cell in floor.fromX until floor.toX) {
            for ((i, at) in listOf(VISITOR_LEFT, VISITOR_RIGHT).withIndex()) {
                places += Visitor(cell + at, floor.y, floor.fromX, floor.toX, cell * 2 + i + floor.y * 5)
            }
        }
    }
    // Every other one from the end, so people fill all the floors at once rather than one after another.
    return places
        .withIndex()
        .sortedBy { (i, _) -> (i * VISITOR_SPREAD) % places.size.coerceAtLeast(1) }
        .map { it.value }
}

private const val VISITOR_LEFT = 0.3f
private const val VISITOR_RIGHT = 0.72f
private const val VISITOR_SPREAD = 7
