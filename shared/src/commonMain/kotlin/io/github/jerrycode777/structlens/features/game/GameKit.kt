package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.StructLensTheme

/*
 * THE LOOK OF THE GAME. One place for it, so that every screen of the game is drawn from the same
 * few things and none of them borrows the look of the screening app around it.
 *
 * The idea: a building site on a clear day, drawn like a cut-out model. A pale sky with far hills,
 * a strip of grass, and under it the ground cut open so that the soil and the footings are seen.
 * Parts are chunky and outlined in one dark ink, with a lighter edge on their upper side as their
 * only shading: concrete is warm grey, steel is blue-grey with a dot where it is pinned, walls are
 * brick with their courses drawn, floors are slabs with crates on them for the weight they carry.
 * Words stand on cream signboards with a thick edge and a hard shadow, never on Material cards.
 * Buttons are slabs with a visible side that sink when pressed. One warm colour, coral, is kept for
 * the one thing to press next.
 *
 * How hard a part works is shown ON its material, not instead of it: its fill warms towards amber
 * and then red, and its outline thickens and breaks into dashes near its limit, so the picture
 * still reads without colour. No colour in the game means "safe".
 *
 * It is our own: the genre of building games is the reference for how such a game feels, and
 * nothing here is taken from any one of them. Everything is drawn with Canvas and Compose; there
 * are no image files and no fonts of the game's own.
 *
 * At dusk (the dark theme) the same site is drawn under an evening sky; the materials keep their
 * colours a little dimmed, so a part is recognised by the same colour day and night.
 */

/** Every colour the game is drawn with. */
internal data class GameColors(
    val skyTop: Color,
    val skyBottom: Color,
    val sun: Color,
    val hillFar: Color,
    val hillNear: Color,
    val grass: Color,
    /** The soil of the cut ground, its darker lower layer, and the stones in it. */
    val ground: Color,
    val groundDeep: Color,
    val pebble: Color,
    val groundLine: Color,
    val dot: Color,
    val foundation: Color,
    /** The one dark ink every part and sign is outlined in. */
    val ink: Color,
    /** Concrete: a part the player built, and its lighter upper edge. */
    val part: Color,
    val partLight: Color,
    /** A part the level gives: the same material, weathered. */
    val given: Color,
    val steel: Color,
    val brick: Color,
    val mortar: Color,
    val joint: Color,
    val accent: Color,
    val refused: Color,
    val slab: Color,
    /** The crates that stand for the weight on a floor, and their bands. */
    val load: Color,
    val loadBand: Color,
    val open: Color,
    /** A part working near its strength, and one beyond it. Neither is green: no colour here says "safe". */
    val strained: Color,
    val breaking: Color,
    val flash: Color,
    val dust: Color,
    /** Signboards and what is written on them. */
    val sign: Color,
    val signEdge: Color,
    val signText: Color,
    val signTextSoft: Color,
    /** The one thing to press next, its side, and what is written on it. */
    val action: Color,
    val actionSide: Color,
    val actionText: Color,
    /** Every other button. */
    val button: Color,
    val buttonSide: Color,
    val coin: Color,
    val coinEdge: Color,
    val star: Color,
)

private val Day =
    GameColors(
        skyTop = Color(0xFF8FD3F4),
        skyBottom = Color(0xFFE9F7FB),
        sun = Color(0xFFFFE9A8),
        hillFar = Color(0xFFBFDDE3),
        hillNear = Color(0xFF9CC9C4),
        grass = Color(0xFF7DBE8A),
        ground = Color(0xFFC08A5B),
        groundDeep = Color(0xFF9A6A44),
        pebble = Color(0xFFDDB48C),
        groundLine = Color(0xFF2B2F3A),
        dot = Color(0x552B2F3A),
        foundation = Color(0xFFB9B2A6),
        ink = Color(0xFF2B2F3A),
        part = Color(0xFFDAD4C8),
        partLight = Color(0xFFF4F0E8),
        given = Color(0xFFA9A49A),
        steel = Color(0xFF5E7FA6),
        brick = Color(0xFFCF6F52),
        mortar = Color(0xFFF1D9C4),
        joint = Color(0xFFFFFFFF),
        accent = Color(0xFF2F7BFF),
        refused = Color(0xFFE5352B),
        slab = Color(0xFFC9C3B6),
        load = Color(0xFFE2A54A),
        loadBand = Color(0xFF9B6A22),
        open = Color(0xFFF2B632),
        strained = Color(0xFFFFB020),
        breaking = Color(0xFFE5352B),
        flash = Color(0xFFFFFFFF),
        dust = Color(0xFF8C7A66),
        sign = Color(0xFFFFF6E3),
        signEdge = Color(0xFF2B2F3A),
        signText = Color(0xFF2B2F3A),
        signTextSoft = Color(0xFF6B6558),
        action = Color(0xFFFF6B4A),
        actionSide = Color(0xFFC2452A),
        actionText = Color(0xFFFFFFFF),
        button = Color(0xFFFFFFFF),
        buttonSide = Color(0xFFB9B2A6),
        coin = Color(0xFFF2B632),
        coinEdge = Color(0xFF9B6A22),
        star = Color(0xFFF2B632),
    )

