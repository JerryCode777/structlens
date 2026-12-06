package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_mode_free
import io.github.jerrycode777.structlens.resources.game_mode_free_line
import io.github.jerrycode777.structlens.resources.game_town_ai_vision
import io.github.jerrycode777.structlens.resources.game_town_ask_training
import io.github.jerrycode777.structlens.resources.game_town_ask_training_no
import io.github.jerrycode777.structlens.resources.game_town_ask_training_yes
import io.github.jerrycode777.structlens.resources.game_town_free_site_picture
import io.github.jerrycode777.structlens.resources.game_town_own_home
import io.github.jerrycode777.structlens.resources.game_town_own_home_line
import io.github.jerrycode777.structlens.resources.game_town_own_home_picture
import io.github.jerrycode777.structlens.resources.game_town_padlock
import io.github.jerrycode777.structlens.resources.game_town_training_site
import io.github.jerrycode777.structlens.resources.game_town_training_site_line
import io.github.jerrycode777.structlens.resources.game_town_training_site_picture
import io.github.jerrycode777.structlens.resources.game_xp_more
import io.github.jerrycode777.structlens.resources.game_xp_needs
import org.jetbrains.compose.resources.stringResource

/*
 * Three special places of the town, drawn as the plots are and sized to the same frame: the training
 * site, a practice yard with a small braced frame and a windsock, where the tutorial is played; the free
 * site, an open lot with a small crane, a stack of beams and its sign, behind a fence until it opens; and
 * the player's own home, an ordinary house in its garden with a drawing board by the door, where the
 * professional mode begins. None is a level: no client waits by them.
 */

/** The tag of the free site's picture on the town map. */
internal const val GAME_TOWN_FREE_SITE_TAG = "game-town-free-site"

/** The tag of the own home's picture on the town map. */
internal const val GAME_TOWN_OWN_HOME_TAG = "game-town-own-home"

/** The tag of the caption under the free site. */
internal const val GAME_TOWN_FREE_SITE_CAPTION_TAG = "game-town-free-site-caption"

/** The tag of the caption under the own home. */
internal const val GAME_TOWN_OWN_HOME_CAPTION_TAG = "game-town-own-home-caption"

/**
 * The free site: an open lot with a small crane, a stack of beams and a sign that names it. While
 * [locked] it stands faded behind a fence with a padlock over it, and its description says so and
 * how much experience it needs, [xpNeeded], against the [experience] the player has. The picture is one node and keeps nothing inside it
 * for a screen reader, as the other plots do.
 */
@Composable
internal fun FreeSitePlacePicture(
    locked: Boolean,
    xpNeeded: Int,
    experience: Int,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val measurer = rememberTextMeasurer()
    val name = stringResource(Res.string.game_mode_free)
    val words =
        buildList {
            add(stringResource(Res.string.game_town_free_site_picture))
            if (locked) {
                add(stringResource(Res.string.game_town_padlock))
                add(stringResource(Res.string.game_xp_more))
                add(stringResource(Res.string.game_xp_needs, xpNeeded, experience))
            }
        }
    Canvas(
        modifier.clearAndSetSemantics {
            testTag = GAME_TOWN_FREE_SITE_TAG
            this[SemanticsProperties.ContentDescription] = words
        },
    ) {
        drawFreeSite(name, measurer, colors, faded = locked)
        if (locked) {
            drawPlotFence(colors)
            drawTownPadlock(colors)
        }
    }
}

/**
 * The words under the free site: its name, and while [locked] the experience it needs, [xpNeeded],
 * against the [experience] the player has; once open, what is done there.
 */
@Composable
internal fun FreeSitePlaceCaption(
    locked: Boolean,
    xpNeeded: Int,
    experience: Int,
    modifier: Modifier = Modifier,
) {
    PlaceCaption(
        title = stringResource(Res.string.game_mode_free),
        line =
            if (locked) {
                stringResource(Res.string.game_xp_needs, xpNeeded, experience)
            } else {
                stringResource(Res.string.game_mode_free_line)
            },
        modifier = modifier.testTag(GAME_TOWN_FREE_SITE_CAPTION_TAG),
    )
}

