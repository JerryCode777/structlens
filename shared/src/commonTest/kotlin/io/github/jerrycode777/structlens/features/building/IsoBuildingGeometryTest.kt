package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IsoBuildingGeometryTest {
    private fun finding(
        id: String,
        element: ElementType,
        priority: InspectionPriority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
    ) = AssessmentFinding(
        id = id,
        ruleId = "test-rule",
        title = "Test finding",
        description = "Test description.",
        priority = priority,
        element = element,
        sources = setOf(InformationSource.RULE_ENGINE),
        technicalBasis = "Test basis.",
        recommendedVerification = "Test verification.",
    )

    @Test
    fun markersAreNumberedInFindingOrder() {
        val findings =
            listOf(
                finding("a", ElementType.EXPANSION, InspectionPriority.HIGH_INSPECTION_PRIORITY),
                finding("b", ElementType.WALL),
                finding("c", ElementType.FOUNDATION, InspectionPriority.INSUFFICIENT_INFORMATION),
            )

        val markers = IsoBuildingGeometry(storeys = 2).placeMarkers(findings)

        assertEquals(listOf(1, 2, 3), markers.map { it.number })
        assertEquals(listOf("a", "b", "c"), markers.map { it.findingId })
        assertEquals(findings.map { it.priority }, markers.map { it.priority })
    }

    @Test
    fun findingsOnTheSameElementDoNotHideEachOther() {
        val findings = (1..4).map { finding("wall-$it", ElementType.WALL) }

        assertNoOverlap(IsoBuildingGeometry(storeys = 2).placeMarkers(findings))
    }

    @Test
    fun aFindingOnEveryElementStaysReadable() {
        val findings = ElementType.entries.map { finding(it.name, it) }

        for (storeys in 1..IsoBuildingGeometry.MAX_DRAWN_STOREYS) {
            assertNoOverlap(IsoBuildingGeometry(storeys).placeMarkers(findings))
        }
    }

    private fun assertNoOverlap(markers: List<BuildingMarker>) {
        markers.forEachIndexed { index, marker ->
            markers.drop(index + 1).forEach { other ->
                assertTrue(
                    marker.position.distanceTo(other.position) >= IsoBuildingGeometry.MARKER_SPACING,
                    "markers ${marker.number} and ${other.number} overlap",
                )
            }
        }
    }

    @Test
    fun everyElementIsPinnedInsideTheDrawingForAnyHeight() {
        val findings = ElementType.entries.map { finding(it.name, it) }

        for (storeys in 1..IsoBuildingGeometry.MAX_DRAWN_STOREYS) {
            val geometry = IsoBuildingGeometry(storeys)
            geometry.placeMarkers(findings).forEach { marker ->
                val (x, y) = marker.position
                assertTrue(x in geometry.viewLeft..geometry.viewLeft + geometry.viewWidth, "x of ${marker.findingId}")
                assertTrue(y in geometry.viewTop..geometry.viewTop + geometry.viewHeight, "y of ${marker.findingId}")
            }
        }
    }

    @Test
    fun storeyCountIsClampedToWhatCanBeDrawn() {
        assertEquals(1, IsoBuildingGeometry(storeys = 0).storeys)
        assertEquals(IsoBuildingGeometry.MAX_DRAWN_STOREYS, IsoBuildingGeometry(storeys = 30).storeys)
    }

    @Test
    fun tallerBuildingsNeedATallerDrawing() {
        assertTrue(IsoBuildingGeometry(storeys = 3).viewHeight > IsoBuildingGeometry(storeys = 2).viewHeight)
    }
}
