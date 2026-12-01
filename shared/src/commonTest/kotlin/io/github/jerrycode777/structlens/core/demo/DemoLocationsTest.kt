package io.github.jerrycode777.structlens.core.demo

import kotlin.test.Test
import kotlin.test.assertTrue

/** The demo shows where its signs are, so the pins can be seen without an AI provider. */
class DemoLocationsTest {
    @Test
    fun theDemoCaseHasPlacesInsideItsOwnIllustrations() {
        val demo = DemoAssessments.unverifiedExpansion
        val photoIds = demo.evidence.map { it.id }
        val locations =
            demo.observations.flatMap { observation ->
                observation.locations.onEach {
                    assertTrue(it.evidenceId in observation.evidenceIds)
                    assertTrue(it.evidenceId in photoIds)
                }
            }

        assertTrue(locations.isNotEmpty())
        for (region in locations.map { it.region }) {
            assertTrue(0.0 <= region.left && region.left < region.right && region.right <= 1.0)
            assertTrue(0.0 <= region.top && region.top < region.bottom && region.bottom <= 1.0)
        }
    }
}
