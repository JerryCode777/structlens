package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PhotoFrameTest {
    private fun assertClose(
        expected: PhotoRegion,
        actual: PhotoRegion,
        message: String,
    ) {
        val pairs =
            listOf(
                expected.left to actual.left,
                expected.top to actual.top,
                expected.right to actual.right,
                expected.bottom to actual.bottom,
            )
        for ((want, got) in pairs) assertEquals(want, got, 1e-9, message)
    }

    @Test
    fun aPointOnAStoredImageMovesToWhereTheOwnerSeesIt() {
        // A spot near the top-left corner of the stored pixels, a tenth in and a fifth down.
        val stored = PhotoRegion.point(0.1, 0.2)
        val upright =
            mapOf(
                1 to PhotoRegion.point(0.1, 0.2),
                2 to PhotoRegion.point(0.9, 0.2),
                3 to PhotoRegion.point(0.9, 0.8),
                4 to PhotoRegion.point(0.1, 0.8),
                5 to PhotoRegion.point(0.2, 0.1),
                // A quarter turn clockwise: the stored top-left corner ends up at the top right.
                6 to PhotoRegion.point(0.8, 0.1),
                7 to PhotoRegion.point(0.8, 0.9),
                // A quarter turn the other way: it ends up at the bottom left.
                8 to PhotoRegion.point(0.2, 0.9),
            )
        for ((orientation, expected) in upright) {
            assertClose(expected, stored.toUpright(orientation), "orientation $orientation")
        }
    }

    @Test
    fun aBoxStaysABoxWithItsCornersInOrder() {
        val box = PhotoRegion(left = 0.1, top = 0.2, right = 0.4, bottom = 0.3)

        assertClose(PhotoRegion(0.7, 0.1, 0.8, 0.4), box.toUpright(6), "quarter turn")
        assertClose(PhotoRegion(0.6, 0.7, 0.9, 0.8), box.toUpright(3), "half turn")
    }

    @Test
    fun goingToTheUprightFrameAndBackIsExactForEveryOrientation() {
        val box = PhotoRegion(left = 0.1, top = 0.2, right = 0.4, bottom = 0.35)
        for (orientation in 1..8) {
            assertClose(box, box.toUpright(orientation).fromUpright(orientation), "orientation $orientation")
            assertClose(box, box.fromUpright(orientation).toUpright(orientation), "orientation $orientation")
        }
        assertEquals(box, box.toUpright(0))
        assertEquals(box, box.toUpright(9))
    }

    @Test
    fun aRegionIsPlacedOverTheImageNotOverTheBarsAroundIt() {
        val centre = PhotoRegion.point(0.5, 0.5)
        val box = PhotoRegion(0.0, 0.0, 0.5, 1.0)

        // A 400 x 300 image in a 400 x 400 container: 50 units of bar above and below.
        assertEquals(PlacedRegion(0f, 50f, 200f, 350f), box.placedIn(400f, 400f, 400, 300))
        assertEquals(200f, centre.placedIn(400f, 400f, 400, 300).centerY)

        // A tall image in a wide container: bars left and right, and the image scaled down.
        assertEquals(PlacedRegion(250f, 0f, 400f, 400f), box.placedIn(800f, 400f, 300, 400))

        // Same shape: no bars.
        assertEquals(PlacedRegion(0f, 0f, 400f, 600f), box.placedIn(800f, 600f, 4000, 3000))
        assertEquals(PlacedRegion(0f, 0f, 0f, 0f), box.placedIn(800f, 600f, 0, 0))
    }

    @Test
    fun theSizeOfAJpegIsReadFromItsFrameHeader() {
        val frameHeader = TestImages.segment(0xC0, TestImages.bytes(8, 0x01, 0x2C, 0x01, 0x90, 1, 1, 0x11, 0))
        val jpeg = TestImages.jpeg(TestImages.JFIF, frameHeader, TestImages.SCAN)

        assertEquals(400 to 300, jpegSize(jpeg))
        assertNull(jpegSize(TestImages.PNG_SIGNATURE))
        assertNull(jpegSize(TestImages.bytes(0xFF, 0xD8, 0xFF)))
    }
}
