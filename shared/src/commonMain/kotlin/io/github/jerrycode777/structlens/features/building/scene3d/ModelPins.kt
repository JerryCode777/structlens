package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.OpenGroundFloorRule
import io.github.jerrycode777.structlens.core.assessment.PlanFacing
import io.github.jerrycode777.structlens.core.assessment.PlanSketchRule
import io.github.jerrycode777.structlens.core.assessment.readConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import kotlin.math.abs

/**
 * A finding of the rule engine with a place on the model. [number] is its position in the list of
 * findings, starting at 1, so the pin and the list name it the same way.
 */
internal class ModelPin(
    val number: Int,
    val findingId: String,
    val title: String,
    val priority: InspectionPriority,
    val x: Float,
    val y: Float,
    val z: Float,
    /** The layer the pin is lifted with when the storeys are taken apart. */
    val layer: Int,
    /**
     * The part of the model the finding is about, as the four corners of an upright or level
     * rectangle, three numbers each; null when the pin alone marks the place.
     */
    val area: FloatArray? = null,
)

/** The pins of a model, and how many findings have no place on it. */
internal class ModelPins(
    val pins: List<ModelPin>,
    val withoutPlace: Int,
)

/**
 * The findings of [result] that say where on the building they are, placed on [mesh]. Only what
 * the finding itself locates is pinned: a side the plan leaves open, an inward corner of the
 * outline, the ground storey, the storey on top. A finding about the building as a whole, or about
 * something the model does not show, gets no pin: a place is never made up for it.
 */
internal fun modelPinsOf(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    mesh: ModelMesh,
): ModelPins {
    val spec = mesh.spec
    val pins = ArrayList<ModelPin>()
    var withoutPlace = 0
    val planFloor = mesh.floorHeight(spec.planStorey)
    val planWalls = 2 * spec.planStorey + 1
    val wallHeight = ModelMesh.STOREY_HEIGHT - ModelMesh.SLAB_THICKNESS
    result.findings.forEachIndexed { index, finding ->
        val before = pins.size

        fun pin(
            x: Float,
            y: Float,
            z: Float,
            layer: Int,
            area: FloatArray? = null,
        ) {
            pins += ModelPin(index + 1, finding.id, finding.title, finding.priority, x, y, z, layer, area)
        }
        when {
            finding.id == PlanSketchRule.OPEN_SIDE_ID -> {
                val read = assessment.confirmedPlan?.takeIf { spec.outlineSource == OutlineSource.CONFIRMED_PLAN }
                val open =
                    read
                        ?.let(::readConfirmedPlan)
                        ?.measures
                        ?.openShare
                        .orEmpty()
                for ((facing, share) in open) {
                    if (share < PlanSketchRule.OPEN_SIDE_SHARE - SHARE_SLACK) continue
                    val y0 = planFloor
                    val y1 = planFloor + wallHeight
                    val side = sideOf(mesh, facing)
                    pin(
                        (side[0] + side[2]) / 2f,
                        y1,
                        (side[1] + side[3]) / 2f,
                        planWalls,
                        floatArrayOf(
                            side[0],
                            y0,
                            side[1],
                            side[2],
                            y0,
                            side[3],
                            side[2],
                            y1,
                            side[3],
                            side[0],
                            y1,
                            side[1],
                        ),
                    )
                }
            }

            finding.id == PlanSketchRule.INWARD_CORNERS_ID && spec.outlineKnown -> {
                val outline = spec.outline
                val corner =
                    outline.indices.firstOrNull { at ->
                        val a = outline[(at + outline.size - 1) % outline.size]
                        val b = outline[at]
                        val c = outline[(at + 1) % outline.size]
                        ((b - a).normalized() cross (c - b).normalized()) < -INWARD_SINE
                    }
                if (corner != null) pin(outline[corner].x, planFloor + wallHeight, outline[corner].z, planWalls)
            }

            finding.id == OpenGroundFloorRule.id && spec.outlineKnown -> {
                val y0 = mesh.floorHeight(0)
                val y1 = y0 + wallHeight
                pin(
                    (mesh.minX + mesh.maxX) / 2f,
                    (y0 + y1) / 2f,
                    mesh.maxZ,
                    1,
                    floatArrayOf(
                        mesh.minX,
                        y0,
                        mesh.maxZ,
                        mesh.maxX,
                        y0,
                        mesh.maxZ,
                        mesh.maxX,
                        y1,
                        mesh.maxZ,
                        mesh.minX,
                        y1,
                        mesh.maxZ,
                    ),
                )
            }

            finding.element == ElementType.EXPANSION && spec.storeysDeclared && spec.storeys >= 2 -> {
                // Storeys that were added are on top; which ones below the top is not said.
                val top = spec.storeys - 1
                val y0 = mesh.floorHeight(top)
                pin(mesh.maxX, y0 + wallHeight / 2f, mesh.maxZ, 2 * top + 1)
            }
        }
        if (pins.size == before) withoutPlace++
    }
    return ModelPins(pins, withoutPlace)
}

/**
 * The two ends of the longest stretch of the outline that looks towards [facing], as x, z, x, z:
 * the part of that side a pin can stand on. The whole side of the box around the building when no
 * stretch looks that way.
 */
private fun sideOf(
    mesh: ModelMesh,
    facing: PlanFacing,
): FloatArray {
    val outline = mesh.spec.outline
    var best: FloatArray? = null
    var longest = 0f
    for (index in outline.indices) {
        val a = outline[index]
        val b = outline[(index + 1) % outline.size]
        // The outside of a positive outline is to the right of the way it is walked.
        val outX = b.z - a.z
        val outZ = -(b.x - a.x)
        val looks =
            when {
                abs(outZ) >= abs(outX) -> if (outZ > 0f) PlanFacing.FRONT else PlanFacing.BACK
                else -> if (outX > 0f) PlanFacing.RIGHT else PlanFacing.LEFT
            }
        val length = (b - a).length
        if (looks == facing && length > longest) {
            longest = length
            best = floatArrayOf(a.x, a.z, b.x, b.z)
        }
    }
    return best ?: when (facing) {
        PlanFacing.FRONT -> floatArrayOf(mesh.minX, mesh.maxZ, mesh.maxX, mesh.maxZ)
        PlanFacing.BACK -> floatArrayOf(mesh.maxX, mesh.minZ, mesh.minX, mesh.minZ)
        PlanFacing.LEFT -> floatArrayOf(mesh.minX, mesh.minZ, mesh.minX, mesh.maxZ)
        PlanFacing.RIGHT -> floatArrayOf(mesh.maxX, mesh.maxZ, mesh.maxX, mesh.minZ)
    }
}

private const val SHARE_SLACK = 1e-9
private const val INWARD_SINE = 0.34f
