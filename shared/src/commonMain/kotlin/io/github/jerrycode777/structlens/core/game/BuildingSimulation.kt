package io.github.jerrycode777.structlens.core.game

import kotlin.math.abs
import kotlin.math.max

/*
 * How a whole building is tested, with the flat frame solver of FrameSolver.kt. Three things are
 * simplified, and they are the whole of what this file adds to that solver:
 *
 * 1. Each line of the grid is a flat frame, solved on its own. A column stands on two lines, so it is
 *    in two frames: it bends in each from that frame's loads, and the push along it is the sum of
 *    the two. Each frame shortens it by the push that frame gives it, so a node drops by the sum of
 *    the two; each frame sees only its own part of that drop, a small effect on the beams it ignores.
 * 2. A slab is not solved as a plate. It is a weight shared out to the beams at its edges by the rule
 *    of [SlabSpan], spread evenly along each beam: the total each beam carries is right, the shape
 *    along it is simplified. If a beam that carries it breaks, the floor falls.
 * 3. Sideways, every level that has a slab moves as one piece, the same distance on every line along
 *    the push, and does not turn. The push at a level is shared among the frames along it by how
 *    stiff each is, solved exactly for that one movement. A building whose stiff parts stand off the
 *    middle of its weight would twist as well; the game does not simulate that, and says so with a
 *    [TwistNote] instead.
 *
 * Braces and walls are made of pinned bars, which carry a force along themselves and nothing else. A
 * brace is one bar from end to end. A wall is two bars, the two diagonals of its rectangle: the
 * "equivalent strut" picture of a wall panel in a frame, taken at its simplest, a panel that resists
 * being pushed out of square and does nothing else. It carries no weight of its own, has no openings,
 * and does not bend. What is simplified, and what a closer model would do instead:
 *
 * - A bar works the same pulled or pushed. A real wall panel only pushes along its diagonal, and a
 *   slender brace mostly pulls; here both diagonals of a wall always work, and a brace carries push
 *   until it buckles.
 * - A brace buckles by Euler's formula over its whole length, with the bending stiffness in its row
 *   of [PartType]. A wall's bars do not buckle. Either breaks when the force along it passes its
 *   axial strength, and a wall goes as a whole when one of its two bars does.
 * - How stiff and how strong they are next to a column or a beam is a game value, chosen so that
 *   the levels show their lessons (see `BuildingLevelsTest`): a wall is several times stiffer than
 *   the frame around it, a brace about as stiff as a storey of columns.
 *
 * Every number is a game value, as everywhere in this package.
 */

/**
 * Tests [build] in [level], through the phases of [RunPhase] it has: the dead load, the people
 * coming in, then the wind along each direction of [BuildingLevel.windAlong] in turn, each dropping
 * before the next, and then the ground shaking along each direction of [BuildingLevel.shakeAlong] in
 * turn. Never two sideways loads at once. After each solve the part used furthest beyond its strength
 * breaks and the building is solved again without it, until nothing is beyond its strength or nothing
 * can stand.
 */
fun simulateBuilding(
    level: BuildingLevel,
    build: BuildingBuild,
): BuildingRun {
    val gaps = buildingGapsOf(level, build)
    if (gaps.isNotEmpty()) {
        return BuildingRun(level.id, RunOutcome.NOT_READY, gaps = gaps, cost = build.costIn(level.grid))
    }
    return BuildingSimulation(level, build).run()
}

