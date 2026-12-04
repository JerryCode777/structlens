package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SectionCm
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.text

/*
 * Synthetic cases about what the owner declares: a roof made heavier, an open ground floor, a wall
 * taken out. Each is a different kind of home with a different story; none describes a real building.
 */

/**
 * A one-storey adobe home whose roof was replaced by a heavier one, with a crack at a wall corner.
 * It shows that a home whose walls carry it is asked for its walls and not for columns and beams.
 */
internal fun adobeHeavyRoofIn(language: Language) =
    BuildingAssessment(
        id = "demo-adobe-heavy-roof",
        title =
            demoTitle(
                language,
                english = "One-storey adobe home with a new roof",
                spanish = "Casa de adobe de un piso con techo nuevo",
            ),
        isDemo = true,
        planDrawing = adobePlanDrawing(language),
        confirmedPlan = adobeConfirmedPlan(language),
        appearance = adobeAppearance,
        profile =
            BuildingProfile(
                siteContext =
                    SiteContext(
                        floodsOrIsNearWater = Answer.NO,
                        earthenWallBaseGetsWet = Answer.YES,
                        heavyRoofOnEarthenWalls = Answer.YES,
                    ),
                storeys = 1,
                approximateAgeYears = 45,
                primaryMaterial = ConstructionMaterial.ADOBE,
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
                        heavyLoadAdded = Answer.YES,
                        addedLoadIsOnAnUpperFloor = Answer.YES,
                    ),
            ).withPlace(
                demoPlace(
                    language,
                    department = "Cusco",
                    province = "Anta",
                    setting = GeographicSetting.HIGHLANDS,
                    settlement = SettlementKind.RURAL,
                ),
            ),
        evidence =
            listOf(
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/facade-one"),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/wall"),
                demoPhoto("photo-neighbour", ElementType.ADJACENT_BUILDING, "sketch/neighbour"),
            ),
        observations =
            listOf(
                seenInPhoto(
                    id = "obs-corner-crack",
                    indicator = StructuralIndicator.VERTICAL_CRACK,
                    element = ElementType.WALL,
                    photoId = "photo-wall",
                    region = PhotoRegion(0.1, 0.14, 0.17, 0.82),
                    description =
                        language.text(
                            english =
                                "A vertical crack runs down the wall near the corner where it meets the next wall.",
                            spanish =
                                "Una grieta vertical baja por el muro cerca de la esquina donde se une con el " +
                                    "muro vecino.",
                        ),
                ),
            ),
        interview =
            listOf(
                answered(
                    id = "q-roof",
                    question =
                        language.text(
                            english = "Was something heavy added, or is a floor now used for storage?",
                            spanish = "¿Se agregó algo pesado, o algún piso se usa ahora como depósito?",
                        ),
                    answer =
                        language.text(
                            english = "We changed the old light roof for clay tiles on thick timber a few years ago.",
                            spanish =
                                "Hace unos años cambiamos el techo liviano por tejas de arcilla sobre madera gruesa.",
                        ),
                    ProfileField.HEAVY_LOAD_ADDED,
                    ProfileField.ADDED_LOAD_IS_ON_AN_UPPER_FLOOR,
                    ProfileField.HEAVY_ROOF_ON_EARTHEN_WALLS,
                ),
                answered(
                    id = "q-damp",
                    question =
                        language.text(
                            english =
                                "Does the base of the adobe walls get wet from rain or from the ground, or is " +
                                    "it worn away near the ground?",
                            spanish =
                                "¿La base de los muros de adobe se moja con la lluvia o con el suelo, o está " +
                                    "desgastada cerca del suelo?",
                        ),
                    answer =
                        language.text(
                            english = "Yes, the base of the back wall gets damp every rainy season.",
                            spanish = "Sí, la base del muro del fondo se humedece en cada temporada de lluvias.",
                        ),
                    ProfileField.EARTHEN_WALL_BASE_GETS_WET,
                ),
                unanswered(
                    id = "q-foundation",
                    question =
                        language.text(
                            english = "Do you know how the foundation was built?",
                            spanish = "¿Sabes cómo se construyó la cimentación?",
                        ),
                ),
            ),
    )

/**
 * A two-storey brick home with a shop on the ground floor. The owner declares the open ground
 * floor and a photograph shows it too, so the declared finding and the observed one stand side by
 * side. Its plan has most of its walls in one direction.
 */
