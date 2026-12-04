package io.github.jerrycode777.structlens.features.game.scene3d

import io.github.jerrycode777.structlens.features.building.scene3d.P2

/**
 * Scenes of the game's building made by hand, until the game's own model gives them: a frame of
 * [baysX] by [baysZ] bays and [storeys] storeys, with a brick wall, a brace and furniture.
 */
internal object GameSceneFixtures {
    const val BAY = 2f
    const val STOREY = 2f
    private const val COLUMN = 0.3f
    private const val BEAM = 0.28f
    private const val SLAB = 0.16f
    private const val WALL = 0.22f

    fun columnId(
        x: Int,
        z: Int,
        storey: Int,
    ) = "c-$x-$z-$storey"

    fun frame(
        baysX: Int = 2,
        baysZ: Int = 1,
        storeys: Int = 2,
        withWall: Boolean = true,
        withBrace: Boolean = true,
        furniturePerBay: Int = 1,
    ): GameScene {
        val solids = mutableListOf<GameSolid>()
        val width = baysX * BAY
        val depth = baysZ * BAY

        fun rect(
            x0: Float,
            z0: Float,
            x1: Float,
            z1: Float,
        ) = listOf(P2(x0, z0), P2(x1, z0), P2(x1, z1), P2(x0, z1))
        solids += GameSolid.Block(null, SolidKind.GROUND, rect(-1f, -1f, width + 1f, depth + 1f), -0.3f, 0f)
        for (storey in 0 until storeys) {
            val y0 = storey * STOREY
            val y1 = y0 + STOREY
            for (x in 0..baysX) {
                for (z in 0..baysZ) {
                    val cx = x * BAY
                    val cz = z * BAY
                    solids +=
                        GameSolid.Block(
                            columnId(x, z, storey),
                            SolidKind.COLUMN,
                            rect(cx - COLUMN / 2, cz - COLUMN / 2, cx + COLUMN / 2, cz + COLUMN / 2),
                            y0,
                            y1 - BEAM,
                        )
                }
            }
            // Beams along x and along z at the top of the storey.
            for (z in 0..baysZ) {
                for (x in 0 until baysX) {
                    solids +=
                        GameSolid.Block(
                            "bx-$x-$z-$storey",
                            SolidKind.BEAM,
                            rect(
                                x * BAY - COLUMN / 2,
                                z * BAY - BEAM / 2,
                                (x + 1) * BAY + COLUMN / 2,
                                z * BAY + BEAM / 2,
                            ),
                            y1 - BEAM,
                            y1,
                        )
                }
            }
            for (x in 0..baysX) {
                for (z in 0 until baysZ) {
                    solids +=
                        GameSolid.Block(
                            "bz-$x-$z-$storey",
                            SolidKind.BEAM,
                            rect(
                                x * BAY - BEAM / 2,
                                z * BAY + COLUMN / 2,
                                x * BAY + BEAM / 2,
                                (z + 1) * BAY - COLUMN / 2,
                            ),
                            y1 - BEAM,
                            y1,
                        )
                }
            }
            // A slab over every bay, and furniture standing on the floor below it.
            for (x in 0 until baysX) {
                for (z in 0 until baysZ) {
                    solids +=
                        GameSolid.Block(
                            "s-$x-$z-$storey",
                            SolidKind.SLAB,
                            rect(
                                x * BAY + BEAM / 2,
                                z * BAY + BEAM / 2,
                                (x + 1) * BAY - BEAM / 2,
                                (z + 1) * BAY - BEAM / 2,
                            ),
                            y1 - SLAB,
                            y1,
                        )
                    repeat(furniturePerBay) { item ->
                        val fx = x * BAY + 0.5f + item * 0.6f
                        val fz = z * BAY + 0.6f
                        solids +=
                            GameSolid.Block(
                                null,
                                SolidKind.FURNITURE,
                                rect(fx, fz, fx + 0.45f, fz + 0.45f),
                                y0,
                                y0 + 0.4f,
                            )
                    }
                }
            }
            if (withWall && storey == 0) {
                solids +=
                    GameSolid.Block(
                        "w-back",
                        SolidKind.WALL,
                        rect(COLUMN / 2, depth - WALL / 2, BAY - COLUMN / 2, depth + WALL / 2),
                        y0,
                        y1 - BEAM,
                    )
            }
            if (withBrace && storey == 0) {
                solids += GameSolid.Bar("brace", SolidKind.BRACE, P3(BAY, y0, 0f), P3(2 * BAY, y1 - BEAM, 0f), 0.14f)
            }
        }
        return GameScene(solids)
    }

    /** The most a level of the game could ask: a site at its widest and tallest, every bay furnished. */
    fun largest(): GameScene = frame(baysX = 6, baysZ = 3, storeys = 4, furniturePerBay = 2)
}
