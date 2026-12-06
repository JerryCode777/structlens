package io.github.jerrycode777.structlens.core.game

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs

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
    /** It carried everything to the end of the test. Parts may have broken on the way: see [BuildingRun.breaks]. */
    STANDS,

    /** It fell: see [BuildingRun.collapse]. */
    COLLAPSES,

    /** Nothing broke, but it moved sideways more than the level allows. */
    SWAYS_TOO_FAR,

    /** It was not tested: see [BuildingRun.gaps]. */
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
 * How far a joint may move, in cells, before the structure is taken to be falling. A game value: the
 * analysis assumes small movements, and half a cell is far outside that.
 */
internal const val GIVES_WAY = 1.0 * GameLevel.CELL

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
