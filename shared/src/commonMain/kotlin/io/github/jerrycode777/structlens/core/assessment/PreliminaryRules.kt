package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue

/**
 * Prototype rule set. Every rule is preliminary and pending validation by qualified structural
 * engineers; none of them certifies safety or quantifies capacity.
 */
object PreliminaryRules {
    /** The base rule set every screening is evaluated with. */
    val all: List<AssessmentRule> =
        listOf(
            ImmediateDangerRule,
            UnverifiedVerticalExpansionRule,
            NewOrGrowingDamageRule,
            RemovedSupportRule,
            SiteConditionRule,
            AddedLoadRule,
            OpenGroundFloorRule,
            FloodingOrWaterNearbyRule,
            TimberDecayRule,
            EarthenWallBaseRule,
            HeavyRoofOnEarthenWallsRule,
            RustNearTheSeaRule,
            VisibleDeteriorationRule,
            SoftStoreyRule,
            ShortColumnRule,
            VerticalDiscontinuityRule,
            UnconfinedMasonryRule,
            DifferentialSettlementRule,
            CrackingRule,
            PlanIrregularityRule,
            PlanSketchRule,
            DrawingsNotSeenRule,
            PoundingGapRule,
            NonStructuralHazardRule,
            UnknownFoundationRule,
            IncompleteProfileRule,
            MissingEvidenceRule,
            EvidenceQualityRule,
            UnreviewedEvidenceRule,
            IncompletePhotoCoverageRule,
        )
}

/** Signs compatible with an unstable condition stop the screening and show conservative safety guidance. */
object ImmediateDangerRule : AssessmentRule {
    override val id = "immediate-danger"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val signals = assessment.observations.filter { it.indicator.signalsImmediateDanger }
        if (signals.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "Possible immediate danger reported",
                        spanish = "Se reportó un posible peligro inmediato",
                    ),
                description =
                    language.text(
                        english =
                            "One or more reported signs are compatible with an unstable condition. " +
                                "Stay in or move to a safe place if you can do so without exposing yourself, " +
                                "do not re-enter the building, and contact local emergency services or a " +
                                "qualified structural engineer.",
                        spanish =
                            "Una o más señales reportadas son compatibles con una condición inestable. " +
                                "Quédate en un lugar seguro, o ve a uno, si puedes hacerlo sin exponerte; " +
                                "no vuelvas a entrar al edificio y contacta a los servicios de emergencia " +
                                "locales o a un ingeniero estructural calificado.",
                    ),
                priority = InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION,
                element = ElementType.WHOLE_BUILDING,
                sources = signals.sourcesWithRuleEngine(),
                technicalBasis =
                    language.text(
                        english =
                            "Leaning, partial collapse or cracks that grow quickly can indicate ongoing loss of " +
                                "stability. This cannot be ruled out remotely, so the screening stops here.",
                        spanish =
                            "Una inclinación, un derrumbe parcial o grietas que crecen rápido pueden indicar " +
                                "una pérdida de estabilidad en curso. Esto no se puede descartar a distancia, " +
                                "así que la evaluación se detiene aquí.",
                    ),
                limitations =
                    listOf(
                        language.text(
                            english = "StructLens cannot confirm or dismiss an emergency from photos or answers.",
                            spanish =
                                "StructLens no puede confirmar ni descartar una emergencia a partir de fotos " +
                                    "o respuestas.",
                        ),
                    ),
                recommendedVerification =
                    language.text(
                        english = "Urgent on-site evaluation by a qualified professional or local authority.",
                        spanish =
                            "Evaluación urgente en el lugar por un profesional calificado o por la autoridad local.",
                    ),
                observationIds = signals.map { it.id },
                evidenceIds = signals.evidenceIds(),
            ),
        )
    }
}

