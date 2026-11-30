package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InspectionPlanTest {
    private val allSubjects =
        listOf(
            ElementType.FACADE,
            ElementType.COLUMN,
            ElementType.BEAM,
            ElementType.WALL,
            ElementType.JOINT,
            ElementType.EXPANSION,
            ElementType.ADJACENT_BUILDING,
        )

    private fun photo(
        subject: ElementType,
        quality: EvidenceQuality = EvidenceQuality.SUFFICIENT,
        id: String = "p-${subject.name}-${quality.name}",
    ) = Evidence(id = id, subject = subject, uri = "test://$id", quality = quality)

    private fun assessment(
        evidence: List<Evidence> = emptyList(),
        hasVerticalExpansion: Answer = Answer.UNKNOWN,
        observations: List<StructuralObservation> = emptyList(),
    ) = BuildingAssessment(
        id = "a1",
        title = "Test",
        profile = BuildingProfile(hasVerticalExpansion = hasVerticalExpansion),
        evidence = evidence,
        observations = observations,
    )

    @Test
    fun emptyAssessmentRequestsEverySubjectInAFixedOrder() {
        val plan = inspectionPlanFor(assessment())

        assertEquals(allSubjects, plan.requests.map { it.subject })
        assertTrue(plan.requests.all { it.reason == PhotoRequestReason.NOT_PHOTOGRAPHED })
        assertTrue(plan.requests.all { it.purpose.isNotBlank() && it.guidance.isNotBlank() })
        assertFalse(plan.isComplete)
    }

    @Test
    fun sufficientAndUnreviewedPhotosCoverTheirSubject() {
        val plan =
            inspectionPlanFor(
                assessment(
                    listOf(photo(ElementType.FACADE), photo(ElementType.COLUMN, EvidenceQuality.NOT_REVIEWED)),
                ),
            )

        assertEquals(allSubjects - ElementType.FACADE - ElementType.COLUMN, plan.requests.map { it.subject })
    }

    @Test
    fun subjectWithOnlyLowQualityPhotosNeedsARetake() {
        val plan =
            inspectionPlanFor(
                assessment(
                    listOf(
                        photo(ElementType.BEAM, EvidenceQuality.UNCLEAR),
                        photo(ElementType.BEAM, EvidenceQuality.INSUFFICIENT),
                    ),
                ),
            )

        assertEquals(PhotoRequestReason.RETAKE_NEEDED, plan.requests.single { it.subject == ElementType.BEAM }.reason)
    }

    @Test
    fun oneGoodPhotoIsEnoughEvenIfAnotherIsUnclear() {
        val plan =
            inspectionPlanFor(
                assessment(listOf(photo(ElementType.WALL, EvidenceQuality.UNCLEAR), photo(ElementType.WALL))),
            )

        assertFalse(plan.requests.any { it.subject == ElementType.WALL })
    }

    @Test
    fun expansionIsRequestedUnlessTheOwnerDeclaredThereIsNone() {
        fun requestsExpansion(answer: Answer) =
            inspectionPlanFor(assessment(hasVerticalExpansion = answer)).requests.any {
                it.subject == ElementType.EXPANSION
            }

        assertTrue(requestsExpansion(Answer.YES))
        assertTrue(requestsExpansion(Answer.UNKNOWN))
        assertFalse(requestsExpansion(Answer.NO))
    }

    @Test
    fun planIsCompleteWhenEverySubjectIsCovered() {
        val plan = inspectionPlanFor(assessment(allSubjects.map { photo(it) }))

        assertTrue(plan.requests.isEmpty())
        assertTrue(plan.isComplete)
    }

    @Test
    fun immediateDangerSuspendsThePlanInsteadOfAskingForPhotos() {
        val leaning =
            StructuralObservation(
                id = "o1",
                indicator = StructuralIndicator.VISIBLE_LEANING,
                element = ElementType.WHOLE_BUILDING,
                description = "Test observation.",
                source = InformationSource.OWNER_DECLARED,
                confidence = EvidenceConfidence.MEDIUM,
            )

        val plan = inspectionPlanFor(assessment(observations = listOf(leaning)))

        assertTrue(plan.isSuspendedForSafety)
        assertTrue(plan.requests.isEmpty())
        assertFalse(plan.isComplete)
    }

    @Test
    fun demoCaseStillNeedsARetakeOfTheColumnAndTheUncoveredSubjects() {
        val plan = inspectionPlanFor(DemoAssessments.unverifiedExpansion)

        assertEquals(
            listOf(
                ElementType.COLUMN to PhotoRequestReason.RETAKE_NEEDED,
                ElementType.BEAM to PhotoRequestReason.NOT_PHOTOGRAPHED,
                ElementType.JOINT to PhotoRequestReason.NOT_PHOTOGRAPHED,
                ElementType.EXPANSION to PhotoRequestReason.NOT_PHOTOGRAPHED,
                ElementType.ADJACENT_BUILDING to PhotoRequestReason.NOT_PHOTOGRAPHED,
            ),
            plan.requests.map { it.subject to it.reason },
        )
        assertEquals(plan, inspectionPlanFor(DemoAssessments.unverifiedExpansion))
    }
}
