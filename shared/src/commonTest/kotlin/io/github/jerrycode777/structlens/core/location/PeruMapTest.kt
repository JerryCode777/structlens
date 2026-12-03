package io.github.jerrycode777.structlens.core.location

import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PeruMapTest {
    /** Well-known cities, each well inside its department, as longitude and latitude. */
    private val cities =
        mapOf(
            "Arequipa" to GeoPoint(-71.54, -16.40),
            "Lima" to GeoPoint(-76.60, -12.00),
            "Cusco" to GeoPoint(-71.97, -13.53),
            "Loreto" to GeoPoint(-73.25, -3.75),
            "Puno" to GeoPoint(-70.13, -15.50),
            "Piura" to GeoPoint(-80.63, -5.19),
            "La Libertad" to GeoPoint(-78.50, -7.90),
            "Junín" to GeoPoint(-75.21, -12.07),
            "Ucayali" to GeoPoint(-74.55, -8.38),
            "Madre de Dios" to GeoPoint(-69.19, -12.59),
            "Tacna" to GeoPoint(-70.25, -18.01),
            "Cajamarca" to GeoPoint(-78.52, -7.16),
            "Ayacucho" to GeoPoint(-74.22, -13.16),
            "San Martín" to GeoPoint(-76.37, -6.49),
            "Áncash" to GeoPoint(-77.53, -9.53),
            "Ica" to GeoPoint(-75.73, -14.07),
        )

    @Test
    fun thereAreTwentyFiveDivisionsAndOneHundredAndNinetySixProvinces() {
        assertEquals(25, PeruDivisions.departments.size)
        assertEquals(PeruDivisions.PROVINCE_COUNT, PeruDivisions.departments.sumOf { it.provinces.size })
        assertEquals(
            25,
            PeruDivisions.departments
                .map { it.code }
                .toSet()
                .size,
        )
    }

    @Test
    fun eachDepartmentHasItsNumberOfProvinces() {
        val expected =
            mapOf(
                "Amazonas" to 7,
                "Áncash" to 20,
                "Apurímac" to 7,
                "Arequipa" to 8,
                "Ayacucho" to 11,
                "Cajamarca" to 13,
                "Callao" to 1,
                "Cusco" to 13,
                "Huancavelica" to 7,
                "Huánuco" to 11,
                "Ica" to 5,
                "Junín" to 9,
                "La Libertad" to 12,
                "Lambayeque" to 3,
                "Lima" to 10,
                "Loreto" to 8,
                "Madre de Dios" to 3,
                "Moquegua" to 3,
                "Pasco" to 3,
                "Piura" to 8,
                "Puno" to 13,
                "San Martín" to 10,
                "Tacna" to 4,
                "Tumbes" to 3,
                "Ucayali" to 4,
            )

        assertEquals(expected, PeruDivisions.departments.associate { it.name to it.provinces.size })
    }

    @Test
    fun namesAreUniqueWithinADepartmentAndReadAsPlaceNames() {
        for (department in PeruDivisions.departments) {
            assertTrue(BuildingProfile.isPlaceName(department.name), department.name)
            assertEquals(department.provinces.size, department.provinces.toSet().size, department.name)
            for (province in department.provinces) assertTrue(BuildingProfile.isPlaceName(province), province)
        }
    }

    @Test
    fun departmentsAreFoundWhateverTheAccentsAndCase() {
        assertEquals("Áncash", PeruDivisions.byName("ancash")?.name)
        assertEquals("San Martín", PeruDivisions.byName(" SAN MARTIN ")?.name)
        assertNull(PeruDivisions.byName("Atlantis"))
        assertNull(PeruDivisions.byName(null))
        assertEquals(listOf("Huancavelica", "Huánuco"), PeruDivisions.matching("hua").map { it.name })
        assertEquals(25, PeruDivisions.matching("").size)
    }

    @Test
    fun everyDepartmentHasAnOutline() {
        assertEquals(PeruDivisions.departments, PeruMap.outlines.map { it.department })
        for (outline in PeruMap.outlines) assertTrue(outline.ring.size >= 3, outline.department.name)
    }

    @Test
    fun aPointInsideADepartmentSelectsThatDepartment() {
        for ((department, city) in cities) {
            assertEquals(department, PeruMap.departmentAt(city)?.name, "at $city")
        }
    }

    @Test
    fun aPointOutsideTheCountrySelectsNothing() {
        assertNull(PeruMap.departmentAt(GeoPoint(-85.0, -12.0)), "the Pacific")
        assertNull(PeruMap.departmentAt(GeoPoint(-65.0, -17.0)), "Bolivia")
        assertNull(PeruMap.departmentAt(GeoPoint(-75.0, 3.0)), "north of the country")
    }

    @Test
    fun aTapJustOffTheCoastSelectsTheNearestDepartmentAndAFarOneNothing() {
        val offTheCoastOfIca = GeoPoint(-76.6, -14.2)

        assertNull(PeruMap.departmentAt(offTheCoastOfIca))
        assertEquals("Ica", PeruMap.departmentNear(offTheCoastOfIca, toleranceDegrees = 0.5)?.name)
        assertNull(PeruMap.departmentNear(GeoPoint(-85.0, -12.0), toleranceDegrees = 0.5))
    }

    @Test
    fun noPointBelongsToTwoDepartments() {
        for (city in cities.values) assertEquals(1, PeruMap.outlines.count { city in it }, "at $city")
    }

    @Test
    fun theOutlinesStayInsideTheCountrysBox() {
        assertTrue(PeruMap.west > -82 && PeruMap.east < -68, "${PeruMap.west}..${PeruMap.east}")
        assertTrue(PeruMap.south > -19 && PeruMap.north < 0.5, "${PeruMap.south}..${PeruMap.north}")
    }

    @Test
    fun theProjectionPutsAPlaceBackWhereItCameFrom() {
        val projection = PeruMapProjection(width = 320f, height = 480f, padding = 12f)

        for (city in cities.values) {
            val back = projection.pointAt(projection.x(city), projection.y(city))
            assertTrue(abs(back.longitude - city.longitude) < 1e-3, "$city came back as $back")
            assertTrue(abs(back.latitude - city.latitude) < 1e-3, "$city came back as $back")
        }
    }

    @Test
    fun theProjectionKeepsTheWholeCountryInsideTheDrawingAndNorthUp() {
        val projection = PeruMapProjection(width = 320f, height = 480f, padding = 12f)

        for (outline in PeruMap.outlines) {
            for (point in outline.ring) {
                assertTrue(projection.x(point) in 11.9f..308.1f, "x of $point")
                assertTrue(projection.y(point) in 11.9f..468.1f, "y of $point")
            }
        }
        assertTrue(projection.y(cities.getValue("Loreto")) < projection.y(cities.getValue("Tacna")))
        assertTrue(projection.x(cities.getValue("Piura")) < projection.x(cities.getValue("Puno")))
    }
}
