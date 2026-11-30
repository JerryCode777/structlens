package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.domain.ElementType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class InspectionMemoriesTest {
    @Test
    fun eachAssessmentKeepsItsOwnMemory() {
        val memories = InspectionMemories()

        assertSame(memories.of("a-1"), memories.of("a-1"))
        memories.of("a-1").hasAgreedToShareAnswers = true

        assertFalse(memories.of("a-2").hasAgreedToShareAnswers)
    }

    @Test
    fun thePendingPhotoSubjectTheAgreementAndUnsentTextSurviveASaveAndRestore() {
        val memories = InspectionMemories()
        memories.of("a-1").pendingSubject = ElementType.COLUMN
        memories.of("a-1").hasAgreedToShareAnswers = true
        memories.of("a-1").drafts[InspectionMemory.INTERVIEW_DRAFT] = "Two floors | built in \"2009\"\nthen one more"
        memories.of("a-1").drafts["unknown-foundation"] = "Why does it matter?"
        memories.of("a-2")

        val restored = InspectionMemories.restore(memories.snapshot())

        assertEquals(ElementType.COLUMN, restored.of("a-1").pendingSubject)
        assertTrue(restored.of("a-1").hasAgreedToShareAnswers)
        assertEquals(
            "Two floors | built in \"2009\"\nthen one more",
            restored.of("a-1").drafts[InspectionMemory.INTERVIEW_DRAFT],
        )
        assertEquals("Why does it matter?", restored.of("a-1").drafts["unknown-foundation"])
        assertNull(restored.of("a-2").pendingSubject)
        assertFalse(restored.of("a-2").hasAgreedToShareAnswers)
    }

    @Test
    fun anUnreadableSnapshotStartsEmptyInsteadOfFailing() {
        val restored = InspectionMemories.restore("not json at all")

        assertFalse(restored.of("a-1").hasAgreedToShareAnswers)
        assertNull(restored.of("a-1").pendingSubject)
    }

    @Test
    fun anUnknownPhotoSubjectIsIgnored() {
        val restored =
            InspectionMemories.restore(
                """[{"assessmentId":"a-1","agreedToShareAnswers":true,"pendingSubject":"ROOF"}]""",
            )

        assertTrue(restored.of("a-1").hasAgreedToShareAnswers)
        assertNull(restored.of("a-1").pendingSubject)
    }

    @Test
    fun changingTheProviderSettingsWithdrawsEveryAgreement() {
        val memories = InspectionMemories()
        memories.of("a-1").hasAgreedToShareAnswers = true
        memories.of("a-2").hasAgreedToShareAnswers = true

        memories.withdrawAgreements()

        assertFalse(memories.of("a-1").hasAgreedToShareAnswers)
        assertFalse(memories.of("a-2").hasAgreedToShareAnswers)
    }

    @Test
    fun aRunningActionBlocksOnlyItsOwnAssessmentAndIsVisibleOverall() {
        val memories = InspectionMemories()
        assertFalse(memories.isAnyBusy)

        memories.of("a-1").isBusy = true

        assertTrue(memories.isBusy("a-1"))
        assertFalse(memories.isBusy("a-2"))
        assertTrue(memories.isAnyBusy)
    }
}
