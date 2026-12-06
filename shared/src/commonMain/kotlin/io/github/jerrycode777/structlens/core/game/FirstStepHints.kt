package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text

/*
 * Hint 2 before any failed test: what to build first. A level asks for floors (its loads); a floor
 * needs a slab on each loaded bay, a slab needs beams under the edges that carry it, and a beam needs
 * a column under each end, down to the ground. This reads what is still missing from the level and
 * the build alone, storey by storey from the ground, and after that what core's own readiness check
 * ([buildingGapsOf]) still finds. It never says more than those checks do.
 */

/** What the first missing thing is. */
enum class FirstStepKind {
    /** Columns are missing at some nodes of a storey, under beams a floor needs. */
    COLUMNS,

    /** Beams are missing under the slabs of a floor the level asks for. */
    BEAMS,

    /** A floor the level asks for has no slab on some bay. */
    SLAB,

    /** Nothing the floors need is missing, but core's readiness check finds something else ([gap]). */
    FIX,

    /** Everything the level asks for is there: the test will show what is too weak. */
    TEST,
}

/**
 * What to do first in a level, as data: the [kind] of step, and where. [storey] is the storey from the
 * ground, 0 for the ground one: the one the columns stand in, or the one the beams and slab roof.
 */
data class FirstStepHint(
    val kind: FirstStepKind,
    val storey: Int? = null,
    val nodes: List<PlanNode> = emptyList(),
    val beams: List<Pair<FrameLine, Int>> = emptyList(),
    val bays: List<PlanBay> = emptyList(),
    val gap: BuildingGap? = null,
)

/** What to build first in [level] from [build], read from the level's floors and core's checks (see above). */
fun firstStepHintOf(
    level: BuildingLevel,
    build: BuildingBuild,
): FirstStepHint {
    val grid = level.grid
    val parts = level.given + build.parts
    val columns = parts.filterIsInstance<BuildingPart.Column>().map { it.at to it.storey }.toSet()
    val beams = parts.filterIsInstance<BuildingPart.Beam>().map { Triple(it.line, it.bay, it.level) }.toSet()
    val slabs = parts.filterIsInstance<BuildingPart.Slab>().map { it.bay to it.level }.toSet()
    // The floors the level asks for: each loaded bay, at its level.
    val floors =
        level.loads
            .flatMap { load -> (load.bays ?: grid.allBays()).map { it to load.level } }
            .distinct()
    // The beams those floors need, under the edges that carry their slabs.
    val neededBeams =
        floors
            .flatMap { (bay, k) -> grid.carryingEdgesOf(bay).map { Triple(it, bay.bayAlong(it), k) } }
            .distinct()

    // A node a column can stand on all the way down: a foundation, or a column the level gives at the ground.
    fun groundable(node: PlanNode) = node in level.foundations || (node to 0) in columns

    // The columns those beams need: under each end, through every storey down to the ground.
    val neededColumns =
        neededBeams
            .flatMap { (line, bay, k) ->
                grid
                    .endsOf(line, bay)
                    .toList()
                    .filter(::groundable)
                    .flatMap { node -> (0 until k).map { node to it } }
            }.distinct()
    for (storey in grid.storeys.indices) {
        val k = storey + 1
        val missingColumns = neededColumns.filter { it.second == storey && it !in columns }.map { it.first }
        if (missingColumns.isNotEmpty()) {
            return FirstStepHint(FirstStepKind.COLUMNS, storey, nodes = missingColumns.sortedWith(NODE_ORDER))
        }
        val missingBeams = neededBeams.filter { it.third == k && it !in beams }.map { it.first to it.second }
        if (missingBeams.isNotEmpty()) {
            return FirstStepHint(FirstStepKind.BEAMS, storey, beams = missingBeams.sortedWith(BEAM_ORDER))
        }
        val missingSlabs = floors.filter { it.second == k && it !in slabs }.map { it.first }
        if (missingSlabs.isNotEmpty()) return FirstStepHint(FirstStepKind.SLAB, storey, bays = missingSlabs)
    }
    val gap = buildingGapsOf(level, build).firstOrNull()
    return if (gap != null) FirstStepHint(FirstStepKind.FIX, gap = gap) else FirstStepHint(FirstStepKind.TEST)
}

/** [hint] in plain words of [language]: what to build first, and where, by the labels of the drawing. */
fun firstStepHintSentence(
    hint: FirstStepHint,
    level: BuildingLevel,
    build: BuildingBuild,
    language: Language,
): String {
    val storey = (hint.storey ?: 0) + 1
    return when (hint.kind) {
        FirstStepKind.COLUMNS -> {
            val at = listed(hint.nodes.map(::nodeLabel), language)
            language.text(
                english = "Build from the ground up: storey $storey still needs columns at $at.",
                spanish = "Construye desde abajo: al piso $storey aún le faltan columnas en $at.",
            )
        }

        FirstStepKind.BEAMS -> {
            val on = listed(hint.beams.map { (line, bay) -> beamLabel(level.grid, line, bay) }, language)
            val many = hint.beams.size > 1
            language.text(
                english =
                    "Next, the beams that carry the slab on top of storey $storey: " +
                        (if (many) "on axes" else "on axis") + " $on.",
                spanish =
                    "Luego, las vigas que cargan la losa de techo del piso $storey: " +
                        (if (many) "en los ejes" else "en el eje") + " $on.",
            )
        }

        FirstStepKind.SLAB -> {
            val where = listed(hint.bays.map { bayLabel(it, language) }, language)
            language.text(
                english = "Now the floor: storey $storey still needs its slab on top $where.",
                spanish = "Ahora el piso: al piso $storey aún le falta su losa de techo $where.",
            )
        }

        FirstStepKind.FIX -> {
            val what = hint.gap?.let { buildingGapWhat(it, level, build, language) }.orEmpty()
            language.text(english = "Fix this first: ", spanish = "Arregla esto primero: ") +
                what.replaceFirstChar(Char::lowercase)
        }

        FirstStepKind.TEST -> {
            language.text(
                english =
                    "Everything the level asks for is there. Press Test: it shows what is too weak, " +
                        "and the next hint will say where it broke.",
                spanish =
                    "Ya está todo lo que pide el nivel. Pulsa Probar: verás qué es demasiado débil, " +
                        "y la siguiente pista dirá dónde se rompió.",
            )
        }
    }
}

/** A beam's place on a drawing: its axis and the axes at its ends, "A 1–2". */
private fun beamLabel(
    grid: BuildingGrid,
    line: FrameLine,
    bay: Int,
): String {
    val (a, b) = grid.endsOf(line, bay)
    val crossing = if (line.axis == Axis.X) Axis.Y else Axis.X

    fun label(node: PlanNode) = lineLabel(FrameLine(crossing, if (crossing == Axis.Y) node.i else node.j))
    return "${lineLabel(line)} ${label(a)}–${label(b)}"
}

/** Up to [SHOWN] labels joined, and how many more there are. */
private fun listed(
    labels: List<String>,
    language: Language,
): String {
    val shown = labels.take(SHOWN).joinToString(", ")
    val more = labels.size - SHOWN
    return if (more > 0) shown + language.text(" and $more more", " y $more más") else shown
}

private val NODE_ORDER = compareBy<PlanNode>({ it.j }, { it.i })
private val BEAM_ORDER = compareBy<Pair<FrameLine, Int>>({ it.first.axis }, { it.first.index }, { it.second })
private const val SHOWN = 4
