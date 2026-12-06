package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.core.game.firmName
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.building.systemPrefersReducedMotion
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_story_begin
import io.github.jerrycode777.structlens.resources.game_story_line_build
import io.github.jerrycode777.structlens.resources.game_story_line_client
import io.github.jerrycode777.structlens.resources.game_story_line_firm
import io.github.jerrycode777.structlens.resources.game_story_line_shake
import io.github.jerrycode777.structlens.resources.game_story_line_town
import io.github.jerrycode777.structlens.resources.game_story_next
import io.github.jerrycode777.structlens.resources.game_story_scene
import io.github.jerrycode777.structlens.resources.game_tutorial_skip
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/*
 * THE OPENING STORY. A new player meets the game through five pictures before its title: a town in
 * the hills that builds a storey at a time, a shake that cracks some of its houses, the firm where the
 * player is handed a hard hat, the first client waiting with her books, and the first frame going up.
 * Each picture moves a little and carries one line; a tap anywhere goes on, and Skip is always there.
 *
 * Everything is drawn here with Canvas in the game's own look (see GameKit): the same sky, hills,
 * ground cut open, ink outlines and materials. The people are the game's own: the senior in the hard
 * hat, the player, and Mrs. Petronila with the face her level gives her. Nothing is taken from any
 * other game. The town has no name and no country; nothing here is about a real building.
 */

internal const val STORY_TAG = "game-story"
internal const val STORY_SKIP_TAG = "game-story-skip"
internal const val STORY_TAP_TAG = "game-story-tap"
internal const val STORY_PICTURE_TAG = "game-story-picture"
internal const val STORY_LINE_TAG = "game-story-line"
internal const val STORY_BEGIN_TAG = "game-story-begin"

/** The pictures of the story, in order. */
internal enum class StoryScene(
    val line: StringResource,
) {
    TOWN(Res.string.game_story_line_town),
    SHAKE(Res.string.game_story_line_shake),
    FIRM(Res.string.game_story_line_firm),
    CLIENT(Res.string.game_story_line_client),
    BUILD(Res.string.game_story_line_build),
}

/**
 * The opening story, full screen. A tap anywhere shows the next picture; on the last, the tap or its
 * button calls [onDone]. [onSkip] leaves at any picture. With [reducedMotion] every picture is drawn
 * still, at the moment that tells its story; the line then appears at once.
 */
@Composable
internal fun GameStoryIntro(
    onDone: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = systemPrefersReducedMotion(),
    startAt: StoryScene = StoryScene.TOWN,
) {
    val colors = gameColors()
    val scenes = StoryScene.entries
    var at by rememberSaveable { mutableIntStateOf(startAt.ordinal) }
    val scene = scenes[at]
    val last = at == scenes.lastIndex
    // Seconds since this picture appeared; a still picture stays at the moment that tells it.
    var seconds by remember(at) { mutableFloatStateOf(if (reducedMotion) STILL else 0f) }
    if (!reducedMotion) {
        LaunchedEffect(at) {
            // An endless animation: tests stop it, so they can wait for the screen to settle.
            val start = withInfiniteAnimationFrameNanos { it }
            while (true) seconds = withInfiniteAnimationFrameNanos { (it - start) / NANOS }
        }
    }
    // The picture before, and how far it had got, so the new one can come in over it.
    var before by remember { mutableStateOf<StoryScene?>(null) }
    var beforeSeconds by remember { mutableFloatStateOf(0f) }
    val sounds = LocalGameSounds.current
    val begin: () -> Unit = {
        sounds.play(SoundCue.STORY_START)
        onDone()
    }
    val goOn: () -> Unit = {
        if (last) {
            begin()
        } else {
            sounds.play(SoundCue.TAP)
            before = scene
            beforeSeconds = seconds
            at++
        }
    }
    val next = stringResource(Res.string.game_story_next)
    val measurer = rememberTextMeasurer()
    val firm = firmName(LocalAppLanguage.current.content)
    // How tall the line's sign and the notice under it stand: the picture is drawn above them.
    var under by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().background(colors.groundDeep).testTag(STORY_TAG)) {
        // On a wide screen with room to spare, the line is a big caption, to be read from across a room.
        val wide = maxWidth >= WIDE_CAPTION && maxHeight >= ROOMY_CAPTION
        // The picture ends a little under the top of the sign, so its people always stand in view.
        val picture = (maxHeight - with(density) { under.toDp() } + SIGN_OVERLAP).coerceIn(maxHeight / 2, maxHeight)
        val area = Modifier.fillMaxWidth().height(picture).clearAndSetSemantics { testTag = STORY_PICTURE_TAG }
        Canvas(area) {
            drawStoryScene(scene, seconds, colors, measurer, firm)
        }
        // The picture before fades away over the new one, which is already moving under it.
        val leaving = before
        if (leaving != null && !reducedMotion && seconds < CROSSFADE) {
            Canvas(area.graphicsLayer { alpha = 1f - (seconds / CROSSFADE).coerceIn(0f, 1f) }) {
                drawStoryScene(leaving, beforeSeconds + seconds, colors, measurer, firm)
            }
        }
        // A tap anywhere goes on: a layer of its own under the line and the buttons, which keep theirs.
        Box(
            Modifier
                .fillMaxSize()
                .testTag(STORY_TAP_TAG)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = next,
                    role = Role.Button,
                    onClick = goOn,
                ),
        )
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(Spacing.Sm), horizontalArrangement = Arrangement.End) {
                GameButton(
                    stringResource(Res.string.game_tutorial_skip),
                    onSkip,
                    Modifier.testTag(STORY_SKIP_TAG),
                    minWidth = if (wide) SKIP_WIDE else 0.dp,
                )
            }
            Spacer(Modifier.weight(1f))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                // It only grows, so the ground does not jump between pictures with lines of different lengths.
                modifier = Modifier.fillMaxWidth().onSizeChanged { under = maxOf(under, it.height) },
            ) {
                StoryLine(
                    scene = scene,
                    at = at,
                    count = scenes.size,
                    shown = if (reducedMotion) 1f else ((seconds - LINE_DELAY) / LINE_FADE).coerceIn(0f, 1f),
                    wide = wide,
                    // Its button makes the story's last sound itself.
                    onBegin = onDone.takeIf { last },
                )
                GameNoticeLine()
            }
        }
    }
}

