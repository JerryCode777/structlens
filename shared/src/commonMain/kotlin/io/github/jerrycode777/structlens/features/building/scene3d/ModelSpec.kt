package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.assessment.Extent
import io.github.jerrycode777.structlens.core.assessment.isWallBearing
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanScale
import io.github.jerrycode777.structlens.core.domain.PlanSide
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.features.building.Footprint
import io.github.jerrycode777.structlens.features.building.FootprintCell
import io.github.jerrycode777.structlens.features.building.footprintFor
import io.github.jerrycode777.structlens.features.building.footprintOf

/** The kind of roof the model raises, from the shape the owner declared (see [roofKindOf]). */
enum class RoofKind {
    /** Not declared: drawn as a translucent lid, never as a roof. */
    UNDECLARED,

    /** A flat slab. */
    FLAT,

    /**
     * A roof that slopes. Over an outline with four corners it is two slopes meeting at a ridge along
     * the longer side; over any other outline it is one slope across the shorter side, which fits a
     * plane over any shape. The owner says only that the roof slopes; which of the two is the model's.
     */
    GABLE,
}

/** Where the outline of the model comes from. */
enum class OutlineSource {
    /** The plan the owner confirmed from their drawing. */
    CONFIRMED_PLAN,

    /** The plan the owner drew on the grid: an outline, without the walls. */
    GRID_SKETCH,

    /** Nothing was drawn: a placeholder rectangle that claims nothing about the real shape. */
    PLACEHOLDER,
}

/**
 * What the model is built from: only what the owner drew and declared, and a flag for everything
 * they did not. A description, not a drawing, so it can be tested without a screen.
 *
 * Lengths are in world units. With [toScale] they are metres along the ground; otherwise the longer
 * side of the plan is [SCHEMATIC_SPAN] units and nothing can be measured on the model. Heights are
 * never to scale: no answer declares one.
 */
internal data class BuildingModelSpec(
    /** The outline on the ground, positive, centred on the origin, with the front towards +z. */
    val outline: List<P2>,
    val outlineSource: OutlineSource,
    /** The walls the plan shows, for the storey at [planStorey]. Empty when no plan shows walls. */
    val walls: List<WallLine>,
    val columns: List<P2>,
    /** The flights of stairs the plan shows, on the storey at [planStorey]. */
    val stairs: List<StairFlight> = emptyList(),
    /**
     * True when the owner said the other storeys have the same walls as the drawn one, and the plan
     * shows walls: every storey is then drawn with them. False keeps the others as unknown shells.
     */
    val otherStoreysRepeat: Boolean = false,
    /**
     * False when the owner did not say they know how the foundation was built: the band the building
     * stands on is then drawn as unknown. It stands for the foundation, which no photograph shows.
     */
    val foundationKnown: Boolean = true,
    /** Storeys drawn: the declared number, or one when it is not declared. */
    val storeys: Int,
    val storeysDeclared: Boolean,
    /** The storey the plan shows, counted from 0. The others repeat its outline and nothing else. */
    val planStorey: Int,
    val material: ConstructionMaterial,
    /** True when the declared material is one in which the walls carry the building. */
    val wallBearing: Boolean,
    val roof: RoofKind,
    /** True when the owner marked the street side on the drawing. */
    val frontMarked: Boolean,
    /** True when the owner declared lengths, so the ground plan is in metres. */
    val toScale: Boolean,
    /** The beams the plan shows, at the top of the storey at [planStorey]. */
    val beams: List<BeamLine> = emptyList(),
    /** How thick the members are drawn, and which of those sizes the owner declared. */
    val sizes: ModelSizes = ModelSizes(),
    /** What the owner says holds the building up. Shown in the legend; it changes nothing in the mesh. */
    val structuralSystem: StructuralSystem = StructuralSystem.UNKNOWN,
) {
    /** True when the walls of the plan's storey are known. */
    val wallsKnown: Boolean get() = walls.isNotEmpty()

    /** True when the building's outline is the owner's and not a placeholder. */
    val outlineKnown: Boolean get() = outlineSource != OutlineSource.PLACEHOLDER
}

