package io.github.jerrycode777.structlens.core.domain

import kotlinx.serialization.Serializable

/** A yes/no fact that the owner may legitimately not know. Unknown is never coerced to a guess. */
@Serializable
enum class Answer { YES, NO, UNKNOWN }

/** Main structural material as declared by the owner. [UNKNOWN] is a valid, lasting answer. */
@Serializable
enum class ConstructionMaterial {
    REINFORCED_CONCRETE,
    CONFINED_MASONRY,
    UNREINFORCED_MASONRY,
    ADOBE,
    TIMBER,
    STEEL,
    UNKNOWN,
}

/** What the building is used for. [UNKNOWN] is a valid, lasting answer. */
@Serializable
enum class BuildingUse { RESIDENTIAL, MIXED_USE, COMMERCIAL, OTHER, UNKNOWN }

/**
 * The shape of the roof as the owner describes it. [SLOPED] covers one slope or two; [UNKNOWN] is a
 * valid, lasting answer. It is a look, for the model of the home: it says nothing about what the roof
 * is made of or how heavy it is, and no rule reads it.
 */
@Serializable
enum class RoofShape { FLAT, SLOPED, UNKNOWN }

/** What the owner declared about the building. Every field can stay unknown. */
@Serializable
data class BuildingProfile(
    val country: String? = null,
    val region: String? = null,
    val storeys: Int? = null,
    val approximateAgeYears: Int? = null,
    val primaryMaterial: ConstructionMaterial = ConstructionMaterial.UNKNOWN,
    val use: BuildingUse = BuildingUse.UNKNOWN,
    val hasVerticalExpansion: Answer = Answer.UNKNOWN,
    val expansionAssessedByEngineer: Answer = Answer.UNKNOWN,
    val hasStructuralDrawings: Answer = Answer.UNKNOWN,
    val builtWithProfessionalSupervision: Answer = Answer.UNKNOWN,
    val hasFoundationInformation: Answer = Answer.UNKNOWN,
    /** What the owner knows about changes to the building and about its site. Everything unknown by default. */
    val history: BuildingHistory = BuildingHistory(),
    /**
     * The ground floor is mostly open, such as a shop, a garage or parking, with fewer walls than
     * the floors above. An owner statement, like every answer here; it is not an observation.
     */
    val hasOpenGroundFloor: Answer = Answer.UNKNOWN,
    /**
     * Where the building is, chosen from lists instead of typed: country, department or state,
     * province, and the kind of land. Null in files written before the location picker existed and
     * whenever only [country] and [region] were typed. Read it through [declaredPlace] and write it
     * through [withPlace], which keep it in step with [country] and [region].
     */
    val place: BuildingLocation? = null,
    /** What the owner answered about water, decay and weight at the site. Everything unknown by default. */
    val siteContext: SiteContext = SiteContext(),
    /**
     * Whether the roof is flat or sloped, for drawing the model. Cosmetic: the weight of a roof is
     * asked separately where it matters (see [SiteContext.heavyRoofOnEarthenWalls]) and this answers
     * none of it.
     */
    val roofShape: RoofShape = RoofShape.UNKNOWN,
    /**
     * Whether the other storeys have the same walls as the storey the owner drew. A yes lets the
     * model of the home repeat the drawn storey instead of showing the others as unknown; a no or
     * an unknown changes nothing. It is the owner's word about a look, read by the model alone: no
     * rule reads it, and it is not evidence that the storeys are in fact alike.
     */
    val storeysAlike: Answer = Answer.UNKNOWN,
    /**
     * What holds the building up, in the owner's plain terms (see [StructuralSystem]). It is kept
     * beside [primaryMaterial] and neither is worked out from the other. The model of the home and
     * the report show it; no rule reads it.
     */
    val structuralSystem: StructuralSystem = StructuralSystem.UNKNOWN,
    /**
     * The typical sizes the owner declared for columns, beams and walls. Nothing is declared by
     * default and nothing fills one in. For the model of the home and the report only: no rule
     * reads a size and none is compared with a requirement.
     */
    val memberSizes: MemberSizes = MemberSizes(),
) {
    /**
     * Where the building is, from whatever was declared. The structured [place] is used while it
     * still names the same country and region as the typed [country] and [region]; when those were
     * changed afterwards, they win and only the kind of land is kept from [place]. A country typed
     * by its English or Spanish name is recognised, so files written before the picker existed
     * still get the rules of their country.
     */
    val declaredPlace: BuildingLocation
        get() {
            val structured = place
            if (structured != null && structured.names(countryName, regionName)) return structured
            val known = Countries.byName(countryName)
            return BuildingLocation(
                countryCode = known?.code,
                countryName = countryName,
                division = regionName,
                setting = structured?.setting ?: GeographicSetting.UNKNOWN,
                settlement = structured?.settlement ?: SettlementKind.UNKNOWN,
            )
        }

    /**
     * This profile located at [location]. [country] and [region] are written too, so everything
     * that reads the typed fields keeps working.
     */
    fun withPlace(location: BuildingLocation): BuildingProfile {
        val normalized = location.normalized()
        return copy(
            place = normalized.takeUnless { it.isEmpty },
            country = normalized.countryName,
            region = normalized.division,
        )
    }

    private fun BuildingLocation.names(
        typedCountry: String?,
        typedRegion: String?,
    ): Boolean =
        typedCountry?.searchKey() == countryName?.searchKey() && typedRegion?.searchKey() == division?.searchKey()

    /** The declared country when it reads as a place name; null when unknown, blank or anything else. */
    val countryName: String?
        get() = country?.trim()?.takeIf(::isPlaceName)

    /** The declared region when it reads as a place name; null when unknown, blank or anything else. */
    val regionName: String?
        get() = region?.trim()?.takeIf(::isPlaceName)

    /** "Region, Country" from the parts that read as place names, or null when neither does. */
    val location: String?
        get() = listOfNotNull(regionName, countryName).joinToString(", ").ifEmpty { null }

    /** True when every declared number is inside its accepted range. Unknown values are always valid. */
    val hasValidNumbers: Boolean
        get() = isValidStoreys(storeys) && isValidAgeYears(approximateAgeYears)

    companion object {
        /** Storeys a home in scope of this screening can have. Taller buildings are out of scope. */
        val STOREYS_RANGE: IntRange = 1..10

        /** Accepted approximate age of a building, in years. */
        val AGE_YEARS_RANGE: IntRange = 0..300

        /** Longest text accepted as a country or region. */
        const val MAX_PLACE_NAME_LENGTH = 60

        private const val PLACE_NAME_PUNCTUATION = " -'.,"

        /** Words that make a text a statement about the building instead of the name of a place. */
        private val STATEMENT_WORDS =
            setOf(
                "safe",
                "unsafe",
                "stable",
                "unstable",
                "habitable",
                "uninhabitable",
                "dangerous",
                "danger",
                "risk",
                "collapse",
                "priority",
                "certified",
                "segura",
                "seguro",
                "insegura",
                "inseguro",
                "estable",
                "inestable",
                "inhabitable",
                "peligrosa",
                "peligroso",
                "peligro",
                "riesgo",
                "colapso",
                "prioridad",
                "certificada",
                "certificado",
            )

        /**
         * True when [value] can be shown as a country or region: not blank, short, made of letters
         * and name punctuation only, and free of words that would read as a statement about the
         * building. Whatever writes the profile, a report only shows text that passes this check.
         */
        fun isPlaceName(value: String): Boolean =
            value.length <= MAX_PLACE_NAME_LENGTH &&
                value.any { it.isLetter() } &&
                value.all { it.isLetter() || it in PLACE_NAME_PUNCTUATION } &&
                value.lowercase().split(' ', '-', '.', ',', '\'').none { it in STATEMENT_WORDS }

        /** Null means "unknown" and is valid; a number must be inside [STOREYS_RANGE]. */
        fun isValidStoreys(storeys: Int?): Boolean = storeys == null || storeys in STOREYS_RANGE

        /** Null means "unknown" and is valid; a number must be inside [AGE_YEARS_RANGE]. */
        fun isValidAgeYears(ageYears: Int?): Boolean = ageYears == null || ageYears in AGE_YEARS_RANGE
    }
}
