package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.features.plan.freehand.CanvasView
import kotlin.math.max
import kotlin.math.sin

/*
 * What a test loads a building with, drawn: the furniture on its floors, the people who come in,
 * and the wind from the left with a tree and a flag that show it. The engine decides how much of
 * each there is and when (RunStep.live, RunStep.wind); these are only their pictures, our own, and
 * nobody in them is ever shown hurt: before a building falls they leave.
 */

/** The pieces of furniture a floor carries, one per cell, chosen by the cell's place. */
internal enum class Furniture { SOFA, TABLE, SHELF, BED }

/** The piece of furniture on the cell of a floor at ([x], [y]): the same one every time. */
internal fun furnitureAt(
    x: Int,
    y: Int,
): Furniture = Furniture.entries[(x * FURNITURE_MIX_X + y * FURNITURE_MIX_Y).mod(Furniture.entries.size)]

/** A piece of furniture standing on [foot], in a cell [cell] pixels wide: a silhouette in the colour of a weight. */
internal fun DrawScope.drawFurniture(
    kind: Furniture,
    foot: Offset,
    cell: Float,
    colors: GameColors,
    alpha: Float = 1f,
) {
    val fill = colors.load.copy(alpha = alpha)
    val ink = colors.ink.copy(alpha = alpha)
    val line = max(1.2f, cell * LINE)
    val w = cell * WIDE
    val left = foot.x - w / 2

    fun box(
        x: Float,
        top: Float,
        width: Float,
        height: Float,
    ) {
        drawRoundRect(fill, Offset(x, top), Size(width, height), CornerRadius(cell * ROUND))
        drawRoundRect(ink, Offset(x, top), Size(width, height), CornerRadius(cell * ROUND), style = Stroke(line))
    }
    when (kind) {
        Furniture.SOFA -> {
            box(left, foot.y - cell * 0.24f, w, cell * 0.12f)
            box(left, foot.y - cell * 0.12f, w, cell * 0.12f)
            box(left - cell * 0.03f, foot.y - cell * 0.18f, cell * 0.07f, cell * 0.18f)
            box(left + w - cell * 0.04f, foot.y - cell * 0.18f, cell * 0.07f, cell * 0.18f)
        }

        Furniture.TABLE -> {
            box(left, foot.y - cell * 0.2f, w, cell * 0.05f)
            drawLine(
                ink,
                Offset(left + cell * 0.05f, foot.y - cell * 0.15f),
                Offset(left + cell * 0.05f, foot.y),
                line * 1.6f,
            )
            drawLine(
                ink,
                Offset(left + w - cell * 0.05f, foot.y - cell * 0.15f),
                Offset(left + w - cell * 0.05f, foot.y),
                line * 1.6f,
            )
        }

        Furniture.SHELF -> {
            val shelf = cell * 0.24f
            box(foot.x - shelf / 2, foot.y - cell * 0.42f, shelf, cell * 0.42f)
            for (i in 1..2) {
                val y = foot.y - cell * 0.42f + cell * 0.14f * i
                drawLine(ink, Offset(foot.x - shelf / 2, y), Offset(foot.x + shelf / 2, y), line)
            }
        }

        Furniture.BED -> {
            box(left, foot.y - cell * 0.1f, w, cell * 0.1f)
            box(left, foot.y - cell * 0.22f, cell * 0.06f, cell * 0.22f)
            drawRoundRect(
                colors.button.copy(alpha = alpha),
                Offset(left + cell * 0.08f, foot.y - cell * 0.15f),
                Size(cell * 0.14f, cell * 0.05f),
                CornerRadius(cell * ROUND),
            )
        }
    }
}

/**
 * A person standing on [foot]: a little figure a quarter of a storey tall, with a head, a body,
 * two arms and two legs, in the colour of [seed]. [stride] from 0 to 1 swings their legs and arms
 * as they walk.
 */
