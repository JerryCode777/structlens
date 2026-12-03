package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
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
 * Synthetic cases about the site and about how much is known: a home on a slope with a tank on its
 * roof, a home with everything documented, and a home about which almost nothing was said.
 */

/**
 * A three-storey concrete home on a slope with a water tank added on the roof, close to its
 * neighbour. One photograph is unclear, and its plan is an L.
 */
internal fun slopeAndTankIn(language: Language) =
    BuildingAssessment(
        id = "demo-slope-and-tank",
        title = demoTitle(language, english = "Three-storey home on a slope", spanish = "Casa de tres pisos en ladera"),
        isDemo = true,
        profile =
            BuildingProfile(
                siteContext = SiteContext(rustNearTheSea = Answer.NO),
                storeys = 3,
                approximateAgeYears = 12,
                primaryMaterial = ConstructionMaterial.REINFORCED_CONCRETE,
                roofShape = RoofShape.FLAT,
                use = BuildingUse.RESIDENTIAL,
                hasVerticalExpansion = Answer.NO,
                hasStructuralDrawings = Answer.YES,
                builtWithProfessionalSupervision = Answer.YES,
                hasFoundationInformation = Answer.YES,
                hasOpenGroundFloor = Answer.NO,
                history =
                    BuildingHistory(
                        damageNewOrGrowing = Answer.NO,
                        supportRemovedOrOpened = Answer.NO,
                        onSlopeCutOrFill = Answer.YES,
                        excavationOrLostGroundBeside = Answer.NO,
                        heavyLoadAdded = Answer.YES,
                        addedLoadIsOnAnUpperFloor = Answer.YES,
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
                demoPhoto("photo-facade", ElementType.FACADE, "sketch/facade-three"),
                demoPhoto("photo-column", ElementType.COLUMN, "sketch/column"),
                demoPhoto("photo-beam", ElementType.BEAM, "sketch/beam", EvidenceQuality.UNCLEAR),
                demoPhoto("photo-wall", ElementType.WALL, "sketch/wall"),
                demoPhoto("photo-joint", ElementType.JOINT, "sketch/joint"),
                demoPhoto("photo-neighbour", ElementType.ADJACENT_BUILDING, "sketch/neighbour"),
            ),
        observations =
            listOf(
                seenInPhoto(
                    id = "obs-tank",
                    indicator = StructuralIndicator.NON_STRUCTURAL_HAZARD,
                    element = ElementType.NON_STRUCTURAL,
                    photoId = "photo-facade",
                    region = PhotoRegion(0.56, 0.08, 0.72, 0.2),
                    description =
                        language.text(
                            english = "A water tank stands on a raised base at the edge of the roof.",
                            spanish = "Un tanque de agua está sobre una base elevada al borde del techo.",
                        ),
                ),
                seenInPhoto(
                    id = "obs-gap",
                    indicator = StructuralIndicator.POUNDING_GAP,
                    element = ElementType.ADJACENT_BUILDING,
                    photoId = "photo-neighbour",
                    region = PhotoRegion(0.46, 0.24, 0.51, 0.8),
                    description =
                        language.text(
                            english = "No gap is visible between this building and the next one.",
                            spanish = "No se ve separación entre este edificio y el vecino.",
                        ),
                ),
            ),
        interview =
            listOf(
                answered(
                    id = "q-site",
                    question =
                        language.text(
                            english =
                                "Is the building on a slope, at the edge of a cut in the ground, or on filled ground?",
                            spanish =
                                "¿El edificio está en una ladera, al borde de un corte del terreno o sobre relleno?",
                        ),
                    answer =
                        language.text(
                            english =
                                "It is on a hillside. The back of the lot was cut and the front was filled to " +
                                    "make it level.",
                            spanish =
                                "Está en una ladera. El fondo del lote se cortó y el frente se rellenó para nivelarlo.",
                        ),
                    ProfileField.ON_SLOPE_CUT_OR_FILL,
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
                            english = "We put a second water tank on the roof last year.",
                            spanish = "El año pasado pusimos un segundo tanque de agua en el techo.",
                        ),
                    ProfileField.HEAVY_LOAD_ADDED,
                    ProfileField.ADDED_LOAD_IS_ON_AN_UPPER_FLOOR,
                ),
            ),
        planSketch = demoPlan("##..", "##..", "####", "####"),
        planDrawing = slopePlanDrawing(language),
        confirmedPlan = slopeConfirmedPlan(language),
        appearance = slopeAppearance,
    )