/**
 * The player's own home: a small, warm family house in its garden, a light on in the window, a path to
 * the door, a drawing board with a pencil by it, and a sign of a house under a magnifying glass, the
 * mark of the professional mode. In its corner, a tag names the technology used inside: AI Vision, a
 * model that looks at the plan the player draws and at their photos. One node, its description naming
 * the tag too, and nothing inside it for a screen reader.
 */
@Composable
internal fun OwnHomePlacePicture(modifier: Modifier = Modifier) {
    val colors = gameColors()
    val badge = stringResource(Res.string.game_town_ai_vision)
    val words = stringResource(Res.string.game_town_own_home_picture)
    Box(
        modifier.clearAndSetSemantics {
            testTag = GAME_TOWN_OWN_HOME_TAG
            this[SemanticsProperties.ContentDescription] = listOf(badge, words)
        },
    ) {
        Canvas(Modifier.matchParentSize()) { drawOwnHome(colors) }
        AiVisionBadge(badge, Modifier.align(Alignment.TopStart).padding(Spacing.Xs))
    }
}

/** A small tag in the game's look: an eye, and the name of the technology, on the colour of the action button. */
@Composable
private fun AiVisionBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val shape = RoundedCornerShape(BADGE_CORNER)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .background(colors.action, shape)
                .border(BADGE_EDGE, colors.ink, shape)
                .padding(horizontal = Spacing.Xs, vertical = BADGE_PADDING),
    ) {
        Canvas(Modifier.size(BADGE_EYE)) { drawEye(colors.actionText) }
        Text(text = text, style = GameType.label(), color = colors.actionText, maxLines = 1)
    }
}

/** An eye: its lids as two arcs meeting at the corners, and the pupil in the middle. */
private fun DrawScope.drawEye(color: Color) {
    val w = size.width
    val h = size.height
    val line = (size.minDimension * 0.12f).coerceAtLeast(1f)
    val lids = Path()
    lids.moveTo(0f, h / 2)
    lids.quadraticTo(w / 2, -h * 0.15f, w, h / 2)
    lids.quadraticTo(w / 2, h * 1.15f, 0f, h / 2)
    lids.close()
    drawPath(lids, color, style = Stroke(line))
    drawCircle(color, size.minDimension * 0.2f, Offset(w / 2, h / 2))
}

/** The words under the own home: that it is the player's real home, and what is done with it there. */
@Composable
internal fun OwnHomePlaceCaption(modifier: Modifier = Modifier) {
    PlaceCaption(
        title = stringResource(Res.string.game_town_own_home),
        line = stringResource(Res.string.game_town_own_home_line),
        modifier = modifier.testTag(GAME_TOWN_OWN_HOME_CAPTION_TAG),
    )
}

/**
 * The training site, where the tutorial is played: a practice yard of packed earth, a small frame on it,
 * two columns and a beam with a brace across them, a stack of practice blocks, cones along the front and a
 * windsock blowing on its pole, for the wind and the shaking a test brings there. One node, its
 * description in words, and nothing inside it for a screen reader.
 */
@Composable
internal fun TrainingSitePlacePicture(modifier: Modifier = Modifier) {
    val colors = gameColors()
    val words = stringResource(Res.string.game_town_training_site_picture)
    Canvas(
        modifier.clearAndSetSemantics {
            testTag = GAME_TOWN_TRAINING_SITE_TAG
            this[SemanticsProperties.ContentDescription] = listOf(words)
        },
    ) { drawTrainingSite(colors) }
}

/** The words under the training site: its name, and what is learned there. */
@Composable
internal fun TrainingSitePlaceCaption(modifier: Modifier = Modifier) {
    PlaceCaption(
        title = stringResource(Res.string.game_town_training_site),
        line = stringResource(Res.string.game_town_training_site_line),
        modifier = modifier.testTag(GAME_TOWN_TRAINING_SITE_CAPTION_TAG),
    )
}

