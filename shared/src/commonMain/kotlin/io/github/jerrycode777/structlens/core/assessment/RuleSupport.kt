package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.StructuralObservation

internal val PHOTO_LIMITATION =
    Localized(
        english =
            "Photographs show surfaces only; hidden reinforcement, material strength and foundations " +
                "cannot be assessed.",
        spanish =
            "Las fotografías solo muestran superficies; no permiten evaluar el acero de refuerzo oculto, " +
                "la resistencia de los materiales ni la cimentación.",
    )

internal val LOW_QUALITY_EVIDENCE_LIMITATION =
    Localized(
        english =
            "At least one observation behind this finding is backed only by photographs marked as unclear or " +
                "insufficient, so it may change once those photographs are retaken.",
        spanish =
            "Al menos una observación detrás de este hallazgo se apoya solo en fotografías marcadas como " +
                "poco claras o insuficientes, así que puede cambiar cuando esas fotografías se vuelvan a tomar.",
    )

internal val FOUNDATION_LIMITATION =
    Localized(
        english =
            "The full layout of a foundation and what it rests on cannot be established from photographs, " +
                "even where part of it is exposed.",
        spanish =
            "La configuración completa de una cimentación y aquello sobre lo que se apoya no se pueden " +
                "establecer con fotografías, aunque una parte esté expuesta.",
    )

/**
 * False for a photograph the review found not to show a home. Such a photograph is treated as if
 * its subject had not been photographed: it is not a blurred picture to take again, it is a
 * picture of something else.
 */
internal val Evidence.showsTheBuilding: Boolean
    get() = scopeIssue == null

/** Photo qualities that cannot support an observation on their own. */
internal val LOW_EVIDENCE_QUALITIES = setOf(EvidenceQuality.UNCLEAR, EvidenceQuality.INSUFFICIENT)

/**
 * Ids of the observations whose photographs are all unclear or insufficient. Observations without
 * photographs (for example owner statements) are not included: they do not rely on a photo at all.
 */
internal fun BuildingAssessment.observationIdsBackedOnlyByLowQualityEvidence(): Set<String> {
    val lowQualityEvidenceIds = evidence.filter { it.quality in LOW_EVIDENCE_QUALITIES }.mapTo(mutableSetOf()) { it.id }
    return observations
        .filter { it.evidenceIds.isNotEmpty() && lowQualityEvidenceIds.containsAll(it.evidenceIds) }
        .mapTo(mutableSetOf()) { it.id }
}

internal fun List<StructuralObservation>.sourcesWithRuleEngine(): Set<InformationSource> =
    mapTo(mutableSetOf()) { it.source } + InformationSource.RULE_ENGINE

internal fun List<StructuralObservation>.evidenceIds(): List<String> = flatMap { it.evidenceIds }.distinct()

internal fun Enum<*>.displayName(): String = name.lowercase().replace('_', ' ')