internal fun openGroundFloorIn(language: Language) =
    BuildingAssessment(
        id = "demo-open-ground-floor",
        title =
            demoTitle(
                language,
                english = "Two-storey home over a shop",
                spanish = "Casa de dos pisos sobre una tienda",
            ),
        isDemo = true,
        profile =
            BuildingProfile(
                siteContext = SiteContext(rustNearTheSea = Answer.NO),
                storeys = 2,
                approximateAgeYears = 20,
                primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                storeysAlike = Answer.NO,
                // What the owner answered about the drawing and when the app asked the sizes (see SHOP_SIZES).
                structuralSystem = StructuralSystem.BOTH,
                memberSizes = MemberSizes(column = SectionCm(25, 25), beam = SectionCm(25, 40)),
                use = BuildingUse.MIXED_USE,
                hasVerticalExpansion = Answer.NO,
                hasStructuralDrawings = Answer.NO,
                builtWithProfessionalSupervision = Answer.UNKNOWN,
                hasFoundationInformation = Answer.YES,
                hasOpenGroundFloor = Answer.YES,
                history =
                    BuildingHistory(
                        damageNewOrGrowing = Answer.NO,
                        supportRemovedOrOpened = Answer.NO,
                        onSlopeCutOrFill = Answer.NO,
                        excavationOrLostGroundBeside = Answer.NO,
                        heavyLoadAdded = Answer.NO,
                    ),
            ).withPlace(
                demoPlace(
                    language,
                    department = "Lima",
                    province = "Lima",
                    setting = GeographicSetting.COAST,
                    settlement = SettlementKind.URBAN,
                ),
            ),
        evidence =
            listOf(
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/facade-two"),
                demoPhoto("photo-column", ElementType.COLUMN, "sketch/column"),
                demoPhoto("photo-beam", ElementType.BEAM, "sketch/beam"),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/wall"),
                demoPhoto("photo-joint", ElementType.JOINT, "sketch/joint"),
                demoPhoto("photo-neighbour", ElementType.ADJACENT_BUILDING, "sketch/neighbour"),
            ),
        observations =
            listOf(
                seenInPhoto(
                    id = "obs-open-storey",
                    indicator = StructuralIndicator.SOFT_STOREY,
                    element = ElementType.FACADE,
                    photoId = "photo-facade",
                    region = PhotoRegion(0.22, 0.6, 0.78, 0.8),
                    description =
                        language.text(
                            english =
                                "The ground storey is almost fully open to the street, while the storey above " +
                                    "has walls and windows.",
                            spanish =
                                "El primer piso está casi totalmente abierto hacia la calle, mientras que el " +
                                    "piso de arriba tiene muros y ventanas.",
                        ),
                ),
            ),
        interview =
            listOf(
                answered(
                    id = "q-ground-floor",
                    question =
                        language.text(
                            english = "Is the ground floor mostly open, such as a shop, a garage or parking?",
                            spanish =
                                "¿El primer piso es mayormente abierto, como una tienda, una cochera o un " +
                                    "estacionamiento?",
                        ),
                    answer =
                        language.text(
                            english = "Yes, the whole front is a shop with a roller door.",
                            spanish = "Sí, todo el frente es una tienda con puerta enrollable.",
                        ),
                    ProfileField.HAS_OPEN_GROUND_FLOOR,
                    askedBy = Interviewer.APP,
                ),
                answered(
                    id = "q-foundation",
                    question =
                        language.text(
                            english = "Do you know how the foundation was built?",
                            spanish = "¿Sabes cómo se construyó la cimentación?",
                        ),
                    answer =
                        language.text(
                            english = "Yes, I was there when the footings were dug and poured.",
                            spanish = "Sí, estuve cuando se excavaron y se vaciaron las zapatas.",
                        ),
                    ProfileField.HAS_FOUNDATION_INFORMATION,
                ),
            ),
        // Open along the front, with two cross walls: far more wall from front to back than along the front.
        planSketch = demoPlan("####", "####", "####", openFront = true, partitions = listOf(1, 3)),
        planDrawing = shopPlanDrawing(language),
        confirmedPlan = shopConfirmedPlan(language),
        appearance = shopAppearance,
    )

/**
 * A two-storey brick home without columns where a wall was taken out to widen a room, and a
 * crack that the owner says is growing. One photograph is still waiting to be reviewed.
 */
