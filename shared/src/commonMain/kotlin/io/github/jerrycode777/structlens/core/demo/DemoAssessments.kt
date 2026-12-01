package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InterviewEntry
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.text

/**
 * Synthetic cases. They are always labelled as demo data, in every language, and never presented as
 * real AI analysis.
 *
 * A demo case is built in memory and never stored, so it exists once per [Language] with the same
 * id, answers, photographs and observation ids: only its sentences and place names differ.
 */
object DemoAssessments {
    /** The demo case in English. */
    val unverifiedExpansion: BuildingAssessment = unverifiedExpansionIn(Language.ENGLISH)

    private val unverifiedExpansionInSpanish: BuildingAssessment = unverifiedExpansionIn(Language.SPANISH)

    /** The demo case written in [language]. */
    fun unverifiedExpansion(language: Language): BuildingAssessment =
        when (language) {
            Language.ENGLISH -> unverifiedExpansion
            Language.SPANISH -> unverifiedExpansionInSpanish
        }

    /**
     * [assessment] as it should be shown in [language]: a demo case is replaced by its version in
     * that language, and anything else, which holds the owner's own words, is returned unchanged.
     */
    fun inLanguage(
        assessment: BuildingAssessment,
        language: Language,
    ): BuildingAssessment =
        if (assessment.isDemo && assessment.id == unverifiedExpansion.id) unverifiedExpansion(language) else assessment

    private fun unverifiedExpansionIn(language: Language) =
        BuildingAssessment(
            id = "demo-unverified-expansion",
            title =
                language.text(
                    english = "Two-storey family home (synthetic demo)",
                    spanish = "Casa familiar de dos pisos (demo sintética)",
                ),
            isDemo = true,
            profile =
                BuildingProfile(
                    country = language.text(english = "Peru", spanish = "Perú"),
                    region = "Arequipa",
                    storeys = 2,
                    approximateAgeYears = 15,
                    primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                    use = BuildingUse.RESIDENTIAL,
                    hasVerticalExpansion = Answer.YES,
                    expansionAssessedByEngineer = Answer.NO,
                    hasStructuralDrawings = Answer.NO,
                    builtWithProfessionalSupervision = Answer.NO,
                ),
            evidence =
                listOf(
                    Evidence("photo-facade", ElementType.FACADE, "demo://facade", EvidenceQuality.SUFFICIENT),
                    Evidence("photo-wall", ElementType.WALL, "demo://wall", EvidenceQuality.SUFFICIENT),
                    Evidence("photo-column", ElementType.COLUMN, "demo://column", EvidenceQuality.UNCLEAR),
                ),
            observations =
                listOf(
                    StructuralObservation(
                        id = "obs-wall-crack",
                        indicator = StructuralIndicator.DIAGONAL_CRACK,
                        element = ElementType.WALL,
                        description =
                            language.text(
                                english = "A diagonal crack runs from the window corner towards the floor.",
                                spanish = "Una grieta diagonal va desde la esquina de la ventana hacia el piso.",
                            ),
                        source = InformationSource.AI_VISUAL_ANALYSIS,
                        confidence = EvidenceConfidence.MEDIUM,
                        evidenceIds = listOf("photo-wall"),
                        // The crack as drawn in the wall illustration, from the window corner to the floor.
                        locations = listOf(ObservationLocation("photo-wall", PhotoRegion(0.24, 0.52, 0.475, 0.835))),
                    ),
                    StructuralObservation(
                        id = "obs-column-rebar",
                        indicator = StructuralIndicator.EXPOSED_REINFORCEMENT,
                        element = ElementType.COLUMN,
                        description =
                            language.text(
                                english = "Reinforcing bars appear exposed near the base of a ground-floor column.",
                                spanish =
                                    "Parece haber acero de refuerzo expuesto cerca de la base de una columna " +
                                        "del primer piso.",
                            ),
                        source = InformationSource.AI_VISUAL_ANALYSIS,
                        confidence = EvidenceConfidence.LOW,
                        evidenceIds = listOf("photo-column"),
                        // The opening with the bars as drawn at the base of the column illustration.
                        locations = listOf(ObservationLocation("photo-column", PhotoRegion(0.415, 0.54, 0.59, 0.79))),
                    ),
                ),
            interview =
                listOf(
                    InterviewEntry(
                        id = "q-expansion",
                        askedBy = Interviewer.APP,
                        question =
                            language.text(
                                english = "Were storeys added after the original construction?",
                                spanish = "¿Se agregaron pisos después de la construcción original?",
                            ),
                        answer =
                            language.text(
                                english = "Yes, we built the second floor some years later.",
                                spanish = "Sí, construimos el segundo piso algunos años después.",
                            ),
                        answerSource = InformationSource.OWNER_DECLARED,
                        changedProfileFields = setOf(ProfileField.HAS_VERTICAL_EXPANSION),
                    ),
                    InterviewEntry(
                        id = "q-expansion-assessment",
                        askedBy = Interviewer.AI_AGENT,
                        question =
                            language.text(
                                english =
                                    "Did an engineer review the original structure before the second floor was added?",
                                spanish =
                                    "¿Un ingeniero revisó la estructura original antes de agregar el segundo piso?",
                            ),
                        answer =
                            language.text(
                                english = "No, a builder did the work without an engineer.",
                                spanish = "No, un maestro de obra hizo el trabajo sin un ingeniero.",
                            ),
                        answerSource = InformationSource.OWNER_DECLARED,
                        changedProfileFields =
                            setOf(
                                ProfileField.EXPANSION_ASSESSED_BY_ENGINEER,
                                ProfileField.BUILT_WITH_PROFESSIONAL_SUPERVISION,
                            ),
                    ),
                    InterviewEntry(
                        id = "q-foundation",
                        askedBy = Interviewer.AI_AGENT,
                        question =
                            language.text(
                                english = "Do you have any information about the foundation of the house?",
                                spanish = "¿Tienes alguna información sobre la cimentación de la casa?",
                            ),
                    ),
                ),
        )
}