/** A beam as the model draws it: a straight run from [a] to [b] under the floor above. */
internal data class BeamLine(
    val a: P2,
    val b: P2,
)

/**
 * How thick columns, beams and walls are drawn, in world units, and whether each is the size the
 * owner declared or a schematic one. A declared size is taken as metres; it is true to the plan only
 * when the plan is to scale ([BuildingModelSpec.toScale]), and otherwise only to the height of a
 * storey. A schematic size is a proportion chosen to read well and claims nothing.
 *
 * A declared size outside what the model can draw is drawn at the nearest size it can
 * (see [modelSizesOf]) and still counts as declared.
 */
internal data class ModelSizes(
    /** The side of a column across the front of the building. */
    val columnWidth: Float = 2 * ModelMesh.COLUMN_HALF,
    /** The side of a column from front to back. */
    val columnDepth: Float = 2 * ModelMesh.COLUMN_HALF,
    val columnDeclared: Boolean = false,
    val beamWidth: Float = SCHEMATIC_BEAM_WIDTH,
    /** How far a beam hangs below the floor above. */
    val beamDepth: Float = SCHEMATIC_BEAM_DEPTH,
    val beamDeclared: Boolean = false,
    /** Half the thickness of an outside wall. */
    val exteriorHalf: Float = ModelMesh.EXTERIOR_HALF,
    /** Half the thickness of an inside wall. One declared thickness stands for both kinds. */
    val interiorHalf: Float = ModelMesh.INTERIOR_HALF,
    val wallDeclared: Boolean = false,
)

/** The sizes to draw for what the owner declared in [declared]; whatever is not declared stays schematic. */
internal fun modelSizesOf(declared: MemberSizes): ModelSizes {
    val sizes = declared.normalized()
    var drawn = ModelSizes()
    sizes.column?.let {
        drawn =
            drawn.copy(
                columnWidth = (it.widthCm / CM).coerceIn(DRAWABLE_SIDE),
                columnDepth = (it.depthCm / CM).coerceIn(DRAWABLE_SIDE),
                columnDeclared = true,
            )
    }
    sizes.beam?.let {
        drawn =
            drawn.copy(
                beamWidth = (it.widthCm / CM).coerceIn(DRAWABLE_SIDE),
                beamDepth = (it.depthCm / CM).coerceIn(DRAWABLE_SIDE),
                beamDeclared = true,
            )
    }
    sizes.wallThicknessCm?.let {
        val half = (it / CM / 2).coerceIn(DRAWABLE_WALL_HALF)
        drawn = drawn.copy(exteriorHalf = half, interiorHalf = half, wallDeclared = true)
    }
    return drawn
}

private const val CM = 100f
internal const val SCHEMATIC_BEAM_WIDTH = 0.25f
internal const val SCHEMATIC_BEAM_DEPTH = 0.4f

/** The sides of a column or a beam the model can draw, in world units: thinner disappears, thicker fills a room. */
private val DRAWABLE_SIDE = 0.08f..1.2f

/** Half the thickness of a wall the model can draw, in world units. */
private val DRAWABLE_WALL_HALF = 0.04f..0.4f

/**
 * A flight of stairs as the model draws it: a straight run from [foot] to [head]. The plan gives only
 * where the stairs are; the run is laid along the nearest wall, because nothing says which way they
 * climb, and is as long as fits inside the outline.
 */
internal data class StairFlight(
    val foot: P2,
    val head: P2,
)

/** The longer side of a plan without declared lengths, in world units. */
internal const val SCHEMATIC_SPAN = 10f

/** The sizes of the longer side, in metres, that the model is drawn at when they are declared. */
private val DRAWABLE_SPAN_METRES = 3.0..60.0

/**
 * The model of [assessment]: its confirmed plan when there is a usable one, else the outline of
 * the grid sketch, else a placeholder. The plan is drawn in metres when the lengths its owner
 * declared agree on a size, and to no scale otherwise.
 */
