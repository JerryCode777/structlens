package io.github.jerrycode777.structlens.core.domain

import io.github.jerrycode777.structlens.core.storage.AssessmentCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuildingLocationTest {
    private val arequipa =
        BuildingLocation(
            countryCode = "PE",
            countryName = "Peru",
            division = "Arequipa",
            subdivision = "Caylloma",
            setting = GeographicSetting.HIGHLANDS,
            settlement = SettlementKind.RURAL,
        )

    @Test
    fun aLocationHasNoFieldForAnAddressOrCoordinates() {
        val json = AssessmentCodec.encode(BuildingAssessment("a1", "Test", BuildingProfile().withPlace(arequipa)))

        for (word in listOf("address", "street", "latitude", "longitude", "coordinates", "gps")) {
            assertFalse(word in json.lowercase(), word)
        }
    }

    @Test
    fun aProfileWithALocationAndSiteAnswersSurvivesARoundTrip() {
        val profile =
            BuildingProfile(siteContext = SiteContext(earthenWallBaseGetsWet = Answer.YES, rustNearTheSea = Answer.NO))
                .withPlace(arequipa)
        val assessment = BuildingAssessment("a1", "Test", profile)

        assertEquals(assessment, AssessmentCodec.decodeOrNull(AssessmentCodec.encode(assessment)))
    }

    @Test
    fun aFileWrittenBeforeTheLocationExistedStillLoads() {
        val old =
            """
            {"formatVersion": 1, "assessment": {"id": "a1", "title": "Old",
              "profile": {"country": "Perú", "region": "Cusco", "storeys": 2}}}
            """.trimIndent()

        val profile = assertNotNull(AssessmentCodec.decodeOrNull(old)).profile

        assertNull(profile.place)
        assertEquals(SiteContext(), profile.siteContext)
        assertEquals("Cusco, Perú", profile.location)
        // The typed country is recognised by name, so the rules of that country still apply.
        assertEquals("PE", profile.declaredPlace.countryCode)
        assertEquals("Cusco", profile.declaredPlace.division)
        assertEquals(GeographicSetting.UNKNOWN, profile.declaredPlace.setting)
    }

    @Test
    fun choosingAPlaceAlsoWritesTheTypedCountryAndRegion() {
        val profile = BuildingProfile().withPlace(arequipa)

        assertEquals("Peru", profile.country)
        assertEquals("Arequipa", profile.region)
        assertEquals("Arequipa, Peru", profile.location)
        assertEquals(arequipa, profile.declaredPlace)
    }

    @Test
    fun aCountryTypedAfterwardsWinsOverTheChosenPlaceButTheKindOfLandIsKept() {
        val profile = BuildingProfile().withPlace(arequipa).copy(country = "Chile", region = "Atacama")

        val declared = profile.declaredPlace

        assertEquals("CL", declared.countryCode)
        assertEquals("Atacama", declared.division)
        assertNull(declared.subdivision)
        assertFalse(declared.isInPeru)
        assertEquals(GeographicSetting.HIGHLANDS, declared.setting)
        assertEquals(SettlementKind.RURAL, declared.settlement)
    }

    @Test
    fun anUnknownLocationIsNeverTreatedAsPeru() {
        assertFalse(BuildingProfile().declaredPlace.isInPeru)
        assertFalse(BuildingProfile(country = "Somewhere").declaredPlace.isInPeru)
        assertTrue(BuildingProfile(country = " peru ").declaredPlace.isInPeru)
    }

    @Test
    fun anEmptyLocationIsStoredAsNoLocation() {
        val profile = BuildingProfile(country = "Peru", region = "Lima").withPlace(BuildingLocation())

        assertNull(profile.place)
        assertNull(profile.country)
        assertNull(profile.region)
    }

    @Test
    fun onlyTextThatReadsAsAPlaceNameIsKept() {
        val normalized =
            BuildingLocation(
                countryCode = "ZZ",
                countryName = " Testland ",
                division = "The house is safe",
                subdivision = "Somewhere",
            ).normalized()

        assertNull(normalized.countryCode)
        assertEquals("Testland", normalized.countryName)
        assertNull(normalized.division)
        // A province means nothing without its department.
        assertNull(normalized.subdivision)
    }

    @Test
    fun theCountryIsNamedInTheLanguageAskedForWhenItWasChosenFromTheList() {
        assertEquals("Perú", arequipa.countryNameIn(Language.SPANISH))
        assertEquals("Caylloma, Arequipa, Perú", arequipa.placeIn(Language.SPANISH))
        assertEquals("Testland", BuildingLocation(countryName = "Testland").countryNameIn(Language.SPANISH))
        assertNull(BuildingLocation().placeIn(Language.ENGLISH))
    }

    @Test
    fun everyCountryHasAUniqueCodeAndNamesThatReadAsPlaceNames() {
        assertEquals(
            Countries.all.size,
            Countries.all
                .map { it.code }
                .toSet()
                .size,
        )
        assertEquals(
            Countries.all.size,
            Countries.all
                .map { it.english }
                .toSet()
                .size,
        )
        assertEquals(
            Countries.all.size,
            Countries.all
                .map { it.spanish }
                .toSet()
                .size,
        )
        for (country in Countries.all) {
            assertEquals(2, country.code.length, country.code)
            assertTrue(BuildingProfile.isPlaceName(country.english), country.english)
            assertTrue(BuildingProfile.isPlaceName(country.spanish), country.spanish)
        }
    }

    @Test
    fun countriesAreFoundByCodeByNameAndBySearch() {
        assertEquals("Peru", Countries.byCode("pe")?.english)
        assertEquals("PE", Countries.byName("PERÚ")?.code)
        assertNull(Countries.byName("Atlantis"))
        assertEquals(listOf("Perú"), Countries.matching("peru", Language.SPANISH).map { it.spanish })
        assertEquals(Countries.all.size, Countries.matching("", Language.ENGLISH).size)
    }
}
