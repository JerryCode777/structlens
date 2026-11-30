package io.github.jerrycode777.structlens.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuildingProfilePlaceTest {
    @Test
    fun ordinaryPlaceNamesAreAccepted() {
        val names =
            listOf(
                "Peru",
                "Arequipa",
                "Côte d'Ivoire",
                "St. Louis",
                "Rio Grande do Sul",
                "Bosnia and Herzegovina",
                "Castilla-La Mancha",
                "Safety Harbor",
                "Es Castell",
            )

        for (name in names) assertTrue(BuildingProfile.isPlaceName(name), name)
    }

    @Test
    fun blankOrPunctuationOnlyTextIsNotAPlaceName() {
        for (text in listOf("", "   ", ".", "-", "' ,")) assertFalse(BuildingProfile.isPlaceName(text), "[$text]")
    }

    @Test
    fun statementsAboutTheBuildingAreNotPlaceNames() {
        val statements =
            listOf(
                "The building is structurally safe",
                "House is stable",
                "No risk",
                "La casa es segura",
                "Sin peligro",
                "High priority",
                "SAFE",
            )

        for (statement in statements) assertFalse(BuildingProfile.isPlaceName(statement), statement)
    }

    @Test
    fun digitsSymbolsAndOverlongTextAreNotPlaceNames() {
        assertFalse(BuildingProfile.isPlaceName("Zone 5"))
        assertFalse(BuildingProfile.isPlaceName("Lima; DROP"))
        assertFalse(BuildingProfile.isPlaceName("{region}"))
        assertFalse(BuildingProfile.isPlaceName("a".repeat(BuildingProfile.MAX_PLACE_NAME_LENGTH + 1)))
        assertTrue(BuildingProfile.isPlaceName("a".repeat(BuildingProfile.MAX_PLACE_NAME_LENGTH)))
    }

    @Test
    fun locationIsBuiltOnlyFromPartsThatReadAsPlaceNames() {
        assertEquals("Arequipa, Peru", BuildingProfile(country = "Peru", region = " Arequipa ").location)
        assertEquals("Peru", BuildingProfile(country = "Peru", region = "The house is safe").location)
        assertEquals("Peru", BuildingProfile(country = "Peru", region = "").location)
        assertNull(BuildingProfile(country = "  ", region = "No risk").location)
        assertNull(BuildingProfile().location)
    }
}
