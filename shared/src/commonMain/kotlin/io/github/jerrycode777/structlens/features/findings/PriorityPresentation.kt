package io.github.jerrycode777.structlens.features.findings

import androidx.compose.ui.graphics.Color
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.StructLensColors

internal val InspectionPriority.label: String
    get() =
        when (this) {
            InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> "Immediate professional attention"
            InspectionPriority.HIGH_INSPECTION_PRIORITY -> "High inspection priority"
            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> "Further investigation required"
            InspectionPriority.INSUFFICIENT_INFORMATION -> "Insufficient information"
            InspectionPriority.NO_CONCERNING_INDICATORS -> "No concerning indicators observed in available evidence"
        }

/** Green is intentionally absent: a favourable screening is never shown as a safety certificate. */
internal val InspectionPriority.color: Color
    get() =
        when (this) {
            InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> StructLensColors.Red

            InspectionPriority.HIGH_INSPECTION_PRIORITY -> StructLensColors.Amber

            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> StructLensColors.SignalBlue

            InspectionPriority.INSUFFICIENT_INFORMATION,
            InspectionPriority.NO_CONCERNING_INDICATORS,
            -> StructLensColors.Neutral
        }

internal val InformationSource.label: String
    get() =
        when (this) {
            InformationSource.OWNER_DECLARED -> "Owner declared"
            InformationSource.AI_VISUAL_ANALYSIS -> "AI visual analysis"
            InformationSource.AI_INFERENCE -> "AI inference"
            InformationSource.RULE_ENGINE -> "Rule engine"
        }

internal val ConstructionMaterial.label: String
    get() =
        when (this) {
            ConstructionMaterial.REINFORCED_CONCRETE -> "Concrete frame"
            ConstructionMaterial.CONFINED_MASONRY -> "Brick with concrete columns"
            ConstructionMaterial.UNREINFORCED_MASONRY -> "Brick without columns"
            ConstructionMaterial.ADOBE -> "Adobe"
            ConstructionMaterial.TIMBER -> "Timber"
            ConstructionMaterial.STEEL -> "Steel"
            ConstructionMaterial.UNKNOWN -> "Not sure"
        }