private class BuildingSimulation(
    private val level: BuildingLevel,
    private val build: BuildingBuild,
) {
    private val grid = level.grid
    private val standing = (level.given + build.parts).toMutableList()
    private val steps = mutableListOf<BuildingRunStep>()
    private val breaks = mutableListOf<PartBreak>()
    private var hardestPartId: String? = null
    private var hardestUse = 0.0
    private var widestSway = 0.0
    private var twist: List<TwistNote> = emptyList()

    fun run(): BuildingRun {
        for (load in buildingLoadsOf(level)) end(load)?.let { return it }
        return finished(RunOutcome.STANDS)
    }

    private fun end(load: BuildingLoad): BuildingRun? {
        while (true) {
            val solved = solve() ?: return finished(RunOutcome.COLLAPSES, CollapseKind.CANNOT_STAND)
            if (steps.isEmpty() && breaks.isEmpty()) twist = solved.twist()
            val state = solved.under(load)
            if (state.furthest > GIVES_WAY) return finished(RunOutcome.COLLAPSES, CollapseKind.OVERWHELMED)
            widestSway = max(widestSway, state.sway)
            val worst = state.worst
            if (worst != null && worst.use > hardestUse) {
                hardestUse = worst.use
                hardestPartId = worst.partId
            }
            val broke =
                worst?.takeIf { it.use > 1.0 }?.let {
                    PartBreak(it.partId, it.mode, load.loadStep, load.phase, load.phaseStep, load.direction)
                }
            steps +=
                BuildingRunStep(
                    index = steps.size,
                    loadStep = load.loadStep,
                    phase = load.phase,
                    direction = load.direction,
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
            if (aFloorFell()) return finished(RunOutcome.COLLAPSES, CollapseKind.FLOOR_FELL)
        }
    }

    /** True when a slab has lost a beam under an edge that carries it. */
    private fun aFloorFell(): Boolean {
        val beams = standing.filterIsInstance<BuildingPart.Beam>().map { Triple(it.line, it.bay, it.level) }.toSet()
        return standing.filterIsInstance<BuildingPart.Slab>().any { slab ->
            grid.carryingEdgesOf(slab.bay).any { Triple(it, slab.bay.bayAlong(it), slab.level) !in beams }
        }
    }

    private fun finished(
        outcome: RunOutcome,
        collapse: CollapseKind? = null,
    ): BuildingRun {
        val stands = outcome == RunOutcome.STANDS
        val cost = build.costIn(grid)
        val thrifty = cost <= level.stars.thriftyCost
        val calm = breaks.isEmpty() && hardestUse <= level.stars.calmUse
        val hardest = (level.given + build.parts).firstOrNull { it.id == hardestPartId }
        return BuildingRun(
            levelId = level.id,
            outcome = outcome,
            collapse = collapse,
            steps = steps.toList(),
            breaks = breaks.toList(),
            cost = cost,
            hardestPartId = hardestPartId,
            hardestUse = hardestUse,
            hardestLines = hardest?.linesIn(grid).orEmpty(),
            widestSway = widestSway,
            stars = if (stands && level.scored) 1 + (if (thrifty) 1 else 0) + (if (calm) 1 else 0) else 0,
            twist = twist,
        )
    }

    private fun perCell(slab: BuildingPart.Slab): Pair<Double, Double> = level.perCellOf(slab)

    private fun areaOf(slab: BuildingPart.Slab): Double = grid.areaOf(slab.bay)

    /** The standing building as frames, solved for every load it can meet, or null when it cannot stand. */
    private fun solve(): SolvedBuilding? {
        val loads = beamLoadsOf(level, standing)
        val frames = mutableListOf<LineFrame>()
        for (line in grid.lines) {
            val parts = standing.filter { it !is BuildingPart.Slab && line in it.linesIn(grid) }
            if (parts.isEmpty()) continue
            frames += lineFrameOf(line, parts, loads) ?: return null
        }
        val slabs = standing.filterIsInstance<BuildingPart.Slab>()
        val floors = slabs.map { it.level }.distinct().sorted()
        val solved = SolvedBuilding(grid, frames, floors)
        for (axis in Axis.entries) {
            val windy = level.wind > 0.0 && axis in level.windAlong
            val shaken = level.shake > 0.0 && axis in level.shakeAlong
            if ((!windy && !shaken) || floors.isEmpty()) continue
            val weights = floors.map { k -> slabs.filter { it.level == k } }
            val wind = gatheredHeights(floors).map { it * faceWidth(axis) }
            val dead = weights.map { at -> at.sumOf { perCell(it).first * areaOf(it) } }
            val people = weights.map { at -> at.sumOf { perCell(it).second * areaOf(it) } }
            val cases = mapOf(Case.WIND to wind, Case.PUSH_DEAD to dead, Case.PUSH_LIVE to people)
            if (!solved.share(axis, cases, twistCase = if (shaken) Case.PUSH_DEAD else Case.WIND)) {
                return null
            }
            solved.loadCentres[axis] = loadCentres(axis, weights, shaken)
        }
        return solved
    }

    /**
     * For each storey, where the sideways load above it is centred across [axis]: the middle of the
     * weight for the shaking, the middle of the face for the wind.
     */
    private fun loadCentres(
        axis: Axis,
        weights: List<List<BuildingPart.Slab>>,
        byWeight: Boolean,
    ): List<Double?> {
        val across = if (axis == Axis.X) grid.ys else grid.xs
        val middle = (across.first() + across.last()) / 2.0
        if (!byWeight) return List(grid.levels) { middle }
        return List(grid.levels) { storey ->
            val above = weights.flatten().filter { it.level > storey }
            val total = above.sumOf { weightOf(it) }
            if (total <= 0.0) {
                null
            } else {
                above.sumOf { slab ->
                    val centre =
                        if (axis == Axis.X) {
                            (grid.ys[slab.bay.j] + grid.ys[slab.bay.j + 1]) / 2.0
                        } else {
                            (grid.xs[slab.bay.i] + grid.xs[slab.bay.i + 1]) / 2.0
                        }
                    weightOf(slab) * centre
                } / total
            }
        }
    }

    private fun weightOf(slab: BuildingPart.Slab): Double = perCell(slab).let { (d, p) -> (d + p) * areaOf(slab) }

    /**
     * For each floor, the height of the building's side it gathers wind from: half the storey below it
     * and half the one above.
     */
    private fun gatheredHeights(floors: List<Int>): List<Double> =
        floors.mapIndexed { index, k ->
            val h = grid.heightOf(k)
            val below = floors.getOrNull(index - 1)?.let { grid.heightOf(it) } ?: 0
            val above = floors.getOrNull(index + 1)?.let { grid.heightOf(it) } ?: h
            (h - below) / 2.0 + (above - h) / 2.0
        }

    /**
     * How wide the face the wind meets is, across [axis], in cells. A building one line deep counts as
     * one cell deep, so that it still meets some wind: a game rule.
     */
    private fun faceWidth(axis: Axis): Double {
        val across = if (axis == Axis.X) grid.ys else grid.xs
        return max(1, across.last() - across.first()).toDouble()
    }

    /** The frame of [line] made of [parts], with the beam loads [loads], or null when it cannot stand. */
    private fun lineFrameOf(
        line: FrameLine,
        parts: List<BuildingPart>,
        loads: Map<String, Pair<Double, Double>>,
    ): LineFrame? {
        val nodes = mutableListOf<GridNode>()
        val nodeAt = HashMap<GridNode, Int>()

        fun joint(node: GridNode): Int = nodeAt.getOrPut(node) { nodes.add(node).let { nodes.lastIndex } }
        val members = mutableListOf<FrameMember>()
        val owners = mutableListOf<BuildingPart>()
        val people = mutableListOf<Double>()
        for (part in parts) {
            val ends = part.nodesIn(grid)
            when (part) {
                is BuildingPart.Column, is BuildingPart.Beam -> {
                    val type = if (part is BuildingPart.Column) part.type else (part as BuildingPart.Beam).type
                    val (dead, live) = loads[part.id] ?: (0.0 to 0.0)
                    members +=
                        FrameMember(
                            joint(ends[0]),
                            joint(ends[1]),
                            type.axialStiffness,
                            type.bendingStiffness,
                            load = dead,
                        )
                    people += live
                    owners += part
                }

                is BuildingPart.Brace -> {
                    members += FrameMember(joint(ends[0]), joint(ends[1]), part.type.axialStiffness, 0.0, pinned = true)
                    people += 0.0
                    owners += part
                }

                // A wall is its two diagonals (see the top of this file).
                is BuildingPart.Wall -> {
                    for ((a, b) in listOf(ends[0] to ends[2], ends[1] to ends[3])) {
                        members += FrameMember(joint(a), joint(b), part.type.axialStiffness, 0.0, pinned = true)
                        people += 0.0
                        owners += part
                    }
                }

                is BuildingPart.Slab -> {}
            }
        }
        val along = grid.along(line)
        val joints =
            nodes.map { node ->
                val held = node.k == 0
                FrameJoint(
                    x = along[if (line.axis == Axis.X) node.i else node.j] * GameLevel.CELL,
                    y = grid.heightOf(node.k) * GameLevel.CELL,
                    fixX = held,
                    fixY = held,
                    fixTurn = held,
                )
            }
        val system = frameSystemOf(joints, members) ?: return null
        return LineFrame(line, nodes, members, owners, people, system)
    }
}

/** What [slab] weighs in this level, always and with all the people in, for each square cell. */
internal fun BuildingLevel.perCellOf(slab: BuildingPart.Slab): Pair<Double, Double> {
    val on = loads.filter { it.level == slab.level && (it.bays == null || slab.bay in it.bays) }
    return (slab.type.weightPerCell + on.sumOf { it.dead }) to on.sumOf { it.people }
}

internal fun BuildingGrid.areaOf(bay: PlanBay): Double = sidesOf(bay).let { (x, y) -> (x * y).toDouble() }

/**
 * The weight spread along each beam of [parts], by id, always and from the people, from the slabs it
 * carries (see [SlabSpan]): the share of each slab its edge carries, spread evenly along the beam.
 */
internal fun beamLoadsOf(
    level: BuildingLevel,
    parts: List<BuildingPart>,
): Map<String, Pair<Double, Double>> {
    val grid = level.grid
    val beams = parts.filterIsInstance<BuildingPart.Beam>()
    val loads = HashMap<String, Pair<Double, Double>>()
    for (slab in parts.filterIsInstance<BuildingPart.Slab>()) {
        val (dead, people) = level.perCellOf(slab)
        val area = grid.areaOf(slab.bay)
        val shares = grid.edgeSharesOf(slab.bay)
        val edges =
            listOf(
                FrameLine(Axis.X, slab.bay.j) to shares.front,
                FrameLine(Axis.X, slab.bay.j + 1) to shares.back,
                FrameLine(Axis.Y, slab.bay.i) to shares.left,
                FrameLine(Axis.Y, slab.bay.i + 1) to shares.right,
            )
        for ((edge, share) in edges) {
            if (share == 0.0) continue
            val bay = slab.bay.bayAlong(edge)
            val beam = beams.first { it.line == edge && it.bay == bay && it.level == slab.level }
            val length = grid.bayLength(edge, bay)
            val (d, p) = loads[beam.id] ?: (0.0 to 0.0)
            loads[beam.id] = (d + dead * area * share / length) to (p + people * area * share / length)
        }
    }
    return loads
}

/** The loads a test of a building is solved for, each solved once; a step adds them up in its amounts. */
private enum class Case { DEAD, LIVE, WIND, PUSH_DEAD, PUSH_LIVE }

/** The flat frame of one line of the building, and how it moves under each solved case. */
private class LineFrame(
    val line: FrameLine,
    val nodes: List<GridNode>,
    val members: List<FrameMember>,
    val owners: List<BuildingPart>,
    val people: List<Double>,
    val system: FrameSystem,
) {
    private val size = 3 * nodes.size

    /** The movements of the joints under each case, and the forces at the ends of each member. */
    val moved = HashMap<Case, DoubleArray>()
    val ends = HashMap<Case, List<DoubleArray>>()

    init {
        store(Case.DEAD, system.solve(system.spreadLoads()), withSpread = true)
        store(Case.LIVE, system.solve(system.spreadLoadsOf { people[it] }), withSpread = true)
    }

    fun store(
        case: Case,
        movements: DoubleArray,
        withSpread: Boolean = false,
    ) {
        moved[case] = movements
        ends[case] =
            members.indices.map {
                val spread =
                    when {
                        !withSpread -> 0.0
                        case == Case.DEAD -> members[it].load
                        else -> people[it]
                    }
                system.endForces(it, movements, spread)
            }
    }

    /** The joint where a sideways push reaches this frame at level [k]: its first joint there, or null. */
    fun controlAt(k: Int): Int? =
        nodes.indices.filter { nodes[it].k == k }.minByOrNull { if (line.axis == Axis.X) nodes[it].i else nodes[it].j }

    /** How the frame moves when [forces] push it sideways at the joints [at]. */
    fun pushedAt(
        at: List<Int>,
        forces: List<Double>,
    ): DoubleArray {
        val loads = DoubleArray(size)
        at.forEachIndexed { index, joint -> loads[3 * joint] += forces[index] }
        return system.solve(loads)
    }
}

/** The building's frames, solved, with what each frame takes of a sideways push at each floor. */
private class SolvedBuilding(
    private val grid: BuildingGrid,
    val frames: List<LineFrame>,
    /** The levels that have a slab, and so move sideways as one piece. */
    private val floors: List<Int>,
) {
    /** For each direction and frame along it, the push it takes at each floor under the shaking, or else the wind. */
    private val shares = HashMap<Axis, Map<FrameLine, DoubleArray>>()
    val loadCentres = HashMap<Axis, List<Double?>>()

    /**
     * Shares the sideways [loads] along [axis] at each floor among the frames along it, so that each
     * floor moves the same on every frame (see the note at the top of this file), and stores how each
     * frame moves. False when the frames together cannot hold a floor still.
     */
    fun share(
        axis: Axis,
        loads: Map<Case, List<Double>>,
        twistCase: Case,
    ): Boolean {
        val along = frames.filter { it.line.axis == axis }
        val n = floors.size
        val total = Array(n) { DoubleArray(n) }
        val stiffness = HashMap<FrameLine, Pair<List<Int>, Array<DoubleArray>>>()
        for (frame in along) {
            val levels = floors.indices.filter { frame.controlAt(floors[it]) != null }
            if (levels.isEmpty()) continue
            val at = levels.map { frame.controlAt(floors[it])!! }
            // How far each floor of the frame moves for a unit push at each: its flexibility, then its stiffness.
            val flexibility =
                Array(levels.size) { row ->
                    DoubleArray(levels.size) { column ->
                        frame.pushedAt(listOf(at[column]), listOf(1.0))[3 * at[row]]
                    }
                }
            val own = inverseOf(flexibility) ?: return false
            stiffness[frame.line] = levels to own
            for (r in levels.indices) for (c in levels.indices) total[levels[r]][levels[c]] += own[r][c]
        }
        val factor = inverseOf(total) ?: return false
        val pushes = HashMap<FrameLine, DoubleArray>()
        for ((case, forces) in loads) {
            val movement = DoubleArray(n) { r -> (0 until n).sumOf { c -> factor[r][c] * forces[c] } }
            for (frame in along) {
                val (levels, own) = stiffness[frame.line] ?: continue
                val taken =
                    DoubleArray(levels.size) { r ->
                        levels.indices.sumOf { c ->
                            own[r][c] * movement[levels[c]]
                        }
                    }
                val at = levels.map { frame.controlAt(floors[it])!! }
                frame.store(case, frame.pushedAt(at, taken.toList()))
                if (case == twistCase) {
                    pushes[frame.line] =
                        DoubleArray(n).also { all -> levels.forEachIndexed { r, l -> all[l] = taken[r] } }
                }
            }
        }
        shares[axis] = pushes
        return true
    }

    /** The building under [load]: how every node moves and how hard every part works. */
    fun under(load: BuildingLoad): BuildingState {
        val amounts = amountsOf(load)

        fun sum(values: (CaseKey) -> Double): Double = amounts.entries.sumOf { (key, amount) -> amount * values(key) }
        val moves = HashMap<GridNode, DoubleArray>()
        val columnForces = HashMap<String, MutableList<MemberForces>>()
        val use = LinkedHashMap<String, Double>()
        val modes = HashMap<String, BreakMode>()

        fun record(
            id: String,
            share: Double,
            mode: BreakMode,
        ) {
            if (share > (use[id] ?: -1.0)) {
                use[id] = share
                modes[id] = mode
            }
        }
        for (frame in frames) {
            frame.nodes.forEachIndexed { index, node ->
                val shift = moves.getOrPut(node) { doubleArrayOf(0.0, 0.0, 0.0) }
                val sideways = sum { frame.movedBy(it)?.get(3 * index) ?: 0.0 }
                val up = sum { frame.movedBy(it)?.get(3 * index + 1) ?: 0.0 }
                if (frame.line.axis == Axis.X) shift[0] = sideways else shift[1] = sideways
                shift[2] += up
            }
            frame.members.forEachIndexed { index, member ->
                val part = frame.owners[index]
                val ends = DoubleArray(FrameSystem.DOFS) { i -> sum { frame.endsBy(it)?.get(index)?.get(i) ?: 0.0 } }
                val forces = frame.system.forcesIn(index, ends, member.load + load.live * frame.people[index])
                if (part is BuildingPart.Column) {
                    columnForces.getOrPut(part.id) { mutableListOf() } += forces
                } else {
                    val type = typeOf(part)
                    val (share, mode) = useOf(type, forces, frame.system.lengthOf(member))
                    record(part.id, share, mode)
                }
            }
        }
        for (frame in frames) {
            for (part in frame.owners.filterIsInstance<BuildingPart.Column>()) {
                if (part.id in use) continue
                val both = columnForces.getValue(part.id)
                val forces =
                    MemberForces(
                        axial = both.sumOf { it.axial },
                        bending = both.sumOf { it.bending },
                        shear = both.maxOf { it.shear },
                    )
                val (share, mode) = useOf(part.type, forces, grid.storeys[part.storey] * GameLevel.CELL)
                record(part.id, share, mode)
            }
        }
        val shifts =
            moves.entries
                .sortedWith(compareBy({ it.key.k }, { it.key.j }, { it.key.i }))
                .map { (node, m) -> NodeShift(node, m[0], m[1], m[2]) }
        val worst =
            use.entries.maxByOrNull { it.value }?.let {
                BuildingHardest(
                    it.key,
                    it.value,
                    modes.getValue(it.key),
                )
            }
        return BuildingState(
            shifts = shifts,
            use = use,
            worst = worst,
            sway = shifts.maxOfOrNull { max(abs(it.dx), abs(it.dy)) } ?: 0.0,
            furthest = shifts.maxOfOrNull { maxOf(abs(it.dx), abs(it.dy), abs(it.dz)) } ?: 0.0,
        )
    }

    /** The warnings that a storey would twist, from how the shaking, or else the wind, is shared out. */
    fun twist(): List<TwistNote> {
        val notes = mutableListOf<TwistNote>()
        for ((axis, pushes) in shares) {
            val centres = loadCentres[axis] ?: continue
            val across = if (axis == Axis.X) grid.ys else grid.xs
            val depth = (across.last() - across.first()).toDouble()
            if (depth <= 0.0 || pushes.size < 2) continue
            for (storey in 0 until grid.levels) {
                val load = centres[storey] ?: continue
                val above = floors.indices.filter { floors[it] > storey }
                val held = pushes.mapValues { (_, push) -> above.sumOf { push[it] } }
                val sum = held.values.sum()
                if (abs(sum) <= TINY) continue
                val resists = held.entries.sumOf { (line, shear) -> shear * across[line.index] } / sum
                val share = abs(resists - load) / depth
                if (share > TWIST_WARNING_SHARE) notes += TwistNote(storey, axis, share)
            }
        }
        return notes.sortedWith(compareBy({ it.along }, { it.storey }))
    }

    private fun amountsOf(load: BuildingLoad): Map<CaseKey, Double> {
        val amounts = mutableMapOf(CaseKey(Case.DEAD, null) to 1.0, CaseKey(Case.LIVE, null) to load.live)
        val axis = load.direction ?: return amounts
        amounts[CaseKey(Case.WIND, axis)] = load.wind * load.windStrength
        amounts[CaseKey(Case.PUSH_DEAD, axis)] = load.shake
        amounts[CaseKey(Case.PUSH_LIVE, axis)] = load.shake * load.live
        return amounts
    }

    private companion object {
        const val TINY = 1e-12
    }
}

/** A solved case of a frame: [case] along [axis] for the sideways ones, with no axis for the weights. */
private data class CaseKey(
    val case: Case,
    val axis: Axis?,
)

private fun LineFrame.movedBy(key: CaseKey): DoubleArray? =
    if (key.axis == null ||
        key.axis == line.axis
    ) {
        moved[key.case]
    } else {
        null
    }

private fun LineFrame.endsBy(key: CaseKey): List<DoubleArray>? =
    if (key.axis == null ||
        key.axis == line.axis
    ) {
        ends[key.case]
    } else {
        null
    }

private fun typeOf(part: BuildingPart): PartType =
    when (part) {
        is BuildingPart.Column -> part.type
        is BuildingPart.Beam -> part.type
        is BuildingPart.Wall -> part.type
        is BuildingPart.Brace -> part.type
        is BuildingPart.Slab -> error("a slab is not solved")
    }

private class BuildingHardest(
    val partId: String,
    val use: Double,
    val mode: BreakMode,
)

private class BuildingState(
    val shifts: List<NodeShift>,
    val use: Map<String, Double>,
    val worst: BuildingHardest?,
    val sway: Double,
    val furthest: Double,
)

/** One load of a building's test (see [simulateBuilding]). */
private class BuildingLoad(
    val loadStep: Int,
    val phase: RunPhase,
    val direction: Axis?,
    val phaseStep: Int,
    val phaseSteps: Int,
    val live: Double,
    val wind: Double,
    val windStrength: Double,
    val shake: Double,
)

private fun buildingLoadsOf(level: BuildingLevel): List<BuildingLoad> {
    val loads = mutableListOf(BuildingLoad(0, RunPhase.DEAD, null, 0, 0, 0.0, 0.0, 0.0, 0.0))
    var loadStep = 0
    val hasPeople = level.loads.any { it.people > 0.0 }
    val people = if (hasPeople) 1.0 else 0.0
    if (hasPeople) {
        val count = level.liveSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        for (step in 1..count) {
            loads += BuildingLoad(++loadStep, RunPhase.LIVE, null, step, count, step.toDouble() / count, 0.0, 0.0, 0.0)
        }
    }
    if (level.wind > 0.0) {
        val count = level.windSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        for (axis in level.windAlong.distinct()) {
            for (step in 1..count) {
                loads +=
                    BuildingLoad(
                        ++loadStep,
                        RunPhase.WIND,
                        axis,
                        step,
                        count,
                        people,
                        step.toDouble() / count,
                        level.wind,
                        0.0,
                    )
            }
        }
    }
    if (level.shake > 0.0) {
        val count = level.shakeSteps.coerceIn(1, GameLevel.MAX_SHAKE_STEPS)
        for (axis in level.shakeAlong.distinct()) {
            for (step in 1..count) {
                val push = level.shake * step / count
                loadStep++
                for (way in listOf(push, -push)) {
                    loads += BuildingLoad(loadStep, RunPhase.QUAKE, axis, step, count, people, 0.0, 0.0, way)
                }
            }
        }
    }
    return loads
}

/** The inverse of the small square matrix [m], by Gauss–Jordan with partial pivoting, or null when it has none. */
private fun inverseOf(m: Array<DoubleArray>): Array<DoubleArray>? {
    val n = m.size
    val a =
        Array(n) { r ->
            DoubleArray(2 * n) { c ->
                if (c < n) {
                    m[r][c]
                } else if (c - n == r) {
                    1.0
                } else {
                    0.0
                }
            }
        }
    val largest = m.maxOfOrNull { row -> row.maxOfOrNull { abs(it) } ?: 0.0 } ?: 0.0
    for (col in 0 until n) {
        val pivot = (col until n).maxBy { abs(a[it][col]) }
        if (abs(a[pivot][col]) <= largest * SINGULAR_SHARE || largest == 0.0) return null
        val swap = a[pivot]
        a[pivot] = a[col]
        a[col] = swap
        val p = a[col][col]
        for (c in 0 until 2 * n) a[col][c] /= p
        for (r in 0 until n) {
            if (r == col) continue
            val f = a[r][col]
            if (f != 0.0) for (c in 0 until 2 * n) a[r][c] -= f * a[col][c]
        }
    }
    return Array(n) { r -> DoubleArray(n) { c -> a[r][c + n] } }
}

private const val SINGULAR_SHARE = 1e-12
