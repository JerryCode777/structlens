package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/**
 * The kind of land the building stands on, as the owner describes it. It is the owner's own choice,
 * never derived from the place: the same department can have coast, highlands and rainforest.
 */
@Serializable
enum class GeographicSetting { COAST, HIGHLANDS, RAINFOREST, OTHER, UNKNOWN }

/** Whether the building is in a town or city, or in the countryside, as the owner describes it. */
@Serializable
enum class SettlementKind { URBAN, RURAL, UNKNOWN }

/**
 * Where the building is, as coarsely as a screening needs it: the country, its first-level division
 * (department, state) and, optionally, the second level (province). Every part can stay unknown.
 *
 * It deliberately has no street address and no coordinates. The app strips location metadata from
 * photographs for the same reason: a screening does not need to know which house this is.
 */
@Serializable
data class BuildingLocation(
    /** ISO 3166-1 alpha-2 code, set when the country was chosen from the list. */
    val countryCode: String? = null,
    /** The country's name as it was shown when it was chosen, or as it was typed. */
    val countryName: String? = null,
    /** First-level division: a department in Peru, a state or region elsewhere. */
    val division: String? = null,
    /** Second-level division: a province in Peru. Only meaningful together with [division]. */
    val subdivision: String? = null,
    val setting: GeographicSetting = GeographicSetting.UNKNOWN,
    val settlement: SettlementKind = SettlementKind.UNKNOWN,
) {
    /** True when the declared country is Peru. An unknown country is never treated as Peru. */
    val isInPeru: Boolean
        get() = countryCode == Countries.PERU_CODE

    /** True when nothing at all was declared. */
    val isEmpty: Boolean
        get() = this == BuildingLocation()

    /** The country's name in [language] when it was chosen from the list, otherwise as it was typed. */
    fun countryNameIn(language: Language): String? = Countries.byCode(countryCode)?.nameIn(language) ?: countryName

    /** "Province, Department, Country" from the parts that were declared, or null when none was. */
    fun placeIn(language: Language): String? =
        listOfNotNull(subdivision, division, countryNameIn(language)).joinToString(", ").ifEmpty { null }

    /**
     * This location with only text that reads as a place name: names are trimmed, anything else is
     * dropped, a code that is not a known country is dropped, and a second-level division without
     * its first level is dropped.
     */
    fun normalized(): BuildingLocation {
        val country = Countries.byCode(countryCode)
        val firstLevel = division.asPlaceName()
        return copy(
            countryCode = country?.code,
            countryName = countryName.asPlaceName() ?: country?.english,
            division = firstLevel,
            subdivision = subdivision.asPlaceName().takeIf { firstLevel != null },
        )
    }

    private fun String?.asPlaceName(): String? = this?.trim()?.takeIf(BuildingProfile::isPlaceName)
}
