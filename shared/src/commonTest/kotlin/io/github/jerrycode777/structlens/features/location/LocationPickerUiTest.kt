package io.github.jerrycode777.structlens.features.location

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.location.GeoPoint
import io.github.jerrycode777.structlens.core.location.PeruDivisions
import io.github.jerrycode777.structlens.core.location.PeruMap
import io.github.jerrycode777.structlens.core.location.PeruMapProjection
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The picker on its own, driven the way an owner would: typing in the search boxes and tapping. */
@OptIn(ExperimentalTestApi::class)
class LocationPickerUiTest {
    private var location by mutableStateOf(BuildingLocation())
    private var changes = 0

    private val peru = BuildingLocation(countryCode = "PE", countryName = "Peru")
    private val arequipaCity = GeoPoint(-71.54, -16.40)
    private val iquitos = GeoPoint(-73.25, -3.75)

    private fun ComposeUiTest.showPicker(
        width: Int = 360,
        language: AppLanguage = AppLanguage.ENGLISH,
        darkTheme: Boolean = false,
        enabled: Boolean = true,
    ) {
        setContentIn(language) {
            StructLensTheme(darkTheme = darkTheme) {
                // The test plays the caller that keeps the location, through the profile as the form would.
                Box(Modifier.width(width.dp).verticalScroll(rememberScrollState())) {
                    LocationPicker(
                        location = location,
                        onLocationChange = {
                            changes++
                            location = BuildingProfile().withPlace(it).declaredPlace
                        },
                        enabled = enabled,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.tap(label: String) {
        onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
        waitForIdle()
    }

    /** Taps a row of one of the lists, which scroll on their own inside the form. */
    private fun ComposeUiTest.tapInList(
        listTag: String,
        label: String,
    ) {
        onNode(hasTestTag(listTag)).performScrollTo()
        onNode(hasText(label) and hasClickAction() and hasAnyAncestor(hasTestTag(listTag))).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.search(
        tag: String,
        text: String,
    ) {
        onNode(hasTestTag(tag)).performScrollTo().performTextInput(text)
        waitForIdle()
    }

    /** Where [place] is drawn on the map right now: the map closes in on the selected department. */
    private fun ComposeUiTest.onMap(place: GeoPoint): Offset {
        val size = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode().size
        val width = size.width.toFloat()
        val height = size.height.toFloat()
        val padding = with(density) { MAP_PADDING.toPx() }
        val margin = with(density) { SELECTION_MARGIN.toPx() }
        val projection = PeruMapProjection(width, height, padding)
        val viewport = selectionViewport(PeruDivisions.byName(location.division), width, height, padding, margin)
        return Offset(viewport.screenX(projection.x(place)), viewport.screenY(projection.y(place)))
    }

    /** Taps the map where [place] is drawn, and waits for the map to settle on the new selection. */
    private fun ComposeUiTest.tapMapAt(place: GeoPoint) {
        val position = onMap(place)
        onNode(hasTestTag(LOCATION_MAP_TAG)).performScrollTo().performTouchInput { click(position) }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        waitForIdle()
    }

    @Test
    fun thePickerSaysThatNoAddressIsNeeded() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPicker()

            onNode(hasText("No address needed", substring = true)).assertExists()
        }

    @Test
    fun aCountryIsFoundBySearchingAndPeruShowsItsMap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPicker()
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertDoesNotExist()

            search(LOCATION_COUNTRY_SEARCH_TAG, "per")
            tapInList(LOCATION_COUNTRY_LIST_TAG, "Peru")

            assertEquals(peru, location)
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertExists()
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Peru")
        }

    @Test
    fun tappingADepartmentOnTheMapSelectsItAndOffersItsProvinces() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker()

            tapMapAt(arequipaCity)

            assertEquals("Arequipa", location.division)
            assertNull(location.subdivision)
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Arequipa")
            onNode(hasContentDescription("Selected: Arequipa", substring = true)).assertExists()

            tap("Caylloma")

            assertEquals("Caylloma", location.subdivision)
            onNode(hasText("Caylloma") and hasClickAction()).assertIsSelected()
        }

    @Test
    fun tappingAnotherDepartmentForgetsTheProvinceOfThePreviousOne() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru.copy(division = "Arequipa", subdivision = "Caylloma")
            showPicker()
            // A place that is already chosen is one line; the map opens on request.
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertDoesNotExist()
            tap("Change")
            mainClock.advanceTimeBy(SETTLE_MILLIS)

            // The map has closed in on Arequipa, so Loreto is reached by zooming back out first.
            onNode(hasTestTag(LOCATION_MAP_TAG)).performScrollTo().performTouchInput { doubleClick(center) }
            mainClock.advanceTimeBy(SETTLE_MILLIS)
            waitForIdle()
            val size = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode().size
            val projection =
                PeruMapProjection(size.width.toFloat(), size.height.toFloat(), with(density) { MAP_PADDING.toPx() })
            onNode(hasTestTag(LOCATION_MAP_TAG)).performTouchInput {
                click(Offset(projection.x(iquitos), projection.y(iquitos)))
            }
            mainClock.advanceTimeBy(SETTLE_MILLIS)
            waitForIdle()

            assertEquals("Loreto", location.division)
            assertNull(location.subdivision)
            onNode(hasText("Maynas") and hasClickAction()).assertExists()
            onNode(hasText("Caylloma") and hasClickAction()).assertDoesNotExist()
        }

    @Test
    fun theListChoosesADepartmentWithoutTheMapIncludingOneTooSmallToTap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker()

            search(LOCATION_DEPARTMENT_SEARCH_TAG, "call")
            tapInList(LOCATION_DEPARTMENT_LIST_TAG, "Callao")

            assertEquals("Callao", location.division)
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Callao")
        }

    @Test
    fun theKindOfLandAndTownOrCountrysideAreChosenWithoutAnyPlace() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            showPicker()

            tap("Rainforest")
            tap("Countryside")

            assertEquals(GeographicSetting.RAINFOREST, location.setting)
            assertEquals(SettlementKind.RURAL, location.settlement)
            assertNull(location.countryName)
        }

