package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.EngineeringReference

/**
 * Seam for rules that only make sense in one country or region, for example construction practices
 * that are typical there. The engine asks every strategy whether it applies to the declared
 * location and, if so, evaluates its rules after the base rules.
 *
 * Implementations must stay pure, like every rule, and must not treat an unknown location as a
 * match: when the owner did not declare where the building is, only the generic strategy applies.
 */
interface RegionalAssessmentStrategy {
    val id: String

    /** Rules evaluated in addition to the base rule set when this strategy applies. */
    val additionalRules: List<AssessmentRule>

    /**
     * The seismic zones this strategy can look up. Empty by default: a strategy only gets a table
     * when someone verified it against the published standard of that country.
     */
    val seismicZones: SeismicZoneTable
        get() = NoSeismicZones

    fun appliesTo(profile: BuildingProfile): Boolean
}

/**
 * The seismic zone a published standard gives to a place, exactly as that standard labels it.
 * StructLens only repeats the label next to its [source]; it attaches no factor, no hazard value
 * and no judgement to it.
 */
data class SeismicZone(
    val label: String,
    val source: EngineeringReference,
)

/**
 * Looks up the seismic zone of a declared location in a table copied from a published standard.
 * An implementation returns null whenever the table has no verified entry for the place: an
 * unknown zone stays unknown and is never guessed from a neighbouring place.
 */
fun interface SeismicZoneTable {
    fun zoneOf(location: BuildingLocation): SeismicZone?
}

/** The table of a place nobody has verified a table for: it knows no zone at all. */
object NoSeismicZones : SeismicZoneTable {
    override fun zoneOf(location: BuildingLocation): SeismicZone? = null
}

/** The strategies the app evaluates with, in order. */
object RegionalStrategies {
    val all: List<RegionalAssessmentStrategy> = listOf(GenericRegionalStrategy, PeruRegionalStrategy)

    /** The verified seismic zone of [profile]'s declared location, or null when no table has one. */
    fun seismicZoneOf(
        profile: BuildingProfile,
        strategies: List<RegionalAssessmentStrategy> = all,
    ): SeismicZone? {
        val location = profile.declaredPlace
        return strategies.filter { it.appliesTo(profile) }.firstNotNullOfOrNull { it.seismicZones.zoneOf(location) }
    }
}

/** Default strategy: applies everywhere and adds nothing to the base rules. */
object GenericRegionalStrategy : RegionalAssessmentStrategy {
    override val id = "generic"

    override val additionalRules: List<AssessmentRule> = emptyList()

    override fun appliesTo(profile: BuildingProfile): Boolean = true
}
