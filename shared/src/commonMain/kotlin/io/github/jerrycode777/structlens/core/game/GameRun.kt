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
    /** What was loading the structure when it broke. */
    val phase: RunPhase = RunPhase.DEAD,
    /** The step within that phase, from 1, or 0 for [RunPhase.DEAD]. */
    val phaseStep: Int = 0,
    /** In a building level, along which direction the wind or the shaking came; null otherwise. */
    val direction: Axis? = null,
)

/** How far the joint at [at] has moved, in world units (see [GameLevel.CELL]): [dx] to the right, [dy] up. */
@Serializable
data class JointShift(
    val at: GridPoint,
    val dx: Double,
    val dy: Double,
)

/**
 * What is loading the structure in a step. A test goes through them in this order. The dead load
 * and the people, once in, stay to the end. The wind grows on top of them and then drops; only then
 * does the ground shake, on the dead load and the people. The two sideways loads are tested one after
 * the other, never together. A level runs only the phases it has.
 */
@Serializable
enum class RunPhase {
    /** What is always there: the structure's floors with their furniture and finishes, and any heavy thing. */
    DEAD,

    /** The people come in, in steps (see [FloorLoad.peoplePerCell]). */
    LIVE,

    /** The wind blows from the left and grows, in steps (see [GameLevel.wind]). It drops when the phase ends. */
    WIND,

