package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.agent.VerdictLanguage
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import io.github.jerrycode777.structlens.core.storage.applyProfileForm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A ground floor the owner declares to be open: a statement, never an observation. */
class OpenGroundFloorRuleTest {
    private val engine = StructuralRuleEngine()

    private fun assessment(
        open: Answer,
        storeys: Int? = 2,
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Open ground floor",
        profile = KNOWN_BUILDING.copy(storeys = storeys, hasVerticalExpansion = Answer.NO, hasOpenGroundFloor = open),
        evidence = fullCoverageEvidence(),
        observations = observations,
    )

    private fun findings(
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ) = engine.evaluate(assessment, language).findings.filter { it.ruleId == OpenGroundFloorRule.id }

    private fun AssessmentFinding.texts(): List<String> =
        listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
            missingInformation

    @Test
    fun onlyADeclaredOpenGroundFloorProducesTheFinding() {
        assertEquals(1, findings(assessment(Answer.YES)).size)
        assertTrue(findings(assessment(Answer.NO)).isEmpty())
        assertTrue(findings(assessment(Answer.UNKNOWN)).isEmpty())

        val unknown = assessment(Answer.UNKNOWN)
        val report = buildAssessmentReport(unknown, engine.evaluate(unknown))
        assertTrue("Whether the ground floor is mostly open, such as a shop or a garage." in report.unknowns)
        val declaredNo = assessment(Answer.NO)
        assertTrue(
            buildAssessmentReport(declaredNo, engine.evaluate(declaredNo)).unknowns.none { "ground floor" in it },
        )
    }

    @Test
    fun itIsAnOwnerStatementThatAsksForInvestigationAndNoMore() {
        val finding = findings(assessment(Answer.YES)).single()

        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, finding.priority)
        assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
        assertTrue(finding.observationIds.isEmpty() && finding.evidenceIds.isEmpty())
        assertTrue(finding.hypotheses.size > 1)
        assertTrue(finding.limitations.any { "Nobody observed or verified it" in it })
        assertTrue(finding.limitations.any { "not an observation of the building" in it })
        assertTrue("2 storeys" in finding.description)
        assertEquals(
            InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
            engine.evaluate(assessment(Answer.YES)).overallPriority,
        )
    }

    @Test
    fun itNeverCreatesASoftStoreyObservationOrFinding() {
        val declared = assessment(Answer.YES)
        val result = engine.evaluate(declared)

        assertTrue(declared.observations.isEmpty())
        assertTrue(result.findings.none { it.ruleId == SoftStoreyRule.id })
        assertEquals(listOf(OpenGroundFloorRule.id), result.findings.map { it.ruleId })
    }

    @Test
    fun anObservedOpenStoreyKeepsItsOwnFindingBesideTheDeclaredOne() {
        val observed =
            StructuralObservation(
                id = "o-open",
                indicator = StructuralIndicator.SOFT_STOREY,
                element = ElementType.FACADE,
                description = "The ground storey looks much more open than the one above.",
                source = InformationSource.AI_VISUAL_ANALYSIS,
                confidence = EvidenceConfidence.MEDIUM,
                evidenceIds = listOf("p-facade"),
            )
        val result = engine.evaluate(assessment(Answer.YES, observations = listOf(observed)))

        val fromPhoto = result.findings.single { it.ruleId == SoftStoreyRule.id }
        val fromOwner = result.findings.single { it.ruleId == OpenGroundFloorRule.id }
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, fromPhoto.priority)
        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, fromOwner.priority)
        // The observation produces the same finding whether or not the owner declared anything.
        assertEquals(
            fromPhoto,
            engine.evaluate(assessment(Answer.UNKNOWN, observations = listOf(observed))).findings.single {
                it.ruleId ==
                    SoftStoreyRule.id
            },
        )
    }

    @Test
    fun aSingleStoreyHasNothingAboveItAndAnUnknownNumberIsNamed() {
        assertTrue(findings(assessment(Answer.YES, storeys = 1)).isEmpty())

        val unknownStoreys = findings(assessment(Answer.YES, storeys = null)).single()
        assertEquals("Open ground floor, as declared", unknownStoreys.title)
        assertTrue("How many storeys the building has." in unknownStoreys.missingInformation)
        assertTrue("not known" in unknownStoreys.description)
        assertFalse(
            "How many storeys the building has." in
                findings(assessment(Answer.YES, storeys = 3)).single().missingInformation,
        )
    }

    @Test
    fun bothLanguagesGiveTheSameFindingAndNeitherReadsAsAVerdict() {
        for (storeys in listOf(2, null)) {
            val english = findings(assessment(Answer.YES, storeys), Language.ENGLISH).single()
            val spanish = findings(assessment(Answer.YES, storeys), Language.SPANISH).single()

            assertEquals(english.id, spanish.id)
            assertEquals(english.priority, spanish.priority)
            assertEquals(english.sources, spanish.sources)
            assertEquals(english.texts().size, spanish.texts().size)
            english.texts().zip(spanish.texts()).forEach { (en, es) -> assertTrue(en != es && es.isNotBlank(), en) }
            (english.texts() + spanish.texts()).forEach { assertFalse(VerdictLanguage.containsVerdict(it), it) }
        }
    }

    @Test
    fun theAnswerSurvivesTheFileFormatOldFilesLoadUnknownAndTheFormCarriesIt() {
        val original = assessment(Answer.YES)
        assertEquals(original, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(original)))

        val old =
            assertNotNull(
                AssessmentCodec.decodeOrNull(
                    """{"formatVersion": 1, "assessment": {"id": "old", "title": "Old", "profile": {"storeys": 2}}}""",
                ),
            )
        assertEquals(Answer.UNKNOWN, old.profile.hasOpenGroundFloor)
        assertTrue(engine.evaluate(old).findings.none { it.ruleId == OpenGroundFloorRule.id })

        val opened = assessment(Answer.UNKNOWN)
        val latest = opened.copy(profile = opened.profile.copy(hasFoundationInformation = Answer.NO))
        val saved = applyProfileForm(opened, assessment(Answer.YES), latest)
        assertEquals(Answer.YES, saved.profile.hasOpenGroundFloor)
        assertEquals(Answer.NO, saved.profile.hasFoundationInformation)
    }
}