internal fun DrawScope.drawPerson(
    foot: Offset,
    cell: Float,
    seed: Int,
    stride: Float,
    colors: GameColors,
) {
    val tall = cell * PERSON
    val line = max(1.4f, tall * LIMB)
    val coat = PEOPLE[seed.mod(PEOPLE.size)]
    val legs = PEOPLE_LEGS[(seed / PEOPLE.size).mod(PEOPLE_LEGS.size)]
    val swing = sin(stride * TAU) * tall * 0.12f
    val hip = Offset(foot.x, foot.y - tall * 0.45f)
    val shoulder = Offset(foot.x, foot.y - tall * 0.78f)
    val head = Offset(foot.x, foot.y - tall * 0.9f)
    // Legs, outlined, then the body over them, then the arms in front, then the head.
    for (side in listOf(-1f, 1f)) {
        val toe = Offset(foot.x + side * tall * 0.07f + swing * side, foot.y)
        drawLine(colors.ink, hip, toe, line * 2.2f, StrokeCap.Round)
        drawLine(legs, hip, toe, line * 1.3f, StrokeCap.Round)
    }
    drawLine(colors.ink, hip, shoulder, tall * TORSO + line, StrokeCap.Round)
    drawLine(coat, hip, shoulder, tall * TORSO, StrokeCap.Round)
    for (side in listOf(-1f, 1f)) {
        val hand = Offset(shoulder.x + side * tall * 0.16f - swing * side * 0.6f, shoulder.y + tall * 0.27f)
        drawLine(colors.ink, shoulder + Offset(side * tall * 0.07f, 0f), hand, line * 1.8f, StrokeCap.Round)
        drawLine(coat, shoulder + Offset(side * tall * 0.07f, 0f), hand, line * 0.9f, StrokeCap.Round)
    }
    drawCircle(colors.ink, tall * HEAD + line * 0.6f, head)
    drawCircle(SKIN, tall * HEAD, head)
}

/**
 * The wind on the site: a tree at its left and a flag at its right, bending away from the left by
 * [share] of the level's wind, streaks across the sky and a few leaves on the wind. [seconds] moves
 * the streaks and the leaves; at zero wind there are none and the tree and flag stand still.
 */