/** Storeys added without a confirmed engineering assessment of the original structure. */
object UnverifiedVerticalExpansionRule : AssessmentRule {
    override val id = "unverified-vertical-expansion"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val profile = assessment.profile
        if (profile.hasVerticalExpansion != Answer.YES || profile.expansionAssessedByEngineer == Answer.YES) {
            return emptyList()
        }
        // The owner either said that no engineer assessed it, or does not know. The finding is the
        // same; the wording must not turn "I do not know" into "it was not done".
        val declaredNotAssessed = profile.expansionAssessedByEngineer == Answer.NO
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    if (declaredNotAssessed) {
                        language.text(
                            english = "Added storeys: no engineering assessment, as declared",
                            spanish = "Pisos agregados: sin evaluación de ingeniería, según lo declarado",
                        )
                    } else {
                        language.text(
                            english = "Added storeys: not known whether an engineer assessed them",
                            spanish = "Pisos agregados: no se sabe si un ingeniero los evaluó",
                        )
                    },
                description =
                    if (declaredNotAssessed) {
                        language.text(
                            english =
                                "Storeys were added after the original construction, and the owner declares " +
                                    "that no engineer assessed the original structure for them.",
                            spanish =
                                "Se agregaron pisos después de la construcción original, y el propietario " +
                                    "declara que ningún ingeniero evaluó la estructura original para ellos.",
                        )
                    } else {
                        language.text(
                            english =
                                "Storeys were added after the original construction, and the owner does not " +
                                    "know whether an engineer assessed the original structure for them.",
                            spanish =
                                "Se agregaron pisos después de la construcción original, y el propietario no " +
                                    "sabe si un ingeniero evaluó la estructura original para ellos.",
                        )
                    },
                priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
                element = ElementType.EXPANSION,
                sources = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE),
                technicalBasis =
                    language.text(
                        english =
                            "An added storey increases the gravity load carried by the existing columns, walls " +
                                "and foundations, and adds mass that raises seismic demand. Whether the original " +
                                "structure has enough reserve capacity is unknown until it is evaluated.",
                        spanish =
                            "Un piso agregado aumenta la carga de gravedad que soportan las columnas, los muros " +
                                "y la cimentación existentes, y añade masa que eleva la demanda sísmica. No se " +
                                "sabe si la estructura original tiene suficiente capacidad de reserva hasta " +
                                "que se evalúe.",
                    ),
                hypotheses =
                    language.text(
                        english =
                            listOf(
                                "It is not known how, or whether, the added storeys were considered when the " +
                                    "original structure was designed.",
                                "Existing vertical elements or foundations may be carrying more load than intended.",
                            ),
                        spanish =
                            listOf(
                                "No se sabe cómo, ni si, los pisos agregados se consideraron cuando se diseñó " +
                                    "la estructura original.",
                                "Los elementos verticales o la cimentación existentes pueden estar soportando " +
                                    "más carga de la prevista.",
                            ),
                    ),
                limitations = listOf(PHOTO_LIMITATION[language]),
                missingInformation =
                    language.text(
                        english =
                            listOf(
                                "Dimensions and reinforcement of the original columns and walls.",
                                "Foundation type and soil conditions.",
                                "How the new storey is connected to the original structure.",
                            ),
                        spanish =
                            listOf(
                                "Dimensiones y refuerzo de las columnas y los muros originales.",
                                "Tipo de cimentación y condiciones del suelo.",
                                "Cómo se conecta el piso nuevo con la estructura original.",
                            ),
                    ),
                recommendedVerification =
                    language.text(
                        english =
                            "Ask a structural engineer to review the capacity of the original structure and " +
                                "foundation for the loads of the expansion.",
                        spanish =
                            "Pide a un ingeniero estructural que revise la capacidad de la estructura original " +
                                "y de la cimentación para las cargas de la ampliación.",
                    ),
                references = listOf(KnowledgeCatalogue.EXISTING_STRUCTURES_ASSESSMENT),
            ),
        )
    }
}

