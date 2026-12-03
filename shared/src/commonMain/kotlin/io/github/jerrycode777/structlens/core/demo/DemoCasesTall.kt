package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.Interviewer
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PhotoRegion
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.text

/*
 * Synthetic cases of taller buildings: one that grew floor by floor, and a multi-family building
 * over shops with a tank on its roof.
 */

/**
 * A four-storey brick building that started as one storey and grew a floor at a time, each added
 * by a builder with no engineer looking at what was below. Columns of the upper floors do not
 * line up with those below, and steel was left exposed on the roof for one more floor.
 */
internal fun grownInStagesIn(language: Language) =
    BuildingAssessment(
        id = "demo-grown-in-stages",
        title =
            demoTitle(
                language,
                english = "Four-storey building that grew floor by floor",
                spanish = "Edificio de cuatro pisos que creció piso a piso",
            ),
        isDemo = true,
        planDrawing = narrowPlanDrawing(language),
        confirmedPlan = narrowConfirmedPlan(language),
        appearance = narrowAppearance,
        profile =
            BuildingProfile(
                siteContext = SiteContext(rustNearTheSea = Answer.YES),
                storeys = 4,
                approximateAgeYears = 30,
                primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                roofShape = RoofShape.FLAT,
                use = BuildingUse.RESIDENTIAL,
                hasVerticalExpansion = Answer.YES,
                expansionAssessedByEngineer = Answer.NO,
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
            ).withPlace(
                demoPlace(
                    language,
                    department = "Callao",
                    province = "Callao",
                    setting = GeographicSetting.COAST,
                    settlement = SettlementKind.URBAN,
                ),
            ),
        evidence =
            listOf(
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/facade-four"),
                demoPhoto("photo-column", ElementType.COLUMN, "sketch/column"),
                demoPhoto("photo-beam", ElementType.BEAM, "sketch/beam"),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/wall"),
                demoPhoto("photo-joint", ElementType.JOINT, "sketch/joint"),
                demoPhoto("photo-expansion", ElementType.EXPANSION, "sketch/expansion"),
                demoPhoto("photo-neighbour", ElementType.ADJACENT_BUILDING, "sketch/neighbour"),
            ),
        observations =
            listOf(
                seenInPhoto(
                    id = "obs-offset-columns",
                    indicator = StructuralIndicator.VERTICAL_DISCONTINUITY,
                    element = ElementType.EXPANSION,
                    photoId = "photo-expansion",
                    region = PhotoRegion(0.3, 0.38, 0.46, 0.56),
                    description =
                        language.text(
                            english =
                                "A column of the upper storey seems to stand beside the column below it, not on it.",
                            spanish =
                                "Una columna del piso superior parece estar al costado de la columna de abajo, " +
                                    "no sobre ella.",
                        ),
                ),
                seenInPhoto(
                    id = "obs-waiting-bars",
                    indicator = StructuralIndicator.CORROSION,
                    element = ElementType.EXPANSION,
                    photoId = "photo-expansion",
                    region = PhotoRegion(0.6, 0.06, 0.78, 0.2),
                    description =
                        language.text(
                            english = "Bars left sticking out above the roof for another storey look rusted.",
                            spanish = "Los fierros dejados sobre el techo para otro piso se ven oxidados.",
                        ),
                    confidence = EvidenceConfidence.HIGH,
                ),
            ),
        interview =
            listOf(
                answered(
                    id = "q-expansion",
                    question =
                        language.text(
                            english = "Were floors added after the home was first built?",
                            spanish = "¿Se agregaron pisos después de construida la casa?",
                        ),
                    answer =
                        language.text(
                            english =
                                "Yes. It was one floor; we added the second, then the third, and the fourth five " +
                                    "years ago.",
                            spanish =
                                "Sí. Era de un piso; agregamos el segundo, luego el tercero, y el cuarto hace " +
                                    "cinco años.",
                        ),
                    ProfileField.HAS_VERTICAL_EXPANSION,
                    ProfileField.STOREYS,
                    askedBy = Interviewer.APP,
                ),
                answered(
                    id = "q-engineer",
                    question =
                        language.text(
                            english = "Did an engineer check the original structure before adding them?",
                            spanish = "¿Un ingeniero revisó la estructura original antes de agregarlos?",
                        ),
                    answer =
                        language.text(
                            english = "No, the same builder did every floor.",
                            spanish = "No, el mismo maestro de obra hizo todos los pisos.",
                        ),
                    ProfileField.EXPANSION_ASSESSED_BY_ENGINEER,
                    ProfileField.BUILT_WITH_PROFESSIONAL_SUPERVISION,
                ),
                answered(
                    id = "q-rust",
                    question =
                        language.text(
                            english =
                                "Is the building close to the sea, and can you see rust stains or rusted steel " +
                                    "bars in it?",
                            spanish =
                                "¿El edificio está cerca del mar y se ven en él manchas de óxido o barras de " +
                                    "acero oxidadas?",
                        ),
                    answer =
                        language.text(
                            english = "Yes, we are a few streets from the sea and the bars on the roof are rusty.",
                            spanish = "Sí, estamos a unas cuadras del mar y los fierros del techo están oxidados.",
                        ),
                    ProfileField.RUST_NEAR_THE_SEA,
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
 * A five-storey concrete building with several homes over a ground floor of shops and parking, and
 * a water tank on the roof. It has drawings and was supervised, and it still has things to look at.
 */
internal fun multiFamilyIn(language: Language) =
    BuildingAssessment(
        id = "demo-multi-family",
        title =
            demoTitle(
                language,
                english = "Five-storey building over shops",
                spanish = "Edificio de cinco pisos sobre tiendas",
            ),
        isDemo = true,
        planDrawing = shopsPlanDrawing(language),
        confirmedPlan = shopsConfirmedPlan(language),
        appearance = shopsAppearance,
        drawings = demoStructuralDrawings(),
        profile =
            BuildingProfile(
                storeys = 5,
                approximateAgeYears = 10,
                primaryMaterial = ConstructionMaterial.REINFORCED_CONCRETE,
                roofShape = RoofShape.FLAT,
                storeysAlike = Answer.NO,
                use = BuildingUse.MIXED_USE,
                hasVerticalExpansion = Answer.NO,
                hasStructuralDrawings = Answer.YES,
                builtWithProfessionalSupervision = Answer.YES,
                hasFoundationInformation = Answer.YES,
                hasOpenGroundFloor = Answer.YES,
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
                    department = "Arequipa",
                    province = "Arequipa",
                    setting = GeographicSetting.HIGHLANDS,
                    settlement = SettlementKind.URBAN,
                ),
            ),
        evidence =
            listOf(
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/facade-five"),
                demoPhoto("photo-column", ElementType.COLUMN, "sketch/column"),
                demoPhoto("photo-beam", ElementType.BEAM, "sketch/beam"),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/wall"),
                demoPhoto("photo-joint", ElementType.JOINT, "sketch/joint"),
                demoPhoto("photo-neighbour", ElementType.ADJACENT_BUILDING, "sketch/neighbour"),
            ),
        observations =
            listOf(
                seenInPhoto(
                    id = "obs-short-column",
                    indicator = StructuralIndicator.SHORT_COLUMN,
                    element = ElementType.COLUMN,
                    photoId = "photo-column",
                    region = PhotoRegion(0.4, 0.07, 0.6, 0.4),
                    description =
                        language.text(
                            english =
                                "A low wall is built against the column up to the level of a high window, " +
                                    "leaving only its top free.",
                            spanish =
                                "Un muro bajo está pegado a la columna hasta la altura de una ventana alta, y " +
                                    "deja libre solo su parte superior.",
                        ),
                ),
                seenInPhoto(
                    id = "obs-tank",
                    indicator = StructuralIndicator.NON_STRUCTURAL_HAZARD,
                    element = ElementType.NON_STRUCTURAL,
                    photoId = "photo-facade",
                    region = PhotoRegion(0.56, 0.04, 0.7, 0.13),
                    description =
                        language.text(
                            english = "A water tank stands on a raised base on the roof.",
                            spanish = "Un tanque de agua está sobre una base elevada en el techo.",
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
                            english = "Yes, two shops at the front and parking behind them.",
                            spanish = "Sí, dos tiendas al frente y estacionamiento detrás.",
                        ),
                    ProfileField.HAS_OPEN_GROUND_FLOOR,
                    askedBy = Interviewer.APP,
                ),
                answered(
                    id = "q-tank",
                    question =
                        language.text(
                            english = "Was something heavy added, or is a floor now used for storage?",
                            spanish = "¿Se agregó algo pesado, o algún piso se usa ahora como depósito?",
                        ),
                    answer =
                        language.text(
                            english = "A larger water tank was put on the roof when the last flats were sold.",
                            spanish =
                                "Se puso un tanque de agua más grande en el techo cuando se vendieron los " +
                                    "últimos departamentos.",
                        ),
                    ProfileField.HEAVY_LOAD_ADDED,
                    ProfileField.ADDED_LOAD_IS_ON_AN_UPPER_FLOOR,
                ),
            ),
    )