/** The line of a picture on a sign, with where it stands among the others and what a tap does. */
@Composable
private fun StoryLine(
    scene: StoryScene,
    at: Int,
    count: Int,
    shown: Float,
    wide: Boolean,
    onBegin: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val caption =
        GameType.title().copy(
            fontSize = if (wide) CAPTION_WIDE else CAPTION_NARROW,
            lineHeight = if (wide) CAPTION_WIDE_LINE else CAPTION_NARROW_LINE,
        )
    val place = stringResource(Res.string.game_story_scene, at + 1, count)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .padding(Spacing.Md)
                .widthIn(max = if (wide) LINE_WIDE else LINE_WIDTH)
                .fillMaxWidth()
                .signboard()
                .padding(Spacing.Md),
    ) {
        Text(
            stringResource(scene.line),
            style = caption,
            color = colors.signText.copy(alpha = 0.25f + 0.75f * shown),
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    // The line rises a little into place as it appears.
                    .graphicsLayer { translationY = (1f - shown) * LINE_RISE.toPx() }
                    .testTag(STORY_LINE_TAG)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        stateDescription = place
                    },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            // Where this picture stands among the others, as dots: the reached ones filled.
            Canvas(Modifier.size(DOT_ROW_WIDTH, DOT_SIZE).semantics { contentDescription = place }) {
                val r = size.height / 2
                val gap = (size.width - r * 2) / (count - 1)
                for (i in 0 until count) {
                    val c = Offset(r + gap * i, r)
                    if (i <= at) drawCircle(colors.action, r * 0.8f, c)
                    drawCircle(colors.ink, r * 0.8f, c, style = Stroke(r * 0.3f))
                }
            }
            if (onBegin != null) {
                GameButton(
                    stringResource(Res.string.game_story_begin),
                    onBegin,
                    Modifier.testTag(STORY_BEGIN_TAG),
                    kind = GameButtonKind.ACTION,
                    // The story's end has its own sound; the button adds none of its own.
                    sound = SoundCue.STORY_START,
                )
            }
        }
    }
}

// ---- The pictures ----

/** Draws [scene] as it stands [t] seconds after it appeared. */
private fun DrawScope.drawStoryScene(
    scene: StoryScene,
    t: Float,
    colors: GameColors,
    measurer: TextMeasurer,
    firm: String,
) {
    when (scene) {
        StoryScene.TOWN -> drawTown(t, colors)
        StoryScene.SHAKE -> drawShake(t, colors)
        StoryScene.FIRM -> drawFirm(t, colors, measurer, firm)
        StoryScene.CLIENT -> drawClientScene(t, colors)
        StoryScene.BUILD -> drawFirstFrame(t, colors)
    }
}

/**
 * The ground line, as a share of the height: high enough that the line's sign leaves the people in
 * view. A tall screen puts it lower, so its picture is not mostly sky.
 */
private fun DrawScope.horizon(): Float = if (size.height > size.width * TALL) HORIZON_TALL else HORIZON

private const val HORIZON = 0.6f
private const val HORIZON_TALL = 0.7f
private const val TALL = 1.2f

/**
 * One unit of the pictures: everything is sized from it, so a phone and a desktop see the same picture.
 * A picture is [STAGE] units wide, centred; what matters in it stands within its middle [SAFE] units,
 * which always fit, and its edges are cut on a narrow screen as a camera would cut them.
 */
private fun DrawScope.unit(): Float = minOf(size.width / SAFE, size.height / STAGE_HEIGHT)

/** Where [share] of the picture's width falls on the screen. */
private fun DrawScope.sx(share: Float): Float = size.width / 2 + (share - 0.5f) * STAGE * unit()

private const val STAGE = 24f
private const val SAFE = 14f
private const val STAGE_HEIGHT = 13f

/** The sky, a sun, two lines of hills that drift at their own pace, and the ground cut open. */
private fun DrawScope.drawLand(
    colors: GameColors,
    t: Float,
    dawn: Float = 0f,
    sunAt: Offset = Offset(0.78f, 0.22f),
    shake: Float = 0f,
): Float {
    val ground = size.height * horizon()
    val u = unit()
    // At dawn the low sky warms towards the sun.
    val low = lerp(colors.skyBottom, colors.sun, dawn * 0.7f)
    drawRect(Brush.verticalGradient(listOf(colors.skyTop, low), endY = ground))
    val sun = Offset(size.width * sunAt.x, ground * sunAt.y)
    if (dawn > 0f) {
        for (ring in 3 downTo 1) drawCircle(colors.sun.copy(alpha = 0.18f * dawn), u * (1.6f + ring * 0.9f), sun)
    }
    drawCircle(colors.sun, u * 1.6f, sun)
    // Clouds drift slowly; the far hills slower than the near ones, so the land has depth.
    drawCloud(Offset(wrap(size.width * 0.15f + t * u * 0.35f, u * 4), ground * 0.18f), u, colors)
    drawCloud(Offset(wrap(size.width * 0.6f + t * u * 0.22f, u * 4), ground * 0.3f), u * 0.8f, colors)
    // Far mountains, slowest of all; on a tall screen they rise higher and fill its sky.
    val mountains = lerp(colors.hillFar, colors.skyBottom, 0.45f)
    ridge(ground, maxOf(u * 5f, ground * 0.4f), 0.6f, mountains, t * u * 0.05f + u * 7)
    ridge(ground, maxOf(u * 3.2f, ground * 0.22f), 0.9f, colors.hillFar, t * u * 0.12f)
    ridge(ground, u * 1.9f, 1.6f, colors.hillNear, t * u * 0.3f + u * 3)
    // A few birds cross the sky, flapping.
    for (i in 0 until BIRDS) {
        val x = wrap(size.width * (0.1f + i * 0.23f) + t * u * (0.9f + i * 0.15f), u * 2)
        val y = ground * (0.2f + (i % 3) * 0.09f) + sin(t * 1.3f + i * 2f) * u * 0.3f
        drawBird(Offset(x, y), u * (0.45f + (i % 2) * 0.12f), t * 7f + i * 1.7f, colors)
    }
    val grass = u * 0.7f
    drawRect(colors.grass, Offset(0f, ground), Size(size.width, grass))
    drawRect(colors.ground, Offset(0f, ground + grass), Size(size.width, size.height - ground - grass))
    drawRect(colors.groundDeep, Offset(0f, ground + grass + u * 2.6f), Size(size.width, size.height))
    for (i in 0 until 14) {
        val x = size.width * ((i * 37 % 100) / 100f)
        val y = ground + grass + u * (0.8f + (i * 53 % 7) * 0.5f)
        drawCircle(colors.pebble, u * (0.12f + (i % 3) * 0.05f), Offset(x, y))
    }
    if (shake > 0f) {
        // The ground trembling: a zigzag along the cut, as the game draws a quake.
        val path = Path()
        val step = u * 0.6f
        var x = 0f
        path.moveTo(0f, ground + grass + u * 0.6f)
        var up = true
        while (x < size.width) {
            x += step
            path.lineTo(x, ground + grass + u * 0.6f + (if (up) -1 else 1) * u * 0.3f * shake)
            up = !up
        }
        drawPath(path, colors.ink, style = Stroke(u * 0.08f))
    }
    return ground
}

