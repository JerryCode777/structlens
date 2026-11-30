package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.runtime.Composable
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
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
import io.github.jerrycode777.structlens.resources.field_country
import io.github.jerrycode777.structlens.resources.field_drawings
import io.github.jerrycode777.structlens.resources.field_engineer
import io.github.jerrycode777.structlens.resources.field_expansion
import io.github.jerrycode777.structlens.resources.field_foundation
import io.github.jerrycode777.structlens.resources.field_material
import io.github.jerrycode777.structlens.resources.field_region
import io.github.jerrycode777.structlens.resources.field_storeys
import io.github.jerrycode777.structlens.resources.field_supervision
import io.github.jerrycode777.structlens.resources.field_use
import io.github.jerrycode777.structlens.resources.quality_insufficient
import io.github.jerrycode777.structlens.resources.quality_not_reviewed
import io.github.jerrycode777.structlens.resources.quality_sufficient
import io.github.jerrycode777.structlens.resources.quality_unclear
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
        },
    )

/** Photos that could not be read well are the ones worth a second look. */
internal val EvidenceQuality.needsRetake: Boolean
    get() = this == EvidenceQuality.UNCLEAR || this == EvidenceQuality.INSUFFICIENT
