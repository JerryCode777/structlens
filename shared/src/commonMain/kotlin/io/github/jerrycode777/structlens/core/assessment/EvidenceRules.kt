package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text

/** A screening without any photograph cannot say anything about the visible condition of the building. */
object MissingEvidenceRule : AssessmentRule {
    override val id = "missing-evidence"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        if (assessment.evidence.any { it.showsTheBuilding }) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title = language.text(english = "No photographs available", spanish = "No hay fotografías disponibles"),
                description =
                    language.text(
                        english = "The screening has no visual evidence yet.",
                        spanish = "La evaluación todavía no tiene evidencia visual.",
                    ),
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.RULE_ENGINE),
                technicalBasis =
                    language.text(
                        english = "Visible indicators can only be screened from photographs of the building.",
                        spanish = "Los indicadores visibles solo se pueden revisar en fotografías del edificio.",
                    ),
                missingInformation =
                    listOf(
                        language.text(
                            english = "Photographs of the facade, columns, beams and walls taken from a safe place.",
                            spanish =
                                "Fotografías de la fachada, las columnas, las vigas y los muros, tomadas desde " +
                                    "un lugar seguro.",
                        ),
                    ),
                recommendedVerification =
                    language.text(
                        english = "Add photographs taken from safe, accessible locations.",
                        spanish = "Agrega fotografías tomadas desde lugares seguros y accesibles.",
                    ),
            ),
        )
    }
}

/**
 * Photographs reviewed as unclear or insufficient cannot support or rule out anything, so each
 * affected subject gets a finding that asks for a retake. One finding per photo subject.
 */
object EvidenceQualityRule : AssessmentRule {
    override val id = "evidence-quality"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> =
        assessment.evidence
            // A photograph of something that is not a home is not a poor photograph to take again; the
            // plan and the coverage rule report its subject as not photographed instead.
            .filter { it.quality in LOW_EVIDENCE_QUALITIES && it.showsTheBuilding }
            .groupBy { it.subject }
            .map { (subject, photos) ->
                val photoIds = photos.map { it.id }
                val affectedObservations = assessment.observations.filter { it.evidenceIds.any(photoIds::contains) }
                AssessmentFinding(
                    id = "$id:${subject.name.lowercase()}",
                    ruleId = id,
                    title =
                        language.text(
                            english = "Photographs of the ${subject.displayName()} need to be retaken",
                            spanish = "Hay que volver a tomar las fotografías ${subject.spanishAfterOf()}",
                        ),
                    description =
                        language.text(
                            english =
                                "${photos.size} photograph(s) of the ${subject.displayName()} were reviewed as " +
                                    "unclear or insufficient, so this part of the building has not been " +
                                    "screened reliably.",
                            spanish =
                                "${photos.size} fotografía(s) ${subject.spanishAfterOf()} se revisaron como poco " +
                                    "claras o insuficientes, así que esta parte del edificio no se ha " +
                                    "revisado de forma confiable.",
                        ),
                    priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                    element = subject,
                    sources = setOf(InformationSource.RULE_ENGINE),
                    technicalBasis =
                        language.text(
                            english =
                                "A photograph that is blurred, dark, too distant or partly hidden can neither " +
                                    "show nor rule out visible indicators. Nothing may be concluded from it.",
                            spanish =
                                "Una fotografía borrosa, oscura, demasiado lejana o parcialmente tapada no puede " +
                                    "mostrar ni descartar indicadores visibles. No se puede concluir nada a " +
                                    "partir de ella.",
                        ),
                    limitations =
                        listOf(
                            language.text(
                                english =
                                    "Until the photographs are retaken, any observation based on them stays uncertain.",
                                spanish =
                                    "Hasta que se vuelvan a tomar las fotografías, cualquier observación basada " +
                                        "en ellas sigue siendo incierta.",
                            ),
                        ),
                    missingInformation =
                        listOf(
                            language.text(
                                english = "A clear photograph of the ${subject.displayName()}.",
                                spanish = "Una fotografía clara ${subject.spanishAfterOf()}.",
                            ),
                        ),
                    recommendedVerification =
                        language.text(
                            english =
                                "Retake the photograph from a safe place, in good light, in focus and with the " +
                                    "whole element in the frame.",
                            spanish =
                                "Vuelve a tomar la fotografía desde un lugar seguro, con buena luz, enfocada y " +
                                    "con el elemento completo en el encuadre.",
                        ),
                    observationIds = affectedObservations.map { it.id },
                    evidenceIds = photoIds,
                )
            }
}

