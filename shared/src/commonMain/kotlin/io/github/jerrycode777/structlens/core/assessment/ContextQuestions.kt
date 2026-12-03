package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.SiteContext

/**
 * A yes / no / not sure question about the conditions the building lives in. The one about water
 * is asked of every building; the others follow what the owner declared: the kind of land and the
 * main material. Nothing is assumed from
 * the place itself; a question is only a way of letting the owner say what is there.
 */
enum class ContextQuestion(
    private val wording: Localized<String>,
) {
    FLOODING_OR_WATER_NEARBY(
        Localized(
            english = "Does the site flood in heavy rain, or is the building close to a river or a stream?",
            spanish = "¿El lugar se inunda cuando llueve fuerte, o el edificio está cerca de un río o una quebrada?",
        ),
    ),
    TIMBER_GROUND_CONTACT_OR_DECAY(
        Localized(
            english =
                "Do timber posts or walls touch the ground directly, or does any timber show rot or " +
                    "insect damage?",
            spanish =
                "¿Los postes o muros de madera tocan directamente el suelo, o alguna madera muestra " +
                    "pudrición o daño de insectos?",
        ),
    ),
    EARTHEN_WALL_BASE_WET(
        Localized(
            english =
                "If the walls are adobe or earth: does their base get wet from rain or from the ground, " +
                    "or is it worn away near the ground?",
            spanish =
                "Si los muros son de adobe o tierra: ¿su base se moja con la lluvia o con el suelo, o " +
                    "está desgastada cerca del suelo?",
        ),
    ),
    HEAVY_ROOF_ON_EARTHEN_WALLS(
        Localized(
            english =
                "If the walls are adobe or earth: is the roof a heavy one, such as clay tiles over a " +
                    "layer of mud, or a concrete slab?",
            spanish =
                "Si los muros son de adobe o tierra: ¿el techo es pesado, como tejas de arcilla sobre " +
                    "una capa de barro, o una losa de concreto?",
        ),
    ),
    RUST_NEAR_THE_SEA(
        Localized(
            english = "Is the building close to the sea, and can you see rust stains or rusted steel bars in it?",
            spanish = "¿El edificio está cerca del mar y se ven en él manchas de óxido o barras de acero oxidadas?",
        ),
    ),
    ;

    /** The question as it is asked to the owner. */
    fun textIn(language: Language): String = wording[language]

    /** True when this question is asked for [profile]. */
    fun appliesTo(profile: BuildingProfile): Boolean {
        val setting = profile.declaredPlace.setting
        val material = profile.primaryMaterial
        return when (this) {
            // Water is not a matter of one kind of land: a river or a flood-prone street is found on
            // the coast and in the highlands too, so every building is asked, whatever was declared.
            FLOODING_OR_WATER_NEARBY -> {
                true
            }

            TIMBER_GROUND_CONTACT_OR_DECAY -> {
                setting == GeographicSetting.RAINFOREST || material == ConstructionMaterial.TIMBER
            }

            // Asked of a building declared as adobe anywhere. In the highlands it is also asked
            // while the material is unknown, and the wording itself says "if the walls are adobe".
            EARTHEN_WALL_BASE_WET, HEAVY_ROOF_ON_EARTHEN_WALLS -> {
                material == ConstructionMaterial.ADOBE ||
                    (setting == GeographicSetting.HIGHLANDS && material == ConstructionMaterial.UNKNOWN)
            }

            RUST_NEAR_THE_SEA -> {
                setting == GeographicSetting.COAST
            }
        }
    }
}

/**
 * The context questions asked for [profile], in a fixed order: the one about water always, the
 * others when the declared kind of land or material calls for them.
 */
fun contextQuestionsFor(profile: BuildingProfile): List<ContextQuestion> =
    ContextQuestion.entries.filter { it.appliesTo(profile) }

/** What the owner answered to [question]. */
fun SiteContext.answerTo(question: ContextQuestion): Answer =
    when (question) {
        ContextQuestion.FLOODING_OR_WATER_NEARBY -> floodsOrIsNearWater
        ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY -> timberTouchesGroundOrDecays
        ContextQuestion.EARTHEN_WALL_BASE_WET -> earthenWallBaseGetsWet
        ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS -> heavyRoofOnEarthenWalls
        ContextQuestion.RUST_NEAR_THE_SEA -> rustNearTheSea
    }

/** This context with [answer] recorded for [question]. */
fun SiteContext.withAnswer(
    question: ContextQuestion,
    answer: Answer,
): SiteContext =
    when (question) {
        ContextQuestion.FLOODING_OR_WATER_NEARBY -> copy(floodsOrIsNearWater = answer)
        ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY -> copy(timberTouchesGroundOrDecays = answer)
        ContextQuestion.EARTHEN_WALL_BASE_WET -> copy(earthenWallBaseGetsWet = answer)
        ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS -> copy(heavyRoofOnEarthenWalls = answer)
        ContextQuestion.RUST_NEAR_THE_SEA -> copy(rustNearTheSea = answer)
    }

/** The answer that counts for [question]: unknown while the question is not asked for this profile. */
internal fun BuildingProfile.contextAnswer(question: ContextQuestion): Answer =
    if (question.appliesTo(this)) siteContext.answerTo(question) else Answer.UNKNOWN
