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
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation

/** Synthetic cases. They are always labelled as demo data and never presented as real AI analysis. */
object DemoAssessments {
    val unverifiedExpansion =
        BuildingAssessment(
            id = "demo-unverified-expansion",
            title = "Two-storey family home (synthetic demo)",
            isDemo = true,
            profile =
                BuildingProfile(
                    country = "Peru",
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
                        description = "A diagonal crack runs from the window corner towards the floor.",
                        source = InformationSource.AI_VISUAL_ANALYSIS,
                        confidence = EvidenceConfidence.MEDIUM,
                        evidenceIds = listOf("photo-wall"),
                    ),
                    StructuralObservation(
                        id = "obs-column-rebar",
                        indicator = StructuralIndicator.EXPOSED_REINFORCEMENT,
                        element = ElementType.COLUMN,
                        description = "Reinforcing bars appear exposed near the base of a ground-floor column.",
                        source = InformationSource.AI_VISUAL_ANALYSIS,
                        confidence = EvidenceConfidence.LOW,
                        evidenceIds = listOf("photo-column"),
                    ),
                ),
            interview =
                listOf(
                    InterviewEntry(
                        id = "q-expansion",
                        askedBy = Interviewer.APP,
                        question = "Were storeys added after the original construction?",
                        answer = "Yes, we built the second floor some years later.",
                        answerSource = InformationSource.OWNER_DECLARED,
                        changedProfileFields = setOf(ProfileField.HAS_VERTICAL_EXPANSION),
                    ),
                    InterviewEntry(
                        id = "q-expansion-assessment",
                        askedBy = Interviewer.AI_AGENT,
                        question = "Did an engineer review the original structure before the second floor was added?",
                        answer = "No, a builder did the work without an engineer.",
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
                        question = "Do you have any information about the foundation of the house?",
                    ),
                ),
        )
}
