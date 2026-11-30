package io.github.jerrycode777.structlens.core.knowledge

import io.github.jerrycode777.structlens.core.domain.EngineeringReference

/**
 * Curated background reading attached to findings. Entries identify real, published documents by
 * title and publisher only. StructLens does not quote them, does not cite clauses and does not
 * apply their procedures: they tell the reader where the topic is treated by professionals.
 */
object KnowledgeCatalogue {
    val rapidVisualScreening =
        EngineeringReference(
            title = "FEMA P-154, Rapid Visual Screening of Buildings for Potential Seismic Hazards: A Handbook",
            publisher = "Federal Emergency Management Agency (FEMA)",
            note =
                "Handbook for sidewalk screening of buildings by trained screeners. Background on " +
                    "building configuration and exterior hazards.",
        )

    val existingStructuresAssessment =
        EngineeringReference(
            title = "ISO 13822, Bases for design of structures - Assessment of existing structures",
            publisher = "International Organization for Standardization (ISO)",
            note = "International standard on how existing structures are assessed by professionals.",
        )

    val seismicEvaluationOfExistingBuildings =
        EngineeringReference(
            title = "ASCE/SEI 41, Seismic Evaluation and Retrofit of Existing Buildings",
            publisher = "American Society of Civil Engineers (ASCE)",
            note = "Standard used by engineers for the seismic evaluation of existing buildings.",
        )

    val nonStructuralEarthquakeDamage =
        EngineeringReference(
            title = "FEMA E-74, Reducing the Risks of Nonstructural Earthquake Damage: A Practical Guide",
            publisher = "Federal Emergency Management Agency (FEMA)",
            note = "Guide on hazards from building elements and contents that are not part of the structure.",
        )

    val all: List<EngineeringReference> =
        listOf(
            rapidVisualScreening,
            existingStructuresAssessment,
            seismicEvaluationOfExistingBuildings,
            nonStructuralEarthquakeDamage,
        )
}
