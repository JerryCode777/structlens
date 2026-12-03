package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.assessment.LOW_EVIDENCE_QUALITIES
import io.github.jerrycode777.structlens.core.assessment.isWallBearing
import io.github.jerrycode777.structlens.core.assessment.plannedSubjectsFor
import io.github.jerrycode777.structlens.core.assessment.showsTheBuilding
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator

/** A part of the building the sketch can show as seen, unclear or unknown. */
enum class BuildingPart(
    /** The photo subject this part is seen through; null for the foundation, which no photograph is asked for. */
    val subject: ElementType?,
) {
    FACADE(ElementType.FACADE),
    COLUMNS(ElementType.COLUMN),
    BEAMS(ElementType.BEAM),
    WALLS(ElementType.WALL),
    JOINTS(ElementType.JOINT),
    EXPANSION(ElementType.EXPANSION),
    NEIGHBOUR(ElementType.ADJACENT_BUILDING),
    FOUNDATION(null),
}

/** How much is known about a part from the photographs. */
enum class PartState {
    /** At least one photograph of it was reviewed as sufficient. */
    SEEN,

    /** It was photographed and no photograph has been reviewed yet. */
    WAITING_FOR_REVIEW,

    /** It was photographed, and every photograph was reviewed as unclear or insufficient. */
    UNCLEAR,

    /** No photograph of it exists. */
    NOT_PHOTOGRAPHED,

    /** The only photographs filed under it do not show the building, so it counts as not photographed. */
    PHOTO_SHOWS_SOMETHING_ELSE,

    /** Photographs cannot establish it. Only the foundation is in this state, always. */
    NOT_VISIBLE_IN_PHOTOS,

    /** The building does not have this part, or the owner declared it absent: nothing is drawn for it. */
    NOT_APPLICABLE,
    ;

    /** True for the states the sketch draws as not known: nothing usable was photographed. */
    val isUnknown: Boolean
        get() = this == NOT_PHOTOGRAPHED || this == PHOTO_SHOWS_SOMETHING_ELSE || this == NOT_VISIBLE_IN_PHOTOS
}

/** Something the owner declared, or that was observed, and that the sketch shows as a feature. */
enum class SceneFeature {
    /** A wall, column or support was declared removed, or an opening made later. */
    OPENING_WHERE_SUPPORT_WAS_REMOVED,

    /** The building was declared to stand on a slope, at a cut or on filled ground. */
    SLOPE_OR_FILL,

    /** A recent excavation or lost ground was declared beside the building. */
    EXCAVATION_BESIDE,

    /** A heavy load was declared added on an upper floor or on the roof. */
    ADDED_LOAD_ON_TOP,

    /** Little or no separation from a neighbouring building was observed. */
    NEIGHBOUR_CLOSE_BY,

    /** The ground floor was declared mostly open, such as a shop or a garage. */
    OPEN_GROUND_FLOOR,
}

/** One finding pinned on the sketch. [number] is its position in the findings list, starting at 1. */
data class ScenePin(
    val number: Int,
    val findingId: String,
    val priority: InspectionPriority,
    val element: ElementType,
    val restsOnLowQualityEvidence: Boolean,
    /** The finding's title, shown beside the sketch where there is room for labels. */
    val label: String = "",
)

/**
 * What the sketch draws: only what is known about this home, and how it is known. It is a
 * description, not a drawing, so it can be tested without a screen and compared with another scene
 * to see what changed.
 *
 * Nothing in it is assumed. An unknown number of storeys stays null, an unknown expansion is not an
 * added storey, and an unknown answer about the building's history adds no feature.
 */
data class BuildingScene(
    /** Storeys as declared, or null when unknown. */
    val storeys: Int?,
    /** True when the owner declared that storeys were added later. The top storey is then drawn as added. */
    val topStoreyAdded: Boolean,
    /** True when the declared material has columns and beams to draw. False for wall-bearing and unknown materials. */
    val hasFrame: Boolean,
    /** True when the declared material is one in which the walls carry the building (adobe, brick without columns). */
    val wallBearing: Boolean,
    /** True when the owner declared having information about the foundation. It is still not seen. */
    val foundationDeclared: Boolean,
    val parts: Map<BuildingPart, PartState>,
    val features: Set<SceneFeature>,
    /** One pin per finding, in the order of the findings list. */
    val pins: List<ScenePin>,
    /** The outline on the ground the storeys are raised from. A placeholder rectangle until a plan is known. */
    val footprint: Footprint = Footprint.Default,
) {
    /**
     * Levels the sketch draws. An unknown number of storeys is drawn as one ghost level with a
     * question mark, or two when a storey was declared added, because an added storey sits on
     * something. Tall buildings are drawn as [MAX_DRAWN_STOREYS].
     */
    val drawnStoreys: Int
        get() = maxOf(storeys ?: 1, if (topStoreyAdded) 2 else 1).coerceIn(1, MAX_DRAWN_STOREYS)

    fun stateOf(part: BuildingPart): PartState = parts.getValue(part)

    /** Parts seen in a sufficient photograph, in drawing order. */
    val seenParts: List<BuildingPart>
        get() = BuildingPart.entries.filter { stateOf(it) == PartState.SEEN }

    /** Parts the building has and nothing usable shows yet, in drawing order. */
    val unseenParts: List<BuildingPart>
        get() = BuildingPart.entries.filter { stateOf(it) != PartState.SEEN && stateOf(it) != PartState.NOT_APPLICABLE }

    /**
     * This scene as an illustration of a kind of home, not of one home: every part the building has
     * is drawn as if seen, and there are no pins. It is for examples and galleries, where there are
     * no photographs and nothing to say about evidence. The foundation still is not shown as seen.
     */
    fun asIllustration(): BuildingScene =
        copy(
            parts =
                parts.mapValues { (_, state) ->
                    if (state == PartState.NOT_APPLICABLE ||
                        state == PartState.NOT_VISIBLE_IN_PHOTOS
                    ) {
                        state
                    } else {
                        PartState.SEEN
                    }
                },
            pins = emptyList(),
        )

    companion object {
        /** The tallest building the sketch draws storey by storey; a taller one is drawn with this many. */
        const val MAX_DRAWN_STOREYS = 5
    }
}

