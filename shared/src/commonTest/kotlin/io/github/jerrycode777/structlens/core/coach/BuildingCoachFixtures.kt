package io.github.jerrycode777.structlens.core.coach

import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hint
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.hints
import io.github.jerrycode777.structlens.core.coach.GameCoachFixtures.story
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FrameLine
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanBay
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.StoreyLoad
import io.github.jerrycode777.structlens.core.game.simulateBuilding

/**
 * A small whole building for the coach's panel: one bay 4 along X by 2 along Y, four heavy columns, a
 * beam on each X line and its slab, under a floor heavy enough that light beams break.
 */
object BuildingCoachFixtures {
    private val grid = BuildingGrid(listOf(0, 4), listOf(0, 2), listOf(3))

    val level =
        BuildingLevel(
            id = "coach-building",
            number = 13,
            grid = grid,
            foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
            loads = listOf(StoreyLoad(1, 30.0, people = 2.0)),
            allowed = PartType.entries.toSet(),
            budget = 10_000,
            stars = StarRule(thriftyCost = 10_000, calmUse = 0.9),
        )

    private fun build(beams: PartType) =
        BuildingBuild(
            listOf(
                BuildingPart.Column("c00", PlanNode(0, 0), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c10", PlanNode(1, 0), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c01", PlanNode(0, 1), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Column("c11", PlanNode(1, 1), 0, PartType.HEAVY_COLUMN),
                BuildingPart.Beam("front", FrameLine(Axis.X, 0), 0, 1, beams),
                BuildingPart.Beam("back", FrameLine(Axis.X, 1), 0, 1, beams),
                BuildingPart.Slab("slab", PlanBay(0, 0), 1, SlabType.THIN_SLAB),
            ),
        )

    /** Light beams: one of them breaks under the floor. */
    val failing = build(PartType.LIGHT_BEAM)
    val failedRun = simulateBuilding(level, failing)

    /** The part that broke first. */
    val broke: String = checkNotNull(failedRun.firstBreak).partId

    /** Heavy beams: another build, and another test. */
    val other = build(PartType.HEAVY_BEAM)
    val otherRun = simulateBuilding(level, other)

    /** What a model that read the failed test well would send. */
    val goodCall =
        hints(
            listOf(
                hint("WHAT_HAPPENED", "The beam under the floor was bent until it broke.", broke),
                hint("WHERE_TO_LOOK", "Look at the two columns at the front.", "c00", "c10"),
                hint("WHAT_TO_TRY", "Try a deeper beam where it broke.", broke),
            ),
            listOf(story(0, "Under the weight alone the beam was already past what it can take.", broke)),
        )
}
