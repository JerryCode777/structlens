package io.github.jerrycode777.structlens.features.game.scene3d

import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.GridNode
import io.github.jerrycode777.structlens.core.game.NodeShift
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.nodesIn
import io.github.jerrycode777.structlens.core.game.positionOf
import io.github.jerrycode777.structlens.features.building.scene3d.P2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The game's building as solids for the 3D view, made from the level's grid and the parts on it: a
 * column, a beam or a brace as a bar between the nodes it runs between, a wall or a slab as a panel
 * on its four corners, the weight on a floor as blocks of furniture, and the ground under it all.
 *
 * The game counts in cells along X and Y in plan, with z up. The view has y up and z towards the
 * viewer, so plan Y runs away from the viewer: the front of the building, its Y = 0 side, faces the
 * camera at the start.
 */

/**
 * The scene of [build] in [level]: the level's own parts and the player's. With [run], every node
 * stands where the test left it, its movement drawn [exaggeration] times larger, as the 2D stage
 * says it does; without one, or with a run that has no steps yet, the building is drawn as built.
 * [windAxis], while a wind step plays, is the way the flag blows out.
 */
internal fun buildingScene(
    level: BuildingLevel,
    build: BuildingBuild,
    run: BuildingRun? = null,
    exaggeration: Float = 1f,
    windAxis: Axis? = null,
): GameScene {
    val grid = level.grid
    val shifts: Map<GridNode, NodeShift> = run?.finalShifts.orEmpty().associateBy { it.at }

    fun at(node: GridNode): P3 {
        val rest = grid.positionOf(node)
        val shift = shifts[node]
        val dx = (shift?.dx ?: 0.0) * exaggeration
        val dy = (shift?.dy ?: 0.0) * exaggeration
        val dz = (shift?.dz ?: 0.0) * exaggeration
        return P3((rest.x + dx).toFloat(), (rest.z + dz).toFloat(), -(rest.y + dy).toFloat())
    }
    val solids = mutableListOf<GameSolid>()
    solids += worldOf(level, windAxis)
    val given = level.given.map { it.id }.toSet()
    for (part in level.given + build.parts) {
        val nodes = part.nodesIn(grid).map(::at)
        val isGiven = part.id in given
        solids +=
            when (part) {
                is BuildingPart.Column -> {
                    GameSolid.Bar(
                        part.id,
                        SolidKind.COLUMN,
                        nodes[0],
                        nodes[1],
                        sideOf(part.type),
                        isGiven,
                    )
                }

                is BuildingPart.Beam -> {
                    GameSolid.Bar(
                        part.id,
                        SolidKind.BEAM,
                        nodes[0],
                        nodes[1],
                        sideOf(part.type),
                        isGiven,
                    )
                }

                is BuildingPart.Brace -> {
                    GameSolid.Bar(part.id, SolidKind.BRACE, nodes[0], nodes[1], BRACE, isGiven)
                }

                is BuildingPart.Wall -> {
                    GameSolid.Panel(part.id, SolidKind.WALL, nodes, WALL, isGiven)
                }

                is BuildingPart.Slab -> {
                    GameSolid.Panel(part.id, SolidKind.SLAB, seated(nodes), SLAB, isGiven)
                }
            }
    }
    // A shop front the client keeps open: a pane of glass in each such bay, set in from the frame
    // around it. It belongs to no part, so a tap goes through it to the frame.
    for (open in level.keepOpen) {
        val corners = BuildingPart.Wall("", open.line, open.bay, open.storey).nodesIn(grid).map(::at)
        val middle =
            P3(
                corners
                    .map {
                        it.x
                    }.average()
                    .toFloat(),
                corners.map { it.y }.average().toFloat(),
                corners.map { it.z }.average().toFloat(),
            )
        val inset =
            corners.map {
                P3(
                    middle.x + (it.x - middle.x) * GLASS_SPAN,
                    middle.y + (it.y - middle.y) * GLASS_SPAN,
                    middle.z + (it.z - middle.z) * GLASS_SPAN,
                )
            }
        solids += GameSolid.Panel(null, SolidKind.GLASS, inset, GLASS)
    }
    // The weight a floor carries, as furniture standing on each slab it bears on: the whole floor, or only
    // the bays the load names.
    val loads = level.loads.filter { it.dead > 0.0 }
    for (slab in (level.given + build.parts).filterIsInstance<BuildingPart.Slab>()) {
        if (loads.none { it.level == slab.level && (it.bays == null || slab.bay in it.bays) }) continue
        solids += furnitureOn(seated(slab.nodesIn(grid).map(::at)))
    }
    return GameScene(solids, envelopeOf(level))
}

