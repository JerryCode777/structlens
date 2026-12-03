package io.github.jerrycode777.structlens.features.inspection

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DemoIllustrationTest {
    @Test
    fun everyPieceOfDemoEvidenceHasItsOwnIllustration() {
        val illustrations = DemoAssessments.unverifiedExpansion.evidence.map { DemoIllustration.of(it) }

        illustrations.forEach { assertNotNull(it) }
        assertEquals(illustrations.size, illustrations.toSet().size)
    }

    @Test
    fun everyPhotographOfEveryDemoCaseHasADrawingToShowInItsPlace() {
        for (demo in DemoAssessments.all) {
            for (evidence in demo.evidence) {
                assertNotNull(DemoIllustration.of(evidence), "${demo.id} ${evidence.id} ${evidence.uri}")
            }
            // Within one case, two photographs never share a drawing.
            val drawings = demo.evidence.map { DemoIllustration.of(it) }
            assertEquals(drawings.size, drawings.toSet().size, demo.id)
        }
    }

    @Test
    fun aRealPhotoIsNeverReplacedByADrawing() {
        assertNull(DemoIllustration.of(Evidence("p1", ElementType.FACADE, "assessment-1/p1.jpg")))
        // A stored file that merely has a demo-like name is still a real photo.
        assertNull(DemoIllustration.of(Evidence("p2", ElementType.WALL, "assessment-1/demo://wall")))
        assertNull(DemoIllustration.of(Evidence("p3", ElementType.BEAM, "demo://beam")))
    }
}
