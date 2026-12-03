package io.github.jerrycode777.structlens.core.location

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zooming, panning, finding what is under a finger and fitting names: all without a screen. */
class MapViewportTest {
    private val width = 400f
    private val height = 600f
    private val projection = PeruMapProjection(width, height, padding = 12f)
    private val arequipaCity = GeoPoint(-71.54, -16.40)
    private val iquitos = GeoPoint(-73.25, -3.75)

    private fun outline(name: String) = PeruMap.outlines.first { it.department.name == name }

    private fun MapViewport.screenOf(place: GeoPoint) = screenX(projection.x(place)) to screenY(projection.y(place))

    private fun MapViewport.departmentAt(place: GeoPoint): String? {
        val (x, y) = screenOf(place)
        return projection.departmentAtScreen(x, y, this, toleranceOnScreen = 10f)?.name
    }

    // region viewport

    @Test
    fun theWholeCountryIsTheDrawingAsItIs() {
        val whole = MapViewport.WHOLE

        assertFalse(whole.isZoomed)
        assertEquals(120f, whole.screenX(120f))
        assertEquals(whole, whole.clampedTo(width, height))
        // There is nowhere to go while nothing is magnified.
        assertEquals(whole, whole.pannedBy(80f, -50f, width, height))
    }

    @Test
    fun zoomingKeepsThePointUnderTheFingerWhereItWas() {
        val (x, y) = MapViewport.WHOLE.screenOf(arequipaCity)

        val zoomed = MapViewport.WHOLE.zoomedBy(2.5f, x, y, width, height)

        assertTrue(zoomed.isZoomed)
        val (afterX, afterY) = zoomed.screenOf(arequipaCity)
        assertEquals(x, afterX, 0.01f)
        assertEquals(y, afterY, 0.01f)
        assertEquals(x, zoomed.screenX(zoomed.baseX(x)), 0.001f)
    }

    @Test
    fun theMagnificationStaysWithinItsLimitsAndTheViewInsideTheDrawing() {
        val far = MapViewport.WHOLE.zoomedBy(100f, 200f, 300f, width, height)
        assertEquals(MapViewport.MAX_SCALE, far.scale)
        assertEquals(MapViewport.WHOLE, far.zoomedBy(0.001f, 200f, 300f, width, height))

        val pushed = far.pannedBy(10_000f, 10_000f, width, height)
        assertEquals(0f, pushed.offsetX)
        assertEquals(0f, pushed.offsetY)
        val pulled = far.pannedBy(-10_000f, -10_000f, width, height)
        assertEquals(width - width * far.scale, pulled.offsetX)
        assertEquals(height - height * far.scale, pulled.offsetY)
    }

    @Test
    fun fittingADepartmentShowsAllOfItCentredAndLarger() {
        val bounds = projection.boundsOf(outline("Arequipa"))

        val view = MapViewport.fitting(bounds, width, height, margin = 24f, maxScale = 4f)

        assertTrue(view.scale > 2f)
        val left = view.screenX(bounds.left)
        val right = view.screenX(bounds.right)
        val top = view.screenY(bounds.top)
        val bottom = view.screenY(bounds.bottom)
        assertTrue(left >= 0f && right <= width && top >= 0f && bottom <= height, "Arequipa is not wholly in view")
        assertTrue(right - left > bounds.width * 2)

        // A department that is tiny on the drawing is not magnified past the limit asked for.
        assertEquals(4f, MapViewport.fitting(projection.boundsOf(outline("Callao")), width, height, 24f, 4f).scale)
    }

    // endregion

    // region what is under the finger

    @Test
    fun theSameDepartmentIsFoundUnderTheFingerAtEveryMagnificationAndPosition() {
        val views =
            listOf(
                MapViewport.WHOLE,
                MapViewport.WHOLE.zoomedBy(2f, 200f, 300f, width, height),
                MapViewport.WHOLE.zoomedBy(4f, 320f, 520f, width, height).pannedBy(-40f, 60f, width, height),
                MapViewport.fitting(projection.boundsOf(outline("Arequipa")), width, height, 24f, 4f),
                MapViewport.fitting(projection.boundsOf(outline("Loreto")), width, height, 24f, 4f),
            )
        for (view in views) {
            assertEquals("Arequipa", view.departmentAt(arequipaCity), view.toString())
            assertEquals("Loreto", view.departmentAt(iquitos), view.toString())
        }
    }