internal fun modelSpecOf(
    assessment: BuildingAssessment,
    roof: RoofKind = roofKindOf(assessment),
): BuildingModelSpec {
    val profile = assessment.profile
    val declaredStoreys = profile.storeys?.takeIf { it >= 1 }
    val storeys = declaredStoreys ?: 1
    val plan = assessment.confirmedPlan?.takeIf { it.isUsable }
    val base =
        BuildingModelSpec(
            outline = emptyList(),
            outlineSource = OutlineSource.PLACEHOLDER,
            walls = emptyList(),
            columns = emptyList(),
            storeys = storeys,
            storeysDeclared = declaredStoreys != null,
            planStorey = 0,
            material = profile.primaryMaterial,
            wallBearing = profile.isWallBearing,
            roof = roof,
            frontMarked = false,
            toScale = false,
            foundationKnown = profile.hasFoundationInformation == Answer.YES,
            sizes = modelSizesOf(profile.memberSizes),
            structuralSystem = profile.structuralSystem,
        )
    if (plan != null) {
        // Only a yes repeats the drawn storey; a no and an unknown both leave the others unknown.
        return base.withPlan(
            plan,
            (plan.scale() as? PlanScale.Declared)?.metresPerUnit,
            repeatsOnOtherStoreys = profile.storeysAlike == Answer.YES,
        )
    }
    val drawn = footprintOf(assessment.planSketch)
    return base.copy(
        outline = outlineOf(drawn ?: footprintFor(assessment)),
        outlineSource = if (drawn != null) OutlineSource.GRID_SKETCH else OutlineSource.PLACEHOLDER,
        // The grid is drawn with the front below, and its owner chooses which side that is.
        frontMarked = drawn != null,
    )
}

/**
 * The roof to raise for [assessment]: flat or with slopes when its owner said so, and undeclared,
 * a translucent lid, for as long as they did not. Nothing else decides it: not the material, not
 * the answer about a heavy roof, not a photograph.
 */
internal fun roofKindOf(assessment: BuildingAssessment): RoofKind =
    when (assessment.profile.roofShape) {
        RoofShape.FLAT -> RoofKind.FLAT
        RoofShape.SLOPED -> RoofKind.GABLE
        RoofShape.UNKNOWN -> RoofKind.UNDECLARED
    }

private fun BuildingModelSpec.withPlan(
    plan: ConfirmedPlan,
    metresPerUnit: Double?,
    repeatsOnOtherStoreys: Boolean,
): BuildingModelSpec {
    val proposal = plan.proposal
    val turn = turnToFront(plan)
    val turned = proposal.outline.map(turn)
    val extent = Extent.of(turned)
    val span = maxOf(extent.width, extent.height)
    // A declared size the model cannot be raised at, such as a home one metre wide, is not used.
    val metres = metresPerUnit?.takeIf { it * span in DRAWABLE_SPAN_METRES }
    val scale = metres?.toFloat() ?: (SCHEMATIC_SPAN / span.toFloat())
    val centreX = (extent.minX + extent.maxX) / 2
    val centreY = (extent.minY + extent.maxY) / 2

    fun world(point: PlanPoint): P2 {
        val at = turn(point)
        return P2(((at.x - centreX) * scale).toFloat(), ((at.y - centreY) * scale).toFloat())
    }
    val walls =
        proposal.walls.mapIndexed { index, wall ->
            val a = world(wall.a)
            val b = world(wall.b)
            val length = (b - a).length
            WallLine(
                a = a,
                b = b,
                exterior = wall.kind == WallKind.EXTERIOR,
                openings =
                    proposal.openings.filter { it.wallIndex == index }.map {
                        WallGap((it.from * length).toFloat(), (it.to * length).toFloat(), it.kind.style)
                    },
            )
        }
    val outline = simplified(positive(proposal.outline.map(::world)))
    return copy(
        outline = outline,
        outlineSource = OutlineSource.CONFIRMED_PLAN,
        walls = walls,
        columns = proposal.columns.map(::world),
        stairs = proposal.stairs.map { flightAt(world(it), walls, outline) },
        beams = proposal.beams.map { BeamLine(world(it.a), world(it.b)) },
        otherStoreysRepeat = repeatsOnOtherStoreys && walls.isNotEmpty(),
        planStorey = ((proposal.storey ?: 1) - 1).coerceIn(0, storeys - 1),
        frontMarked = plan.front != null,
        toScale = metres != null,
    )
}