private val Dusk =
    Day.copy(
        // An evening still light at the horizon: warm low down, blue above, so the site reads clearly.
        skyTop = Color(0xFF3B4A86),
        skyBottom = Color(0xFFF2AE80),
        sun = Color(0xFFFFE6BE),
        hillFar = Color(0xFF7B74A6),
        hillNear = Color(0xFF5F6896),
        grass = Color(0xFF68A77A),
        ground = Color(0xFFA9724C),
        groundDeep = Color(0xFF85593C),
        pebble = Color(0xFFCB9C78),
        groundLine = Color(0xFF1C2033),
        dot = Color(0x66FFFFFF),
        ink = Color(0xFF1C2033),
        sign = Color(0xFFF6ECD6),
        dust = Color(0xFFC4B4A0),
    )

/** The colours of the game: the site by day, and at dusk when the app is in its dark theme. */
@Composable
internal fun gameColors(): GameColors = if (StructLensTheme.isDark) Dusk else Day

/** The few sizes of type the game writes in: heavy and round, larger than the app's. */
internal object GameType {
    /** The name of a level, a result. */
    @Composable
    fun title(): TextStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, fontSize = 22.sp)

    /** What a button says. */
    @Composable
    fun button(): TextStyle =
        MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)

    /** A number that matters: the budget, a price. */
    @Composable
    fun number(): TextStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, fontSize = 18.sp)

    /** A sentence on a sign. */
    @Composable
    fun body(): TextStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp)

    /** A small word over something: "Level 3", a price. */
    @Composable
    fun label(): TextStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp)
}

internal val SignShape = RoundedCornerShape(14.dp)
internal val ButtonShape = RoundedCornerShape(14.dp)
private val Edge = 2.5.dp
private val Depth = 5.dp

/**
 * A signboard: cream, with a thick dark edge and a hard shadow under it, as if cut from board and
 * stood on the site. What the game writes stands on one of these.
 */
@Composable
internal fun Modifier.signboard(shape: Shape = SignShape): Modifier {
    val colors = gameColors()
    return this
        .padding(bottom = Depth)
        .background(colors.signEdge.copy(alpha = SHADOW), shape)
        .offset(y = -Depth)
        .clip(shape)
        .background(colors.sign)
        .border(Edge, colors.signEdge, shape)
}

/** Which kind of button: the one thing to press next, or any other. */
internal enum class GameButtonKind { ACTION, PLAIN }

/**
 * A button of the game: a slab with a visible side, which sinks onto that side while it is pressed.
 * [kind] ACTION is the coral one, kept for the one thing to do next on a screen.
 */
@Composable
internal fun GameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: GameButtonKind = GameButtonKind.PLAIN,
    enabled: Boolean = true,
    minWidth: Dp = 0.dp,
    sound: SoundCue = SoundCue.TAP,
) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk by animateDpAsState(if (pressed && enabled) Depth else 0.dp)
    val face = if (kind == GameButtonKind.ACTION) colors.action else colors.button
    val side = if (kind == GameButtonKind.ACTION) colors.actionSide else colors.buttonSide
    val words = if (kind == GameButtonKind.ACTION) colors.actionText else colors.signText
    Box(
        modifier
            .padding(top = Depth)
            .background(if (enabled) side else side.copy(alpha = OFF), ButtonShape)
            .border(Edge, colors.ink.copy(alpha = if (enabled) 1f else OFF), ButtonShape),
        // A button asked to be as wide as its place has a face as wide as its side.
        propagateMinConstraints = true,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .offset(y = sunk - Depth)
                    .defaultMinSize(minWidth = minWidth, minHeight = 48.dp)
                    .clip(ButtonShape)
                    .background(if (enabled) face else face.copy(alpha = OFF_FACE))
                    .border(Edge, colors.ink.copy(alpha = if (enabled) 1f else OFF), ButtonShape)
                    .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                        sounds.play(sound)
                        onClick()
                    }.padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(text, style = GameType.button(), color = if (enabled) words else words.copy(alpha = OFF))
        }
    }
}

