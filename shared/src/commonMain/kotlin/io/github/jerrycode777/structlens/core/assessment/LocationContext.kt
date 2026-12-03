package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.EngineeringReference
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/** One thing the owner declared, as a label and its value, both already in the report's language. */
@Serializable
data class DeclaredFact(
    val label: String,
    val value: String,
)

/**
 * The "Location and context" block of a report: where the building is and what the owner said
 * about the conditions there. It repeats what was declared and adds no judgement about the place.
 */
@Serializable
data class LocationContext(
    /** "Province, Department, Country" from the parts that were declared, or null when none was. */
    val place: String?,
    /** Country, division, province, kind of land and town or countryside; an undeclared one says so. */
    val declared: List<DeclaredFact>,
    /** The context questions asked for this building and what the owner answered. */
    val answers: List<DeclaredFact>,
    /**
     * The seismic zone a verified table gives to the declared province, as its standard labels it.
     * Null whenever no verified table has it; StructLens never guesses a zone.
     */
    val seismicZone: String? = null,
    /** The standard [seismicZone] was read from. Null exactly when [seismicZone] is. */
    val seismicZoneSource: EngineeringReference? = null,
    /** What the report says about the seismic zone. Always asks the professional to confirm it. */
    val seismicZoneNote: String,
    /** Everything in [declared] and [answers] is the owner's word. */
    val sources: Set<InformationSource> = setOf(InformationSource.OWNER_DECLARED),
)

/**
 * Builds the location block for [profile]. [strategies] are the regional strategies whose seismic
 * zone tables may be consulted; only those that apply to the declared location are.
 */
fun locationContextFor(
    profile: BuildingProfile,
    language: Language = Language.ENGLISH,
    strategies: List<RegionalAssessmentStrategy> = RegionalStrategies.all,
): LocationContext {
    val place = profile.declaredPlace
    val notDeclared = language.text(english = "Not declared", spanish = "No declarado")
    val zone = RegionalStrategies.seismicZoneOf(profile, strategies)
    return LocationContext(
        place = place.placeIn(language),
        declared =
            listOf(
                DeclaredFact(
                    language.text(english = "Country", spanish = "País"),
                    place.countryNameIn(language) ?: notDeclared,
                ),
                DeclaredFact(
                    if (place.isInPeru) {
                        language.text(english = "Department", spanish = "Departamento")
                    } else {
                        language.text(english = "State or region", spanish = "Estado o región")
                    },
                    place.division ?: notDeclared,
                ),
                DeclaredFact(
                    language.text(english = "Province", spanish = "Provincia"),
                    place.subdivision ?: notDeclared,
                ),
                DeclaredFact(
                    language.text(english = "Kind of land", spanish = "Tipo de zona"),
                    place.setting.nameIn(language) ?: notDeclared,
                ),
                DeclaredFact(
                    language.text(english = "Town or countryside", spanish = "Ciudad o campo"),
                    place.settlement.nameIn(language) ?: notDeclared,
                ),
            ),
        answers =
            contextQuestionsFor(profile).map { question ->
                DeclaredFact(question.textIn(language), profile.siteContext.answerTo(question).nameIn(language))
            },
        seismicZone = zone?.label,
        seismicZoneSource = zone?.source,
        seismicZoneNote =
            if (zone == null) {
                language.text(
                    english =
                        "StructLens does not state a seismic zone for this location. The professional who " +
                            "reviews the building should confirm the seismic zone that applies to it " +
                            "under the seismic design standard in force there.",
                    spanish =
                        "StructLens no indica una zona sísmica para esta ubicación. El profesional que " +
                            "revise el edificio debe confirmar la zona sísmica que le corresponde según " +
                            "la norma de diseño sismorresistente vigente en el lugar.",
                )
            } else {
                language.text(
                    english =
                        "The declared province is listed in seismic zone ${zone.label} in " +
                            "“${zone.source.title}” (${zone.source.publisher}). The professional who " +
                            "reviews the building should confirm it: the zone depends on the exact " +
                            "place, and standards are updated.",
                    spanish =
                        "La provincia declarada figura en la zona sísmica ${zone.label} en " +
                            "«${zone.source.title}» (${zone.source.publisher}). El profesional que revise " +
                            "el edificio debe confirmarlo: la zona depende del lugar exacto, y las " +
                            "normas se actualizan.",
                )
            },
    )
}

/** What the report's list of unknowns says about the location's context, for what is still unanswered. */
internal fun BuildingProfile.unknownContext(language: Language): List<String> =
    listOfNotNull(
        language
            .text(
                english = "Whether the building is on the coast, in the highlands, in the rainforest or elsewhere.",
                spanish = "Si el edificio está en la costa, en la sierra, en la selva o en otro tipo de zona.",
            ).takeIf { declaredPlace.setting == GeographicSetting.UNKNOWN },
    ) +
        contextQuestionsFor(this)
            .filter { siteContext.answerTo(it) == Answer.UNKNOWN }
            .map { it.textIn(language) }

private fun GeographicSetting.nameIn(language: Language): String? =
    when (this) {
        GeographicSetting.COAST -> language.text(english = "Coast", spanish = "Costa")
        GeographicSetting.HIGHLANDS -> language.text(english = "Highlands", spanish = "Sierra")
        GeographicSetting.RAINFOREST -> language.text(english = "Rainforest", spanish = "Selva")
        GeographicSetting.OTHER -> language.text(english = "Other", spanish = "Otro")
        GeographicSetting.UNKNOWN -> null
    }

private fun SettlementKind.nameIn(language: Language): String? =
    when (this) {
        SettlementKind.URBAN -> language.text(english = "Town or city", spanish = "Ciudad o pueblo")
        SettlementKind.RURAL -> language.text(english = "Countryside", spanish = "Campo")
        SettlementKind.UNKNOWN -> null
    }

private fun Answer.nameIn(language: Language): String =
    when (this) {
        Answer.YES -> language.text(english = "Yes", spanish = "Sí")
        Answer.NO -> language.text(english = "No", spanish = "No")
        Answer.UNKNOWN -> language.text(english = "Not sure", spanish = "No lo sé")
    }
