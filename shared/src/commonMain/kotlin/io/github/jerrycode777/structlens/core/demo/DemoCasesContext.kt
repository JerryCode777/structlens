package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.domain.text

/*
 * A synthetic case about where a building stands. What it shows comes from what its imagined owner
 * answers about the land, the water and the timber; nothing is taken from the name of the place.
 */

/**
 * A one-storey timber home raised on posts beside a river, in the rainforest. Its owner says the
 * ground floods and that the posts go straight into the ground. It shows that a timber building is
 * asked about its posts, connections and braces in its own words, and that the questions about
 * water and timber are asked because of the kind of land and the material the owner declared.
 */
internal fun timberOnPostsIn(language: Language) =
    BuildingAssessment(
        id = "demo-timber-on-posts",
        title =
            demoTitle(
                language,
                english = "Timber home on posts by a river",
                spanish = "Casa de madera sobre postes junto a un río",
            ),
        isDemo = true,
        planDrawing = timberPlanDrawing(language),
        confirmedPlan = timberConfirmedPlan(language),
        appearance = timberAppearance,
        profile =
            BuildingProfile(
                storeys = 1,
                approximateAgeYears = 12,
                primaryMaterial = ConstructionMaterial.TIMBER,
                roofShape = RoofShape.SLOPED,
                use = BuildingUse.RESIDENTIAL,
                hasVerticalExpansion = Answer.NO,
                hasStructuralDrawings = Answer.NO,
                builtWithProfessionalSupervision = Answer.NO,
                hasOpenGroundFloor = Answer.NO,
                history =
                    BuildingHistory(
                        damageNewOrGrowing = Answer.NO,
                        supportRemovedOrOpened = Answer.NO,
                        onSlopeCutOrFill = Answer.NO,
                        excavationOrLostGroundBeside = Answer.NO,
                        heavyLoadAdded = Answer.NO,
                    ),
                siteContext =
                    SiteContext(floodsOrIsNearWater = Answer.YES, timberTouchesGroundOrDecays = Answer.YES),
            ).withPlace(
                demoPlace(
                    language,
                    department = "Loreto",
                    province = "Maynas",
                    setting = GeographicSetting.RAINFOREST,
                    settlement = SettlementKind.RURAL,
                ),
            ),
        evidence =
            listOf(
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/timber-house"),
                demoPhoto("photo-column", ElementType.COLUMN, "sketch/timber-post"),
                demoPhoto("photo-beam", ElementType.BEAM, "sketch/beam"),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/timber-wall"),
                demoPhoto("photo-joint", ElementType.JOINT, "sketch/joint"),
                demoPhoto("photo-neighbour", ElementType.ADJACENT_BUILDING, "sketch/neighbour"),
            ),
        interview =
            listOf(
                answered(
                    id = "q-land",
                    question =
                        language.text(
                            english = "What kind of land is the home on: coast, highlands, rainforest or other?",
                            spanish = "¿En qué tipo de zona está la casa: costa, sierra, selva u otra?",
                        ),
                    answer =
                        language.text(
                            english = "Rainforest. We are outside the town, next to the river.",
                            spanish = "Selva. Estamos fuera del pueblo, al lado del río.",
                        ),
                    ProfileField.GEOGRAPHIC_SETTING,
                    ProfileField.SETTLEMENT_KIND,
                    askedBy = Interviewer.APP,
                ),
                answered(
                    id = "q-water",
                    question =
                        language.text(
                            english =
                                "Does the site flood in heavy rain, or is the building close to a river or a stream?",
                            spanish =
                                "¿El lugar se inunda cuando llueve fuerte, o el edificio está cerca de un río o " +
                                    "una quebrada?",
                        ),
                    answer =
                        language.text(
                            english = "Yes. When the river rises the water comes under the house, most years.",
                            spanish = "Sí. Cuando el río crece el agua llega debajo de la casa, casi todos los años.",
                        ),
                    ProfileField.FLOODS_OR_IS_NEAR_WATER,
                ),
                answered(
                    id = "q-timber",
                    question =
                        language.text(
                            english =
                                "Do timber posts or walls touch the ground directly, or does any timber show rot " +
                                    "or insect damage?",
                            spanish =
                                "¿Los postes o muros de madera tocan directamente el suelo, o alguna madera " +
                                    "muestra pudrición o daño de insectos?",
                        ),
                    answer =
                        language.text(
                            english =
                                "The posts go straight into the ground. Two of them look dark and soft at the base.",
                            spanish =
                                "Los postes van directo al suelo. Dos de ellos se ven oscuros y blandos en la base.",
                        ),
                    ProfileField.TIMBER_TOUCHES_GROUND_OR_DECAYS,
                ),
                unanswered(
                    id = "q-foundation",
                    question =
                        language.text(
                            english = "Do you know how deep the posts go and what they rest on?",
                            spanish = "¿Sabes hasta qué profundidad llegan los postes y sobre qué se apoyan?",
                        ),
                ),
            ),
    )
