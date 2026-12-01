package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality

/** Subjects the inspection plan can ask for. */
internal val PLANNED_PHOTO_SUBJECTS =
    listOf(
        ElementType.FACADE,
        ElementType.COLUMN,
        ElementType.BEAM,
        ElementType.WALL,
        ElementType.JOINT,
        ElementType.EXPANSION,
        ElementType.ADJACENT_BUILDING,
    )

/** One sufficient photograph per planned subject, so evidence rules stay silent. The wall photo is "p1". */
internal fun fullCoverageEvidence(): List<Evidence> =
    PLANNED_PHOTO_SUBJECTS.map { subject ->
        val id = if (subject == ElementType.WALL) "p1" else "p-${subject.name.lowercase()}"
        Evidence(id = id, subject = subject, uri = "test://$id", quality = EvidenceQuality.SUFFICIENT)
    }

/**
 * A profile that says what kind of building it is and has foundation information, so neither the
 * profile rule nor the foundation rule speaks. Its material has columns and beams, so the plan asks
 * for every subject.
 */
internal val KNOWN_BUILDING =
    BuildingProfile(
        storeys = 2,
        primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
        hasFoundationInformation = Answer.YES,
    )
