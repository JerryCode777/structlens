package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.EngineeringReference
import io.github.jerrycode777.structlens.core.domain.searchKey

/**
 * Applies when the declared country is Peru. Today it adds no rule of its own, and its seismic zone
 * table is EMPTY: pending owner verification against the national seismic design standard. Until
 * the table in `PeruSeismicZoneData.kt` is filled and its source named, no zone is ever stated for
 * a place in Peru, and the report says that the professional should confirm it.
 */
object PeruRegionalStrategy : RegionalAssessmentStrategy {
    override val id = "peru"

    override val additionalRules: List<AssessmentRule> = emptyList()

    override val seismicZones: SeismicZoneTable =
        ProvinceSeismicZoneTable(PERU_SEISMIC_ZONE_SOURCE, PERU_SEISMIC_ZONE_BY_PROVINCE)

    override fun appliesTo(profile: BuildingProfile): Boolean = profile.declaredPlace.isInPeru
}

/**
 * A seismic zone table keyed by first-level division and then by province. [zones] may hold null
 * for any province; a null, a blank label, a missing province or a missing [source] all mean the
 * same thing: unknown. A zone is only returned for a location that names both the division and the
 * province, because a zone is never inferred for a whole department.
 */
class ProvinceSeismicZoneTable(
    private val source: EngineeringReference?,
    zones: Map<String, Map<String, String?>>,
) : SeismicZoneTable {
    private val zones: Map<String, Map<String, String?>> =
        zones.entries.associate { (division, provinces) ->
            division.searchKey() to provinces.entries.associate { (province, zone) -> province.searchKey() to zone }
        }

    override fun zoneOf(location: BuildingLocation): SeismicZone? {
        val verifiedSource = source ?: return null
        val division = location.division ?: return null
        val province = location.subdivision ?: return null
        val label = zones[division.searchKey()]?.get(province.searchKey())?.trim()
        return label?.takeIf { it.isNotEmpty() }?.let { SeismicZone(it, verifiedSource) }
    }
}
