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
import io.github.jerrycode777.structlens.core.location.PeruMapProjection
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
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

    /** Taps the map where [place] is drawn. */
    private fun ComposeUiTest.tapMapAt(place: GeoPoint) {
        val map = onNode(hasTestTag(LOCATION_MAP_TAG)).performScrollTo()
        val size = map.fetchSemanticsNode().size
        val padding = with(density) { MAP_PADDING.toPx() }
        val projection = PeruMapProjection(size.width.toFloat(), size.height.toFloat(), padding)
        map.performTouchInput { click(Offset(projection.x(place), projection.y(place))) }
        waitForIdle()
    }

    @Test
    fun thePickerSaysThatNoAddressIsNeeded() =
        runComposeUiTest {
            showPicker()

            onNode(hasText("No address needed", substring = true)).assertExists()
        }

    @Test
    fun aCountryIsFoundBySearchingAndPeruShowsItsMap() =
        runComposeUiTest {
            showPicker()
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertDoesNotExist()

            search(LOCATION_COUNTRY_SEARCH_TAG, "per")
            tapInList(LOCATION_COUNTRY_LIST_TAG, "Peru")

            assertEquals(peru, location)
            onNode(hasTestTag(LOCATION_MAP_TAG)).assertExists()
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Department: not chosen yet")
        }

    @Test
    fun tappingADepartmentOnTheMapSelectsItAndOffersItsProvinces() =
        runComposeUiTest {
            location = peru
            showPicker()

            tapMapAt(arequipaCity)

            assertEquals("Arequipa", location.division)
            assertNull(location.subdivision)
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Department: Arequipa")
            onNode(hasContentDescription("Selected: Arequipa", substring = true)).assertExists()

            tap("Caylloma")

            assertEquals("Caylloma", location.subdivision)
            onNode(hasText("Caylloma") and hasClickAction()).assertIsSelected()
        }

    @Test
    fun tappingAnotherDepartmentForgetsTheProvinceOfThePreviousOne() =
        runComposeUiTest {
            location = peru.copy(division = "Arequipa", subdivision = "Caylloma")
            showPicker()

            tapMapAt(iquitos)

            assertEquals("Loreto", location.division)
            assertNull(location.subdivision)
            onNode(hasText("Maynas") and hasClickAction()).assertExists()
            onNode(hasText("Caylloma") and hasClickAction()).assertDoesNotExist()
        }

    @Test
    fun theListChoosesADepartmentWithoutTheMapIncludingOneTooSmallToTap() =
        runComposeUiTest {
            location = peru
            showPicker()

            search(LOCATION_DEPARTMENT_SEARCH_TAG, "call")
            tapInList(LOCATION_DEPARTMENT_LIST_TAG, "Callao")

            assertEquals("Callao", location.division)
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Department: Callao")
        }

    @Test
    fun theKindOfLandAndTownOrCountrysideAreChosenWithoutAnyPlace() =
        runComposeUiTest {
            showPicker()

            tap("Rainforest")
            tap("Countryside")

            assertEquals(GeographicSetting.RAINFOREST, location.setting)
            assertEquals(SettlementKind.RURAL, location.settlement)
            assertNull(location.countryName)
        }

    @Test
    fun anotherCountryAsksForATypedRegionAndShowsNoMap() =
        runComposeUiTest {
            location = peru.copy(division = "Arequipa", setting = GeographicSetting.COAST)
            showPicker()

            tap("Change")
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
        runComposeUiTest {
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
        runComposeUiTest {
            location = BuildingLocation(countryCode = "PE", countryName = "Perú")
            showPicker(width = 900, language = AppLanguage.SPANISH, darkTheme = true)

            onNode(hasText("No hace falta la dirección", substring = true)).assertExists()
            tapMapAt(arequipaCity)
            tap("Sierra")

            assertEquals("Arequipa", location.division)
            assertEquals(GeographicSetting.HIGHLANDS, location.setting)
            onNode(hasTestTag(LOCATION_SELECTED_TAG)).assertTextEquals("Departamento: Arequipa")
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
        runComposeUiTest {
            location = peru
            showPicker(width = 360)

            val map = onNode(hasTestTag(LOCATION_MAP_TAG)).fetchSemanticsNode()
            val list = onNode(hasTestTag(LOCATION_DEPARTMENT_SEARCH_TAG)).fetchSemanticsNode()
            val widthLimit = with(density) { 360.dp.toPx() }

            assertTrue(map.size.width <= widthLimit, "The map is wider than the phone")
            assertTrue(list.positionInRoot.y >= map.positionInRoot.y + map.size.height, "The list is not below the map")
        }
}
