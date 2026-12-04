package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.runtime.Composable
import io.github.jerrycode777.structlens.core.assessment.showsTheBuilding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.confidence_high
import io.github.jerrycode777.structlens.resources.confidence_low
import io.github.jerrycode777.structlens.resources.confidence_medium
import io.github.jerrycode777.structlens.resources.element_adjacent_building
import io.github.jerrycode777.structlens.resources.element_beam
import io.github.jerrycode777.structlens.resources.element_column
import io.github.jerrycode777.structlens.resources.element_expansion
import io.github.jerrycode777.structlens.resources.element_facade
import io.github.jerrycode777.structlens.resources.element_foundation
import io.github.jerrycode777.structlens.resources.element_joint
import io.github.jerrycode777.structlens.resources.element_non_structural
import io.github.jerrycode777.structlens.resources.element_slab
import io.github.jerrycode777.structlens.resources.element_wall
import io.github.jerrycode777.structlens.resources.element_whole_building
import io.github.jerrycode777.structlens.resources.field_age
import io.github.jerrycode777.structlens.resources.field_beam_section
import io.github.jerrycode777.structlens.resources.field_column_section
import io.github.jerrycode777.structlens.resources.field_context_earth_base
import io.github.jerrycode777.structlens.resources.field_context_flooding
import io.github.jerrycode777.structlens.resources.field_context_heavy_roof
import io.github.jerrycode777.structlens.resources.field_context_rust
import io.github.jerrycode777.structlens.resources.field_context_timber
import io.github.jerrycode777.structlens.resources.field_country
import io.github.jerrycode777.structlens.resources.field_damage_event
import io.github.jerrycode777.structlens.resources.field_damage_new
import io.github.jerrycode777.structlens.resources.field_damage_note
import io.github.jerrycode777.structlens.resources.field_drawings
import io.github.jerrycode777.structlens.resources.field_engineer
import io.github.jerrycode777.structlens.resources.field_excavation
import io.github.jerrycode777.structlens.resources.field_expansion
import io.github.jerrycode777.structlens.resources.field_foundation
import io.github.jerrycode777.structlens.resources.field_load
import io.github.jerrycode777.structlens.resources.field_load_upper
import io.github.jerrycode777.structlens.resources.field_material
import io.github.jerrycode777.structlens.resources.field_open_ground
import io.github.jerrycode777.structlens.resources.field_region
import io.github.jerrycode777.structlens.resources.field_removed
import io.github.jerrycode777.structlens.resources.field_removed_above
import io.github.jerrycode777.structlens.resources.field_removed_note
import io.github.jerrycode777.structlens.resources.field_roof_shape
import io.github.jerrycode777.structlens.resources.field_setting
import io.github.jerrycode777.structlens.resources.field_settlement
import io.github.jerrycode777.structlens.resources.field_site
import io.github.jerrycode777.structlens.resources.field_storeys
import io.github.jerrycode777.structlens.resources.field_storeys_alike
import io.github.jerrycode777.structlens.resources.field_structural_system
import io.github.jerrycode777.structlens.resources.field_supervision
import io.github.jerrycode777.structlens.resources.field_use
import io.github.jerrycode777.structlens.resources.field_wall_thickness
import io.github.jerrycode777.structlens.resources.photo_not_a_home
import io.github.jerrycode777.structlens.resources.quality_insufficient
import io.github.jerrycode777.structlens.resources.quality_not_reviewed
import io.github.jerrycode777.structlens.resources.quality_sufficient
import io.github.jerrycode777.structlens.resources.quality_unclear
import io.github.jerrycode777.structlens.resources.scope_no_structure_visible
import io.github.jerrycode777.structlens.resources.scope_not_a_building
import io.github.jerrycode777.structlens.resources.scope_not_a_real_structure
import io.github.jerrycode777.structlens.resources.scope_not_a_residential_building
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ElementType.label(): String =
    stringResource(
        when (this) {
            ElementType.FACADE -> Res.string.element_facade
            ElementType.COLUMN -> Res.string.element_column
            ElementType.BEAM -> Res.string.element_beam
            ElementType.WALL -> Res.string.element_wall
            ElementType.SLAB -> Res.string.element_slab
            ElementType.JOINT -> Res.string.element_joint
            ElementType.FOUNDATION -> Res.string.element_foundation
            ElementType.EXPANSION -> Res.string.element_expansion
            ElementType.ADJACENT_BUILDING -> Res.string.element_adjacent_building
            ElementType.NON_STRUCTURAL -> Res.string.element_non_structural
            ElementType.WHOLE_BUILDING -> Res.string.element_whole_building
        },
    )

@Composable
internal fun EvidenceQuality.label(): String =
    stringResource(
        when (this) {
            EvidenceQuality.SUFFICIENT -> Res.string.quality_sufficient
            EvidenceQuality.UNCLEAR -> Res.string.quality_unclear
            EvidenceQuality.INSUFFICIENT -> Res.string.quality_insufficient
            EvidenceQuality.NOT_REVIEWED -> Res.string.quality_not_reviewed
        },
    )