/** A coin and a number: what something costs, or what has been spent. */
@Composable
internal fun PriceTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = gameColors().signText,
    style: TextStyle = GameType.label(),
    coin: Dp = 14.dp,
    lines: Int = 1,
) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        Canvas(Modifier.size(coin)) {
            drawCircle(colors.coin)
            drawCircle(colors.coinEdge, style = Stroke(size.minDimension * COIN_EDGE))
            drawCircle(colors.coinEdge, size.minDimension * COIN_DOT, Offset(size.width / 2, size.height / 2))
        }
        Text(text, style = style, color = color, maxLines = lines)
    }
}

/**
 * The face of the coach: a builder in a hard hat, drawn from a few shapes. It is our own and stands
 * for nobody; it only says that what stands beside it is a coach's talk and not the game's result.
 */
@Composable
internal fun GameMascot(modifier: Modifier = Modifier) {
    val colors = gameColors()
    Canvas(modifier) {
        val side = size.minDimension
        val line = side * MASCOT_LINE
        val centre = Offset(size.width / 2, size.height * MASCOT_FACE_Y)
        val face = side * MASCOT_FACE
        // The face, with two eyes and nothing else.
        drawCircle(colors.sign, face, centre)
        drawCircle(colors.ink, face, centre, style = Stroke(line))
        drawCircle(colors.ink, side * MASCOT_EYE, Offset(centre.x - face * MASCOT_EYES, centre.y + face * MASCOT_EYE_Y))
        drawCircle(colors.ink, side * MASCOT_EYE, Offset(centre.x + face * MASCOT_EYES, centre.y + face * MASCOT_EYE_Y))
        // The hat: a dome over the brow and a brim wider than the head.
        val hatTop = centre.y - face * MASCOT_HAT_TOP
        val brimY = centre.y - face * MASCOT_BRIM_Y
        drawArc(
            colors.coin,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(centre.x - face, hatTop),
            size =
                androidx.compose.ui.geometry
                    .Size(face * 2, (brimY - hatTop) * 2),
        )
        drawArc(
            colors.ink,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(centre.x - face, hatTop),
            size =
                androidx.compose.ui.geometry
                    .Size(face * 2, (brimY - hatTop) * 2),
            style = Stroke(line),
        )
        drawLine(
            colors.ink,
            Offset(centre.x - face * MASCOT_BRIM, brimY),
            Offset(centre.x + face * MASCOT_BRIM, brimY),
            line * 2,
            androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

/** The small pictures the game's round buttons carry. */
internal enum class GameIcon { BACK, UNDO, REDO, ZOOM_OUT, ZOOM_IN, FIT, CLEAR }

/**
 * A round button that is a picture: undo, zoom, clear. [description] is what it says to whoever
 * does not see the picture. Switched off, it is still there, faint.
 */
@Composable
internal fun GameIconButton(
    description: String,
    icon: GameIcon,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val ink = colors.signText.copy(alpha = if (enabled) 1f else OFF)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(40.dp)
                .clip(RoundShape)
                .background(colors.button.copy(alpha = if (enabled) 1f else OFF_FACE))
                .border(2.dp, ink, RoundShape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = description) {
                    sounds.play(SoundCue.TAP)
                    onClick()
                }.semantics { contentDescription = description },
    ) {
        Canvas(Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val line = w * ICON_LINE
            val round = androidx.compose.ui.graphics.StrokeCap.Round
            when (icon) {
                GameIcon.UNDO, GameIcon.REDO -> {
                    // An arrow that turns back on itself: to the left for undo, to the right for redo.
                    val flip = if (icon == GameIcon.REDO) -1f else 1f
                    val cx = w / 2

                    fun x(share: Float) = cx + (share - HALF_ICON) * w * flip
                    drawArc(
                        ink,
                        startAngle = if (flip > 0) -90f else -90f,
                        sweepAngle = 200f * flip,
                        useCenter = false,
                        topLeft = Offset(w * ICON_ARC_INSET, h * ICON_ARC_TOP),
                        size =
                            androidx.compose.ui.geometry
                                .Size(w * (1 - 2 * ICON_ARC_INSET), h * ICON_ARC_TALL),
                        style = Stroke(line, cap = round),
                    )
                    val tip = Offset(x(ICON_TIP), h * ICON_ARC_TOP)
                    drawLine(ink, tip, Offset(x(ICON_TIP + ICON_HEAD), h * (ICON_ARC_TOP - ICON_HEAD)), line, round)
                    drawLine(ink, tip, Offset(x(ICON_TIP + ICON_HEAD), h * (ICON_ARC_TOP + ICON_HEAD)), line, round)
                }

                GameIcon.ZOOM_OUT, GameIcon.ZOOM_IN -> {
                    drawLine(ink, Offset(w * ICON_SIDE, h / 2), Offset(w * (1 - ICON_SIDE), h / 2), line, round)
                    if (icon == GameIcon.ZOOM_IN) {
                        drawLine(ink, Offset(w / 2, h * ICON_SIDE), Offset(w / 2, h * (1 - ICON_SIDE)), line, round)
                    }
                }

                GameIcon.FIT -> {
                    // Four corners of a frame: the whole site in view.
                    val arm = w * ICON_CORNER
                    for (cornerX in listOf(w * ICON_SIDE, w * (1 - ICON_SIDE))) {
                        for (cornerY in listOf(h * ICON_SIDE, h * (1 - ICON_SIDE))) {
                            val inX = if (cornerX < w / 2) arm else -arm
                            val inY = if (cornerY < h / 2) arm else -arm
                            drawLine(ink, Offset(cornerX, cornerY), Offset(cornerX + inX, cornerY), line, round)
                            drawLine(ink, Offset(cornerX, cornerY), Offset(cornerX, cornerY + inY), line, round)
                        }
                    }
                }

                GameIcon.BACK -> {
                    // A chevron pointing back.
                    drawLine(ink, Offset(w * BACK_TIP_X, h / 2), Offset(w * BACK_END_X, h * ICON_SIDE), line, round)
                    drawLine(
                        ink,
                        Offset(w * BACK_TIP_X, h / 2),
                        Offset(w * BACK_END_X, h * (1 - ICON_SIDE)),
                        line,
                        round,
                    )
                }

                GameIcon.CLEAR -> {
                    // A bin: a lid, and a body with two ribs.
                    drawLine(
                        ink,
                        Offset(w * ICON_SIDE, h * BIN_LID),
                        Offset(w * (1 - ICON_SIDE), h * BIN_LID),
                        line,
                        round,
                    )
                    drawLine(
                        ink,
                        Offset(w * BIN_HANDLE, h * ICON_SIDE),
                        Offset(w * (1 - BIN_HANDLE), h * ICON_SIDE),
                        line,
                        round,
                    )
                    val left = w * BIN_SIDE
                    val right = w * (1 - BIN_SIDE)
                    val bottom = h * (1 - ICON_SIDE)
                    drawLine(ink, Offset(left, h * BIN_LID), Offset(left, bottom), line, round)
                    drawLine(ink, Offset(right, h * BIN_LID), Offset(right, bottom), line, round)
                    drawLine(ink, Offset(left, bottom), Offset(right, bottom), line, round)
                    drawLine(
                        ink,
                        Offset(w / 2, h * BIN_RIB),
                        Offset(w / 2, bottom - h * BIN_RIB_END),
                        line * HALF_ICON,
                        round,
                    )
                }
            }
        }
    }
}

/** A round sign, for a button that is a picture: back, zoom. */
internal val RoundShape = CircleShape

private const val SHADOW = 0.35f
private const val OFF = 0.4f
private const val OFF_FACE = 0.55f
private const val COIN_EDGE = 0.14f
private const val COIN_DOT = 0.12f
private const val ICON_LINE = 0.12f
private const val HALF_ICON = 0.5f
private const val ICON_ARC_INSET = 0.18f
private const val ICON_ARC_TOP = 0.3f
private const val ICON_ARC_TALL = 0.6f
private const val ICON_TIP = 0.5f
private const val ICON_HEAD = 0.2f
private const val ICON_SIDE = 0.18f
private const val ICON_CORNER = 0.24f
private const val BIN_LID = 0.32f
private const val BIN_HANDLE = 0.38f
private const val BIN_SIDE = 0.26f
private const val BIN_RIB = 0.46f
private const val BIN_RIB_END = 0.12f
private const val MASCOT_LINE = 0.06f
private const val MASCOT_FACE_Y = 0.58f
private const val MASCOT_FACE = 0.34f
private const val MASCOT_EYE = 0.04f
private const val MASCOT_EYES = 0.38f
private const val MASCOT_EYE_Y = 0.2f
private const val MASCOT_HAT_TOP = 1.25f
private const val MASCOT_BRIM_Y = 0.3f
private const val MASCOT_BRIM = 1.3f

private const val BACK_TIP_X = 0.32f
private const val BACK_END_X = 0.62f