/**
 * The firm's senior over the town on a new player's first day, in a bubble with his face: whether they
 * want to learn the basics on the training site. [onYes] takes them there, [onNo] lets them explore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrainingQuestion(
    onYes: () -> Unit,
    onNo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .widthIn(max = QUESTION_WIDTH)
                .testTag(GAME_TOWN_ASK_TRAINING_TAG)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .signboard()
                .padding(Spacing.Sm),
    ) {
        Mentor()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.game_town_ask_training),
                style = GameType.body(),
                color = colors.signText,
            )
            // The two answers side by side, or one under the other where they do not fit.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            ) {
                GameButton(
                    stringResource(Res.string.game_town_ask_training_yes),
                    onYes,
                    Modifier.testTag(GAME_TOWN_ASK_TRAINING_YES_TAG),
                    GameButtonKind.ACTION,
                )
                QuietButton(
                    text = stringResource(Res.string.game_town_ask_training_no),
                    onClick = onNo,
                    contentColor = colors.signTextSoft,
                    modifier = Modifier.testTag(GAME_TOWN_ASK_TRAINING_NO_TAG),
                )
            }
        }
    }
}

/** The tag of the training site's picture on the town map. */
internal const val GAME_TOWN_TRAINING_SITE_TAG = "game-town-training-site"

/** The tag of the caption under the training site. */
internal const val GAME_TOWN_TRAINING_SITE_CAPTION_TAG = "game-town-training-site-caption"

/** The tags of the senior's question on a first day, and of its two answers. */
internal const val GAME_TOWN_ASK_TRAINING_TAG = "game-town-ask-training"
internal const val GAME_TOWN_ASK_TRAINING_YES_TAG = "game-town-ask-training-yes"
internal const val GAME_TOWN_ASK_TRAINING_NO_TAG = "game-town-ask-training-no"

private val QUESTION_WIDTH = 420.dp

/**
 * The training site: sky, a yard of packed earth, a small frame of two columns and a beam with a brace
 * across it, a stack of practice blocks, three cones along the front and a windsock on its pole.
 */
private fun DrawScope.drawTrainingSite(colors: GameColors) {
    val w = size.width
    val h = size.height
    val ink = colors.ink
    val line = (size.minDimension * LINE).coerceAtLeast(1f)
    drawRect(colors.skyBottom)
    val ground = h * PLACE_GROUND
    drawRect(colors.grass, Offset(0f, ground), Size(w, h - ground))
    drawRect(colors.pebble, Offset(w * 0.04f, ground), Size(w * 0.92f, h - ground))
    drawLine(ink, Offset(0f, ground), Offset(w, ground), line)

    // The practice frame: two columns on their footings, a beam on top, and a brace from corner to corner.
    val left = w * 0.18f
    val right = w * 0.52f
    val top = h * 0.3f
    val thick = line * 2.6f
    for (x in listOf(left, right)) {
        drawRect(colors.foundation, Offset(x - thick * 1.2f, ground - thick * 0.6f), Size(thick * 2.4f, thick * 1.2f))
        beam(Offset(x, ground - thick * 0.6f), Offset(x, top), colors, thick, 1f)
    }
    beam(Offset(left - thick * 0.4f, top), Offset(right + thick * 0.4f, top), colors, thick, 1f)
    drawLine(ink, Offset(left, ground - thick * 0.6f), Offset(right, top), thick * 1.1f, StrokeCap.Round)
    drawLine(colors.steel, Offset(left, ground - thick * 0.6f), Offset(right, top), thick * 0.6f, StrokeCap.Round)

    // The windsock on its pole, on the right, blowing out to the left in rings of red and white.
    val poleX = w * 0.86f
    val poleTop = h * 0.16f
    drawLine(ink, Offset(poleX, poleTop), Offset(poleX, ground), line * 1.6f)
    val rings = 4
    val sockLength = w * 0.2f
    for (k in 0 until rings) {
        val x0 = poleX - sockLength * k / rings
        val x1 = poleX - sockLength * (k + 1) / rings
        val half0 = h * 0.06f * (1f - 0.12f * k)
        val half1 = h * 0.06f * (1f - 0.12f * (k + 1))
        val ring = Path()
        ring.moveTo(x0, poleTop + h * 0.06f - half0)
        ring.lineTo(x1, poleTop + h * 0.06f - half1 + h * 0.01f * (k + 1))
        ring.lineTo(x1, poleTop + h * 0.06f + half1 + h * 0.01f * (k + 1))
        ring.lineTo(x0, poleTop + h * 0.06f + half0)
        ring.close()
        drawPath(ring, if (k % 2 == 0) SOCK_RED else Color.White)
        drawPath(ring, ink, style = Stroke(line * 0.7f))
    }

    // Practice blocks stacked by the frame: two on the ground and one on them.
    val block = Size(w * 0.08f, h * 0.09f)
    val blocks =
        listOf(
            Offset(w * 0.6f, ground - block.height),
            Offset(w * 0.6f + block.width, ground - block.height),
            Offset(w * 0.6f + block.width / 2, ground - block.height * 2),
        )
    for (at in blocks) {
        drawRect(colors.brick, at, block)
        drawRect(ink, at, block, style = Stroke(line))
    }

    // Cones along the front of the yard.
    for (fx in listOf(0.1f, 0.42f, 0.74f)) {
        val base = Offset(w * fx, h * 0.96f)
        val cone = Path()
        cone.moveTo(base.x - w * 0.03f, base.y)
        cone.lineTo(base.x, base.y - h * 0.08f)
        cone.lineTo(base.x + w * 0.03f, base.y)
        cone.close()
        drawPath(cone, CONE)
        drawPath(cone, ink, style = Stroke(line * 0.8f))
        drawLine(
            Color.White,
            Offset(base.x - w * 0.015f, base.y - h * 0.035f),
            Offset(
                base.x + w * 0.015f,
                base.y - h * 0.035f,
            ),
            line,
        )
    }
}

