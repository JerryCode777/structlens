package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue

/*
 * Rules about the shape and layout of the building. A configuration seen in a photo is only a
 * possibility: what looks open, short or interrupted may be solved by elements that are not visible.
 */

/** A storey that looks much more open than the storeys above it. */
object SoftStoreyRule : AssessmentRule by IndicatorRule(
    id = "soft-storey",
    indicator = StructuralIndicator.SOFT_STOREY,
    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
    title = { "Possible soft storey configuration" },
    technicalBasis =
        "When one storey has far fewer walls or much larger openings than the storeys above it, " +
            "lateral deformation during an earthquake can concentrate in that storey. Whether this " +
            "happens depends on elements that a photograph does not show.",
    hypotheses =
        listOf(
            "The open storey may be noticeably more flexible or weaker than the storeys above.",
            "Walls or frames that are not visible in the photographs may provide the missing stiffness.",
            "The structure may have been designed for this configuration.",
        ),
    missingInformation =
        listOf(
            "Which walls are structural and whether they continue down to the ground.",
            "Layout of columns and walls in the open storey, in both directions.",
            "Whether the building was designed by an engineer for this configuration.",
        ),
    recommendedVerification =
        "Ask a structural engineer to review the lateral system of the open storey on site.",
    references =
        listOf(
            KnowledgeCatalogue.RAPID_VISUAL_SCREENING,
            KnowledgeCatalogue.SEISMIC_EVALUATION_OF_EXISTING_BUILDINGS,
        ),
)

/** A column that seems restrained over part of its height. */
object ShortColumnRule : AssessmentRule by IndicatorRule(
    id = "short-column",
    indicator = StructuralIndicator.SHORT_COLUMN,
    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
    title = { "Possible short column condition" },
    technicalBasis =
        "A column that is restrained over part of its height, for example by a partial-height wall, " +
            "is stiffer than its neighbours and can attract a larger share of the lateral force " +
            "over its free length. Whether the wall actually restrains the column cannot be seen.",
    hypotheses =
        listOf(
            "A partial-height wall may be restraining the column and shortening its free length.",
            "The wall may be separated from the column by a joint, so the column works over its full height.",
            "The column may have been designed and detailed for this condition.",
        ),
    missingInformation =
        listOf(
            "Whether the wall is in contact with the column or separated from it.",
            "Reinforcement detailing of the column.",
            "How many columns in the building show the same condition.",
        ),
    recommendedVerification =
        "Have a structural engineer inspect the column and the adjoining wall on site.",
    references =
        listOf(
            KnowledgeCatalogue.RAPID_VISUAL_SCREENING,
            KnowledgeCatalogue.SEISMIC_EVALUATION_OF_EXISTING_BUILDINGS,
        ),
)

/** A column or structural wall that seems not to continue down to the ground. */
object VerticalDiscontinuityRule : AssessmentRule by IndicatorRule(
    id = "vertical-discontinuity",
    indicator = StructuralIndicator.VERTICAL_DISCONTINUITY,
    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
    title = { "Possible interruption of a vertical element" },
    technicalBasis =
        "Loads need a continuous path to the foundation. When a column or structural wall does not " +
            "continue to the ground, its load has to be transferred through other elements, and " +
            "those elements must have been intended for it.",
    hypotheses =
        listOf(
            "A column or wall may stop above the ground and rest on a beam or slab.",
            "The element may continue behind finishes or be offset to a position that is not visible.",
            "A transfer element may have been designed to carry the interrupted load.",
        ),
    missingInformation =
        listOf(
            "Position of columns and structural walls on every storey.",
            "What supports the interrupted element.",
            "Structural drawings, if they exist.",
        ),
    recommendedVerification =
        "Ask a structural engineer to trace the load path of the interrupted element on site.",
    references =
        listOf(
            KnowledgeCatalogue.RAPID_VISUAL_SCREENING,
            KnowledgeCatalogue.SEISMIC_EVALUATION_OF_EXISTING_BUILDINGS,
        ),
)

/** An irregular plan shape or an unbalanced layout of walls. */
object PlanIrregularityRule : AssessmentRule by IndicatorRule(
    id = "plan-irregularity",
    indicator = StructuralIndicator.PLAN_IRREGULARITY,
    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
    title = { "Possible irregular plan shape" },
    technicalBasis =
        "Buildings with an irregular plan, or with walls concentrated on one side, can twist during " +
            "an earthquake, which loads some elements more than others. The plan shape and the wall " +
            "layout cannot be established from a few photographs.",
    hypotheses =
        listOf(
            "The layout of walls and columns may be unbalanced and lead to twisting.",
            "Interior walls that are not visible may balance the layout.",
            "Joints may divide the building into regular, independent parts.",
        ),
    missingInformation =
        listOf(
            "Plan shape of the building and position of its structural walls.",
            "Whether structural joints divide the building.",
        ),
    recommendedVerification =
        "Sketch the plan with the position of walls and columns and have a professional review it.",
    references =
        listOf(
            KnowledgeCatalogue.RAPID_VISUAL_SCREENING,
            KnowledgeCatalogue.SEISMIC_EVALUATION_OF_EXISTING_BUILDINGS,
        ),
)

/** Little or no visible separation from a neighbouring building. */
object PoundingGapRule : AssessmentRule by IndicatorRule(
    id = "pounding-gap",
    indicator = StructuralIndicator.POUNDING_GAP,
    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
    title = { "Little or no separation from a neighbouring building" },
    technicalBasis =
        "Neighbouring buildings sway differently during an earthquake. Without enough separation " +
            "they can hit each other, and the effect is more unfavourable when their floors are at " +
            "different heights. The actual separation cannot be measured from a photograph.",
    hypotheses =
        listOf(
            "The buildings may be close enough to hit each other during strong shaking.",
            "A separation joint may exist but be hidden by finishes or flashing.",
            "The floors of both buildings may be aligned, which is a less unfavourable case.",
        ),
    missingInformation =
        listOf(
            "Actual separation between the buildings along their height.",
            "Whether the floor levels of both buildings are aligned.",
            "Height and structural system of the neighbouring building.",
        ),
    recommendedVerification =
        "Have a professional check the separation and the floor alignment with the neighbouring building.",
    limitations =
        listOf(PHOTO_LIMITATION, "The neighbouring building is outside this screening and was not assessed."),
    references =
        listOf(
            KnowledgeCatalogue.RAPID_VISUAL_SCREENING,
            KnowledgeCatalogue.SEISMIC_EVALUATION_OF_EXISTING_BUILDINGS,
        ),
)
