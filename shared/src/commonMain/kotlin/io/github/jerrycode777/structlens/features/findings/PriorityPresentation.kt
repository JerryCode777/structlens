package io.github.jerrycode777.structlens.features.findings

import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

internal val InspectionPriority.label: String
    get() =
        when (this) {
            InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION -> "Immediate professional attention"
            InspectionPriority.HIGH_INSPECTION_PRIORITY -> "High inspection priority"
            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED -> "Further investigation required"
            InspectionPriority.INSUFFICIENT_INFORMATION -> "Insufficient information"
            InspectionPriority.NO_CONCERNING_INDICATORS -> "No concerning indicators in available evidence"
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
