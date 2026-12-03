package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.DeclaredLength
import io.github.jerrycode777.structlens.core.domain.DeclaredLengthSource
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.ProposedOpening
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallFinish
import io.github.jerrycode777.structlens.core.domain.WallKind

/**
 * Homes made up for the tests of the 3D model: plans with everything a plan can hold, which the
 * demo cases do not have. Synthetic, and marked as demo data so the model labels them as such.
 */
internal object ModelFixtures {
    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private fun plan(
        outline: List<PlanPoint>,
        interior: List<Pair<PlanPoint, PlanPoint>> = emptyList(),
        openings: List<ProposedOpening> = emptyList(),
        columns: List<PlanPoint> = emptyList(),
        front: PlanPoint? = p(0.5, 0.95),
    ): ConfirmedPlan {
        val exterior =
            outline.indices.map {
                ProposedWall(
                    outline[it],
                    outline[(it + 1) % outline.size],
                    WallKind.EXTERIOR,
                )
            }
        val proposal =
            PlanProposal(
                outline = outline,
                walls = exterior + interior.map { (a, b) -> ProposedWall(a, b, WallKind.INTERIOR) },
                openings = openings,
                columns = columns,
            )
        return ConfirmedPlan(proposal, PlanProposer.OWNER_EDIT, front)
    }

    private fun home(
        id: String,
        storeys: Int?,
        material: ConstructionMaterial,
        plan: ConfirmedPlan,
    ) = BuildingAssessment(
        id = id,
        title = "Home (synthetic)",
        profile = BuildingProfile(storeys = storeys, primaryMaterial = material),
        isDemo = true,
        confirmedPlan = plan,
    )

    private val lOutline = listOf(p(0.0, 0.0), p(0.62, 0.0), p(0.62, 0.26), p(1.0, 0.26), p(1.0, 0.72), p(0.0, 0.72))

    /** An L-shaped brick home of two storeys: doors, windows, rooms and a column at every corner. */
    val familyHome: BuildingAssessment =
        home(
            id = "fixture-family",
            storeys = 2,
            material = ConstructionMaterial.CONFINED_MASONRY,
            plan =
                plan(
                    outline = lOutline,
                    interior =
                        listOf(
                            p(0.62, 0.26) to p(0.62, 0.72),
                            p(0.0, 0.4) to p(0.62, 0.4),
                            p(0.3, 0.0) to p(0.3, 0.4),
                        ),
                    openings =
                        listOf(
                            // Back wall, the step, the right side, then the front and the left side.
                            ProposedOpening(0, 0.15, 0.4, OpeningKind.WINDOW),
                            ProposedOpening(0, 0.6, 0.85, OpeningKind.WINDOW),
                            ProposedOpening(2, 0.25, 0.75, OpeningKind.WINDOW),
                            ProposedOpening(3, 0.25, 0.7, OpeningKind.WINDOW),
                            ProposedOpening(4, 0.08, 0.26, OpeningKind.WINDOW),
                            ProposedOpening(4, 0.46, 0.56, OpeningKind.DOOR),
                            ProposedOpening(4, 0.7, 0.9, OpeningKind.WINDOW),
                            ProposedOpening(5, 0.2, 0.42, OpeningKind.WINDOW),
                            ProposedOpening(5, 0.62, 0.84, OpeningKind.UNKNOWN),
                            ProposedOpening(6, 0.4, 0.6, OpeningKind.DOOR),
                            ProposedOpening(7, 0.3, 0.48, OpeningKind.DOOR),
                            ProposedOpening(8, 0.5, 0.75, OpeningKind.DOOR),
                        ),
                    columns = lOutline + listOf(p(0.62, 0.72), p(0.62, 0.4), p(0.0, 0.4), p(0.3, 0.0)),
                ),
        )

