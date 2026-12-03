package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.EngineeringReference
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.location.PeruDivisions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PeruSeismicZoneTableTest {
    private val caylloma =
        BuildingLocation(
            countryCode = "PE",
            countryName = "Peru",
            division = "Arequipa",
            subdivision = "Caylloma",
            setting = GeographicSetting.HIGHLANDS,
            settlement = SettlementKind.RURAL,
        )

    /** A standard that does not exist, so that a test never reads like a real zone. */
    private val testStandard = EngineeringReference(title = "Test standard", publisher = "Test publisher")

    private val filledTable =
        ProvinceSeismicZoneTable(testStandard, mapOf("Arequipa" to mapOf("Caylloma" to "TEST-ZONE", "Islay" to null)))

    private object FilledPeru : RegionalAssessmentStrategy {
        override val id = "peru-with-a-test-table"
        override val additionalRules = emptyList<AssessmentRule>()
        override val seismicZones =
            ProvinceSeismicZoneTable(
                EngineeringReference(title = "Test standard", publisher = "Test publisher"),
                mapOf("Arequipa" to mapOf("Caylloma" to "TEST-ZONE")),
            )

        override fun appliesTo(profile: BuildingProfile) = profile.declaredPlace.isInPeru
    }

    /** Peru with the table exactly as the template leaves it: every province present, no source, no value. */
    private object UnfilledPeru : RegionalAssessmentStrategy {
        override val id = "peru-with-the-empty-template"
        override val additionalRules = emptyList<AssessmentRule>()
        override val seismicZones =
            ProvinceSeismicZoneTable(
                null,
                PeruDivisions.departments.associate {
                    it.name to
                        it.provinces.associateWith { null }
                },
            )

        override fun appliesTo(profile: BuildingProfile) = profile.declaredPlace.isInPeru
    }

    private fun profileAt(location: BuildingLocation) = BuildingProfile().withPlace(location)

    private fun reportFor(
        profile: BuildingProfile,
        language: Language = Language.ENGLISH,
        strategies: List<RegionalAssessmentStrategy> = RegionalStrategies.all,
    ): AssessmentReport {
        val assessment = BuildingAssessment(id = "a1", title = "Test", profile = profile)
        val result = StructuralRuleEngine(regionalStrategies = strategies).evaluate(assessment, language)
        return buildAssessmentReport(assessment, result, language, strategies)
    }

    @Test
    fun theTemplateListsExactlyTheProvincesOfPeru() {
        assertEquals(
            PeruDivisions.departments.associate { it.name to it.provinces.toSet() },
            PERU_SEISMIC_ZONE_BY_PROVINCE.mapValues { it.value.keys },
        )
        assertEquals(PeruDivisions.PROVINCE_COUNT, PERU_SEISMIC_ZONE_BY_PROVINCE.values.sumOf { it.size })
    }

    @Test
    fun aValueInTheTableNeverStandsWithoutItsSource() {
        val filled = PERU_SEISMIC_ZONE_BY_PROVINCE.values.sumOf { provinces -> provinces.values.count { it != null } }

        // Either the table is still the empty template, or the standard it was read from is named.
        assertTrue(filled == 0 || PERU_SEISMIC_ZONE_SOURCE != null, "$filled zones are filled in without a source")
    }

    @Test
    fun theUnfilledTableKnowsNoZoneForAnyProvince() {
        for (department in PeruDivisions.departments) {
            for (province in department.provinces) {
                val location = caylloma.copy(division = department.name, subdivision = province)
                assertNull(ProvinceSeismicZoneTable(null, PERU_SEISMIC_ZONE_BY_PROVINCE).zoneOf(location), province)
            }
        }
    }

    @Test
    fun peruAppliesOnlyWhenTheDeclaredCountryIsPeru() {
        assertTrue(PeruRegionalStrategy.appliesTo(profileAt(caylloma)))
        assertTrue(PeruRegionalStrategy.appliesTo(BuildingProfile(country = "Perú", region = "Cusco")))
        assertFalse(PeruRegionalStrategy.appliesTo(BuildingProfile()))
        assertFalse(PeruRegionalStrategy.appliesTo(BuildingProfile(country = "Chile")))
        assertTrue(PeruRegionalStrategy.additionalRules.isEmpty())
    }

    @Test
    fun anUnfilledTableProducesNoZoneStatementAndAsksTheProfessionalToConfirm() {
        val strategies = listOf(GenericRegionalStrategy, UnfilledPeru)
        for (language in Language.entries) {
            val block = assertNotNull(reportFor(profileAt(caylloma), language, strategies).locationContext)

            assertNull(block.seismicZone)
            assertNull(block.seismicZoneSource)
            assertFalse(block.seismicZoneNote.any { it.isDigit() }, block.seismicZoneNote)
            assertTrue(
                language.confirmWord() in block.seismicZoneNote,
                "The note must ask the professional to confirm the zone: ${block.seismicZoneNote}",
            )
        }
    }

    @Test
    fun noFindingStatesAZoneOrChangesBecauseTheCountryIsPeru() {
        val inPeru = StructuralRuleEngine().evaluate(BuildingAssessment("a1", "Test", profileAt(caylloma)))
        val nowhere = StructuralRuleEngine().evaluate(BuildingAssessment("a1", "Test", BuildingProfile()))

        assertEquals(nowhere.findings.map(AssessmentFinding::id), inPeru.findings.map(AssessmentFinding::id))
        assertEquals(nowhere.overallPriority, inPeru.overallPriority)
    }

    @Test
    fun aFilledTableGivesTheZoneOfTheDeclaredProvinceWithItsSource() {
        assertEquals("TEST-ZONE", filledTable.zoneOf(caylloma)?.label)
        assertEquals(testStandard, filledTable.zoneOf(caylloma)?.source)
        assertEquals(
            "TEST-ZONE",
            filledTable.zoneOf(caylloma.copy(division = "AREQUIPA", subdivision = "caylloma"))?.label,
        )
    }

    @Test
    fun aZoneIsNeverGuessedForAProvinceTheTableDoesNotHave() {
        assertNull(filledTable.zoneOf(caylloma.copy(subdivision = "Islay")), "a null entry")
        assertNull(filledTable.zoneOf(caylloma.copy(subdivision = "Camaná")), "a missing province")
        assertNull(filledTable.zoneOf(caylloma.copy(subdivision = null)), "a department without a province")
        assertNull(filledTable.zoneOf(caylloma.copy(division = "Cusco", subdivision = "Cusco")), "another department")
        assertNull(filledTable.zoneOf(BuildingLocation()), "no location")
        val blank = ProvinceSeismicZoneTable(testStandard, mapOf("Arequipa" to mapOf("Caylloma" to "  ")))
        assertNull(blank.zoneOf(caylloma), "a blank label")
        val unsourced = ProvinceSeismicZoneTable(null, mapOf("Arequipa" to mapOf("Caylloma" to "TEST-ZONE")))
        assertNull(unsourced.zoneOf(caylloma), "a table without a source")
    }

    @Test
    fun aKnownZoneIsReportedWithItsSourceAndStillLeftForTheProfessionalToConfirm() {
        val strategies = listOf(GenericRegionalStrategy, FilledPeru)
        for (language in Language.entries) {
            val block = assertNotNull(reportFor(profileAt(caylloma), language, strategies).locationContext)

            assertEquals("TEST-ZONE", block.seismicZone)
            assertEquals(testStandard, block.seismicZoneSource)
            assertTrue("TEST-ZONE" in block.seismicZoneNote && "Test standard" in block.seismicZoneNote)
            assertTrue(language.confirmWord() in block.seismicZoneNote, block.seismicZoneNote)
        }
        // The same table says nothing about a building declared in another country.
        val elsewhere = profileAt(caylloma.copy(countryCode = "CL", countryName = "Chile"))
        assertNull(reportFor(elsewhere, strategies = strategies).locationContext?.seismicZone)
    }

    @Test
    fun theLocationBlockRepeatsWhatTheOwnerDeclaredAndLabelsItAsTheOwnersWord() {
        val profile =
            BuildingProfile(
                primaryMaterial = ConstructionMaterial.ADOBE,
                siteContext = SiteContext(earthenWallBaseGetsWet = Answer.YES),
            ).withPlace(caylloma)

        val block = assertNotNull(reportFor(profile).locationContext)

        assertEquals("Caylloma, Arequipa, Peru", block.place)
        assertEquals(setOf(InformationSource.OWNER_DECLARED), block.sources)
        assertEquals(
            listOf(
                DeclaredFact("Country", "Peru"),
                DeclaredFact("Department", "Arequipa"),
                DeclaredFact("Province", "Caylloma"),
                DeclaredFact("Kind of land", "Highlands"),
                DeclaredFact("Town or countryside", "Countryside"),
            ),
            block.declared,
        )
        assertEquals(
            listOf(
                DeclaredFact(ContextQuestion.FLOODING_OR_WATER_NEARBY.textIn(Language.ENGLISH), "Not sure"),
                DeclaredFact(ContextQuestion.EARTHEN_WALL_BASE_WET.textIn(Language.ENGLISH), "Yes"),
                DeclaredFact(ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS.textIn(Language.ENGLISH), "Not sure"),
            ),
            block.answers,
        )
    }

    @Test
    fun theLocationBlockIsWrittenInSpanishToo() {
        val block = assertNotNull(reportFor(profileAt(caylloma), Language.SPANISH).locationContext)

        assertEquals("Caylloma, Arequipa, Perú", block.place)
        assertEquals(DeclaredFact("Tipo de zona", "Sierra"), block.declared[3])
        assertEquals(DeclaredFact("Ciudad o campo", "Campo"), block.declared[4])
    }

    @Test
    fun whatWasNotDeclaredIsShownAsNotDeclaredAndListedAsUnknown() {
        val report = reportFor(BuildingProfile())
        val block = assertNotNull(report.locationContext)

        assertNull(block.place)
        assertTrue(block.declared.all { it.value == "Not declared" }, block.declared.toString())
        assertEquals("State or region", block.declared[1].label)
        // The one question asked of every building, not answered.
        assertEquals(
            listOf(DeclaredFact(ContextQuestion.FLOODING_OR_WATER_NEARBY.textIn(Language.ENGLISH), "Not sure")),
            block.answers,
        )
        assertTrue(report.unknowns.any { "coast" in it }, report.unknowns.toString())
    }

    @Test
    fun anUnansweredContextQuestionIsListedAsUnknownUntilItIsAnswered() {
        val question = ContextQuestion.RUST_NEAR_THE_SEA.textIn(Language.ENGLISH)
        val coast = profileAt(caylloma.copy(setting = GeographicSetting.COAST))

        assertTrue(question in reportFor(coast).unknowns)
        assertFalse(question in reportFor(coast.copy(siteContext = SiteContext(rustNearTheSea = Answer.NO))).unknowns)
        assertFalse(reportFor(coast).unknowns.any { "on the coast, in the highlands" in it })
    }

    private fun Language.confirmWord(): String =
        when (this) {
            Language.ENGLISH -> "should confirm"
            Language.SPANISH -> "debe confirmar"
        }
}
