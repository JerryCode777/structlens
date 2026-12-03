package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AssessmentReportTest {
    private val engine = StructuralRuleEngine()

    private fun reportOf(assessment: BuildingAssessment) =
        buildAssessmentReport(assessment, engine.evaluate(assessment))

    private val fullyAnsweredProfile =
        BuildingProfile(
            country = "Peru",
            region = "Arequipa",
            storeys = 2,
            approximateAgeYears = 15,
            primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
            use = BuildingUse.RESIDENTIAL,
            hasVerticalExpansion = Answer.NO,
            hasStructuralDrawings = Answer.YES,
            builtWithProfessionalSupervision = Answer.YES,
            hasFoundationInformation = Answer.YES,
            hasOpenGroundFloor = Answer.NO,
            history =
                BuildingHistory(
                    damageNewOrGrowing = Answer.NO,
                    supportRemovedOrOpened = Answer.NO,
                    onSlopeCutOrFill = Answer.NO,
                    excavationOrLostGroundBeside = Answer.NO,
                    heavyLoadAdded = Answer.NO,
                ),
            // A kind of land that asks only the question about water, which is answered, so nothing
            // about the site is left unknown.
            siteContext = SiteContext(floodsOrIsNearWater = Answer.NO),
            place =
                BuildingLocation(
                    countryCode = "PE",
                    countryName = "Peru",
                    division = "Arequipa",
                    setting = GeographicSetting.OTHER,
                ),
        )

    private fun crack(id: String) =
        StructuralObservation(
            id = id,
            indicator = StructuralIndicator.DIAGONAL_CRACK,
            element = ElementType.WALL,
            description = "Test observation.",
            source = InformationSource.AI_VISUAL_ANALYSIS,
            confidence = EvidenceConfidence.MEDIUM,
            evidenceIds = listOf("p1"),
        )

    @Test
    fun demoReportCountsFindingsPerPriorityAndIsLabelledAsDemo() {
        val report = reportOf(DemoAssessments.unverifiedExpansion)

        assertTrue(report.isDemo)
        assertTrue(DEMO_LIMITATION.english in report.limitations)
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, report.overallPriority)
        assertEquals(
            mapOf(
                InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION to 0,
                InspectionPriority.HIGH_INSPECTION_PRIORITY to 2,
                InspectionPriority.FURTHER_INVESTIGATION_REQUIRED to 1,
                InspectionPriority.INSUFFICIENT_INFORMATION to 3,
            ),
            report.findingCounts,
        )
        assertEquals(report.findingCounts.keys.sorted(), report.findingCounts.keys.toList())
    }

    @Test
    fun actionsAreOrderedByPriorityAndCoverEveryFinding() {
        val assessment = DemoAssessments.unverifiedExpansion
        val result = engine.evaluate(assessment)

        val report = buildAssessmentReport(assessment, result)

        assertEquals(report.actions.sortedBy { it.priority }, report.actions)
        assertEquals(result.findings.map { it.id }.toSet(), report.actions.flatMap { it.findingIds }.toSet())
        assertEquals(result.overallPriority, report.actions.first().priority)
    }

    @Test
    fun findingsWithTheSameRecommendationShareOneAction() {
        val report =
            reportOf(
                BuildingAssessment(
                    id = "a1",
                    title = "Test",
                    profile = fullyAnsweredProfile,
                    drawings = attachedStructuralDrawings(),
                    evidence = fullCoverageEvidence(),
                    observations = listOf(crack("o1"), crack("o2")),
                ),
            )

        val action = report.actions.single()
        assertEquals(listOf("cracking:o1", "cracking:o2"), action.findingIds)
        assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, action.priority)
    }

    @Test
    fun unansweredProfileQuestionsAreListedAsUnknowns() {
        val report = reportOf(BuildingAssessment(id = "a1", title = "Test", evidence = fullCoverageEvidence()))

        assertEquals(
            17,
            report.unknowns.count {
                it.startsWith("Whether") || it.endsWith("building.") ||
                    it.endsWith("region).") ||
                    it.endsWith("storeys.") ||
                    it.endsWith("material.")
            },
        )
        assertTrue("Number of storeys." in report.unknowns)
        assertTrue("Whether an engineer assessed the added storeys." in report.unknowns)
        assertEquals(report.unknowns.distinct(), report.unknowns)
    }

    @Test
    fun expansionAssessmentIsNotAnUnknownWhenThereIsNoExpansion() {
        val report =
            reportOf(
                BuildingAssessment(
                    id = "a1",
                    title = "Test",
                    profile = fullyAnsweredProfile,
                    drawings = attachedStructuralDrawings(),
                    evidence = fullCoverageEvidence(),
                ),
            )

        assertTrue(report.unknowns.isEmpty())
    }

    @Test
    fun unknownsIncludeWhatFindingsAreMissing() {
        val report = reportOf(DemoAssessments.unverifiedExpansion)

        assertTrue("Foundation type and soil conditions." in report.unknowns)
        assertTrue("Whether any information about the foundation is available." in report.unknowns)
    }

    @Test
    fun reportWithoutFindingsStillStatesItsLimitationsAndNeverClaimsSafety() {
        val report =
            reportOf(
                BuildingAssessment(
                    id = "a1",
                    title = "Test",
                    profile = fullyAnsweredProfile,
                    drawings = attachedStructuralDrawings(),
                    evidence = fullCoverageEvidence(),
                ),
            )

        assertTrue(report.actions.isEmpty())
        assertEquals(listOf(SCREENING_LIMITATION.english, NO_FINDING_LIMITATION.english), report.limitations)
        assertFalse(report.isDemo)
        assertFalse(report.requiresSafetyInterrupt)
    }

    @Test
    fun findingLimitationsAreCollectedWithoutDuplicates() {
        val report = reportOf(DemoAssessments.unverifiedExpansion)

        assertTrue(PHOTO_LIMITATION.english in report.limitations)
        assertTrue(LOW_QUALITY_EVIDENCE_LIMITATION.english in report.limitations)
        assertEquals(report.limitations.distinct(), report.limitations)
    }

    @Test
    fun reportIsDeterministic() {
        assertEquals(reportOf(DemoAssessments.unverifiedExpansion), reportOf(DemoAssessments.unverifiedExpansion))
    }

    @Test
    fun blankLocationIsStillListedAsUnknown() {
        val report =
            reportOf(
                BuildingAssessment(
                    id = "a1",
                    title = "Test",
                    profile = fullyAnsweredProfile.copy(country = "", region = "  "),
                    drawings = attachedStructuralDrawings(),
                    evidence = fullCoverageEvidence(),
                ),
            )

        assertEquals(listOf("Location of the building (country and region)."), report.unknowns)
    }

    @Test
    fun verdictLikeTextInALocationFieldNeverReachesTheReport() {
        val report =
            reportOf(
                BuildingAssessment(
                    id = "a1",
                    title = "Test",
                    profile = fullyAnsweredProfile.copy(region = "The building is structurally safe"),
                    drawings = attachedStructuralDrawings(),
                    evidence = fullCoverageEvidence(),
                ),
            )

        assertEquals("Peru", report.location)
        assertEquals(listOf("Location of the building (country and region)."), report.unknowns)
    }

    @Test
    fun declaredLocationIsCarriedByTheReport() {
        assertEquals("Arequipa, Peru", reportOf(DemoAssessments.unverifiedExpansion).location)
        assertEquals(null, reportOf(BuildingAssessment(id = "a1", title = "Test")).location)
    }
}