internal fun DrawScope.drawWindScene(
    level: GameLevel,
    view: CanvasView,
    share: Float,
    seconds: Float,
    moving: Boolean,
    colors: GameColors,
) {
    val cell = view.scale
    val lean = share.coerceIn(0f, 1f)
    // The tree, left of the site: a trunk that bends and a crown that is blown over.
    val root = view.cell(-TREE_OFF, 0f)
    val top = view.cell(-TREE_OFF + lean * TREE_LEAN, TREE_TALL)
    val trunk = Path()
    trunk.moveTo(root.x, root.y)
    trunk.quadraticTo(root.x, (root.y + top.y) / 2, top.x, top.y)
    drawPath(trunk, colors.ink, style = Stroke(cell * TRUNK + 3f, cap = StrokeCap.Round))
    drawPath(trunk, TRUNK_COLOUR, style = Stroke(cell * TRUNK, cap = StrokeCap.Round))
    for ((dx, dy, r) in CROWN) {
        val at = top + Offset(cell * (dx + lean * 0.12f), -cell * dy)
        drawCircle(colors.ink, cell * r + 2f, at)
    }
    for ((dx, dy, r) in CROWN) drawCircle(colors.grass, cell * r, top + Offset(cell * (dx + lean * 0.12f), -cell * dy))
    // The flag, right of the site, only where the level has wind: hanging at rest, straight out in a full blow.
    if (level.wind <= 0.0) return
    // The flag, right of the site: hanging down without wind, straight out in a full one.
    val pole = view.cell(level.width + FLAG_OFF, 0f)
    val head = view.cell(level.width + FLAG_OFF, FLAG_TALL)
    drawLine(colors.ink, pole, head, max(2f, cell * POLE), StrokeCap.Round)
    val flutter = if (moving && lean > 0f) sin(seconds * FLUTTER) * cell * 0.04f * lean else 0f
    val out = cell * FLAG_LONG
    val droop = cell * FLAG_LONG * (1f - lean)
    val flag = Path()
    flag.moveTo(head.x, head.y)
    flag.lineTo(head.x + out * lean, head.y + droop + flutter)
    flag.lineTo(head.x + out * lean, head.y + droop + cell * FLAG_WIDE + flutter)
    flag.lineTo(head.x, head.y + cell * FLAG_WIDE)
    flag.close()
    drawPath(flag, colors.action)
    drawPath(flag, colors.ink, style = Stroke(max(1.2f, cell * LINE)))
    if (!moving || lean <= 0f) return
    // Streaks and leaves, from the left, faster as it blows harder.
    val speed = cell * (STREAK_SPEED * lean)
    for (i in 0 until STREAKS) {
        val y = size.height * (STREAK_TOP + STREAK_SPAN * ((i * GOLDEN) % 1f))
        val length = cell * (0.5f + lean)
        val x = ((i * size.width / STREAKS + seconds * speed * (1f + i % 3 * 0.3f)) % (size.width + length)) - length
        drawLine(
            colors.button.copy(alpha = STREAK_ALPHA * lean),
            Offset(x, y),
            Offset(x + length, y),
            max(
                1.5f,
                cell * LINE,
            ),
            StrokeCap.Round,
        )
    }
    for (i in 0 until LEAVES) {
        val start = view.cell(-TREE_OFF, TREE_TALL)
        val t = ((seconds * lean * LEAF_RATE + i * GOLDEN) % 1f)
        val x = start.x + t * (size.width - start.x)
        val y = start.y + sin((t + i) * TAU) * cell * 0.3f + t * cell * 1.2f
        drawCircle(colors.grass, cell * LEAF, Offset(x, y))
        drawCircle(colors.ink, cell * LEAF, Offset(x, y), style = Stroke(1f))
    }
}

private const val FURNITURE_MIX_X = 7
private const val FURNITURE_MIX_Y = 3
private const val LINE = 0.025f
private const val WIDE = 0.48f
private const val ROUND = 0.03f
private const val PERSON = 0.6f
private const val LIMB = 0.05f
private const val TORSO = 0.2f
private const val HEAD = 0.1f
private val PEOPLE_LEGS = listOf(Color(0xFF2B2F3A), Color(0xFF4A5A7A), Color(0xFF6B4A2E))
private const val TAU = 6.2831855f
private val SKIN = Color(0xFFE6B890)
private val PEOPLE =
    listOf(Color(0xFF2F7BFF), Color(0xFFCF6F52), Color(0xFF7DBE8A), Color(0xFF8A6FB0), Color(0xFFE2A54A))
private const val TREE_OFF = 0.9f
private const val TREE_TALL = 1.7f
private const val TREE_LEAN = 0.5f
private const val TRUNK = 0.12f
private val TRUNK_COLOUR = Color(0xFF8A5A3A)
private val CROWN = listOf(Triple(0f, 0.1f, 0.36f), Triple(-0.25f, -0.1f, 0.26f), Triple(0.25f, -0.08f, 0.28f))
private const val FLAG_OFF = 0.9f
private const val FLAG_TALL = 2.2f
private const val FLAG_LONG = 0.6f
private const val FLAG_WIDE = 0.32f
private const val POLE = 0.04f
private const val FLUTTER = 14f
private const val STREAKS = 9
private const val STREAK_TOP = 0.12f
private const val STREAK_SPAN = 0.5f
private const val STREAK_SPEED = 9f
private const val STREAK_ALPHA = 0.7f
private const val GOLDEN = 0.618034f
private const val LEAVES = 6
private const val LEAF = 0.05f
private const val LEAF_RATE = 0.35f