private val SOCK_RED = Color(0xFFE2543B)
private val CONE = Color(0xFFF08A24)

/** A caption on a signboard: a bold [title] and a softer [line] under it. */
@Composable
private fun PlaceCaption(
    title: String,
    line: String,
    modifier: Modifier,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.signboard().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    ) {
        Text(
            text = title,
            style = GameType.label(),
            color = colors.signText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = line,
            style = GameType.label().copy(fontWeight = FontWeight.Medium),
            color = colors.signTextSoft,
            textAlign = TextAlign.Center,
            // Room for the whole line under the picture: the home's says what happens there in full.
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The free site: sky, a lot of bare earth, a crane on the left, beams stacked on the right, and its sign. */
private fun DrawScope.drawFreeSite(
    name: String,
    measurer: TextMeasurer,
    colors: GameColors,
    faded: Boolean,
) {
    val alpha = if (faded) PLACE_FADED else 1f
    val w = size.width
    val h = size.height
    val ink = colors.ink
    val line = (size.minDimension * LINE).coerceAtLeast(1f)
    drawRect(colors.skyBottom, alpha = alpha)
    val ground = h * PLACE_GROUND
    drawRect(colors.grass, Offset(0f, ground), Size(w, h - ground), alpha = alpha)
    drawRect(colors.ground, Offset(w * 0.04f, ground), Size(w * 0.92f, h - ground), alpha = alpha)
    drawLine(ink, Offset(0f, ground), Offset(w, ground), line, alpha = alpha)

    // The crane: a lattice mast, a jib over the lot with its counterweight, and a hook on its cable.
    val mastX = w * 0.2f
    val mastTop = h * 0.16f
    val mastWide = w * 0.05f
    drawRect(colors.open, Offset(mastX - mastWide / 2, mastTop), Size(mastWide, ground - mastTop), alpha = alpha)
    drawRect(
        ink,
        Offset(mastX - mastWide / 2, mastTop),
        Size(mastWide, ground - mastTop),
        style = Stroke(line),
        alpha = alpha,
    )
    val rungs = 6
    for (k in 0 until rungs) {
        val y0 = mastTop + (ground - mastTop) * k / rungs
        val y1 = mastTop + (ground - mastTop) * (k + 1) / rungs
        val (a, b) =
            if (k % 2 ==
                0
            ) {
                mastX - mastWide / 2 to mastX + mastWide / 2
            } else {
                mastX + mastWide / 2 to mastX - mastWide / 2
            }
        drawLine(ink, Offset(a, y0), Offset(b, y1), line * 0.7f, alpha = alpha)
    }
    val jibY = mastTop
    val jibEnd = w * 0.52f
    val back = w * 0.08f
    drawLine(ink, Offset(back, jibY), Offset(jibEnd, jibY), line * 3.2f, StrokeCap.Round, alpha = alpha)
    drawLine(colors.open, Offset(back, jibY), Offset(jibEnd, jibY), line * 1.8f, StrokeCap.Round, alpha = alpha)
    drawLine(ink, Offset(mastX, mastTop - h * 0.08f), Offset(jibEnd, jibY), line * 0.8f, alpha = alpha)
    drawLine(ink, Offset(mastX, mastTop - h * 0.08f), Offset(back, jibY), line * 0.8f, alpha = alpha)
    drawLine(ink, Offset(mastX, mastTop), Offset(mastX, mastTop - h * 0.08f), line * 1.4f, alpha = alpha)
    val weight = Size(w * 0.05f, h * 0.07f)
    drawRect(colors.given, Offset(back, jibY), weight, alpha = alpha)
    drawRect(ink, Offset(back, jibY), weight, style = Stroke(line), alpha = alpha)
    val hookX = w * 0.34f
    val hookY = h * 0.44f
    drawLine(ink, Offset(hookX, jibY), Offset(hookX, hookY), line * 0.8f, alpha = alpha)
    // A beam hanging from the hook, on its way down.
    beam(
        Offset(hookX - w * 0.07f, hookY + h * 0.03f),
        Offset(hookX + w * 0.07f, hookY + h * 0.03f),
        colors,
        line * 2.6f,
        alpha,
    )

    // The beams stacked on the right, three on two.
    val stackLeft = w * 0.62f
    val stackRight = w * 0.92f
    val thick = line * 2.6f
    for (row in 0 until 3) {
        val y = ground - thick * (row + 0.75f) * 1.35f
        val inset = (stackRight - stackLeft) * 0.08f * row
        beam(Offset(stackLeft + inset, y), Offset(stackRight - inset, y), colors, thick, alpha)
    }

    // The sign on its post, between the crane and the beams, naming the site.
    val postX = w * 0.6f
    val board = Size(w * 0.34f, h * 0.16f)
    val boardTop = h * 0.34f
    drawLine(ink, Offset(postX, boardTop), Offset(postX, ground), line * 1.6f, alpha = alpha)
    val boardLeft = (postX - board.width / 2).coerceAtMost(w - board.width - w * 0.02f)
    val corner = CornerRadius(board.height * 0.22f)
    drawRoundRect(colors.sign, Offset(boardLeft, boardTop), board, corner, alpha = alpha)
    drawRoundRect(colors.signEdge, Offset(boardLeft, boardTop), board, corner, style = Stroke(line), alpha = alpha)
    val text =
        measurer.measure(
            name,
            TextStyle(color = colors.signText, fontWeight = FontWeight.Black, fontSize = (board.height * 0.5f).toSp()),
            maxLines = 1,
        )
    val scale = (board.width * 0.9f / text.size.width).coerceAtMost(1f)
    val fitted =
        if (scale < 1f) {
            measurer.measure(
                name,
                TextStyle(
                    color = colors.signText,
                    fontWeight = FontWeight.Black,
                    fontSize = (board.height * 0.5f * scale).toSp(),
                ),
                maxLines = 1,
            )
        } else {
            text
        }
    drawText(
        fitted,
        topLeft =
            Offset(
                boardLeft + (board.width - fitted.size.width) / 2,
                boardTop + (board.height - fitted.size.height) / 2,
            ),
        alpha = alpha,
    )
}

/** A beam from [a] to [b], outlined in ink as the game draws its parts. */
private fun DrawScope.beam(
    a: Offset,
    b: Offset,
    colors: GameColors,
    width: Float,
    alpha: Float,
) {
    drawLine(colors.ink, a, b, width * 1.5f, StrokeCap.Round, alpha = alpha)
    drawLine(colors.part, a, b, width, StrokeCap.Round, alpha = alpha)
}

/** The fence across the front of a plot that is not open yet: posts and two rails, as the map draws it. */
private fun DrawScope.drawPlotFence(colors: GameColors) {
    val post = size.height * FENCE_POST
    val top = size.height * FENCE_TOP
    val gap = size.width / FENCE_POSTS
    for (rail in listOf(FENCE_HIGH_RAIL, FENCE_LOW_RAIL)) {
        val y = top + (size.height - top) * rail
        drawLine(colors.loadBand, Offset(0f, y), Offset(size.width, y), post, StrokeCap.Round)
    }
    for (index in 0..FENCE_POSTS) {
        val x = (gap * index).coerceIn(post / 2, size.width - post / 2)
        drawLine(colors.load, Offset(x, top), Offset(x, size.height), post, StrokeCap.Round)
    }
}

/** A padlock hung on the fence, in the middle: a shackle over a body with its keyhole. */
private fun DrawScope.drawTownPadlock(colors: GameColors) {
    val side = size.height * PADLOCK
    val origin = Offset((size.width - side) / 2, size.height * FENCE_TOP + side * 0.05f)
    val line = side * 0.12f
    drawArc(
        colors.ink,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = origin + Offset(side * 0.25f, side * 0.08f),
        size = Size(side * 0.5f, side * 0.5f),
        style = Stroke(line),
    )
    val body = Size(side * 0.76f, side * 0.55f)
    val corner = CornerRadius(side * 0.1f)
    drawRoundRect(colors.coin, origin + Offset(side * 0.12f, side * 0.4f), body, corner)
    drawRoundRect(colors.ink, origin + Offset(side * 0.12f, side * 0.4f), body, corner, style = Stroke(line * 0.8f))
    drawCircle(colors.ink, side * 0.07f, origin + Offset(side * 0.5f, side * 0.62f))
}

/**
 * The own home: a garden with a path to the door, a one-storey house with a warm light in its window,
 * a drawing board and a pencil by the door, and a sign of a house under a magnifying glass.
 */
private fun DrawScope.drawOwnHome(colors: GameColors) {
    val w = size.width
    val h = size.height
    val ink = colors.ink
    val line = (size.minDimension * LINE).coerceAtLeast(1f)
    drawRect(colors.skyBottom)
    // The garden: a lawn deeper than a plot's strip of grass, its stripes, and bushes along the house.
    val lawn = h * HOME_LAWN
    drawRect(LAWN, Offset(0f, lawn), Size(w, h - lawn))
    for (k in 0 until LAWN_STRIPES) {
        if (k % 2 == 0) continue
        drawRect(
            colors.grass,
            Offset(w * k / LAWN_STRIPES, lawn),
            Size(w / LAWN_STRIPES, h - lawn),
        )
    }
    drawLine(ink, Offset(0f, lawn), Offset(w, lawn), line)

    // The house, small and ordinary: walls, a pitched roof with a chimney, a door and a lit window.
    val left = w * 0.3f
    val right = w * 0.7f
    val wide = right - left
    val top = h * 0.5f
    val chimney = Path()
    chimney.moveTo(left + wide * 0.68f, top - h * 0.1f)
    chimney.lineTo(left + wide * 0.68f, top - h * 0.28f)
    chimney.lineTo(left + wide * 0.8f, top - h * 0.28f)
    chimney.lineTo(left + wide * 0.8f, top - h * 0.03f)
    chimney.close()
    drawPath(chimney, colors.brick)
    drawPath(chimney, ink, style = Stroke(line))
    drawRect(HOME_WALLS, Offset(left, top), Size(wide, lawn - top))
    drawRect(ink, Offset(left, top), Size(wide, lawn - top), style = Stroke(line))
    val roof = Path()
    roof.moveTo(left - wide * 0.1f, top)
    roof.lineTo((left + right) / 2, top - h * 0.22f)
    roof.lineTo(right + wide * 0.1f, top)
    roof.close()
    drawPath(roof, HOME_ROOF)
    drawPath(roof, ink, style = Stroke(line))
    // The door, on the left half, with its knob.
    val doorLeft = left + wide * 0.14f
    val doorSize = Size(wide * 0.24f, (lawn - top) * 0.7f)
    val doorTop = lawn - doorSize.height
    drawRect(HOME_DOOR, Offset(doorLeft, doorTop), doorSize)
    drawRect(ink, Offset(doorLeft, doorTop), doorSize, style = Stroke(line))
    drawCircle(colors.coin, line * 1.1f, Offset(doorLeft + doorSize.width * 0.78f, doorTop + doorSize.height * 0.55f))
    // The window, a light on behind it: a warm glow, the panes and their cross.
    val windowCentre = Offset(left + wide * 0.7f, top + (lawn - top) * 0.42f)
    val pane = Size(wide * 0.26f, (lawn - top) * 0.38f)
    drawCircle(LIGHT.copy(alpha = 0.35f), pane.width * 0.95f, windowCentre)
    val paneOrigin = windowCentre - Offset(pane.width / 2, pane.height / 2)
    drawRect(LIGHT, paneOrigin, pane)
    drawRect(ink, paneOrigin, pane, style = Stroke(line))
    drawLine(ink, windowCentre - Offset(pane.width / 2, 0f), windowCentre + Offset(pane.width / 2, 0f), line * 0.8f)
    drawLine(ink, windowCentre - Offset(0f, pane.height / 2), windowCentre + Offset(0f, pane.height / 2), line * 0.8f)

    // The path from the door down to the front of the garden, widening as it comes closer.
    val path = Path()
    path.moveTo(doorLeft, lawn)
    path.lineTo(doorLeft + doorSize.width, lawn)
    path.lineTo(doorLeft + doorSize.width * 1.9f, h)
    path.lineTo(doorLeft - doorSize.width * 0.9f, h)
    path.close()
    drawPath(path, colors.pebble)
    drawPath(path, ink, style = Stroke(line * 0.8f))

    // Bushes and flowers along the front of the house.
    for (fx in listOf(0.27f, 0.62f, 0.73f)) {
        val centre = Offset(w * fx, lawn - h * 0.02f)
        drawCircle(colors.hillNear, h * 0.05f, centre)
        drawCircle(ink, h * 0.05f, centre, style = Stroke(line * 0.7f))
    }
    for ((k, fx) in listOf(0.08f, 0.14f, 0.2f, 0.82f, 0.88f, 0.94f).withIndex()) {
        drawCircle(HOME_FLOWERS[k % HOME_FLOWERS.size], h * 0.018f, Offset(w * fx, lawn + h * 0.05f))
    }

    // The drawing board by the door, on its easel, a sheet with a house sketched on it and a pencil.
    val boardTop = h * 0.56f
    val boardLeft = w * 0.06f
    val board = Size(w * 0.18f, h * 0.2f)
    drawLine(
        colors.loadBand,
        Offset(boardLeft + board.width * 0.2f, boardTop),
        Offset(boardLeft, lawn + h * 0.04f),
        line * 1.4f,
        StrokeCap.Round,
    )
    drawLine(
        colors.loadBand,
        Offset(boardLeft + board.width * 0.8f, boardTop),
        Offset(boardLeft + board.width, lawn + h * 0.04f),
        line * 1.4f,
        StrokeCap.Round,
    )
    drawRect(colors.load, Offset(boardLeft, boardTop), board)
    drawRect(ink, Offset(boardLeft, boardTop), board, style = Stroke(line))
    val sheetOrigin = Offset(boardLeft + board.width * 0.1f, boardTop + board.height * 0.1f)
    val sheet = Size(board.width * 0.8f, board.height * 0.8f)
    drawRect(colors.joint, sheetOrigin, sheet)
    val sketch = Path()
    sketch.moveTo(sheetOrigin.x + sheet.width * 0.2f, sheetOrigin.y + sheet.height * 0.85f)
    sketch.lineTo(sheetOrigin.x + sheet.width * 0.2f, sheetOrigin.y + sheet.height * 0.48f)
    sketch.lineTo(sheetOrigin.x + sheet.width * 0.5f, sheetOrigin.y + sheet.height * 0.18f)
    sketch.lineTo(sheetOrigin.x + sheet.width * 0.8f, sheetOrigin.y + sheet.height * 0.48f)
    sketch.lineTo(sheetOrigin.x + sheet.width * 0.8f, sheetOrigin.y + sheet.height * 0.85f)
    sketch.close()
    drawPath(sketch, colors.steel, style = Stroke(line * 0.8f))
    // The pencil, leaning on the board's ledge.
    val tip = Offset(boardLeft + board.width * 0.95f, boardTop + board.height * 0.55f)
    val end = Offset(boardLeft + board.width * 1.25f, boardTop + board.height * 1.05f)
    drawLine(ink, tip, end, line * 2.6f, StrokeCap.Round)
    drawLine(PENCIL, tip + (end - tip) * 0.18f, end, line * 1.6f, StrokeCap.Round)

    // The sign of the professional mode on its post: a house under a magnifying glass.
    val signSide = h * 0.22f
    val signOrigin = Offset(w * 0.76f, h * 0.2f)
    val postX = signOrigin.x + signSide / 2
    drawLine(ink, Offset(postX, signOrigin.y + signSide), Offset(postX, lawn + h * 0.03f), line * 1.6f)
    val corner = CornerRadius(signSide * 0.16f)
    drawRoundRect(colors.sign, signOrigin, Size(signSide, signSide), corner)
    drawRoundRect(colors.signEdge, signOrigin, Size(signSide, signSide), corner, style = Stroke(line))
    val mark = Path()
    val markLeft = signOrigin.x + signSide * 0.16f
    val markRight = signOrigin.x + signSide * 0.6f
    val markBase = signOrigin.y + signSide * 0.72f
    mark.moveTo(markLeft, markBase)
    mark.lineTo(markLeft, signOrigin.y + signSide * 0.42f)
    mark.lineTo((markLeft + markRight) / 2, signOrigin.y + signSide * 0.18f)
    mark.lineTo(markRight, signOrigin.y + signSide * 0.42f)
    mark.lineTo(markRight, markBase)
    mark.close()
    drawPath(mark, colors.steel, style = Stroke(line))
    val lens = signOrigin + Offset(signSide * 0.6f, signSide * 0.58f)
    val lensR = signSide * 0.2f
    drawCircle(colors.skyTop.copy(alpha = 0.45f), lensR, lens)
    drawCircle(ink, lensR, lens, style = Stroke(line * 1.2f))
    val handle = Offset(lensR * 0.72f, lensR * 0.72f)
    drawLine(ink, lens + handle, lens + handle * 1.9f, line * 1.8f, StrokeCap.Round)
}

private const val LINE = 0.018f
private val BADGE_CORNER = 6.dp
private val BADGE_EDGE = 1.5.dp
private val BADGE_PADDING = 2.dp
private val BADGE_EYE = 14.dp
private const val PLACE_GROUND = 0.86f
private const val PLACE_FADED = 0.45f
private const val HOME_LAWN = 0.8f
private const val LAWN_STRIPES = 8
private const val FENCE_TOP = 0.45f
private const val FENCE_HIGH_RAIL = 0.3f
private const val FENCE_LOW_RAIL = 0.7f
private const val FENCE_POSTS = 6
private const val FENCE_POST = 0.045f
private const val PADLOCK = 0.3f
private val LAWN = Color(0xFF8CCB7A)
private val HOME_WALLS = Color(0xFFF3D9A4)
private val HOME_ROOF = Color(0xFFC8553D)
private val HOME_DOOR = Color(0xFF8A5A3B)
private val LIGHT = Color(0xFFFFE08A)
private val PENCIL = Color(0xFFF4C430)
private val HOME_FLOWERS = listOf(Color(0xFFE86A7A), Color(0xFFF4C430), Color(0xFFB07AD8))