    @Test
    fun anotherCountryAsksForATypedRegionAndShowsNoMap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru.copy(division = "Arequipa", setting = GeographicSetting.COAST)
            showPicker()

            tap("Change")
            tap("Change country")
            search(LOCATION_COUNTRY_SEARCH_TAG, "chil")
            tapInList(LOCATION_COUNTRY_LIST_TAG, "Chile")

            assertEquals("CL", location.countryCode)
            assertNull(location.division, "The department of the previous country must not be kept")
            assertEquals(GeographicSetting.COAST, location.setting)
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertDoesNotExist()

            search(LOCATION_REGION_TAG, "Atacama 3")

            assertEquals("Atacama", location.division)
        }

    @Test
    fun aDisabledPickerChangesNothing() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker(enabled = false)

            tapMapAt(arequipaCity)
            tap("Coast")
            tapInList(LOCATION_DEPARTMENT_LIST_TAG, "Amazonas")

            assertEquals(peru, location)
            assertEquals(0, changes)
        }

    @Test
    fun theSamePickerWorksInSpanishOnATabletInTheDarkTheme() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = BuildingLocation(countryCode = "PE", countryName = "Perú")
            showPicker(width = 900, language = AppLanguage.SPANISH, darkTheme = true)

            onNode(hasText("No hace falta la dirección", substring = true)).assertExists()
            tapMapAt(arequipaCity)
            tap("Sierra")

            assertEquals("Arequipa", location.division)
            assertEquals(GeographicSetting.HIGHLANDS, location.setting)
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Arequipa — sierra")
            // Beside the map on a wide screen, the list still fits next to it.
            val map = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode()
            val list = onNode(hasTestTag(LOCATION_DEPARTMENT_SEARCH_TAG)).fetchSemanticsNode()
            assertTrue(
                list.positionInRoot.x > map.positionInRoot.x + map.size.width / 2,
                "The list is not beside the map",
            )
        }

    @Test
    fun onAPhoneTheMapFitsTheWidthAndTheListComesBelowIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker(width = 360)

            val map = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode()
            val list = onNode(hasTestTag(LOCATION_DEPARTMENT_SEARCH_TAG)).fetchSemanticsNode()
            val widthLimit = with(density) { 360.dp.toPx() }

            assertTrue(map.size.width <= widthLimit, "The map is wider than the phone")
            assertTrue(list.positionInRoot.y >= map.positionInRoot.y + map.size.height, "The list is not below the map")
        }

    @Test
    fun theChosenPlaceIsOneLineWithAButtonThatOpensAndClosesTheMap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location =
                peru.copy(
                    division = "Arequipa",
                    subdivision = "Caylloma",
                    setting = GeographicSetting.HIGHLANDS,
                    settlement = SettlementKind.URBAN,
                )
            showPicker()

            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Arequipa · Caylloma — highlands, town or city")
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertDoesNotExist()
            // What the owner describes about the land stays in reach without opening anything.
            tap("Coast")
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Arequipa · Caylloma — coast, town or city")

            tap("Change")
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertExists()
            onNode(hasText("Caylloma") and hasClickAction()).assertIsSelected()

            tap("Done")
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertDoesNotExist()
            assertEquals("Caylloma", location.subdivision)
        }

    @Test
    fun aDepartmentIsStillFoundUnderTheFingerAfterTheMapClosedInOnIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker()
            tapMapAt(arequipaCity)
            assertEquals("Arequipa", location.division)

            // The map now shows Arequipa large; its neighbour Puno is where the zoomed view draws it.
            tapMapAt(GeoPoint(-70.13, -15.50))

            assertEquals("Puno", location.division)
        }

    @Test
    fun callaoIsChosenWithItsMarkerOnTheMap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker()
            val anchor = PeruMap.labelSpots.getValue("CAL").anchor
            val place = onMap(anchor)
            val marker = with(density) { Offset(place.x - 26.dp.toPx(), place.y + 8.dp.toPx()) }

            onNode(hasTestTag(LOCATION_MAP_TAG)).performScrollTo().performTouchInput { click(marker) }
            mainClock.advanceTimeBy(SETTLE_MILLIS)
            waitForIdle()

            assertEquals("Callao", location.division)
        }

    @Test
    fun theZoomButtonsWorkWithoutGesturesAndAreNamedForAScreenReader() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker()
            val before = onMap(iquitos)

            onNode(hasContentDescription("Zoom in on the map")).performScrollTo().performClick()
            mainClock.advanceTimeBy(SETTLE_MILLIS)
            waitForIdle()
            // Magnified about the middle of the map: a tap where Iquitos was drawn no longer finds Loreto there
            // unless the view is taken into account, so the selection is made through the zoomed position.
            onNode(hasContentDescription("Zoom out of the map")).performClick()
            mainClock.advanceTimeBy(SETTLE_MILLIS)
            waitForIdle()
            onNode(hasTestTag(LOCATION_MAP_TAG)).performTouchInput { click(before) }
            mainClock.advanceTimeBy(SETTLE_MILLIS)
            waitForIdle()

            assertEquals("Loreto", location.division, "Zooming in and back out returns to the whole country")
            onNode(
                hasContentDescription("The list of departments offers the same choices", substring = true),
            ).assertExists()
        }

    @Test
    fun theMapIsABandOnAPhoneAndTheListStartsOnTheFirstScreen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            showPicker(width = 360)

            val map = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode()
            val search = onNode(hasTestTag(LOCATION_DEPARTMENT_SEARCH_TAG)).fetchSemanticsNode()
            val dp = density.density

            assertTrue(map.size.height / dp <= 280f, "The map is ${map.size.height / dp} dp tall")
            assertTrue(search.positionInRoot.y / dp < 640f, "The department search starts below the first screen")
        }

    @Test
    fun fromTabletPortraitWidthTheListStandsBesideTheMap() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            location = peru
            // A form column on a tablet held upright leaves about this much for the picker.
            showPicker(width = 560)

            val map = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode()
            val search = onNode(hasTestTag(LOCATION_DEPARTMENT_SEARCH_TAG)).fetchSemanticsNode()

            assertTrue(
                search.positionInRoot.x >= map.positionInRoot.x + map.size.width,
                "The list is not beside the map",
            )
        }

    private companion object {
        /** Longer than the map's glide to a new selection and than a double-tap wait. */
        const val SETTLE_MILLIS = 1_000L
    }
}