    private val rectangle = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.62), p(0.0, 0.62))

    /** A one-storey adobe house: thick-looking walls, small windows, one room divided in two. */
    val adobeHouse: BuildingAssessment =
        home(
            id = "fixture-adobe",
            storeys = 1,
            material = ConstructionMaterial.ADOBE,
            plan =
                plan(
                    outline = rectangle,
                    interior = listOf(p(0.55, 0.0) to p(0.55, 0.62)),
                    openings =
                        listOf(
                            ProposedOpening(0, 0.2, 0.34, OpeningKind.WINDOW),
                            ProposedOpening(1, 0.38, 0.6, OpeningKind.WINDOW),
                            ProposedOpening(2, 0.18, 0.3, OpeningKind.WINDOW),
                            ProposedOpening(2, 0.52, 0.62, OpeningKind.DOOR),
                            ProposedOpening(2, 0.74, 0.88, OpeningKind.WINDOW),
                            ProposedOpening(4, 0.4, 0.62, OpeningKind.DOOR),
                        ),
                ),
        )

    /** Three storeys of concrete over a shop: a wide opening on the street and columns in a grid. */
    val overAShop: BuildingAssessment =
        home(
            id = "fixture-shop",
            storeys = 3,
            material = ConstructionMaterial.REINFORCED_CONCRETE,
            plan =
                plan(
                    outline = rectangle,
                    interior = listOf(p(0.0, 0.3) to p(1.0, 0.3), p(0.5, 0.0) to p(0.5, 0.3)),
                    openings =
                        listOf(
                            ProposedOpening(0, 0.1, 0.3, OpeningKind.WINDOW),
                            ProposedOpening(0, 0.65, 0.9, OpeningKind.WINDOW),
                            ProposedOpening(2, 0.08, 0.92, OpeningKind.WIDE_OPENING),
                            ProposedOpening(4, 0.15, 0.3, OpeningKind.DOOR),
                            ProposedOpening(4, 0.6, 0.75, OpeningKind.DOOR),
                        ),
                    columns =
                        listOf(0.0, 0.5, 1.0).flatMap { x -> listOf(0.0, 0.3, 0.62).map { y -> p(x, y) } },
                ),
        )

    /** A timber home of two storeys whose material is all that sets it apart. */
    val timberHome: BuildingAssessment =
        adobeHouse.copy(
            id = "fixture-timber",
            profile = BuildingProfile(storeys = 2, primaryMaterial = ConstructionMaterial.TIMBER),
        )

    /** A home whose owner drew the plan and declared neither storeys nor material. */
    val undeclared: BuildingAssessment = familyHome.copy(id = "fixture-undeclared", profile = BuildingProfile())

    /** The family home with the colours of the real house: plastered and painted walls, a blue door, dark frames. */
    val paintedHome: BuildingAssessment =
        familyHome.copy(
            id = "fixture-painted",
            appearance =
                BuildingAppearance(
                    wallColour = AppearanceColour.chosenByOwner(0xE9C46A),
                    roofColour = AppearanceColour.chosenByOwner(0x8C3F2E),
                    doorColour = AppearanceColour.chosenByOwner(0x2F4B6E),
                    windowFrameColour = AppearanceColour.chosenByOwner(0x3B3B3B),
                    wallFinish = AppearanceFinish.chosenByOwner(WallFinish.PAINTED),
                ),
        )

    /** The adobe house with a wall its owner measured: 9 m along the front, so the plan has a real size. */
    val measuredHouse: BuildingAssessment =
        adobeHouse.copy(
            id = "fixture-measured",
            confirmedPlan =
                adobeHouse.confirmedPlan?.copy(
                    declaredLengths =
                        listOf(
                            DeclaredLength(p(0.0, 0.62), p(1.0, 0.62), 9.0, DeclaredLengthSource.MEASURE_LINE),
                        ),
                ),
        )

    val all: List<Pair<String, BuildingAssessment>> =
        listOf(
            "family" to familyHome,
            "adobe" to adobeHouse,
            "shop" to overAShop,
            "timber" to timberHome,
            "undeclared" to undeclared,
            "painted" to paintedHome,
            "measured" to measuredHouse,
        )
}