/**
 * A two-storey concrete home with drawings, supervision, a known foundation, every photograph
 * usable and nothing observed. The rules produce no finding, which is a result too: the app does
 * not always raise something, and it still does not say that the home is safe.
 */
internal fun wellDocumentedIn(language: Language) =
    BuildingAssessment(
        id = "demo-well-documented",
        title =
            demoTitle(
                language,
                english = "Two-storey home with its papers in order",
                spanish = "Casa de dos pisos con sus papeles en regla",
            ),
        isDemo = true,
        planDrawing = tidyPlanDrawing(language),
        confirmedPlan = tidyConfirmedPlan(language),
        appearance = tidyAppearance,
        drawings = demoStructuralDrawings(),
        profile =
            BuildingProfile(
                storeys = 2,
                approximateAgeYears = 8,
                primaryMaterial = ConstructionMaterial.REINFORCED_CONCRETE,
                roofShape = RoofShape.FLAT,
                storeysAlike = Answer.YES,
                siteContext = SiteContext(floodsOrIsNearWater = Answer.NO),
                use = BuildingUse.RESIDENTIAL,
                hasVerticalExpansion = Answer.NO,
                hasStructuralDrawings = Answer.YES,
                builtWithProfessionalSupervision = Answer.YES,
                hasFoundationInformation = Answer.YES,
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
                    department = "Arequipa",
                    province = "Arequipa",
                    setting = GeographicSetting.HIGHLANDS,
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
        interview =
            listOf(
                answered(
                    id = "q-drawings",
                    question =
                        language.text(
                            english = "Do structural drawings of the home exist?",
                            spanish = "¿Existen planos estructurales de la casa?",
                        ),
                    answer =
                        language.text(
                            english = "Yes, an engineer drew them and visited the site while it was built.",
                            spanish = "Sí, un ingeniero los hizo y visitó la obra mientras se construía.",
                        ),
                    ProfileField.HAS_STRUCTURAL_DRAWINGS,
                    ProfileField.BUILT_WITH_PROFESSIONAL_SUPERVISION,
                ),
                answered(
                    id = "q-changes",
                    question =
                        language.text(
                            english = "Has anything been changed, added or removed since it was built?",
                            spanish = "¿Se cambió, se agregó o se quitó algo desde que se construyó?",
                        ),
                    answer =
                        language.text(
                            english = "No, it is as it was built.",
                            spanish = "No, está como se construyó.",
                        ),
                    ProfileField.SUPPORT_REMOVED_OR_OPENED,
                    ProfileField.HEAVY_LOAD_ADDED,
                ),
            ),
    )

/**
 * A case with one photograph nobody has reviewed and almost no answers. It ends at "insufficient
 * information": not knowing is never turned into a result.
 */
internal fun almostEmptyIn(language: Language) =
    BuildingAssessment(
        id = "demo-almost-empty",
        title =
            demoTitle(
                language,
                english = "A home we know almost nothing about",
                spanish = "Una casa de la que casi no se sabe nada",
            ),
        isDemo = true,
        evidence =
            listOf(
                demoPhoto(
                    "photo-facade",
                    ElementType.FACADE,
                    "sketch/facade-one",
                    EvidenceQuality.NOT_REVIEWED,
                ),
            ),
        interview =
            listOf(
                unanswered(
                    id = "q-material",
                    question =
                        language.text(
                            english = "What is the home mainly built of?",
                            spanish = "¿De qué está construida principalmente la casa?",
                        ),
                ),
                answered(
                    id = "q-storeys",
                    question =
                        language.text(
                            english = "How many storeys does it have?",
                            spanish = "¿Cuántos pisos tiene?",
                        ),
                    answer =
                        language.text(
                            english = "I am not sure, I have only seen it from the street.",
                            spanish = "No estoy seguro, solo la he visto desde la calle.",
                        ),
                ),
            ),
    )