    /** The ground shakes, harder at every step, one way and then the other (see [GameLevel.shake]), with no wind. */
    QUAKE,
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
    /**
     * Which load of the test this is: 0 for the dead load, then 1, 2, … through every step of every
     * phase. Several steps can share one: a part broke and the rest was solved again under the same load,
     * or the ground shook one way and then the other.
     */
    val loadStep: Int,
    val phase: RunPhase,
    /** The step within [phase], from 1 to [phaseSteps]; 0 for [RunPhase.DEAD]. */
    val phaseStep: Int = 0,
    /** How many steps [phase] has. */
    val phaseSteps: Int = 0,
    /** The share of the people that are in, from 0 to 1. */
    val live: Double = 0.0,
    /** The share of the level's wind that blows, from 0 to 1, always from the left. */
    val wind: Double = 0.0,
    /** The sideways push of the ground as a share of the weight present: to the right when positive, to the left when negative. */
    val shake: Double = 0.0,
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
    /** 0 unless it stands on a level that is scored (see [GameLevel.scored]); then one, two or three (see [StarRule]). */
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
 * Tests [build] in [level], through the phases of [RunPhase] that the level has: the dead load; the
 * people coming in, step by step, who then stay; the wind from the left, growing step by step, which
 * then drops; and the ground shaking harder step by step, one way and then the other, on the dead
 * load and the people. After each solve
 * the part used furthest beyond its strength breaks, and the structure is solved again without it,
 * until nothing is beyond its strength or nothing can stand.
 *
 * Pure, deterministic and quick: at most [GameLevel.MAX_PARTS] parts, and five linear solves for
 * each factorisation of the stiffness matrix, whatever the number of steps.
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
        for (load in loadsOf(level)) end(load)?.let { return it }
        return finished(RunOutcome.STANDS)
    }

    /** Loads the structure with [load] and lets parts break until it holds. Returns the run when the test ends here. */
    private fun end(load: TestLoad): GameRun? {
        while (true) {
            val solved = solve() ?: return finished(RunOutcome.COLLAPSES, CollapseKind.CANNOT_STAND)
            val state = solved.under(load)
            // Past this the frame is no longer the shape it was solved in: it is falling, not swaying.
            if (state.furthest > GIVES_WAY) return finished(RunOutcome.COLLAPSES, CollapseKind.OVERWHELMED)
            val worst = state.worst
            widestSway = max(widestSway, state.sway)
            if (worst != null && worst.use > hardestUse) {
                hardestUse = worst.use
                hardestPartId = worst.partId
            }
            val broke =
                worst?.takeIf { it.use > 1.0 }?.let {
                    PartBreak(it.partId, it.mode, load.loadStep, load.phase, load.phaseStep)
                }
            steps +=
                RunStep(
                    index = steps.size,
                    loadStep = load.loadStep,
                    phase = load.phase,
                    phaseStep = load.phaseStep,
                    phaseSteps = load.phaseSteps,
                    live = load.live,
                    wind = load.wind,
                    shake = load.shake,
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
            stars = if (stands && level.scored) 1 + (if (thrifty) 1 else 0) + (if (calm) 1 else 0) else 0,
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
        val people = mutableListOf<Double>()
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

                        fun carried(perCell: (FloorLoad) -> Double): Double =
                            if (type.kind == PartKind.BEAM) {
                                level.floors
                                    .filter { it.y == from.y }
                                    .sumOf { floor ->
                                        val shared = min(to.x, floor.toX) - max(from.x, floor.fromX)
                                        if (shared > 0) perCell(floor) * shared / length else 0.0
                                    }
                            } else {
                                0.0
                            }
                        val weight = carried { it.weightPerCell }
                        people += carried { it.peoplePerCell }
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

                // How a brace and a wall work is in WallsAndBraces.kt.
                PartKind.BRACE, PartKind.WALL -> {
                    for ((from, to) in pinnedBarsOf(part)) {
                        members += FrameMember(joint(from), joint(to), type.axialStiffness, 0.0, pinned = true)
                        people += 0.0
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
        val dead = system.spreadLoads()
        val live = system.spreadLoadsOf { people[it] }
        // The ground pushes every weight sideways where it is: half of a member's at each of its ends.
        val deadPush = DoubleArray(dead.size)
        val livePush = DoubleArray(dead.size)
        members.forEachIndexed { index, member ->
            val length = system.lengthOf(member)
            for (end in listOf(member.a, member.b)) {
                deadPush[3 * end] += member.load * length / 2
                livePush[3 * end] += people[index] * length / 2
            }
        }
        for (load in level.pointLoads) {
            val at = jointAt.getValue(load.at)
            dead[3 * at + 1] -= load.weight
            deadPush[3 * at] += load.weight
        }
        val wind = DoubleArray(dead.size)
        windOn(joints).forEach { (joint, force) -> wind[3 * jointAt.getValue(joint)] += force }
        return SolvedFrame(
            parts = standing.toList(),
            joints = joints,
            members = members,
            people = people,
            owners = owners,
            system = system,
            dead = system.solve(dead),
            live = system.solve(live),
            wind = system.solve(wind),
            deadPush = system.solve(deadPush),
            livePush = system.solve(livePush),
            windStrength = level.wind,
        )
    }

    /**
     * Where the wind pushes and how hard, for a wind of one unit: at each floor, on the joint furthest
     * to the left, a force for the height of the building's side that floor gathers (half the storey
     * below it and half the one above). The wind blows across the picture, against the end of the
     * building that faces the left, so what is built in the picture does not change how much wind
     * there is; it changes only how that push is carried down.
     */
    private fun windOn(joints: List<GridPoint>): List<Pair<GridPoint, Double>> {
        if (level.wind == 0.0) return emptyList()
        val heights =
            level.floors
                .map { it.y }
                .distinct()
                .sorted()
        val ground = level.foundations.minOfOrNull { it.y } ?: 0
        return heights.mapIndexedNotNull { index, y ->
            val below = heights.getOrNull(index - 1) ?: ground
            val above = heights.getOrNull(index + 1) ?: y
            val gathered = (y - below) / 2.0 + (above - y) / 2.0
            joints.filter { it.y == y }.minByOrNull { it.x }?.let { it to gathered }
        }
    }
}

/**
 * How far a joint may move, in cells, before the structure is taken to be falling. A game value: the
 * analysis assumes small movements, and half a cell is far outside that.
 */
internal const val GIVES_WAY = 1.0 * GameLevel.CELL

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
    private val people: List<Double>,
    private val owners: List<Int>,
    private val system: FrameSystem,
    private val dead: DoubleArray,
    private val live: DoubleArray,
    private val wind: DoubleArray,
    private val deadPush: DoubleArray,
    private val livePush: DoubleArray,
    private val windStrength: Double,
) {
    private val deadEnds = members.indices.map { system.endForces(it, dead, members[it].load) }
    private val liveEnds = members.indices.map { system.endForces(it, live, people[it]) }
    private val windEnds = members.indices.map { system.endForces(it, wind, 0.0) }
    private val deadPushEnds = members.indices.map { system.endForces(it, deadPush, 0.0) }
    private val livePushEnds = members.indices.map { system.endForces(it, livePush, 0.0) }

    /** Every load is a sum of the five solved ones, each times how much of it there is. */
    private fun combined(
        load: TestLoad,
        dead: Double,
        live: Double,
        wind: Double,
        deadPush: Double,
        livePush: Double,
    ): Double =
        dead + load.live * live + load.wind * windStrength * wind + load.shake * (deadPush + load.live * livePush)

    fun under(load: TestLoad): LoadedState {
        val shifts =
            joints.mapIndexed { index, point ->
                fun at(unknown: Int) =
                    combined(load, dead[unknown], live[unknown], wind[unknown], deadPush[unknown], livePush[unknown])
                JointShift(at = point, dx = at(3 * index), dy = at(3 * index + 1))
            }
        val use = LinkedHashMap<String, Double>()
        val modes = HashMap<String, BreakMode>()
        members.forEachIndexed { index, member ->
            val part = parts[owners[index]]
            val ends =
                DoubleArray(FrameSystem.DOFS) {
                    combined(
                        load,
                        deadEnds[index][it],
                        liveEnds[index][it],
                        windEnds[index][it],
                        deadPushEnds[index][it],
                        livePushEnds[index][it],
                    )
                }
            val forces = system.forcesIn(index, ends, member.load + load.live * people[index])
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

/** One load of a test: which phase and step it is, and how much of each kind of load is on. */
private class TestLoad(
    val loadStep: Int,
    val phase: RunPhase,
    val phaseStep: Int,
    val phaseSteps: Int,
    val live: Double,
    val wind: Double,
    val shake: Double,
)

/** The loads of a test of [level], in order (see [RunPhase]). */
private fun loadsOf(level: GameLevel): List<TestLoad> {
    val loads = mutableListOf(TestLoad(0, RunPhase.DEAD, 0, 0, 0.0, 0.0, 0.0))
    var loadStep = 0
    val hasPeople = level.floors.any { it.peoplePerCell > 0.0 }
    val people = if (hasPeople) 1.0 else 0.0
    if (hasPeople) {
        val count = level.liveSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        for (step in 1..count) {
            loads +=
                TestLoad(++loadStep, RunPhase.LIVE, step, count, step.toDouble() / count, 0.0, 0.0)
        }
    }
    val windy = level.wind > 0.0
    if (windy) {
        val count = level.windSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        for (step in 1..count) {
            loads += TestLoad(++loadStep, RunPhase.WIND, step, count, people, step.toDouble() / count, 0.0)
        }
    }
    // The wind has dropped before the ground shakes: the two are never tested together.
    if (level.shake > 0.0) {
        val count = level.shakeSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        for (step in 1..count) {
            val push = level.shake * step / count
            loadStep++
            for (way in listOf(push, -push)) {
                loads += TestLoad(loadStep, RunPhase.QUAKE, step, count, people, 0.0, way)
            }
        }
    }
    return loads
}

/**
 * The share of its strength a member of [type] uses under [forces], and how it breaks if that is
 * too much. Bending and the force along the member add up; the force across it is checked on its
 * own; a pushed member is also checked against buckling over its own [length], with Euler's formula
 * for a member free to turn at both ends. The largest of the three is its use.
 */
internal fun useOf(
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
