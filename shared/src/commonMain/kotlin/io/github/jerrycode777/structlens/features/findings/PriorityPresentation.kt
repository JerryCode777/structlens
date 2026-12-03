package io.github.jerrycode777.structlens.features.findings

import androidx.compose.runtime.Composable
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.answer_no
import io.github.jerrycode777.structlens.resources.answer_unknown
import io.github.jerrycode777.structlens.resources.answer_yes
import io.github.jerrycode777.structlens.resources.material_adobe
import io.github.jerrycode777.structlens.resources.material_confined_masonry
import io.github.jerrycode777.structlens.resources.material_reinforced_concrete
import io.github.jerrycode777.structlens.resources.material_steel
import io.github.jerrycode777.structlens.resources.material_timber
import io.github.jerrycode777.structlens.resources.material_unreinforced_masonry
import io.github.jerrycode777.structlens.resources.priority_high
import io.github.jerrycode777.structlens.resources.priority_high_short
import io.github.jerrycode777.structlens.resources.priority_immediate
import io.github.jerrycode777.structlens.resources.priority_immediate_short
import io.github.jerrycode777.structlens.resources.priority_insufficient
import io.github.jerrycode777.structlens.resources.priority_insufficient_short
import io.github.jerrycode777.structlens.resources.priority_investigate
import io.github.jerrycode777.structlens.resources.priority_investigate_short
import io.github.jerrycode777.structlens.resources.priority_none
import io.github.jerrycode777.structlens.resources.priority_none_short
import io.github.jerrycode777.structlens.resources.source_ai_inference
import io.github.jerrycode777.structlens.resources.source_ai_visual
import io.github.jerrycode777.structlens.resources.source_owner
import io.github.jerrycode777.structlens.resources.source_owner_report
import io.github.jerrycode777.structlens.resources.source_rule_engine
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Full name of a review priority, as shown on chips. */
@Composable
internal fun InspectionPriority.label(): String =
    stringResource(
        when (this) {
            InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> Res.string.priority_immediate
            InspectionPriority.HIGH_INSPECTION_PRIORITY -> Res.string.priority_high
            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> Res.string.priority_investigate
            InspectionPriority.INSUFFICIENT_INFORMATION -> Res.string.priority_insufficient
            InspectionPriority.NO_CONCERNING_INDICATORS -> Res.string.priority_none
        },
    )

/** Short name of a review priority, for list rows and count tiles. */
@Composable
internal fun InspectionPriority.shortLabel(): String =
    stringResource(
        when (this) {
            InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> Res.string.priority_immediate_short
            InspectionPriority.HIGH_INSPECTION_PRIORITY -> Res.string.priority_high_short
            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> Res.string.priority_investigate_short
            InspectionPriority.INSUFFICIENT_INFORMATION -> Res.string.priority_insufficient_short
            InspectionPriority.NO_CONCERNING_INDICATORS -> Res.string.priority_none_short
        },
    )

@Composable
internal fun InformationSource.label(): String =
    stringResource(
        when (this) {
            InformationSource.OWNER_DECLARED -> Res.string.source_owner
            InformationSource.AI_VISUAL_ANALYSIS -> Res.string.source_ai_visual
            InformationSource.AI_INFERENCE -> Res.string.source_ai_inference
            InformationSource.RULE_ENGINE -> Res.string.source_rule_engine
        },
    )

/**
 * The source as a report names it. A report is read by a professional, to whom "your answers" would
 * read as their own: there the owner's statements are said to be the owner's.
 */
@Composable
internal fun InformationSource.reportLabel(): String =
    if (this == InformationSource.OWNER_DECLARED) stringResource(Res.string.source_owner_report) else label()

internal val ConstructionMaterial.labelResource: StringResource
    get() =
        when (this) {
            ConstructionMaterial.REINFORCED_CONCRETE -> Res.string.material_reinforced_concrete
            ConstructionMaterial.CONFINED_MASONRY -> Res.string.material_confined_masonry
            ConstructionMaterial.UNREINFORCED_MASONRY -> Res.string.material_unreinforced_masonry
            ConstructionMaterial.ADOBE -> Res.string.material_adobe
            ConstructionMaterial.TIMBER -> Res.string.material_timber
            ConstructionMaterial.STEEL -> Res.string.material_steel
            ConstructionMaterial.UNKNOWN -> Res.string.answer_unknown
        }

@Composable
internal fun ConstructionMaterial.label(): String = stringResource(labelResource)

@Composable
internal fun Answer.label(): String =
    stringResource(
        when (this) {
            Answer.YES -> Res.string.answer_yes
            Answer.NO -> Res.string.answer_no
            Answer.UNKNOWN -> Res.string.answer_unknown
        },
    )

/** "01", "02"… so finding and assessment codes line up in mono type. */
internal fun ordinalCode(position: Int): String = position.toString().padStart(2, '0')
