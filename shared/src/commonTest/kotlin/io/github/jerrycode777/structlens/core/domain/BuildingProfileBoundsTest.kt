package io.github.jerrycode777.structlens.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuildingProfileBoundsTest {
    @Test
    fun boundsAreTheOnesTheFormAndTheAgentShare() {
        assertEquals(1..10, BuildingProfile.STOREYS_RANGE)
        assertEquals(0..300, BuildingProfile.AGE_YEARS_RANGE)
    }

    @Test
    fun unknownNumbersAreValid() {
        assertTrue(BuildingProfile.isValidStoreys(null))
        assertTrue(BuildingProfile.isValidAgeYears(null))
        assertTrue(BuildingProfile().hasValidNumbers)
    }

    @Test
    fun storeysAreValidOnlyInsideTheRange() {
        assertTrue(BuildingProfile.isValidStoreys(1))
        assertTrue(BuildingProfile.isValidStoreys(10))
        assertFalse(BuildingProfile.isValidStoreys(0))
        assertFalse(BuildingProfile.isValidStoreys(11))
        assertFalse(BuildingProfile.isValidStoreys(-1))
    }

    @Test
    fun ageIsValidOnlyInsideTheRange() {
        assertTrue(BuildingProfile.isValidAgeYears(0))
        assertTrue(BuildingProfile.isValidAgeYears(300))
        assertFalse(BuildingProfile.isValidAgeYears(-1))
        assertFalse(BuildingProfile.isValidAgeYears(301))
    }

    @Test
    fun profileReportsWhetherItsNumbersAreValid() {
        assertTrue(BuildingProfile(storeys = 2, approximateAgeYears = 15).hasValidNumbers)
        assertFalse(BuildingProfile(storeys = 11).hasValidNumbers)
        assertFalse(BuildingProfile(approximateAgeYears = 301).hasValidNumbers)
    }
}
