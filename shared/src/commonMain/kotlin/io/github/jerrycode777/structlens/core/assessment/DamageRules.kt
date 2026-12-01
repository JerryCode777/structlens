package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.text
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue

/*
 * Rules about damage that shows on the surface of an element: deteriorated material and cracks.
 * Both report what was seen and list possible causes; neither names one.
 */

/** Damaged concrete, exposed reinforcement or corrosion, reported once per affected element type. */
object VisibleDeteriorationRule : AssessmentRule {
    override val id = "visible-deterioration"

    private val INDICATORS =
        setOf(
            StructuralIndicator.CONCRETE_DETERIORATION,
            StructuralIndicator.EXPOSED_REINFORCEMENT,
            StructuralIndicator.CORROSION,
        )

    private val TECHNICAL_BASIS =
        Localized(
            english =
                "Damaged concrete cover and corroding reinforcement can reduce the cross-section " +
                    "and bond of a load-bearing element over time. The extent cannot be judged " +
                    "from the surface alone.",
            spanish =
                "El recubrimiento de concreto dañado y el acero de refuerzo corroído pueden reducir, con el " +
                    "tiempo, la sección y la adherencia de un elemento que soporta carga. Su alcance no se " +
                    "puede juzgar solo desde la superficie.",
        )

    private val HYPOTHESES =
        Localized(
            english =
                listOf(
                    "Deterioration may be limited to the surface or finishes.",
                    "Reinforcement may have lost section due to corrosion.",
                ),
            spanish =
                listOf(
                    "El deterioro puede limitarse a la superficie o a los acabados.",
                    "El acero de refuerzo puede haber perdido sección por corrosión.",
                ),
        )

    private val MISSING_INFORMATION =
        Localized(
            english = listOf("Depth and extent of the deterioration.", "Cause of moisture exposure."),
            spanish = listOf("Profundidad y extensión del deterioro.", "Causa de la exposición a la humedad."),
        )

    private val RECOMMENDED_VERIFICATION =
        Localized(
            english = "Have a qualified professional inspect the element on site before any repair is decided.",
            spanish =
                "Haz que un profesional calificado inspeccione el elemento en el lugar antes de decidir " +
                    "cualquier reparación.",
        )

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> =
        assessment.observations
            .filter { it.indicator in INDICATORS }
            .groupBy { it.element }
            .map { (element, observations) ->
                AssessmentFinding(
                    id = "$id:${element.name.lowercase()}",
                    ruleId = id,
                    title =
                        language.text(
                            english = "Visible deterioration in a ${element.displayName()}",
                            spanish = "Deterioro visible en ${element.spanishWithIndefiniteArticle()}",
                        ),
                    description = observations.joinToString(separator = " ") { it.description },
                    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
                    element = element,
                    sources = observations.sourcesWithRuleEngine(),
                    technicalBasis = TECHNICAL_BASIS[language],
                    hypotheses = HYPOTHESES[language],
                    limitations = listOf(PHOTO_LIMITATION[language]),
                    missingInformation = MISSING_INFORMATION[language],
                    recommendedVerification = RECOMMENDED_VERIFICATION[language],
                    observationIds = observations.map { it.id },
                    evidenceIds = observations.evidenceIds(),
                    references = listOf(KnowledgeCatalogue.EXISTING_STRUCTURES_ASSESSMENT),
                )
            }
}

/** One finding per observed crack, listing the possible causes instead of choosing one. */
object CrackingRule : AssessmentRule {
    override val id = "cracking"

    private val INDICATORS =
        setOf(
            StructuralIndicator.DIAGONAL_CRACK,
            StructuralIndicator.VERTICAL_CRACK,
            StructuralIndicator.HORIZONTAL_CRACK,
        )

    private val TECHNICAL_BASIS =
        Localized(
            english =
                "A crack pattern alone does not identify its cause. The same pattern can come from " +
                    "structural actions or from non-structural movement of finishes.",
            spanish =
                "El patrón de una grieta, por sí solo, no identifica su causa. El mismo patrón puede deberse " +
                    "a acciones estructurales o a movimientos no estructurales de los acabados.",
        )

    private val MEASUREMENT_LIMITATION =
        Localized(
            english = "Crack width, depth and activity cannot be measured from a photo.",
            spanish = "El ancho, la profundidad y la actividad de una grieta no se pueden medir en una foto.",
        )

    private val MISSING_INFORMATION =
        Localized(
            english =
                listOf(
                    "Whether the crack goes through the element or only the finish.",
                    "When it appeared and whether it is growing.",
                    "Whether similar cracks exist in other elements.",
                ),
            spanish =
                listOf(
                    "Si la grieta atraviesa el elemento o solo el acabado.",
                    "Cuándo apareció y si está creciendo.",
                    "Si hay grietas parecidas en otros elementos.",
                ),
        )

    private val RECOMMENDED_VERIFICATION =
        Localized(
            english = "Monitor the crack and have a qualified professional determine its cause on site.",
            spanish = "Vigila la grieta y haz que un profesional calificado determine su causa en el lugar.",
        )

    private val DIAGONAL_HYPOTHESES =
        Localized(
            english =
                listOf(
                    "In-plane shear demand, for example from past earthquakes.",
                    "Differential settlement of the foundation.",
                    "Shrinkage or thermal movement.",
                    "Cracking limited to plaster or finishes.",
                ),
            spanish =
                listOf(
                    "Demanda de corte en el plano del elemento, por ejemplo por sismos pasados.",
                    "Asentamiento diferencial de la cimentación.",
                    "Contracción o movimientos por temperatura.",
                    "Agrietamiento limitado al tarrajeo o a los acabados.",
                ),
        )

    private val OTHER_HYPOTHESES =
        Localized(
            english =
                listOf(
                    "Shrinkage or thermal movement.",
                    "Separation between different materials or construction stages.",
                    "Structural action that requires on-site evaluation.",
                ),
            spanish =
                listOf(
                    "Contracción o movimientos por temperatura.",
                    "Separación entre materiales distintos o entre etapas de construcción.",
                    "Acción estructural que requiere evaluación en el lugar.",
                ),
        )

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> =
        assessment.observations
            .filter { it.indicator in INDICATORS }
            .map { observation ->
                val indicator = observation.indicator
                val element = observation.element
                val hypotheses =
                    if (indicator == StructuralIndicator.DIAGONAL_CRACK) DIAGONAL_HYPOTHESES else OTHER_HYPOTHESES
                AssessmentFinding(
                    id = "$id:${observation.id}",
                    ruleId = id,
                    title =
                        language.text(
                            english = "Possible ${indicator.displayName()} in a ${element.displayName()}",
                            spanish =
                                "Posible ${indicator.spanishCrackName()} en ${element.spanishWithIndefiniteArticle()}",
                        ),
                    description = observation.description,
                    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
                    element = element,
                    sources = setOf(observation.source, InformationSource.RULE_ENGINE),
                    technicalBasis = TECHNICAL_BASIS[language],
                    hypotheses = hypotheses[language],
                    limitations = listOf(PHOTO_LIMITATION[language], MEASUREMENT_LIMITATION[language]),
                    missingInformation = MISSING_INFORMATION[language],
                    recommendedVerification = RECOMMENDED_VERIFICATION[language],
                    observationIds = listOf(observation.id),
                    evidenceIds = observation.evidenceIds,
                    references = listOf(KnowledgeCatalogue.EXISTING_STRUCTURES_ASSESSMENT),
                )
            }
}
