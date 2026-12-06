package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** A view of a building that a part can be placed or changed in. */
@Serializable
enum class BuildingView { PLAN, ELEVATION }

/**
 * Where a part can be placed or changed: a brace only in an elevation, whose slant a plan cannot
 * show; a slab only in plan, which an elevation shows cut through; every other part in both.
 */
val BuildingPart.editableIn: Set<BuildingView>
    get() =
        when (this) {
            is BuildingPart.Brace -> setOf(BuildingView.ELEVATION)
            is BuildingPart.Slab -> setOf(BuildingView.PLAN)
            else -> setOf(BuildingView.PLAN, BuildingView.ELEVATION)
        }

/**
 * The lines of [grid] whose frames this part is in, and whose elevations show it as its own: both
 * lines through a column, the line of a beam, wall or brace, and for a slab the lines of the edges
 * that carry it (see [SlabSpan]).
 */
fun BuildingPart.linesIn(grid: BuildingGrid): List<FrameLine> =
    when (this) {
        is BuildingPart.Column -> listOf(FrameLine(Axis.X, at.j), FrameLine(Axis.Y, at.i))
        is BuildingPart.Beam -> listOf(line)
        is BuildingPart.Wall -> listOf(line)
        is BuildingPart.Brace -> listOf(line)
        is BuildingPart.Slab -> grid.carryingEdgesOf(bay)
    }

/**
 * The nodes this part runs between, as the 3D view draws it: the foot and the head of a column, the
 * two ends of a beam or a brace (the lower end first), and the four corners of a wall or a slab, in
 * order around it.
 */
fun BuildingPart.nodesIn(grid: BuildingGrid): List<GridNode> =
    when (this) {
        is BuildingPart.Column -> {
            listOf(GridNode(at.i, at.j, storey), GridNode(at.i, at.j, storey + 1))
        }

        is BuildingPart.Beam -> {
            grid.endsOf(line, bay).toList().map { GridNode(it.i, it.j, level) }
        }

        is BuildingPart.Wall -> {
            val (a, b) = grid.endsOf(line, bay)
            listOf(
                GridNode(a.i, a.j, storey),
                GridNode(b.i, b.j, storey),
                GridNode(b.i, b.j, storey + 1),
                GridNode(a.i, a.j, storey + 1),
            )
        }

        is BuildingPart.Brace -> {
            val (a, b) = grid.endsOf(line, bay)
            if (rising) {
                listOf(GridNode(a.i, a.j, storey), GridNode(b.i, b.j, storey + 1))
            } else {
                listOf(GridNode(b.i, b.j, storey), GridNode(a.i, a.j, storey + 1))
            }
        }

        is BuildingPart.Slab -> {
            listOf(
                GridNode(bay.i, bay.j, level),
                GridNode(bay.i + 1, bay.j, level),
                GridNode(bay.i + 1, bay.j + 1, level),
                GridNode(bay.i, bay.j + 1, level),
            )
        }
    }

/** A point in space in cells: [x] along X, [y] along Y in plan, [z] up. */
@Serializable
data class Point3(
    val x: Double,
    val y: Double,
    val z: Double,
)

/** Where [node] is in space, in cells, before any load moves it. */
fun BuildingGrid.positionOf(node: GridNode): Point3 =
    Point3(xs[node.i].toDouble(), ys[node.j].toDouble(), heightOf(node.k).toDouble())

/**
 * How far [at] has moved, in cells: [dx] along X from the frame of its X line, [dy] along Y from the
 * frame of its Y line, and [dz] up, the sum of what those two frames say, since each shortens the
 * columns by the share of the weight it carries. A plan draws dx and dy,
 * an elevation of an X line dx and dz, of a Y line dy and dz, the 3D view all three.
 */
@Serializable
data class NodeShift(
    val at: GridNode,
    val dx: Double,
    val dy: Double,
    val dz: Double,
)

/**
 * A warning that a storey would twist, which the game does not simulate. Along [along], the centre of
 * the storey's stiffness sits off the centre of the weight it carries by [share] of the plan's size
 * across that direction. It never changes how a test ends.
 */
@Serializable
data class TwistNote(
    /** The storey, from 0 for the ground storey. */
    val storey: Int,
    val along: Axis,
    val share: Double,
)

/** One solved state of a building in a test: like [RunStep], with the direction of the sideways load. */
@Serializable
data class BuildingRunStep(
    val index: Int,
    val loadStep: Int,
    val phase: RunPhase,
    /** Along which direction the wind blows or the ground shakes; null for the dead load and the people. */
    val direction: Axis? = null,
    val phaseStep: Int = 0,
    val phaseSteps: Int = 0,
    val live: Double = 0.0,
    val wind: Double = 0.0,
    val shake: Double = 0.0,
    /** Where every node that a part reaches has moved to. */
    val shifts: List<NodeShift>,
    /** For every part still standing, slabs too, by id: the share of its strength in use. Above 1 it breaks. */
    val use: Map<String, Double>,
    val broke: PartBreak? = null,
)

/**
 * A test of one build in one building level, from the first step to its end, with the directions the
 * loads came from and any [twist] warnings, which are told and never scored. Deterministic: the same
 * level and build always give the same run. Everything in it is data; the words are someone else's.
 */
@Serializable
data class BuildingRun(
    val levelId: String,
    val outcome: RunOutcome,
    /** Set when [outcome] is a collapse. */
    val collapse: CollapseKind? = null,
    val steps: List<BuildingRunStep> = emptyList(),
    /** Every part that broke, in order. The first is where the trouble started. */
    val breaks: List<PartBreak> = emptyList(),
    /** What kept the build from being tested. */
    val gaps: List<BuildingGap> = emptyList(),
    val cost: Int = 0,
    /** The part that worked hardest in the whole test and the share of its strength it reached. */
    val hardestPartId: String? = null,
    val hardestUse: Double = 0.0,
    /** The lines whose frames the hardest part is in (see [BuildingPart.linesIn]). */
    val hardestLines: List<FrameLine> = emptyList(),
    /** The furthest any node moved sideways in the whole test. */
    val widestSway: Double = 0.0,
    /** 0 unless it stands on a level that is scored; then one, two or three (see [StarRule]). */
    val stars: Int = 0,
    val twist: List<TwistNote> = emptyList(),
) {
    /** The first part that broke, or null when none did. */
    val firstBreak: PartBreak? get() = breaks.firstOrNull()

    /** Where every node ended: the shifts of the last step, or none when there was no step. */
    val finalShifts: List<NodeShift> get() = steps.lastOrNull()?.shifts.orEmpty()
}

/** The share of the plan beyond which a storey's stiffness is off its weight enough to be told (see [TwistNote]). */
const val TWIST_WARNING_SHARE = 0.1

/** The warning [note] in plain words of [language], saying that the game does not simulate twisting. */
fun twistSentence(
    note: TwistNote,
    language: Language,
): String {
    val percent = (note.share * PERCENT).roundToInt()
    val storey = note.storey + 1
    val axis = note.along.name
    return language.text(
        english =
            "On storey $storey, for a push along $axis, the stiff parts stand $percent% of the plan off the " +
                "middle of the weight: a real building would twist as well as sway. This game does not " +
                "simulate twisting, so the test does not count it.",
        spanish =
            "En el piso $storey, ante un empuje en $axis, las piezas rígidas quedan a un $percent% de la planta " +
                "del centro del peso: un edificio real se torcería además de desplazarse. Este juego no " +
                "simula la torsión, así que la prueba no la cuenta.",
    )
}

private const val PERCENT = 100
