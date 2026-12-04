package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** How a part broke. */
@Serializable
enum class BreakMode {
    /** It was bent beyond its strength. */
    BENDING,

    /** It was cut across: the force across it, which is largest in a short, stiff part, was too much. */
    SHEAR,

    /** It was pulled apart along itself. */
    TENSION,

    /** It was crushed along itself. */
    CRUSHING,

    /** It was pushed along itself until it bowed out sideways, which a slender part does before it is crushed. */
    BUCKLING,
}

/** A part breaking: which one, how, and at which step of the loading (see [RunStep.loadStep]). */
@Serializable
data class PartBreak(
    val partId: String,
    val mode: BreakMode,
    val loadStep: Int,
)

/** How far the joint at [at] has moved, in world units (see [GameLevel.CELL]): [dx] to the right, [dy] up. */
@Serializable
data class JointShift(
    val at: GridPoint,
    val dx: Double,
    val dy: Double,
)

/** What is loading the structure in a step. */
@Serializable
enum class RunPhase {
    /** Only the weight it carries. */
    WEIGHT,

    /** The weight, and the ground shaking. */
    SHAKE,
}

/**
 * One solved state of the structure in a test: the shape it takes and how hard each part works.
 * Every step is a state that was really solved; a structure that can no longer stand has no step.
 *
 * When [broke] is set, the part it names breaks at the end of this step. The step after it, if
 * there is one, is the structure without that part under the same load.
 */
@Serializable
data class RunStep(
    /** Its place in the timeline, from 0. */
    val index: Int,
    /** 0 while only the weight acts, then 1, 2, … as the shaking grows. Several steps can share one. */
    val loadStep: Int,
    val phase: RunPhase,
    /** The sideways push as a share of the weight: positive to the right, negative to the left, zero under weight alone. */
    val shake: Double,
    /** Where every joint of the structure has moved to. */
    val shifts: List<JointShift>,
    /** For every part still standing, by id: the share of its strength in use. Above 1 it breaks. */
    val use: Map<String, Double>,
    val broke: PartBreak? = null,
)

/** How a test ended. */
@Serializable
enum class RunOutcome {
    /** It carried everything to the end of the test. Parts may have broken on the way: see [GameRun.breaks]. */
    STANDS,

    /** It fell: see [GameRun.collapse]. */
    COLLAPSES,

    /** Nothing broke, but it moved sideways more than the level allows. */
    SWAYS_TOO_FAR,

    /** It was not tested: see [GameRun.gaps]. */
    NOT_READY,
}

/** What a collapse was. */
@Serializable
enum class CollapseKind {
    /** A beam under a floor broke, and the floor fell. */
    FLOOR_FELL,

    /** Nothing was left under something heavy. */
    LOAD_FELL,

    /** What was left could move freely: it could not stand, whether or not a part had broken. */
    CANNOT_STAND,

    /**
     * What was left was loaded so far beyond what it could take that it moved further than this
     * kind of analysis can follow: everything goes at once.
     */
    OVERWHELMED,
}

/**
 * A test of one build in one level, from the first step to its end. Deterministic: the same level
 * and build always give the same run. Everything in it is data; the words are someone else's.
 */
@Serializable
data class GameRun(
    val levelId: String,
    val outcome: RunOutcome,
    /** Set when [outcome] is a collapse. */
    val collapse: CollapseKind? = null,
    val steps: List<RunStep> = emptyList(),
    /** Every part that broke, in order. The first is where the trouble started. */
    val breaks: List<PartBreak> = emptyList(),
    /** What kept the build from being tested. */
    val gaps: List<BuildGap> = emptyList(),
    val cost: Int = 0,
    /** The part that worked hardest in the whole test and the share of its strength it reached. */
    val hardestPartId: String? = null,
    val hardestUse: Double = 0.0,
    /** The furthest any joint moved sideways, in world units. */
    val widestSway: Double = 0.0,
    /** 0 unless it stands; then one, two or three (see [StarRule]). */
    val stars: Int = 0,
) {
    /** The first part that broke, or null when none did. */
    val firstBreak: PartBreak? get() = breaks.firstOrNull()

    companion object {
        /** How long a screen may show each step, in milliseconds, as a starting point. */
        const val STEP_MILLIS = 450
    }
}