    @Test
    fun aTouchOnTheZoomedMapIsNotReadAsIfTheMapWereUnzoomed() {
        val onArequipa = MapViewport.fitting(projection.boundsOf(outline("Arequipa")), width, height, 24f, 4f)
        val (x, y) = MapViewport.WHOLE.screenOf(iquitos)

        // Where Iquitos is drawn on the whole country there is something else once the map has closed in.
        assertEquals("Loreto", projection.departmentAtScreen(x, y, MapViewport.WHOLE, 10f)?.name)
        assertFalse(projection.departmentAtScreen(x, y, onArequipa, 10f)?.name == "Loreto")
    }

    @Test
    fun theToleranceOffTheCoastIsAFingerWidthOnScreenWhateverTheMagnification() {
        // A point in the sea, a little west of the coast of Arequipa.
        val offshore = GeoPoint(-73.9, -16.6)
        assertNull(PeruMap.departmentAt(offshore))
        val coast = MapViewport.WHOLE.screenOf(offshore)

        assertNotNull(projection.departmentAtScreen(coast.first, coast.second, MapViewport.WHOLE, 30f))
        // Magnified six times the same place is much farther from the coast in finger-widths.
        val close = MapViewport.WHOLE.zoomedBy(6f, coast.first, coast.second, width, height)
        val (x, y) = close.screenOf(offshore)
        assertNull(projection.departmentAtScreen(x, y, close, 30f))
        assertNull(projection.departmentAtScreen(5f, 595f, MapViewport.WHOLE, 10f), "Open sea selects nothing")
    }

    // endregion

    // region names

    @Test
    fun everyDepartmentHasASpotForItsNameInsideItself() {
        for (outline in PeruMap.outlines) {
            val spot = PeruMap.labelSpots.getValue(outline.department.code)

            assertTrue(spot.anchor in outline, outline.department.name)
            assertTrue(spot.clearance > 0.0, outline.department.name)
            assertTrue(spot.reachWest > 0.0 && spot.reachEast > 0.0, outline.department.name)
            // The room to each side really is inside the department.
            val west = GeoPoint(spot.anchor.longitude - spot.reachWest * 0.9, spot.anchor.latitude)
            val east = GeoPoint(spot.anchor.longitude + spot.reachEast * 0.9, spot.anchor.latitude)
            assertTrue(west in outline && east in outline, outline.department.name)
        }
        val loreto = PeruMap.labelSpots.getValue("LOR").clearance
        val callao = PeruMap.labelSpots.getValue("CAL").clearance
        assertTrue(loreto > callao * 20, "The largest department has far more room than the smallest")
    }

    @Test
    fun aNameIsWrittenWholeThenAsItsCodeThenNotAtAll() {
        fun choose(
            roomWidth: Float,
            roomHeight: Float = 20f,
        ) = chooseMapLabel(roomWidth, roomHeight, fullWidth = 80f, shortWidth = 24f, textHeight = 12f)

        assertEquals(MapLabel.FULL, choose(80f))
        assertEquals(MapLabel.SHORT, choose(79f))
        assertEquals(MapLabel.SHORT, choose(24f))
        assertEquals(MapLabel.NONE, choose(23f))
        // Not enough height: nothing is written however wide the department is.
        assertEquals(MapLabel.NONE, choose(500f, roomHeight = 11f))
        assertEquals(MapLabel.FULL, choose(500f, roomHeight = 12f))
        assertEquals(MapLabel.NONE, chooseMapLabel(500f, 14f, 80f, 24f, textHeight = 12f, minimumHeight = 16f))
    }

    @Test
    fun moreNamesFitAsTheMapIsMagnified() {
        fun written(scale: Float): Int =
            PeruMap.outlines.count { outline ->
                val spot = PeruMap.labelSpots.getValue(outline.department.code)
                val roomWidth =
                    2 * minOf(spot.reachWest, spot.reachEast).toFloat() * projection.unitsPerDegreeOfLongitude * scale
                val roomHeight = 2 * spot.clearance.toFloat() * projection.unitsPerDegree * scale
                // Six units per letter is close to the small type the map uses.
                val full = outline.department.name.length * 6f
                chooseMapLabel(roomWidth, roomHeight, full, shortWidth = 18f, textHeight = 12f) == MapLabel.FULL
            }

        assertTrue(written(1f) < written(3f))
        assertTrue(written(3f) <= written(6f))
        assertTrue(written(1f) >= 1, "Even the whole country names its largest departments")
    }

    @Test
    fun aDegreeOfLongitudeIsNarrowerThanOneOfLatitudeAtThisLatitude() {
        assertTrue(projection.unitsPerDegreeOfLongitude < projection.unitsPerDegree)
        assertTrue(projection.unitsPerDegreeOfLongitude > projection.unitsPerDegree * 0.9f)
    }

    // endregion
}