internal fun removedWallIn(language: Language) =
    BuildingAssessment(
        id = "demo-removed-wall",
        title =
            demoTitle(
                language,
                english = "Brick home with a wall taken out",
                spanish = "Casa de ladrillo con un muro retirado",
            ),
        isDemo = true,
        planDrawing = brickPlanDrawing(language),
        confirmedPlan = brickConfirmedPlan(language),
        appearance = brickAppearance,
        profile =
            BuildingProfile(
                storeys = 2,
                approximateAgeYears = 35,
                primaryMaterial = ConstructionMaterial.UNREINFORCED_MASONRY,
                roofShape = RoofShape.SLOPED,
                storeysAlike = Answer.NO,
                siteContext = SiteContext(floodsOrIsNearWater = Answer.YES),
                use = BuildingUse.RESIDENTIAL,
                hasVerticalExpansion = Answer.NO,
                hasStructuralDrawings = Answer.NO,
                builtWithProfessionalSupervision = Answer.NO,
                hasOpenGroundFloor = Answer.NO,
                history =
                    BuildingHistory(
                        damageNewOrGrowing = Answer.YES,
                        damageFollowedAnEvent = Answer.NO,
                        damageNote =
                            language.text(
                                english = "The crack over the new opening is longer than it was last year.",
                                spanish = "La grieta sobre el vano nuevo está más larga que el año pasado.",
                            ),
                        supportRemovedOrOpened = Answer.YES,
                        somethingAboveTheRemoval = Answer.YES,
                        removalNote =
                            language.text(
                                english = "The wall between the living room and the dining room, on the ground floor.",
                                spanish = "El muro entre la sala y el comedor, en el primer piso.",
                            ),
                        onSlopeCutOrFill = Answer.NO,
                        excavationOrLostGroundBeside = Answer.NO,
                        heavyLoadAdded = Answer.NO,
                    ),
            ).withPlace(
                demoPlace(
                    language,
                    department = "Piura",
                    province = "Sullana",
                    setting = GeographicSetting.COAST,
                    settlement = SettlementKind.URBAN,
                ),
            ),
        evidence =
            listOf(
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/facade-two"),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/wall"),
                demoPhoto(
                    "photo-neighbour",
                    ElementType.ADJACENT_BUILDING,
                    "sketch/neighbour",
                    EvidenceQuality.NOT_REVIEWED,
                ),
            ),
        observations =
            listOf(
                seenInPhoto(
                    id = "obs-crack",
                    indicator = StructuralIndicator.DIAGONAL_CRACK,
                    element = ElementType.WALL,
                    photoId = "photo-wall",
                    region = PhotoRegion(0.3, 0.3, 0.48, 0.72),
                    description =
                        language.text(
                            english = "A diagonal crack rises from the side of the opening towards the ceiling.",
                            spanish = "Una grieta diagonal sube desde el costado del vano hacia el techo.",
                        ),
                ),
                seenInPhoto(
                    id = "obs-no-confinement",
                    indicator = StructuralIndicator.UNCONFINED_MASONRY,
                    element = ElementType.WALL,
                    photoId = "photo-wall",
                    region = PhotoRegion(0.72, 0.14, 0.9, 0.82),
                    description =
                        language.text(
                            english =
                                "No concrete column is visible where the wall ends; the brick goes up to the edge.",
                            spanish =
                                "No se ve una columna de concreto donde termina el muro; el ladrillo llega hasta " +
                                    "el borde.",
                        ),
                    confidence = EvidenceConfidence.LOW,
                ),
            ),
        interview =
            listOf(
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
                            english = "Yes, the street fills with water when it rains hard.",
                            spanish = "Sí, la calle se llena de agua cuando llueve fuerte.",
                        ),
                    ProfileField.FLOODS_OR_IS_NEAR_WATER,
                    askedBy = Interviewer.APP,
                ),
                answered(
                    id = "q-removed",
                    question =
                        language.text(
                            english = "Was a wall, a column or a support ever removed, or an opening made later?",
                            spanish =
                                "¿Alguna vez se quitó un muro, una columna o un apoyo, o se abrió un vano después?",
                        ),
                    answer =
                        language.text(
                            english =
                                "Yes, a builder took out a wall on the ground floor to join two rooms. The " +
                                    "bedroom is above it.",
                            spanish =
                                "Sí, un maestro de obra quitó un muro del primer piso para unir dos ambientes. " +
                                    "Arriba está el dormitorio.",
                        ),
                    ProfileField.SUPPORT_REMOVED_OR_OPENED,
                    ProfileField.SOMETHING_ABOVE_THE_REMOVAL,
                    ProfileField.REMOVAL_NOTE,
                ),
                answered(
                    id = "q-damage",
                    question =
                        language.text(
                            english = "Has any crack or damage appeared recently, or got bigger?",
                            spanish = "¿Alguna grieta o daño apareció hace poco, o ha crecido?",
                        ),
                    answer =
                        language.text(
                            english =
                                "The crack over the new opening is longer than it was last year. Nothing " +
                                    "happened before it.",
                            spanish =
                                "La grieta sobre el vano nuevo está más larga que el año pasado. No pasó nada antes.",
                        ),
                    ProfileField.DAMAGE_NEW_OR_GROWING,
                    ProfileField.DAMAGE_FOLLOWED_AN_EVENT,
                    ProfileField.DAMAGE_NOTE,
                ),
            ),
    )