/** A bird seen from afar: two wings that beat with [flap]. */
private fun DrawScope.drawBird(
    at: Offset,
    span: Float,
    flap: Float,
    colors: GameColors,
) {
    val lift = sin(flap) * span * 0.45f
    val path = Path()
    path.moveTo(at.x - span, at.y - lift)
    path.quadraticTo(at.x - span * 0.45f, at.y - span * 0.35f, at.x, at.y)
    path.quadraticTo(at.x + span * 0.45f, at.y - span * 0.35f, at.x + span, at.y - lift)
    drawPath(path, colors.ink, style = Stroke(span * 0.16f, cap = StrokeCap.Round))
}

/** A dog trotting at [feet] as it walks with [walk] (a phase in turns), wagging its tail. */
private fun DrawScope.drawDog(
    feet: Offset,
    size: Float,
    walk: Float,
    colors: GameColors,
) {
    val coat = Color(0xFFB07A52)
    val line = size * 0.06f
    val body = feet + Offset(0f, -size * 0.55f)
    val swing = sin(walk * 2 * PI.toFloat()) * size * 0.18f
    for ((dx, phase) in listOf(-0.35f to 1f, -0.2f to -1f, 0.25f to -1f, 0.4f to 1f)) {
        val top = body + Offset(size * dx, size * 0.1f)
        drawLine(colors.ink, top, Offset(top.x + swing * phase, feet.y), size * 0.12f + line, StrokeCap.Round)
        drawLine(coat, top, Offset(top.x + swing * phase, feet.y), size * 0.12f, StrokeCap.Round)
    }
    val wag = sin(walk * 6f) * size * 0.2f
    drawLine(
        colors.ink,
        body + Offset(-size * 0.5f, 0f),
        body + Offset(-size * 0.85f, -size * 0.35f + wag),
        size * 0.1f,
        StrokeCap.Round,
    )
    drawOval(coat, body - Offset(size * 0.55f, size * 0.22f), Size(size * 1.1f, size * 0.45f))
    drawOval(
        colors.ink,
        body - Offset(size * 0.55f, size * 0.22f),
        Size(size * 1.1f, size * 0.45f),
        style = Stroke(line),
    )
    val head = body + Offset(size * 0.6f, -size * 0.3f)
    drawCircle(coat, size * 0.25f, head)
    drawCircle(colors.ink, size * 0.25f, head, style = Stroke(line))
    drawOval(colors.loadBand, head + Offset(-size * 0.22f, -size * 0.15f), Size(size * 0.16f, size * 0.32f))
    drawCircle(colors.ink, size * 0.04f, head + Offset(size * 0.08f, -size * 0.05f))
    drawCircle(colors.ink, size * 0.06f, head + Offset(size * 0.24f, size * 0.04f))
}

/** A kite on its string from [hand], dancing in the wind, with a tail of bows. */
private fun DrawScope.drawKite(
    hand: Offset,
    at: Offset,
    u: Float,
    t: Float,
    colors: GameColors,
) {
    val sway = Offset(sin(t * 1.1f) * u * 0.6f, sin(t * 1.7f) * u * 0.3f)
    val kite = at + sway
    val string = Path()
    string.moveTo(hand.x, hand.y)
    string.quadraticTo((hand.x + kite.x) / 2 + u, (hand.y + kite.y) / 2 + u * 1.5f, kite.x, kite.y + u * 0.9f)
    drawPath(string, colors.ink, style = Stroke(u * 0.04f))
    val r = u * 0.9f
    val shape = Path()
    shape.moveTo(kite.x, kite.y - r)
    shape.lineTo(kite.x + r * 0.7f, kite.y)
    shape.lineTo(kite.x, kite.y + r)
    shape.lineTo(kite.x - r * 0.7f, kite.y)
    shape.close()
    drawPath(shape, colors.action)
    val half = Path()
    half.moveTo(kite.x, kite.y - r)
    half.lineTo(kite.x + r * 0.7f, kite.y)
    half.lineTo(kite.x, kite.y + r)
    half.close()
    drawPath(half, colors.coin)
    drawPath(shape, colors.ink, style = Stroke(u * 0.07f))
    for (k in 1..3) {
        val bow = kite + Offset(sin(t * 3f + k) * u * 0.3f, r + k * u * 0.45f)
        drawCircle(if (k % 2 == 0) colors.coin else colors.steel, u * 0.14f, bow)
    }
}