/** The flight drawn for stairs at [at]: along the nearest wall, shortened until both its ends are inside [outline]. */
private fun flightAt(
    at: P2,
    walls: List<WallLine>,
    outline: List<P2>,
): StairFlight {
    val nearest =
        walls.minByOrNull { wall ->
            val along = wall.b - wall.a
            val t =
                (((at.x - wall.a.x) * along.x + (at.z - wall.a.z) * along.z) / (along.length * along.length))
                    .coerceIn(
                        0f,
                        1f,
                    )
            (at - (wall.a + along * t)).length
        }
    val direction = nearest?.let { (it.b - it.a) * (1f / (it.b - it.a).length) } ?: P2(1f, 0f)
    val run =
        STAIR_RUNS.firstOrNull { run ->
            inside(at - direction * (run / 2), outline) && inside(at + direction * (run / 2), outline)
        } ?: STAIR_RUNS.last()
    return StairFlight(at - direction * (run / 2), at + direction * (run / 2))
}

/** The lengths a flight is tried at, longest first, in world units. */
private val STAIR_RUNS = listOf(2.4f, 2f, 1.6f, 1.2f)

private val OpeningKind.style: OpeningStyle
    get() =
        when (this) {
            OpeningKind.DOOR -> OpeningStyle.DOOR
            OpeningKind.WINDOW -> OpeningStyle.WINDOW
            OpeningKind.WIDE_OPENING -> OpeningStyle.WIDE
            OpeningKind.UNKNOWN -> OpeningStyle.UNKNOWN
        }

/**
 * How to turn the points of [plan] so that its front is where y is largest, exactly as the rule
 * engine reads it: the side nearest the owner's street-side mark, or the bottom of the drawing.
 * Turned, never mirrored.
 */
private fun turnToFront(plan: ConfirmedPlan): (PlanPoint) -> PlanPoint {
    val front = plan.front?.let(Extent.of(plan.proposal.outline)::nearestSide) ?: PlanSide.BOTTOM
    return { point ->
        when (front) {
            PlanSide.BOTTOM -> point
            PlanSide.TOP -> PlanPoint(-point.x, -point.y)
            PlanSide.RIGHT -> PlanPoint(-point.y, point.x)
            PlanSide.LEFT -> PlanPoint(point.y, -point.x)
        }
    }
}

/**
 * The outer outline of [footprint], positive and centred on the origin, with its longer side
 * [SCHEMATIC_SPAN] units long. A courtyard inside it is not followed.
 */
internal fun outlineOf(footprint: Footprint): List<P2> {
    val cells = footprint.cells
    val next = HashMap<Pair<Int, Int>, MutableList<Pair<Int, Int>>>()

    fun edge(
        fromX: Int,
        fromZ: Int,
        toX: Int,
        toZ: Int,
        neighbour: FootprintCell,
    ) {
        if (neighbour !in cells) next.getOrPut(fromX to fromZ) { ArrayList() } += toX to toZ
    }
    for (cell in cells) {
        val x = cell.x
        val z = cell.z
        edge(x, z, x + 1, z, FootprintCell(x, z - 1))
        edge(x + 1, z, x + 1, z + 1, FootprintCell(x + 1, z))
        edge(x + 1, z + 1, x, z + 1, FootprintCell(x, z + 1))
        edge(x, z + 1, x, z, FootprintCell(x - 1, z))
    }
    val start = next.keys.minWith(compareBy({ it.second }, { it.first }))
    val corners = ArrayList<Pair<Int, Int>>()
    var at = start
    var guard = next.size * 4 + 4
    do {
        corners += at
        val choices = next[at] ?: break
        // Where two squares touch only at a corner, the first way on is taken and the rest is left out.
        at = choices.removeAt(0)
    } while (at != start && guard-- > 0)
    val width = footprint.maxX - footprint.minX + 1
    val depth = footprint.maxZ - footprint.minZ + 1
    val unit = SCHEMATIC_SPAN / maxOf(width, depth)
    val centreX = footprint.minX + width / 2f
    val centreZ = footprint.minZ + depth / 2f
    return simplified(positive(corners.map { (x, z) -> P2((x - centreX) * unit, (z - centreZ) * unit) }))
}