/**
 * Tests [build] in [level]: the weight first, then the ground shaking harder step by step, one way
 * and then the other. After each solve the part used furthest beyond its strength breaks, and the
 * structure is solved again without it, until nothing is beyond its strength or nothing can stand.
 *
 * Pure, deterministic and quick: at most [GameLevel.MAX_PARTS] parts and
 * 1 + 2 × [GameLevel.MAX_SHAKE_STEPS] loads.
 */
fun simulate(
    level: GameLevel,
    build: GameBuild,
): GameRun {
    val gaps = gapsOf(level, build)
    if (gaps.isNotEmpty()) return GameRun(level.id, RunOutcome.NOT_READY, gaps = gaps, cost = build.cost)
    return Simulation(level, build).run()
}

private class Simulation(
    private val level: GameLevel,
    private val build: GameBuild,
) {
    private val all = level.given + build.parts
    private val standing = all.toMutableList()
    private val steps = mutableListOf<RunStep>()
    private val breaks = mutableListOf<PartBreak>()
    private var hardestPartId: String? = null
    private var hardestUse = 0.0
    private var widestSway = 0.0

    fun run(): GameRun {
        val count = level.shakeSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        val pushes =
            buildList {
                add(0.0)
                if (level.shake > 0.0) {
                    for (step in 1..count) {
                        val push = level.shake * step / count
                        add(push)
                        add(-push)
                    }
                }
            }
        pushes.forEachIndexed { at, push ->
            val loadStep = (at + 1) / 2
            end(loadStep, push)?.let { return it }
        }
        return finished(RunOutcome.STANDS)
    }

    /** Loads the structure with [push] and lets parts break until it holds. Returns the run when the test ends here. */
    private fun end(
        loadStep: Int,
        push: Double,
    ): GameRun? {
        while (true) {
            val solved = solve() ?: return finished(RunOutcome.COLLAPSES, CollapseKind.CANNOT_STAND)
            val state = solved.under(push)
            // Past this the frame is no longer the shape it was solved in: it is falling, not swaying.
            if (state.furthest > GIVES_WAY) return finished(RunOutcome.COLLAPSES, CollapseKind.OVERWHELMED)
            val worst = state.worst
            widestSway = max(widestSway, state.sway)
            if (worst != null && worst.use > hardestUse) {
                hardestUse = worst.use
                hardestPartId = worst.partId
            }
            val broke = worst?.takeIf { it.use > 1.0 }?.let { PartBreak(it.partId, it.mode, loadStep) }
            steps +=
                RunStep(
                    index = steps.size,
                    loadStep = loadStep,
                    phase = if (loadStep == 0) RunPhase.WEIGHT else RunPhase.SHAKE,
                    shake = push,
                    shifts = state.shifts,
                    use = state.use,
                    broke = broke,
                )
            if (broke == null) {
                val limit = level.swayLimit
                return if (limit != null && state.sway > limit) finished(RunOutcome.SWAYS_TOO_FAR) else null
            }
            breaks += broke
            standing.removeAll { it.id == broke.partId }
            if (uncarriedCells(level, standing).isNotEmpty()) {
                return finished(RunOutcome.COLLAPSES, CollapseKind.FLOOR_FELL)
            }
            val ends = standing.flatMap { it.corners() }.toSet()
            if (level.pointLoads.any { it.at !in ends }) return finished(RunOutcome.COLLAPSES, CollapseKind.LOAD_FELL)
        }
    }

    private fun finished(
        outcome: RunOutcome,
        collapse: CollapseKind? = null,
    ): GameRun {
        val stands = outcome == RunOutcome.STANDS
        val thrifty = build.cost <= level.stars.thriftyCost
        val calm = breaks.isEmpty() && hardestUse <= level.stars.calmUse
        return GameRun(
            levelId = level.id,
            outcome = outcome,
            collapse = collapse,
            steps = steps.toList(),
            breaks = breaks.toList(),
            cost = build.cost,
            hardestPartId = hardestPartId,
            hardestUse = hardestUse,
            widestSway = widestSway,
            stars = if (stands) 1 + (if (thrifty) 1 else 0) + (if (calm) 1 else 0) else 0,
        )
    }

    /** The parts still standing as a frame, solved for the weight and for the shaking, or null when it cannot stand. */
    private fun solve(): SolvedFrame? {
        // Every point where parts meet is a joint, and a column or a beam is cut at each joint on it.
        val meeting = (standing.flatMap { it.corners() } + level.pointLoads.map { it.at }).toSet()
        val joints = mutableListOf<GridPoint>()
        val jointAt = HashMap<GridPoint, Int>()

        fun joint(point: GridPoint): Int = jointAt.getOrPut(point) { joints.add(point).let { joints.lastIndex } }
        val members = mutableListOf<FrameMember>()
        val owners = mutableListOf<Int>()
        standing.forEachIndexed { owner, part ->
            val type = part.type
            when (type.kind) {
                PartKind.COLUMN, PartKind.BEAM -> {
                    val points =
                        meeting
                            .filter { it.liesOn(part) }
                            .sortedWith(compareBy({ it.x }, { it.y }))
                    for ((from, to) in points.zipWithNext()) {
                        val length = (to.x - from.x + to.y - from.y).toDouble()
                        val weight =
                            if (type.kind == PartKind.BEAM) {
                                level.floors
                                    .filter { it.y == from.y }
                                    .sumOf { floor ->
                                        val shared = min(to.x, floor.toX) - max(from.x, floor.fromX)
                                        if (shared > 0) floor.weightPerCell * shared / length else 0.0
                                    }
                            } else {
                                0.0
                            }
                        members +=
                            FrameMember(
                                joint(from),
                                joint(to),
                                type.axialStiffness,
                                type.bendingStiffness,
                                load = weight,
                            )
                        owners += owner
                    }
                }

                PartKind.BRACE -> {
                    members += FrameMember(joint(part.a), joint(part.b), type.axialStiffness, 0.0, pinned = true)
                    owners += owner
                }

                PartKind.WALL -> {
                    val low = min(part.a.y, part.b.y)
                    val high = max(part.a.y, part.b.y)
                    val left = min(part.a.x, part.b.x)
                    val right = max(part.a.x, part.b.x)
                    val rising = joint(GridPoint(left, low)) to joint(GridPoint(right, high))
                    val falling = joint(GridPoint(left, high)) to joint(GridPoint(right, low))
                    for ((from, to) in listOf(rising, falling)) {
                        members += FrameMember(from, to, type.axialStiffness, 0.0, pinned = true)
                        owners += owner
                    }
                }
            }
        }
        for (load in level.pointLoads) joint(load.at)
        val frameJoints =
            joints.map { point ->
                val held = point in level.foundations
                FrameJoint(
                    x = point.x * GameLevel.CELL,
                    y = point.y * GameLevel.CELL,
                    fixX = held,
                    fixY = held,
                    fixTurn = held && level.footing == Footing.FIXED,
                )
            }
        val system = frameSystemOf(frameJoints, members) ?: return null
        val weight = system.spreadLoads()
        val push = DoubleArray(weight.size)
        for (member in members) {
            if (member.load == 0.0) continue
            val half = member.load * system.lengthOf(member) / 2
            push[3 * member.a] += half
            push[3 * member.b] += half
        }
        for (load in level.pointLoads) {
            val at = jointAt.getValue(load.at)
            weight[3 * at + 1] -= load.weight
            push[3 * at] += load.weight
        }
        return SolvedFrame(standing.toList(), joints, members, owners, system, system.solve(weight), system.solve(push))
    }
}

