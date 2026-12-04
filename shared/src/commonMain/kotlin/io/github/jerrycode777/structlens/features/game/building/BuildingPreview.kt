package io.github.jerrycode777.structlens.features.game.building

import io.github.jerrycode777.structlens.core.game.BuildingGrid
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.StarRule
import io.github.jerrycode777.structlens.core.game.StoreyLoad

/**
 * A site to try the plan editor on until core brings the building levels: two bays by one, two
 * storeys, a foundation at every crossing. It is not a level of the game: it gives no stars and no
 * place on the map, and it goes when the real ones come.
 */
internal val PreviewBuildingSite: BuildingLevel =
    BuildingGrid(xs = listOf(0, 3, 6), ys = listOf(0, 4), storeys = listOf(3, 3)).let { grid ->
        BuildingLevel(
            id = "building-preview",
            number = 0,
            grid = grid,
            foundations = grid.xs.indices.flatMap { i -> grid.ys.indices.map { j -> PlanNode(i, j) } },
            loads = listOf(StoreyLoad(level = 1, dead = 4.0, people = 2.0), StoreyLoad(level = 2, dead = 3.0)),
            allowed =
                setOf(
                    PartType.LIGHT_COLUMN,
                    PartType.HEAVY_COLUMN,
                    PartType.LIGHT_BEAM,
                    PartType.HEAVY_BEAM,
                    PartType.WALL,
                    PartType.BRACE,
                ),
            budget = 2_000,
            stars = StarRule(thriftyCost = 1_500, calmUse = 0.6),
            scored = false,
        )
    }