/**
 * What the camera frames in [level]: the whole volume of its grid, from the ground to its top floor, so
 * that the building fills the picture before a part is placed and does not jump while it is built.
 */
internal fun envelopeOf(level: BuildingLevel): List<P3> {
    val width =
        level.grid.xs
            .last()
            .toFloat()
    val depth =
        level.grid.ys
            .last()
            .toFloat()
    // Up to what stands on the top floor, so the furniture there is not cut off.
    val top = level.grid.heightOf(level.grid.levels).toFloat() + SLAB + CRATE * 2
    return listOf(0f, top).flatMap { y ->
        listOf(P3(0f, y, 0f), P3(width, y, 0f), P3(width, y, -depth), P3(0f, y, -depth))
    }
}

/**
 * The site around a building of [level]: the cut ground it stands in, a footing wherever a column may
 * stand on the ground, the tree beside it and, where the level has wind, the flag, out along [windAxis],
 * or along the level's first wind when none blows now. A few dozen faces;
 * the sky, the hills and the grass to the horizon are drawn flat behind them.
 */
internal fun worldOf(
    level: BuildingLevel,
    windAxis: Axis? = null,
): List<GameSolid> {
    val grid = level.grid
    val width = grid.xs.last().toFloat()
    val depth = grid.ys.last().toFloat()
    val world = mutableListOf(groundOf(level))
    for (node in level.foundations) {
        val x = grid.xs[node.i].toFloat()
        val z = -grid.ys[node.j].toFloat()
        world +=
            GameSolid.Block(
                null,
                SolidKind.FOOTING,
                listOf(
                    P2(x - FOOTING, z - FOOTING),
                    P2(x + FOOTING, z - FOOTING),
                    P2(x + FOOTING, z + FOOTING),
                    P2(x - FOOTING, z + FOOTING),
                ),
                -FOOTING_DEEP,
                FOOTING_HIGH,
            )
    }
    // The tree, on the grass behind the site's left corner, where the camera sees it beside the building.
    val treeX = -TREE_AWAY
    val treeZ = -depth - MARGIN - TREE_AWAY
    world += GameSolid.Bar(null, SolidKind.TRUNK, P3(treeX, 0f, treeZ), P3(treeX, TRUNK_TALL, treeZ), TRUNK_WIDE)
    // Three layers, each narrower than the one under it, the middle one set a little off: a round crown.
    world += crown(treeX, treeZ, TRUNK_TALL * CROWN_LOW, TRUNK_TALL + CROWN_SIDE * 0.5f, CROWN_SIDE * 0.8f)
    world +=
        crown(
            treeX + CROWN_OFF,
            treeZ - CROWN_OFF,
            TRUNK_TALL + CROWN_SIDE * 0.5f,
            TRUNK_TALL + CROWN_SIDE * 1.1f,
            CROWN_SIDE,
        )
    world += crown(treeX, treeZ, TRUNK_TALL + CROWN_SIDE * 1.1f, TRUNK_TALL + CROWN_SIDE * 1.6f, CROWN_SIDE * 0.55f)
    // The flag, on the grass behind the site's right corner, only where the level has wind; it blows out
    // along the wind.
    if (level.wind > 0.0) {
        val poleX = width + FLAG_AWAY
        val poleZ = -depth - MARGIN - FLAG_BACK
        world += GameSolid.Bar(null, SolidKind.TRUNK, P3(poleX, 0f, poleZ), P3(poleX, POLE_TALL, poleZ), POLE_WIDE)
        val alongX = (windAxis ?: level.windAlong.firstOrNull()) != Axis.Y
        val outX = if (alongX) FLAG_LONG else 0f
        val outZ = if (alongX) 0f else -FLAG_LONG
        val top = POLE_TALL - POLE_WIDE
        val low = top - FLAG_WIDE
        world +=
            GameSolid.Panel(
                null,
                SolidKind.FLAG,
                listOf(
                    P3(poleX, top, poleZ),
                    P3(poleX + outX, top, poleZ + outZ),
                    P3(poleX + outX, low, poleZ + outZ),
                    P3(poleX, low, poleZ),
                ),
                FLAG_THICK,
            )
    }
    return world
}

