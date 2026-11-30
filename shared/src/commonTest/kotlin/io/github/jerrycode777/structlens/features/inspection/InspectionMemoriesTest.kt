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
    fun thePendingPhotoSubjectAndTheAgreementSurviveASaveAndRestore() {
        val memories = InspectionMemories()
        memories.of("a-1").pendingSubject = ElementType.COLUMN
        memories.of("a-1").hasAgreedToShareAnswers = true
        memories.of("a-2")

        val restored = InspectionMemories.restore(memories.snapshot())

        assertEquals(ElementType.COLUMN, restored.of("a-1").pendingSubject)
        assertTrue(restored.of("a-1").hasAgreedToShareAnswers)
        assertNull(restored.of("a-2").pendingSubject)
        assertFalse(restored.of("a-2").hasAgreedToShareAnswers)
    }

    @Test
    fun unreadableSavedLinesAreIgnored() {
        val restored = InspectionMemories.restore(listOf("broken", "a-1|true|NOT_A_SUBJECT"))

        assertTrue(restored.of("a-1").hasAgreedToShareAnswers)
        assertNull(restored.of("a-1").pendingSubject)
    }
}