/** Without confirmed foundation information the screening cannot be complete. */
object UnknownFoundationRule : AssessmentRule {
    override val id = "unknown-foundation"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        if (assessment.profile.hasFoundationInformation == Answer.YES) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "Foundation capacity is unknown",
                        spanish = "Se desconoce la capacidad de la cimentación",
                    ),
                description =
                    language.text(
                        english = "No information about the foundation type, depth or soil is available.",
                        spanish = "No hay información sobre el tipo de cimentación, su profundidad ni el suelo.",
                    ),
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.FOUNDATION,
                sources = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE),
                technicalBasis =
                    language.text(
                        english =
                            "Every load in the building reaches the ground through the foundation. Without " +
                                "information about it, no conclusion about the load path can be complete.",
                        spanish =
                            "Todas las cargas del edificio llegan al suelo a través de la cimentación. Sin " +
                                "información sobre ella, ninguna conclusión sobre el recorrido de las cargas " +
                                "puede estar completa.",
                    ),
                limitations =
                    listOf(
                        FOUNDATION_LIMITATION[language],
                    ),
                missingInformation =
                    language.text(
                        english = listOf("Foundation type and depth.", "Soil conditions."),
                        spanish = listOf("Tipo y profundidad de la cimentación.", "Condiciones del suelo."),
                    ),
                recommendedVerification =
                    language.text(
                        english =
                            "Look for construction records, or ask a professional whether an exploration is " +
                                "warranted.",
                        spanish =
                            "Busca registros de la construcción, o pregunta a un profesional si se justifica " +
                                "una exploración.",
                    ),
            ),
        )
    }
}

/**
 * Without the facts that say what kind of building this is, the screening cannot end with "no
 * findings": the rules and the inspection plan had too little to work with.
 *
 * The decisive facts are the main material and the number of storeys. Both are asked in the profile
 * form, the material decides which photographs the plan asks for, and the number of storeys decides
 * whether the building is in scope at all. The use and the location stay in the report's list of
 * unknowns but do not trigger this rule: no rule reads them yet and the form does not ask for them,
 * so requiring them would hold every screening made without the AI interview at "insufficient".
 */
object IncompleteProfileRule : AssessmentRule {
    override val id = "incomplete-profile"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val profile = assessment.profile
        val missing =
            listOfNotNull(
                language
                    .text(
                        english = "What the building is mainly built of.",
                        spanish = "De qué está construido principalmente el edificio.",
                    ).takeIf { profile.primaryMaterial == ConstructionMaterial.UNKNOWN },
                language
                    .text(english = "How many storeys the building has.", spanish = "Cuántos pisos tiene el edificio.")
                    .takeIf { profile.storeys == null },
            )
        if (missing.isEmpty()) return emptyList()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    language.text(
                        english = "Basic facts about the building are unknown",
                        spanish = "Se desconocen datos básicos del edificio",
                    ),
                description =
                    language.text(
                        english =
                            "The profile does not say what kind of building this is, so the screening " +
                                "looked for signs without knowing which ones apply to it.",
                        spanish =
                            "Los detalles no dicen qué tipo de edificio es este, así que la evaluación buscó " +
                                "señales sin saber cuáles le corresponden.",
                    ),
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources = setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE),
                technicalBasis =
                    language.text(
                        english =
                            "Which signs matter, and which parts should be photographed, depend on what a " +
                                "building is made of and how tall it is. Without those facts, finding " +
                                "nothing means little.",
                        spanish =
                            "Qué señales importan, y qué partes conviene fotografiar, depende de qué está " +
                                "hecho un edificio y de su altura. Sin esos datos, no encontrar nada " +
                                "significa poco.",
                    ),
                missingInformation = missing,
                recommendedVerification =
                    language.text(
                        english = "Complete the building profile, or ask someone who knows the building.",
                        spanish = "Completa los detalles del edificio, o pregunta a alguien que conozca el edificio.",
                    ),
            ),
        )
    }
}