/** One layer of the tree's crown: an eight-sided block round ([x], [z]), so the crown reads round, not as a cube. */
private fun crown(
    x: Float,
    z: Float,
    y0: Float,
    y1: Float,
    half: Float,
) = GameSolid.Block(
    null,
    SolidKind.CROWN,
    (0 until CROWN_SIDES).map { side ->
        val angle = (side + HALF_TURN) * 2 * PI.toFloat() / CROWN_SIDES
        P2(x + half * cos(angle), z + half * sin(angle))
    },
    y0,
    y1,
)

/**
 * The corners of a slab on the nodes [corners], raised to lie on the beams: its underside at the top of
 * the thickest beam, not through them, where the beams in front would hide it. The furniture stands on it.
 */
internal fun seated(corners: List<P3>): List<P3> = corners.map { it.copy(y = it.y + SEAT) }

/** The ground under [level], a little wider than its grid on every side. */
internal fun groundOf(level: BuildingLevel): GameSolid {
    val width =
        level.grid.xs
            .last()
            .toFloat()
    val depth =
        level.grid.ys
            .last()
            .toFloat()
    return GameSolid.Block(
        null,
        SolidKind.GROUND,
        listOf(
            P2(-MARGIN, MARGIN),
            P2(width + MARGIN, MARGIN),
            P2(width + MARGIN, -depth - MARGIN),
            P2(-MARGIN, -depth - MARGIN),
        ),
        -GROUND,
        0f,
    )
}

/** The furniture standing on a slab whose corners are [corners]: blocks in a row across its middle. */
internal fun furnitureOn(corners: List<P3>): List<GameSolid> {
    val floor = corners.maxOf { it.y } + SLAB / 2
    val x0 = corners.minOf { it.x }
    val x1 = corners.maxOf { it.x }
    val z0 = corners.minOf { it.z }
    val z1 = corners.maxOf { it.z }
    return (0 until FURNITURE_PER_SLAB).map { item ->
        val cx = x0 + (x1 - x0) * (item + 1) / (FURNITURE_PER_SLAB + 1)
        val cz = (z0 + z1) / 2
        GameSolid.Block(
            null,
            SolidKind.FURNITURE,
            listOf(
                P2(cx - CRATE, cz - CRATE),
                P2(cx + CRATE, cz - CRATE),
                P2(cx + CRATE, cz + CRATE),
                P2(
                    cx - CRATE,
                    cz + CRATE,
                ),
            ),
            floor,
            floor + CRATE * 2,
        )
    }
}

/** The highest share of its strength each part reached in [run], by id: what the view colours after a test. */
internal fun usesOf(run: BuildingRun?): Map<String, Float> {
    val most = mutableMapOf<String, Float>()
    for (step in run?.steps.orEmpty()) {
        for ((id, use) in step.use) most[id] = maxOf(most[id] ?: 0f, use.toFloat())
    }
    return most
}

/** How thick a part of [type] is drawn: a heavy part thicker than a light one. Not to scale. */
internal fun sideOf(type: PartType): Float = if (type.name.startsWith("HEAVY")) HEAVY else LIGHT

internal const val MARGIN = 1.5f
internal const val GROUND = 0.4f
private const val LIGHT = 0.3f
private const val HEAVY = 0.42f
internal const val BRACE = 0.16f
internal const val WALL = 0.24f
internal const val SLAB = 0.2f

/** How far a slab's middle stands above its nodes: half the thickest beam, and half the slab. */
private const val SEAT = HEAVY / 2 + SLAB / 2
private const val GLASS = 0.06f
private const val FOOTING = 0.34f
private const val FOOTING_DEEP = 0.1f
private const val FOOTING_HIGH = 0.12f
private const val TREE_AWAY = 1.2f
private const val TRUNK_TALL = 2.2f
private const val TRUNK_WIDE = 0.3f
private const val CROWN_LOW = 0.6f
private const val CROWN_SIDE = 1.0f
private const val CROWN_SIDES = 8
private const val CROWN_OFF = 0.15f

/** Half a side's turn, so a flat face, not a corner, looks at the camera. */
private const val HALF_TURN = 0.5f
private const val FLAG_AWAY = 0.8f
private const val FLAG_BACK = 2.4f
private const val POLE_TALL = 2.6f
private const val POLE_WIDE = 0.1f
private const val FLAG_LONG = 0.9f
private const val FLAG_WIDE = 0.5f
private const val FLAG_THICK = 0.05f

/** How much of its bay a pane of glass fills, so it stands clear of the columns and beam around it. */
private const val GLASS_SPAN = 0.86f
internal const val CRATE = 0.28f
internal const val FURNITURE_PER_SLAB = 2