/**
 * A photograph that nobody has reviewed yet says nothing about the building. Until it is reviewed
 * the screening stays at "insufficient information" instead of looking clean.
 */
object UnreviewedEvidenceRule : AssessmentRule {
    override val id = "unreviewed-evidence"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val unreviewed = assessment.evidence.filter { it.quality == EvidenceQuality.NOT_REVIEWED }
        if (unreviewed.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "Photographs waiting for review",
                        spanish = "Fotografías en espera de revisión",
                    ),
                description =
                    language.text(
                        english = "${unreviewed.size} photograph(s) have not been reviewed yet.",
                        spanish = "${unreviewed.size} fotografía(s) todavía no se han revisado.",
                    ),
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.RULE_ENGINE),
                technicalBasis =
                    language.text(
                        english =
                            "A photograph only contributes to the screening once it has been looked at. " +
                                "Nothing may be concluded from photographs that were not reviewed.",
                        spanish =
                            "Una fotografía solo aporta a la evaluación cuando alguien la ha mirado. " +
                                "No se puede concluir nada de fotografías que no se revisaron.",
                    ),
                missingInformation =
                    listOf(
                        language.text(
                            english = "Review of the photographs that were added.",
                            spanish = "Revisión de las fotografías que se agregaron.",
                        ),
                    ),
                recommendedVerification =
                    language.text(
                        english = "Run the photo review, or have a professional look at the photographs.",
                        spanish = "Ejecuta la revisión de fotos, o haz que un profesional mire las fotografías.",
                    ),
                evidenceIds = unreviewed.map { it.id },
            ),
        )
    }
}

/**
 * Parts of the building that the inspection plan asks for and that have no photograph at all.
 * Subjects that only need a retake are reported by [EvidenceQualityRule], and a screening without
 * any photograph by [MissingEvidenceRule].
 */
object IncompletePhotoCoverageRule : AssessmentRule {
    override val id = "incomplete-photo-coverage"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        if (assessment.evidence.none { it.showsTheBuilding }) return emptyList()
        val missing =
            inspectionPlanFor(assessment, language)
                .requests
                .filter { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED }
                .map { it.subject }
        if (missing.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "Parts of the building have not been photographed",
                        spanish = "Hay partes del edificio sin fotografiar",
                    ),
                description =
                    language.text(
                        english =
                            "No photograph is available of: ${missing.joinToString { it.displayName() }}. " +
                                "These parts have not been screened.",
                        spanish =
                            "No hay ninguna fotografía de: " +
                                "${missing.joinToString { it.spanishWithDefiniteArticle() }}. " +
                                "Estas partes no se han revisado.",
                    ),
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.RULE_ENGINE),
                technicalBasis =
                    language.text(
                        english =
                            "Only what was photographed can be screened. A part of the building without a " +
                                "photograph is unknown, not free of indicators.",
                        spanish =
                            "Solo se puede revisar lo que se fotografió. Una parte del edificio sin " +
                                "fotografía es desconocida, no libre de indicadores.",
                    ),
                missingInformation =
                    missing.map {
                        language.text(
                            english = "A photograph of the ${it.displayName()}.",
                            spanish = "Una fotografía ${it.spanishAfterOf()}.",
                        )
                    },
                recommendedVerification =
                    language.text(
                        english =
                            "Add the missing photographs from safe, accessible places, following the " +
                                "inspection plan.",
                        spanish =
                            "Agrega las fotografías que faltan desde lugares seguros y accesibles, siguiendo " +
                                "el plan de inspección.",
                    ),
            ),
        )
    }
}