/**
 * How many photos count as photographs of the building. A photo found not to show a home is kept
 * and shown, but it covers nothing, so it is left out wherever photos are counted, as in the plan.
 */
internal val BuildingAssessment.photosOfTheBuilding: Int
    get() = evidence.count { it.showsTheBuilding }

/** How a photo stands, in a few words: that it is not of a home, or else how well it could be read. */
@Composable
internal fun Evidence.statusLabel(): String =
    if (scopeIssue != null) stringResource(Res.string.photo_not_a_home) else quality.label()

/** Why a photo was not analysed, as one sentence. */
@Composable
internal fun PhotoScopeIssue.text(): String =
    stringResource(
        when (this) {
            PhotoScopeIssue.NOT_A_BUILDING -> Res.string.scope_not_a_building
            PhotoScopeIssue.NOT_A_RESIDENTIAL_BUILDING -> Res.string.scope_not_a_residential_building
            PhotoScopeIssue.NO_STRUCTURE_VISIBLE -> Res.string.scope_no_structure_visible
            PhotoScopeIssue.NOT_A_REAL_STRUCTURE -> Res.string.scope_not_a_real_structure
        },
    )

@Composable
internal fun EvidenceConfidence.label(): String =
    stringResource(
        when (this) {
            EvidenceConfidence.HIGH -> Res.string.confidence_high
            EvidenceConfidence.MEDIUM -> Res.string.confidence_medium
            EvidenceConfidence.LOW -> Res.string.confidence_low
        },
    )

@Composable
internal fun ProfileField.label(): String =
    stringResource(
        when (this) {
            ProfileField.COUNTRY -> Res.string.field_country
            ProfileField.REGION -> Res.string.field_region
            ProfileField.STOREYS -> Res.string.field_storeys
            ProfileField.APPROXIMATE_AGE_YEARS -> Res.string.field_age
            ProfileField.PRIMARY_MATERIAL -> Res.string.field_material
            ProfileField.USE -> Res.string.field_use
            ProfileField.HAS_VERTICAL_EXPANSION -> Res.string.field_expansion
            ProfileField.EXPANSION_ASSESSED_BY_ENGINEER -> Res.string.field_engineer
            ProfileField.HAS_STRUCTURAL_DRAWINGS -> Res.string.field_drawings
            ProfileField.BUILT_WITH_PROFESSIONAL_SUPERVISION -> Res.string.field_supervision
            ProfileField.HAS_FOUNDATION_INFORMATION -> Res.string.field_foundation
            ProfileField.DAMAGE_NEW_OR_GROWING -> Res.string.field_damage_new
            ProfileField.DAMAGE_FOLLOWED_AN_EVENT -> Res.string.field_damage_event
            ProfileField.DAMAGE_NOTE -> Res.string.field_damage_note
            ProfileField.SUPPORT_REMOVED_OR_OPENED -> Res.string.field_removed
            ProfileField.SOMETHING_ABOVE_THE_REMOVAL -> Res.string.field_removed_above
            ProfileField.REMOVAL_NOTE -> Res.string.field_removed_note
            ProfileField.ON_SLOPE_CUT_OR_FILL -> Res.string.field_site
            ProfileField.EXCAVATION_OR_LOST_GROUND_BESIDE -> Res.string.field_excavation
            ProfileField.HEAVY_LOAD_ADDED -> Res.string.field_load
            ProfileField.ADDED_LOAD_IS_ON_AN_UPPER_FLOOR -> Res.string.field_load_upper
            ProfileField.HAS_OPEN_GROUND_FLOOR -> Res.string.field_open_ground
            ProfileField.GEOGRAPHIC_SETTING -> Res.string.field_setting
            ProfileField.SETTLEMENT_KIND -> Res.string.field_settlement
            ProfileField.FLOODS_OR_IS_NEAR_WATER -> Res.string.field_context_flooding
            ProfileField.TIMBER_TOUCHES_GROUND_OR_DECAYS -> Res.string.field_context_timber
            ProfileField.EARTHEN_WALL_BASE_GETS_WET -> Res.string.field_context_earth_base
            ProfileField.HEAVY_ROOF_ON_EARTHEN_WALLS -> Res.string.field_context_heavy_roof
            ProfileField.RUST_NEAR_THE_SEA -> Res.string.field_context_rust
            ProfileField.ROOF_SHAPE -> Res.string.field_roof_shape
            ProfileField.STOREYS_ALIKE -> Res.string.field_storeys_alike
            ProfileField.STRUCTURAL_SYSTEM -> Res.string.field_structural_system
            ProfileField.COLUMN_SECTION -> Res.string.field_column_section
            ProfileField.BEAM_SECTION -> Res.string.field_beam_section
            ProfileField.WALL_THICKNESS -> Res.string.field_wall_thickness
        },
    )

/** Photos that could not be read well are the ones worth a second look. */
internal val EvidenceQuality.needsRetake: Boolean
    get() = this == EvidenceQuality.UNCLEAR || this == EvidenceQuality.INSUFFICIENT