/** A cup on a little table, its steam rising and curling away. */
private fun DrawScope.drawCupOfTea(
    feet: Offset,
    u: Float,
    t: Float,
    colors: GameColors,
) {
    val top = feet.y - u * 1.1f
    val line = u * 0.07f
    drawLine(colors.ink, Offset(feet.x, top), feet, u * 0.14f)
    drawLine(
        colors.ink,
        Offset(feet.x - u * 0.4f, feet.y),
        Offset(feet.x + u * 0.4f, feet.y),
        u * 0.12f,
        StrokeCap.Round,
    )
    drawRect(colors.loadBand, Offset(feet.x - u * 0.7f, top - u * 0.15f), Size(u * 1.4f, u * 0.18f))
    drawRect(colors.ink, Offset(feet.x - u * 0.7f, top - u * 0.15f), Size(u * 1.4f, u * 0.18f), style = Stroke(line))
    val cup = Offset(feet.x - u * 0.22f, top - u * 0.55f)
    drawRect(colors.partLight, cup, Size(u * 0.44f, u * 0.4f))
    drawRect(colors.ink, cup, Size(u * 0.44f, u * 0.4f), style = Stroke(line))
    drawArc(
        colors.ink,
        -90f,
        180f,
        false,
        cup + Offset(u * 0.32f, u * 0.08f),
        Size(u * 0.24f, u * 0.24f),
        style = Stroke(line),
    )
    for (k in 0 until 2) {
        val rise = ((t * 0.5f + k * 0.5f) % 1f)
        val steam = Path()
        val x0 = cup.x + u * (0.12f + k * 0.2f)
        val y0 = cup.y - u * 0.1f - rise * u * 0.4f
        steam.moveTo(x0, y0)
        for (step in 1..6) {
            val y = y0 - step * u * 0.18f
            steam.lineTo(x0 + sin(step * 1.2f + t * 3f + k) * u * 0.12f, y)
        }
        drawPath(
            steam,
            colors.partLight.copy(alpha = 0.9f * (1f - rise)),
            style = Stroke(u * 0.08f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.wrap(
    x: Float,
    margin: Float,
): Float {
    val span = size.width + margin * 2
    return ((x + margin) % span + span) % span - margin
}

private fun DrawScope.drawCloud(
    at: Offset,
    u: Float,
    colors: GameColors,
) {
    val white = colors.partLight.copy(alpha = 0.9f)
    drawCircle(white, u * 0.9f, at)
    drawCircle(white, u * 0.7f, at + Offset(u * 1.0f, u * 0.2f))
    drawCircle(white, u * 0.6f, at + Offset(-u * 0.9f, u * 0.25f))
    drawRoundRect(white, at + Offset(-u * 1.5f, u * 0.1f), Size(u * 3.1f, u * 0.75f), CornerRadius(u * 0.4f))
}

/** A line of hills along [ground], [height] tall, moved left by [shift]. */
private fun DrawScope.ridge(
    ground: Float,
    height: Float,
    waves: Float,
    color: Color,
    shift: Float,
) {
    val path = Path()
    path.moveTo(0f, ground)
    val steps = 48
    for (s in 0..steps) {
        val x = size.width * s / steps
        val phase = (x + shift) / size.width * waves * 2 * PI.toFloat()
        val rise = (sin(phase) + 1) / 2 * 0.7f + (sin(phase * 2.3f + 1f) + 1) / 2 * 0.3f
        path.lineTo(x, ground - height * (0.35f + 0.65f * rise))
    }
    path.lineTo(size.width, ground)
    path.close()
    drawPath(path, color)
}

/**
 * A house of the town: [storeys] of plastered brick, the last one possibly still rising (a fraction),
 * windows, a flat roof, and, while it may still grow, steel bars standing out of the roof for the
 * next storey, as homes built a storey at a time are. [crack] draws a crack through its lower storey.
 */
private fun DrawScope.drawHouse(
    left: Float,
    ground: Float,
    width: Float,
    storeys: Float,
    wall: Color,
    colors: GameColors,
    crack: Float = 0f,
    bars: Boolean = true,
) {
    val u = unit()
    val storey = u * 1.9f
    val line = u * 0.09f
    val whole = storeys.toInt()
    val part = storeys - whole
    val top = ground - storey * storeys
    // The storeys that stand, then the one rising: its brick shows, not yet plastered.
    drawRect(wall, Offset(left, ground - storey * whole), Size(width, storey * whole))
    if (part > 0f) {
        drawRect(colors.brick, Offset(left, top), Size(width, storey * part))
        val courses = (storey * part / (u * 0.35f)).toInt()
        for (c in 1..courses) {
            val y = ground - storey * whole - c * u * 0.35f
            drawLine(colors.mortar, Offset(left, y), Offset(left + width, y), u * 0.05f)
        }
    }
    drawRect(colors.ink, Offset(left, top), Size(width, storey * storeys), style = Stroke(line))
    // A slab line at each floor, and windows in every finished storey.
    for (s in 1..whole) {
        val y = ground - storey * s
        drawRect(colors.part, Offset(left - u * 0.15f, y - u * 0.12f), Size(width + u * 0.3f, u * 0.24f))
        drawRect(
            colors.ink,
            Offset(left - u * 0.15f, y - u * 0.12f),
            Size(width + u * 0.3f, u * 0.24f),
            style = Stroke(line),
        )
        val windows = (width / (u * 1.4f)).toInt().coerceAtLeast(1)
        val gap = width / windows
        for (w in 0 until windows) {
            if (s == 1 && w == windows / 2) {
                // A door on the ground floor.
                val door = Offset(left + gap * w + gap * 0.28f, ground - storey * 0.75f)
                drawRect(colors.loadBand, door, Size(gap * 0.44f, storey * 0.75f))
                drawRect(colors.ink, door, Size(gap * 0.44f, storey * 0.75f), style = Stroke(line))
            } else {
                val win = Offset(left + gap * w + gap * 0.25f, y + storey * 0.3f)
                drawRect(colors.skyBottom, win, Size(gap * 0.5f, storey * 0.38f))
                drawRect(colors.ink, win, Size(gap * 0.5f, storey * 0.38f), style = Stroke(line))
            }
        }
    }
    if (bars && part == 0f) {
        for (x in listOf(left + u * 0.15f, left + width - u * 0.15f)) {
            drawLine(colors.ink, Offset(x, top), Offset(x, top - u * 0.7f), u * 0.08f)
        }
    }
    if (crack > 0f) {
        // A crack runs from a corner of a window towards the ground, as far as [crack] has grown.
        val start = Offset(left + width * 0.3f, ground - storey * 0.92f)
        val points =
            listOf(
                start,
                start + Offset(u * 0.25f, storey * 0.2f),
                start + Offset(-u * 0.1f, storey * 0.42f),
                start + Offset(u * 0.3f, storey * 0.62f),
                start + Offset(u * 0.05f, storey * 0.86f),
            )
        val shownTo = (crack * (points.size - 1)).coerceAtMost((points.size - 1).toFloat())
        for (i in 0 until points.size - 1) {
            val share = (shownTo - i).coerceIn(0f, 1f)
            if (share <= 0f) break
            val to = points[i] + (points[i + 1] - points[i]) * share
            drawLine(colors.ink, points[i], to, u * 0.16f, StrokeCap.Round)
        }
    }
}

/** How a person of the story looks. */
private class Figure(
    val skin: Color,
    val shirt: Color,
    val trousers: Color,
    val hair: Color?,
    val bun: Boolean = false,
    val hardHat: Boolean = false,
)

private fun playerFigure(
    colors: GameColors,
    hat: Boolean,
) = Figure(Color(0xFFD9A57C), colors.steel, Color(0xFF3C4A63), Color(0xFF2B2F3A), hardHat = hat)

private fun seniorFigure(colors: GameColors) =
    Figure(Color(0xFFB07A52), colors.grass, Color(0xFF4F4A42), Color(0xFFB8B2A6), hardHat = true)

/** Mrs. Petronila, with the colours her level gives her face, so she is the same person there. */
private fun petronila(): Figure {
    val look = clientLookOf("first-beam")
    return Figure(look.skin, look.shirt, Color(0xFF5B4B6B), look.hair, bun = true)
}

/**
 * A person standing on [feet], [tall] high. [walk] swings the legs and arms (a phase in turns; still
 * at whole numbers). [arm] raises the right arm, from 0 (down) to 1 (held out). [facing] turns the
 * face towards someone: -1 to the left, 1 to the right, 0 straight out of the picture.
 */
private fun DrawScope.drawFigure(
    feet: Offset,
    tall: Float,
    look: Figure,
    colors: GameColors,
    walk: Float = 0f,
    arm: Float = 0f,
    bob: Float = 0f,
    facing: Float = 0f,
) {
    val line = tall * 0.03f
    val swing = sin(walk * 2 * PI.toFloat()) * tall * 0.09f
    val hip = feet + Offset(0f, -tall * 0.42f - abs(sin(walk * 2 * PI.toFloat())) * tall * 0.015f + bob)
    val legW = tall * 0.075f
    // Legs.
    for (side in listOf(-1f, 1f)) {
        val foot = Offset(feet.x + side * tall * 0.06f + side * swing, feet.y)
        drawLine(colors.ink, hip + Offset(side * tall * 0.05f, 0f), foot, legW + line * 2, StrokeCap.Round)
        drawLine(look.trousers, hip + Offset(side * tall * 0.05f, 0f), foot, legW, StrokeCap.Round)
    }
    // The body.
    val bodyTop = hip + Offset(0f, -tall * 0.33f)
    val body = Size(tall * 0.26f, tall * 0.38f)
    val corner = CornerRadius(tall * 0.08f)
    drawRoundRect(look.shirt, bodyTop - Offset(body.width / 2, 0f), body, corner)
    drawRoundRect(colors.ink, bodyTop - Offset(body.width / 2, 0f), body, corner, style = Stroke(line))
    // Arms: one swings as the person walks; the other can be held out, on the side they look to.
    val side = if (facing < 0f) -1f else 1f
    val shoulderL = bodyTop + Offset(-side * body.width / 2, tall * 0.05f)
    val shoulderR = bodyTop + Offset(side * body.width / 2, tall * 0.05f)
    val handL = shoulderL + Offset(-side * (tall * 0.04f + swing * 0.6f), tall * 0.27f)
    val handR =
        shoulderR +
            Offset(
                side * (tall * (0.04f + 0.2f * arm) + swing * 0.6f * (1 - arm)),
                tall * (0.27f - 0.25f * arm),
            )
    for ((from, to) in listOf(shoulderL to handL, shoulderR to handR)) {
        drawLine(colors.ink, from, to, tall * 0.06f + line * 2, StrokeCap.Round)
        drawLine(look.shirt, from, to, tall * 0.06f, StrokeCap.Round)
        drawCircle(look.skin, tall * 0.035f, to)
    }
    // The head, with hair or a hard hat.
    val r = tall * 0.11f
    val head = bodyTop + Offset(0f, -r * 0.95f)
    if (look.hair != null && look.bun) {
        drawCircle(look.hair, r * 0.45f, head + Offset(0f, -r * 1.05f))
        drawCircle(colors.ink, r * 0.45f, head + Offset(0f, -r * 1.05f), style = Stroke(line))
    }
    drawCircle(look.skin, r, head)
    drawCircle(colors.ink, r, head, style = Stroke(line))
    if (look.hair != null && !look.hardHat) {
        drawArc(look.hair, 180f, 180f, true, head - Offset(r, r), Size(r * 2, r * 1.1f))
    }
    // The eyes and the mouth move to the side the person looks at.
    val gaze = Offset(r * 0.3f * facing, 0f)
    drawCircle(colors.ink, r * 0.11f, head + gaze + Offset(-r * 0.36f * (1 - abs(facing) * 0.3f), r * 0.08f))
    drawCircle(colors.ink, r * 0.11f, head + gaze + Offset(r * 0.36f * (1 - abs(facing) * 0.3f), r * 0.08f))
    drawArc(
        colors.ink,
        20f,
        140f,
        false,
        head + gaze + Offset(-r * 0.3f, r * 0.2f),
        Size(r * 0.6f, r * 0.4f),
        style = Stroke(line * 0.9f, cap = StrokeCap.Round),
    )
    if (look.hardHat) drawHardHat(head + Offset(0f, -r * 0.25f), r, colors)
}

/** The game's hard hat, the senior's and soon the player's: a dome and a brim wider than the head. */
private fun DrawScope.drawHardHat(
    brimCentre: Offset,
    r: Float,
    colors: GameColors,
) {
    val line = r * 0.22f
    drawArc(colors.coin, 180f, 180f, true, brimCentre - Offset(r, r * 0.95f), Size(r * 2, r * 1.9f))
    drawArc(
        colors.ink,
        180f,
        180f,
        false,
        brimCentre - Offset(r, r * 0.95f),
        Size(r * 2, r * 1.9f),
        style = Stroke(line),
    )
    drawLine(
        colors.ink,
        brimCentre - Offset(r * 1.35f, 0f),
        brimCentre + Offset(r * 1.35f, 0f),
        line * 1.8f,
        StrokeCap.Round,
    )
}

// 1. A town in the hills at dawn, building a storey at a time.
private fun DrawScope.drawTown(
    t: Float,
    colors: GameColors,
) {
    val ground = drawLand(colors, t, dawn = 1f, sunAt = Offset(0.2f, 0.62f))
    val u = unit()
    val walls = listOf(colors.partLight, colors.mortar, colors.sign, colors.foundation)
    // The houses of the town, each with the storeys it has so far.
    val houses = listOf(-0.02f to 1f, 0.09f to 2f, 0.2f to 3f, 0.52f to 2f, 0.67f to 1f, 0.79f to 2f, 0.92f to 1f)
    houses.forEachIndexed { i, (x, storeys) ->
        drawHouse(sx(x), ground, u * (2.6f + (i % 2) * 0.8f), storeys, walls[i % walls.size], colors)
    }
    // One home grows a storey while we watch.
    val rising = 1f + ((t - 0.8f) / 2.6f).coerceIn(0f, 1f)
    drawHouse(sx(0.36f), ground, u * 3.2f, rising, colors.partLight, colors)
    // Someone carries a bar to it, walking in from the left and stopping beside it.
    val walkTo = sx(0.335f)
    val x = (sx(0.0f) + t * u * 2.2f).coerceAtMost(walkTo)
    val walking = x < walkTo
    val feet = Offset(x, ground + u * 0.35f)
    val tall = u * 2.6f
    val neighbour = Figure(Color(0xFF7A4E33), colors.load, Color(0xFF4F4A42), Color(0xFF2B2F3A))
    drawFigure(feet, tall, neighbour, colors, if (walking) t * 1.4f else 0f, arm = 0.6f, facing = 1f)
    // A dog trots along behind, and sits once they stop.
    drawDog(Offset(x - u * 1.6f, ground + u * 0.35f), u * 0.9f, if (walking) t * 1.4f else 0f, colors)
    // A child flies a kite over the roofs.
    val child = Offset(sx(0.7f), ground + u * 0.35f)
    val kid = Figure(Color(0xFFD9A57C), colors.action, Color(0xFF3C4A63), Color(0xFF6B4A2E))
    drawFigure(child, u * 1.7f, kid, colors, arm = 1f, bob = -abs(sin(t * 2.2f)) * u * 0.12f, facing = -0.6f)
    drawKite(child + Offset(u * 0.5f, -u * 1.25f), Offset(sx(0.6f), ground * 0.42f), u, t, colors)
    val hand = feet + Offset(tall * 0.2f, -tall * 0.62f)
    drawLine(
        colors.ink,
        hand - Offset(u * 1.3f, u * 0.3f),
        hand + Offset(u * 1.3f, u * 0.3f),
        u * 0.18f,
        StrokeCap.Round,
    )
    drawLine(
        colors.steel,
        hand - Offset(u * 1.3f, u * 0.3f),
        hand + Offset(u * 1.3f, u * 0.3f),
        u * 0.1f,
        StrokeCap.Round,
    )
}

// 2. The ground shakes, and some houses crack.
private fun DrawScope.drawShake(
    t: Float,
    colors: GameColors,
) {
    // Shakes come and die away, one after another.
    val since = (t - 0.4f).coerceAtLeast(0f) % 3.2f
    val strength = if (t < 0.4f) 0f else exp(-since * 1.3f)
    val jiggle = sin(t * 38f) * strength
    val u = unit()
    val ground = drawLand(colors, t, shake = strength)
    val walls = listOf(colors.partLight, colors.mortar, colors.sign, colors.foundation)
    val crack = ((t - 0.7f) / 1.4f).coerceIn(0f, 1f)
    val houses = listOf(0.0f to 1f, 0.12f to 2f, 0.27f to 1f, 0.42f to 3f, 0.58f to 2f, 0.86f to 1f)
    translate(left = jiggle * u * 0.25f) {
        houses.forEachIndexed { i, (x, storeys) ->
            val cracks = i == 2 || i == 3
            rotate(jiggle * (if (cracks) 1.6f else 0.6f), Offset(sx(x) + u * 1.5f, ground)) {
                drawHouse(
                    sx(x),
                    ground,
                    u * (2.8f + (i % 2) * 0.8f),
                    storeys,
                    walls[i % walls.size],
                    colors,
                    crack = if (cracks) crack else 0f,
                )
            }
        }
    }
    // Dust where the cracked houses stand, while the ground moves.
    for ((x, k) in listOf(0.3f to 0, 0.46f to 1, 0.49f to 2)) {
        val puff = (strength * (0.7f + 0.3f * sin(t * 5f + k))).coerceAtLeast(0f)
        if (puff > 0.05f) {
            val at = Offset(sx(x) + k * u * 0.6f, ground - u * (0.3f + k * 0.2f) - (1 - strength) * u)
            drawCircle(colors.dust.copy(alpha = 0.45f * puff), u * (0.4f + 0.3f * k), at)
        }
    }
    // Bits of plaster drop from the cracked houses at each shake.
    for (k in 0 until 4) {
        val fall = (since * 1.6f - k * 0.15f).coerceIn(0f, 1f)
        if (t > 0.4f && fall in 0.01f..0.99f) {
            val x = sx(if (k % 2 == 0) 0.3f else 0.46f) + k * u * 0.4f
            val y = ground - u * 1.6f + fall * fall * u * 1.6f
            drawRect(colors.mortar, Offset(x, y), Size(u * 0.22f, u * 0.16f))
            drawRect(colors.ink, Offset(x, y), Size(u * 0.22f, u * 0.16f), style = Stroke(u * 0.04f))
        }
    }
    // A person in the street holds still and looks; nobody is hurt.
    val passer = Figure(Color(0xFFF2D0B1), colors.steel, Color(0xFF5B4B6B), Color(0xFF6B4A2E))
    drawFigure(Offset(sx(0.77f), ground + u * 0.35f), u * 2.6f, passer, colors, facing = -1f)
}

// 3. The firm: the player walks up and the senior hands over a hard hat.
private fun DrawScope.drawFirm(
    t: Float,
    colors: GameColors,
    measurer: TextMeasurer,
    firm: String,
) {
    val ground = drawLand(colors, t, sunAt = Offset(0.85f, 0.25f))
    val u = unit()
    // The firm's small office: two storeys, a wide window, its name on a sign.
    val left = sx(0.4f)
    val width = u * 7.5f
    drawHouse(left, ground, width, 2f, colors.sign, colors, bars = false)
    val signTop = ground - u * 1.9f * 2 - u * 1.4f
    val signSize = Size(width * 0.9f, u * 1.1f)
    val signAt = Offset(left + width * 0.05f, signTop)
    drawRoundRect(colors.ink, signAt + Offset(u * 0.12f, u * 0.12f), signSize, CornerRadius(u * 0.3f))
    drawRoundRect(colors.action, signAt, signSize, CornerRadius(u * 0.3f))
    drawRoundRect(colors.ink, signAt, signSize, CornerRadius(u * 0.3f), style = Stroke(u * 0.08f))
    val style = TextStyle(fontSize = (u * 0.62f).toSp(), fontWeight = FontWeight.Black, color = colors.actionText)
    val name = measurer.measure(firm, style)
    drawText(
        name,
        topLeft = signAt + Offset((signSize.width - name.size.width) / 2, (signSize.height - name.size.height) / 2),
    )
    // A cup of tea steams on a little table by the door: the firm is expecting someone.
    drawCupOfTea(Offset(left + width + u * 0.9f, ground + u * 0.3f), u, t, colors)
    val tall = u * 3f
    // The senior waits at the door.
    val seniorAt = Offset(left + width * 0.2f, ground + u * 0.35f)
    val handing = ((t - 2.4f) / 1.1f).coerceIn(0f, 1f)
    drawFigure(
        seniorAt,
        tall,
        seniorFigure(colors),
        colors,
        arm =
            if (t >
                2f
            ) {
                1f - handing * 0.3f
            } else {
                0f
            },
        facing = -1f,
    )
    // The player walks in from the left and stops in front of the senior.
    val stop = seniorAt.x - u * 2.6f
    val x = (sx(0.0f) + t * u * 2.4f).coerceAtMost(stop)
    val walking = x < stop
    val playerAt = Offset(x, ground + u * 0.35f)
    val wearing = handing >= 1f
    drawFigure(playerAt, tall, playerFigure(colors, wearing), colors, if (walking) t * 1.5f else 0f, facing = 1f)
    if (!wearing && t > 2f) {
        // The hat goes from the senior's hand to the player's head, in a small arc.
        val from = seniorAt + Offset(-tall * 0.3f, -tall * 0.7f)
        val to = playerAt + Offset(0f, -tall * 0.94f)
        val at = from + (to - from) * handing + Offset(0f, -sin(handing * PI.toFloat()) * u * 1.2f)
        drawHardHat(at, tall * 0.11f, colors)
    }
    if (wearing) {
        // A little shine on the new hat.
        val shine = ((t - 3.5f) * 2f).coerceIn(0f, 1f) * (0.5f + 0.5f * sin(t * 4f))
        val head = playerAt + Offset(0f, -tall * 1.02f)
        for (k in 0 until 4) {
            val a = k * PI.toFloat() / 2 + PI.toFloat() / 4
            val d = Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * u * 0.8f
            drawLine(colors.coin.copy(alpha = shine), head + d * 0.7f, head + d * 1.1f, u * 0.12f, StrokeCap.Round)
        }
    }
}

// 4. Mrs. Petronila waits with her books, and the reading room she wants is drawn over her garden.
private fun DrawScope.drawClientScene(
    t: Float,
    colors: GameColors,
) {
    val ground = drawLand(colors, t, sunAt = Offset(0.12f, 0.2f))
    val u = unit()
    // Her house and her garden: a tree, and flowers.
    drawHouse(sx(0.02f), ground, u * 3.6f, 1f, colors.mortar, colors, bars = false)
    val garden = sx(0.49f)
    val trunk = Offset(garden + u * 5.5f, ground)
    drawRect(colors.loadBand, trunk - Offset(u * 0.25f, u * 2.6f), Size(u * 0.5f, u * 2.6f))
    val leaves = colors.grass
    val sway = sin(t * 1.2f) * u * 0.12f
    drawCircle(leaves, u * 1.5f, trunk + Offset(sway, -u * 3.2f))
    drawCircle(colors.ink, u * 1.5f, trunk + Offset(sway, -u * 3.2f), style = Stroke(u * 0.08f))
    for (k in 0 until 5) {
        val f = Offset(garden + u * (0.6f + k * 0.9f), ground + u * 0.2f)
        drawLine(colors.ink, f, f - Offset(0f, u * 0.6f), u * 0.06f)
        drawCircle(if (k % 2 == 0) colors.action else colors.coin, u * 0.22f, f - Offset(0f, u * 0.7f))
    }
    // The promise: the reading room she asked for, drawn in dashes over the garden, coming into view.
    val promise = ((t - 1.2f) / 1.6f).coerceIn(0f, 1f)
    if (promise > 0f) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(u * 0.4f, u * 0.25f))
        val roomLeft = garden - u * 0.2f
        val roomW = u * 5f
        val legs = u * 2.6f
        val floor = ground - legs
        val roof = floor - u * 2f
        val ink = colors.accent.copy(alpha = promise)
        val stroke = Stroke(u * 0.12f, pathEffect = dash, cap = StrokeCap.Round)
        for (x in listOf(
            roomLeft,
            roomLeft + roomW,
        )) {
            drawLine(ink, Offset(x, ground), Offset(x, roof), u * 0.12f, pathEffect = dash)
        }
        drawRect(ink, Offset(roomLeft, roof), Size(roomW, floor - roof), style = stroke)
        // Shelves of books inside it.
        for (row in 0 until 2) {
            val y = floor - u * (0.6f + row * 0.7f)
            for (b in 0 until 7) {
                val c = listOf(colors.action, colors.steel, colors.coin, colors.grass)[(b + row) % 4]
                drawRect(
                    c.copy(alpha = 0.7f * promise),
                    Offset(roomLeft + u * (0.5f + b * 0.55f), y - u * 0.5f),
                    Size(u * 0.4f, u * 0.5f),
                )
            }
        }
    }
    // Mrs. Petronila, a pile of books in her arms, which wobbles now and then.
    val her = Offset(sx(0.38f), ground + u * 0.35f)
    val tall = u * 3f
    drawFigure(her, tall, petronila(), colors, arm = 0.6f, facing = -0.7f)
    // Held at her side, clear of her face.
    val pile = her + Offset(-tall * 0.32f, -tall * 0.42f)
    val wobble = sin(t * 2.4f) * 2.5f
    rotate(wobble, pile) {
        val books = listOf(colors.steel, colors.action, colors.coin, colors.grass, colors.brick)
        books.forEachIndexed { i, c ->
            val w = u * (1.1f - (i % 2) * 0.15f)
            val at = pile + Offset(-w / 2 + (i % 3 - 1) * u * 0.06f, -u * 0.22f * (i + 1))
            drawRect(c, at, Size(w, u * 0.22f))
            drawRect(colors.ink, at, Size(w, u * 0.22f), style = Stroke(u * 0.05f))
        }
    }
    // The player, in the new hat, has come to see her.
    drawFigure(Offset(sx(0.26f), ground + u * 0.35f), tall, playerFigure(colors, true), colors, facing = 1f)
}

// 5. Let's build: a first frame goes up, column by column, then its beam and its floor.
private fun DrawScope.drawFirstFrame(
    t: Float,
    colors: GameColors,
) {
    val ground = drawLand(colors, t, sunAt = Offset(0.8f, 0.18f))
    val u = unit()
    val bay = u * 3f
    val storey = u * 2.8f
    val left = size.width / 2 - bay
    val part = u * 0.45f
    val line = u * 0.08f
    // Footings first, then the columns rise one after another, then the beams drop on, then the slab.
    val columns = 3
    for (c in 0 until columns) {
        val x = left + bay * c
        drawRect(colors.foundation, Offset(x - part, ground), Size(part * 2, part))
        drawRect(colors.ink, Offset(x - part, ground), Size(part * 2, part), style = Stroke(line))
        val grow = ((t - 0.3f - c * 0.45f) / 0.6f).coerceIn(0f, 1f)
        if (grow > 0f) {
            val top = ground - storey * grow
            drawRect(colors.part, Offset(x - part / 2, top), Size(part, ground - top))
            drawRect(colors.partLight, Offset(x - part / 2, top), Size(part * 0.3f, ground - top))
            drawRect(colors.ink, Offset(x - part / 2, top), Size(part, ground - top), style = Stroke(line))
        }
    }
    for (b in 0 until columns - 1) {
        val drop = ((t - 1.8f - b * 0.4f) / 0.5f).coerceIn(0f, 1f)
        if (drop > 0f) {
            val y = ground - storey - (1 - drop) * u * 3f
            val from = Offset(left + bay * b - part / 2, y - part / 2)
            val beam = Size(bay + part, part)
            drawRect(colors.part, from, beam)
            drawRect(colors.ink, from, beam, style = Stroke(line))
            if (drop >= 1f) {
                drawCircle(colors.joint, part * 0.3f, Offset(left + bay * b, y))
                drawCircle(colors.joint, part * 0.3f, Offset(left + bay * (b + 1), y))
            }
        }
    }
    val slab = ((t - 2.8f) / 0.6f).coerceIn(0f, 1f)
    if (slab > 0f) {
        val top = ground - storey - part / 2 - part * 0.8f
        drawRect(colors.slab.copy(alpha = slab), Offset(left - part, top), Size(bay * 2 + part * 2, part * 0.8f))
        drawRect(
            colors.ink.copy(alpha = slab),
            Offset(left - part, top),
            Size(bay * 2 + part * 2, part * 0.8f),
            style = Stroke(line),
        )
        // Crates for the weight the floor will carry.
        for (k in 0 until 3) {
            val crate = Offset(left + bay * 0.3f + k * bay * 0.6f, top - u * 0.7f)
            drawRect(colors.load.copy(alpha = slab), crate, Size(u * 0.7f, u * 0.7f))
            drawRect(colors.ink.copy(alpha = slab), crate, Size(u * 0.7f, u * 0.7f), style = Stroke(line))
        }
    }
    // The player and the senior, beside it: the senior points at it, the player gets to work.
    val tall = u * 2.9f
    drawFigure(Offset(left - u * 2.2f, ground + u * 0.35f), tall, seniorFigure(colors), colors, arm = 1f, facing = 1f)
    val hop = if (slab >= 1f) -abs(sin((t - 3.4f) * 5f)) * u * 0.35f else 0f
    val player = Offset(left + bay * 2 + u * 2f, ground + u * 0.35f)
    drawFigure(
        player,
        tall,
        playerFigure(colors, true),
        colors,
        bob = hop,
        arm =
            if (slab >=
                1f
            ) {
                1f
            } else {
                0f
            },
        facing = -1f,
    )
}

private const val NANOS = 1_000_000_000f
private const val BIRDS = 4

/** The moment a still picture is drawn at: after everything in it has happened. */
private const val STILL = 5f
private const val CROSSFADE = 0.7f
private val WIDE_CAPTION = 600.dp
private val ROOMY_CAPTION = 560.dp
private val SIGN_OVERLAP = 28.dp
private val SKIP_WIDE = 128.dp
private val CAPTION_WIDE = 40.sp
private val CAPTION_WIDE_LINE = 48.sp
private val CAPTION_NARROW = 24.sp
private val CAPTION_NARROW_LINE = 30.sp
private val LINE_WIDE = 960.dp
private val LINE_RISE = 10.dp
private const val LINE_DELAY = 0.25f
private const val LINE_FADE = 0.5f
private val LINE_WIDTH = 620.dp
private val DOT_ROW_WIDTH = 96.dp
private val DOT_SIZE = 14.dp
