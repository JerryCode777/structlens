package io.github.jerrycode777.structlens.features.photo

import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.evidence.PlacedRegion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zooming, and where marks and their labels go while zoomed. */
class PhotoViewportTest {
    private fun pin(
        x: Double,
        y: Double,
    ) = PhotoPin("o-$x-$y", PhotoRegion.point(x, y), null, null, null, false)

    private fun at(
        x: Float,
        y: Float,
    ) = PinPlacement(PlacedRegion(x, y, x, y), x, y)

    @Test
    fun aPinchKeepsThePointUnderTheFingersWhereItWas() {
        val zoomed = PhotoTransform.IDENTITY.changedBy(2f, 0f, 0f, 100f, 150f, 400f, 300f)

        assertEquals(2f, zoomed.scale, EPSILON)
        assertEquals(100f, 100f * zoomed.scale + zoomed.offsetX, EPSILON)
        assertEquals(150f, 150f * zoomed.scale + zoomed.offsetY, EPSILON)
        assertTrue(zoomed.isZoomed)
    }

    @Test
    fun thePictureNeverGetsSmallerThanItsBoxNorLeavesIt() {
        val pinchedIn = PhotoTransform.IDENTITY.changedBy(0.4f, 30f, 30f, 100f, 100f, 400f, 300f)
        assertEquals(PhotoTransform.IDENTITY, pinchedIn)
        assertFalse(pinchedIn.isZoomed)

        val draggedFar = PhotoTransform(scale = 2f).changedBy(1f, 900f, -900f, 200f, 150f, 400f, 300f)
        assertEquals(0f, draggedFar.offsetX, EPSILON)
        assertEquals(-300f, draggedFar.offsetY, EPSILON)

        val tooFar = PhotoTransform.IDENTITY.changedBy(40f, 0f, 0f, 0f, 0f, 400f, 300f)
        assertEquals(PhotoTransform.MAX_ZOOM, tooFar.scale, EPSILON)
    }

    @Test
    fun aZoomedMarkStaysOnItsPlaceInThePicture() {
        // Twice the size around the top-left corner: the place at (100, 75) is now at (200, 150).
        val placed =
            placePins(
                listOf(pin(0.25, 0.25)),
                1,
                400f,
                300f,
                400,
                300,
                MIN_DISTANCE,
                PhotoTransform(scale = 2f),
            ).single()

        assertEquals(200f, placed.x, EPSILON)
        assertEquals(150f, placed.y, EPSILON)
        assertFalse(placed.isNudged)
    }

    @Test
    fun aMarkWhosePlaceWasMovedOutOfViewIsNotHeldAtTheEdge() {
        val moved = PhotoTransform(scale = 2f, offsetX = -400f, offsetY = 0f)
        val placed = placePins(listOf(pin(0.25, 0.25)), 1, 400f, 300f, 400, 300, MIN_DISTANCE, moved).single()

        assertEquals(-200f, placed.x, EPSILON)
        assertFalse(placed.isNudged)
    }

    @Test
    fun zoomingInGivesCrowdedMarksTheirOwnPlacesBack() {
        val close = listOf(pin(0.50, 0.5), pin(0.54, 0.5))

        assertTrue(placePins(close, 1, 400f, 300f, 400, 300, MIN_DISTANCE).all { it.isNudged })
        val zoomed = PhotoTransform.IDENTITY.changedBy(4f, 0f, 0f, 208f, 150f, 400f, 300f)
        assertTrue(placePins(close, 1, 400f, 300f, 400, 300, MIN_DISTANCE, zoomed).none { it.isNudged })
    }

    @Test
    fun aLabelGoesOnTheSideWithMoreSpace() {
        val labels =
            placeLabels(listOf(at(100f, 100f), at(300f, 200f)), listOf(LABEL, LABEL), 400f, 300f, RADIUS, GAP)

        val first = assertNotNull(labels[0])
        assertTrue(first.onRight)
        assertEquals(PlacedRegion(127f, 90f, 207f, 110f), first.rect)
        val second = assertNotNull(labels[1])
        assertFalse(second.onRight)
        assertEquals(PlacedRegion(193f, 190f, 273f, 210f), second.rect)
    }

    @Test
    fun aLabelIsLeftOutWhenThereIsNoRoomForIt() {
        // Too wide for either side of a mark in the middle.
        val wide = LabelSize(190f, 20f)
        assertEquals(listOf(null), placeLabels(listOf(at(200f, 100f)), listOf(wide), 400f, 300f, RADIUS, GAP))

        // Another mark sits where the label would go on the roomy side, and the other side is too narrow.
        val blocked = placeLabels(listOf(at(60f, 100f), at(130f, 100f)), listOf(LABEL, null), 400f, 300f, RADIUS, GAP)
        assertNull(blocked[0])
        assertNull(blocked[1])
    }

    @Test
    fun labelsDoNotCoverEachOther() {
        val stacked = placeLabels(listOf(at(100f, 100f), at(100f, 110f)), listOf(LABEL, LABEL), 400f, 300f, RADIUS, GAP)

        assertNotNull(stacked[0])
        assertNull(stacked[1])
    }

    private companion object {
        const val MIN_DISTANCE = 36f
        const val EPSILON = 0.01f
        const val RADIUS = 17f
        const val GAP = 10f
        val LABEL = LabelSize(80f, 20f)
    }
}