/** What a sketch is a picture of, which decides whether it talks about evidence. */
enum class SketchStyle {
    /** One real home: line styles say what was seen, declared or unknown, and findings are pinned on it. */
    EVIDENCE,

    /** A kind of home, for examples: drawn solid and neutral, with no evidence states, pins or legend. */
    ILLUSTRATION,
}

/** The materials the inspection plan asks columns (or posts), beams and joints of. */
private val FRAME_MATERIALS =
    setOf(
        ConstructionMaterial.REINFORCED_CONCRETE,
        ConstructionMaterial.CONFINED_MASONRY,
        ConstructionMaterial.TIMBER,
        ConstructionMaterial.STEEL,
    )

/**
 * Describes what to draw for [assessment] and the [result] the rule engine gave for it. Pure and
 * deterministic: the same assessment and result always give the same scene.
 *
 * [footprint] is the outline on the ground. By default it is taken from the plan the owner drew,
 * when there is one in one piece, and is otherwise a placeholder rectangle.
 */
fun buildingSceneOf(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    footprint: Footprint = footprintFor(assessment),
): BuildingScene {
    val profile = assessment.profile
    val history = profile.history
    val planned = plannedSubjectsFor(profile)
    val poundingObserved = assessment.observations.any { it.indicator == StructuralIndicator.POUNDING_GAP }
    val parts =
        BuildingPart.entries.associateWith { part ->
            when (val subject = part.subject) {
                null -> PartState.NOT_VISIBLE_IN_PHOTOS
                !in planned -> PartState.NOT_APPLICABLE
                else -> assessment.stateOf(subject)
            }
        }
    return BuildingScene(
        storeys = profile.storeys?.takeIf { it >= 1 },
        topStoreyAdded = profile.hasVerticalExpansion == Answer.YES,
        hasFrame = profile.primaryMaterial in FRAME_MATERIALS,
        wallBearing = profile.isWallBearing,
        foundationDeclared = profile.hasFoundationInformation == Answer.YES,
        parts = parts,
        features =
            setOfNotNull(
                SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED.takeIf { history.supportRemovedOrOpened == Answer.YES },
                SceneFeature.SLOPE_OR_FILL.takeIf { history.onSlopeCutOrFill == Answer.YES },
                SceneFeature.EXCAVATION_BESIDE.takeIf { history.excavationOrLostGroundBeside == Answer.YES },
                SceneFeature.ADDED_LOAD_ON_TOP.takeIf {
                    history.heavyLoadAdded == Answer.YES && history.addedLoadIsOnAnUpperFloor == Answer.YES
                },
                SceneFeature.NEIGHBOUR_CLOSE_BY.takeIf { poundingObserved },
                SceneFeature.OPEN_GROUND_FLOOR.takeIf { profile.hasOpenGroundFloor == Answer.YES },
            ),
        pins =
            result.findings.mapIndexed { index, finding ->
                ScenePin(
                    number = index + 1,
                    findingId = finding.id,
                    priority = finding.priority,
                    element = finding.element,
                    restsOnLowQualityEvidence = finding.restsOnLowQualityEvidence,
                    label = finding.title,
                )
            },
        footprint = footprint,
    )
}

/** What the photographs filed under [subject] let the sketch show. */
private fun BuildingAssessment.stateOf(subject: ElementType): PartState {
    val filed = evidence.filter { it.subject == subject }
    val ofTheBuilding = filed.filter { it.showsTheBuilding }
    return when {
        ofTheBuilding.any { it.quality == EvidenceQuality.SUFFICIENT } -> PartState.SEEN
        ofTheBuilding.any { it.quality == EvidenceQuality.NOT_REVIEWED } -> PartState.WAITING_FOR_REVIEW
        ofTheBuilding.any { it.quality in LOW_EVIDENCE_QUALITIES } -> PartState.UNCLEAR
        filed.isNotEmpty() -> PartState.PHOTO_SHOWS_SOMETHING_ELSE
        else -> PartState.NOT_PHOTOGRAPHED
    }
}
