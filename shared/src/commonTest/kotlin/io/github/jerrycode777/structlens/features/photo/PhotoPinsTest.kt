package io.github.jerrycode777.structlens.features.photo

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.ObservationLocation
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.evidence.fromUpright
import io.github.jerrycode777.structlens.core.evidence.placedIn
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoPinsTest {
    private val crackBox = PhotoRegion(0.1, 0.2, 0.5, 0.6)
    private val columnSpot = PhotoRegion.point(0.8, 0.9)
    private val stainSpot = PhotoRegion.point(0.6, 0.1)

    private fun observation(
        id: String,
        vararg locations: ObservationLocation,
    ) = StructuralObservation(
        id = id,
        indicator = StructuralIndicator.DIAGONAL_CRACK,
        element = ElementType.WALL,
        description = "Synthetic test observation $id",
        source = InformationSource.AI_VISUAL_ANALYSIS,
        confidence = EvidenceConfidence.MEDIUM,
        evidenceIds = locations.map { it.evidenceId },
        locations = locations.toList(),
    )

    private fun finding(
        id: String,
        priority: InspectionPriority,
        vararg observationIds: String,
        weak: Boolean = false,
    ) = AssessmentFinding(
        id = id,
        ruleId = "test-rule",
        title = "Finding $id",
        description = "Synthetic test finding",
        priority = priority,
        element = ElementType.WALL,
        sources = setOf(InformationSource.RULE_ENGINE),
        technicalBasis = "None: test data",
        recommendedVerification = "None: test data",
        observationIds = observationIds.toList(),
        restsOnLowQualityEvidence = weak,
    )

    private val observations =
        listOf(
            observation("crack", ObservationLocation("photo-1", crackBox), ObservationLocation("photo-2", stainSpot)),
            observation("unplaced"),
            observation("stain", ObservationLocation("photo-1", stainSpot)),
            observation("column", ObservationLocation("photo-1", columnSpot)),
            observation("elsewhere", ObservationLocation("photo-2", columnSpot)),
        )

    private val findings =
        listOf(
            finding("f-unplaced", InspectionPriority.IMMEDIATE_PROFESSIONAL_ATTENTION, "unplaced"),
            finding("f-investigate", InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, "crack", "column"),
            finding("f-high", InspectionPriority.HIGH_INSPECTION_PRIORITY, "crack", weak = true),
        )

    @Test
    fun thereIsOneMarkForEveryPlaceInThisPhotoInTheOrderOfTheObservations() {
        val pins = pinsFor("photo-1", observations, findings)

        assertEquals(listOf("crack", "stain", "column"), pins.map { it.observationId })
        assertEquals(listOf(crackBox, stainSpot, columnSpot), pins.map { it.region })
    }

    @Test
    fun placesInAnotherPhotoAndObservationsWithoutAPlaceGiveNoMark() {
        assertEquals(
            listOf("crack" to stainSpot, "elsewhere" to columnSpot),
            pinsFor("photo-2", observations, findings).map { it.observationId to it.region },
        )
        assertEquals(emptyList(), pinsFor("photo-3", observations, findings))
    }

    @Test
    fun anObservationCitedByTwoFindingsOpensTheMostUrgentOne() {
        val crack = pinsFor("photo-1", observations, findings).first { it.observationId == "crack" }

        assertEquals("f-high", crack.findingId)
        assertEquals(InspectionPriority.HIGH_INSPECTION_PRIORITY, crack.priority)
        assertTrue(crack.restsOnWeakEvidence)
    }

    @Test
    fun equallyUrgentFindingsAreSettledByTheirOrderInTheList() {
        val twins =
            listOf(
                finding("first", InspectionPriority.HIGH_INSPECTION_PRIORITY, "crack"),
                finding("second", InspectionPriority.HIGH_INSPECTION_PRIORITY, "crack"),
            )

        assertEquals("first", pinsFor("photo-1", observations, twins).first().findingId)
    }

    @Test
    fun theNumberIsThePositionOfTheFindingInTheList() {
        val pins = pinsFor("photo-1", observations, findings).associateBy { it.observationId }

        assertEquals(3, pins.getValue("crack").number)
        assertEquals(2, pins.getValue("column").number)
        assertEquals("f-investigate", pins.getValue("column").findingId)
        assertFalse(pins.getValue("column").restsOnWeakEvidence)
    }

    @Test
    fun anObservationWithoutAFindingHasNothingToOpen() {
        val stain = pinsFor("photo-1", observations, findings).first { it.observationId == "stain" }

        assertNull(stain.findingId)
        assertNull(stain.priority)
        assertNull(stain.number)
        assertFalse(stain.restsOnWeakEvidence)
    }

    @Test
    fun anObservationPointedAtTwiceInOnePhotoGetsTwoMarks() {
        val twice =
            listOf(observation("crack", ObservationLocation("p", crackBox), ObservationLocation("p", columnSpot)))

        assertEquals(listOf(crackBox, columnSpot), pinsFor("p", twice, findings).map { it.region })
    }

    @Test
    fun aMarkIsPlacedInsideTheLetterboxedPicture() {
        // A 400 x 200 picture in a 400 x 400 container is shown with bars of 100 above and below.
        val pins = pinsFor("photo-1", observations, findings)
        val placed = placePins(pins, 1, 400f, 400f, 400, 200, MIN_DISTANCE)

        pins.zip(placed).forEach { (pin, placement) ->
            assertEquals(pin.region.placedIn(400f, 400f, 400, 200), placement.region)
            assertFalse(placement.isNudged)
        }
        val crack = placed[0]
        assertEquals(40f, crack.region.left, EPSILON)
        assertEquals(140f, crack.region.top, EPSILON)
        assertEquals(200f, crack.region.right, EPSILON)
        assertEquals(220f, crack.region.bottom, EPSILON)
        assertEquals(120f, crack.x, EPSILON)
        assertEquals(180f, crack.y, EPSILON)
        // Bars on the sides instead: a 200 x 400 picture is shown 200 wide, starting at x = 100.
        val tall = placePins(pins, 1, 400f, 400f, 200, 400, MIN_DISTANCE)[0]
        assertEquals(160f, tall.x, EPSILON)
        assertEquals(160f, tall.y, EPSILON)
    }

    @Test
    fun aMarkFollowsAPictureThatIsShownAsStored() {
        // Orientation 6: the stored picture is wide and still needs a quarter turn to be upright.
        val pin = pinsFor("photo-1", observations, findings).first { it.observationId == "column" }
        val placement = placePins(listOf(pin), 6, 400f, 400f, 400, 200, MIN_DISTANCE).single()

        assertEquals(columnSpot.fromUpright(6).placedIn(400f, 400f, 400, 200), placement.region)
        assertEquals(360f, placement.x, EPSILON)
        assertEquals(140f, placement.y, EPSILON)
    }

    @Test
    fun marksOnTheSameSpotArePushedApartAndStayInside() {
        val spot = PhotoRegion.point(0.0, 0.5)
        val crowd = List(4) { PhotoPin("o$it", spot, null, null, null, false) }
        val placed = placePins(crowd, 1, 300f, 300f, 300, 300, MIN_DISTANCE)

        for (first in placed.indices) {
            for (second in first + 1 until placed.size) {
                val dx = placed[first].x - placed[second].x
                val dy = placed[first].y - placed[second].y
                assertTrue(sqrt(dx * dx + dy * dy) >= MIN_DISTANCE - 1f, "Marks $first and $second overlap")
            }
        }
        placed.forEach {
            assertTrue(it.x in MIN_DISTANCE / 2..300f - MIN_DISTANCE / 2, "x = ${it.x}")
            assertTrue(it.y in MIN_DISTANCE / 2..300f - MIN_DISTANCE / 2, "y = ${it.y}")
            assertTrue(it.isNudged)
            assertEquals(0f, it.region.centerX, EPSILON)
        }
        assertEquals(placed, placePins(crowd, 1, 300f, 300f, 300, 300, MIN_DISTANCE))
    }

    private companion object {
        const val MIN_DISTANCE = 34f
        const val EPSILON = 0.01f
    }
}