/**
 * How far a joint may move, in cells, before the structure is taken to be falling. A game value: the
 * analysis assumes small movements, and half a cell is far outside that.
 */
private const val GIVES_WAY = 1.0 * GameLevel.CELL

/** True when this grid point lies on the straight part [part], ends included. */
private fun GridPoint.liesOn(part: GamePart): Boolean =
    if (part.a.x == part.b.x) {
        x == part.a.x && y in min(part.a.y, part.b.y)..max(part.a.y, part.b.y)
    } else {
        y == part.a.y && x in min(part.a.x, part.b.x)..max(part.a.x, part.b.x)
    }

/** The part that works hardest in a state, with how it would break. */
private class Hardest(
    val partId: String,
    val use: Double,
    val mode: BreakMode,
)

/** The structure under one load: its shape and how hard each part works. */
private class LoadedState(
    val shifts: List<JointShift>,
    val use: Map<String, Double>,
    val worst: Hardest?,
    val sway: Double,
    /** The furthest any joint moved, in any direction. */
    val furthest: Double,
)

/** A frame solved once for the weight and once for a unit of shaking; any amount of shaking is the two added up. */
private class SolvedFrame(
    private val parts: List<GamePart>,
    private val joints: List<GridPoint>,
    private val members: List<FrameMember>,
    private val owners: List<Int>,
    private val system: FrameSystem,
    private val underWeight: DoubleArray,
    private val underPush: DoubleArray,
) {
    private val weightEnds = members.indices.map { system.endForces(it, underWeight, withSpreadLoad = true) }
    private val pushEnds = members.indices.map { system.endForces(it, underPush, withSpreadLoad = false) }

    fun under(push: Double): LoadedState {
        val shifts =
            joints.mapIndexed { index, point ->
                JointShift(
                    at = point,
                    dx = underWeight[3 * index] + push * underPush[3 * index],
                    dy = underWeight[3 * index + 1] + push * underPush[3 * index + 1],
                )
            }
        val use = LinkedHashMap<String, Double>()
        val modes = HashMap<String, BreakMode>()
        members.forEachIndexed { index, member ->
            val part = parts[owners[index]]
            val ends = DoubleArray(FrameSystem.DOFS) { weightEnds[index][it] + push * pushEnds[index][it] }
            val forces = system.forcesIn(index, ends, member.load)
            val (share, mode) = useOf(part.type, forces, system.lengthOf(member))
            if (share > (use[part.id] ?: -1.0)) {
                use[part.id] = share
                modes[part.id] = mode
            }
        }
        // The first of the hardest-working parts, in the order they were built: the same every time.
        val worst = use.entries.maxByOrNull { it.value }?.let { Hardest(it.key, it.value, modes.getValue(it.key)) }
        return LoadedState(
            shifts = shifts,
            use = use,
            worst = worst,
            sway = shifts.maxOfOrNull { abs(it.dx) } ?: 0.0,
            furthest = shifts.maxOfOrNull { max(abs(it.dx), abs(it.dy)) } ?: 0.0,
        )
    }
}

/**
 * The share of its strength a member of [type] uses under [forces], and how it breaks if that is
 * too much. Bending and the force along the member add up; the force across it is checked on its
 * own; a pushed member is also checked against buckling over its own [length], with Euler's formula
 * for a member free to turn at both ends. The largest of the three is its use.
 */
private fun useOf(
    type: PartType,
    forces: MemberForces,
    length: Double,
): Pair<Double, BreakMode> {
    val along = abs(forces.axial) / type.axialStrength
    val bent = if (type.bendingStrength > 0.0) forces.bending / type.bendingStrength else 0.0
    val pushed = forces.axial < 0.0
    val buckling =
        if (pushed && type.bendingStiffness > 0.0) {
            -forces.axial / (PI * PI * type.bendingStiffness / (length * length))
        } else {
            0.0
        }
    val combined = along + bent
    val cut = if (type.shearStrength > 0.0) forces.shear / type.shearStrength else 0.0
    return when {
        cut > combined && cut > buckling -> cut to BreakMode.SHEAR
        buckling > combined -> buckling to BreakMode.BUCKLING
        bent >= along -> combined to BreakMode.BENDING
        pushed -> combined to BreakMode.CRUSHING
        else -> combined to BreakMode.TENSION
    }
}
