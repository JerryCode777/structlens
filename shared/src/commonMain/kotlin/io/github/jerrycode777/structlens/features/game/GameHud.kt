package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.gameNotice
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.game_goal
import io.github.jerrycode777.structlens.resources.game_goal_furniture
import io.github.jerrycode777.structlens.resources.game_goal_open
import io.github.jerrycode777.structlens.resources.game_goal_people
import io.github.jerrycode777.structlens.resources.game_goal_quake
import io.github.jerrycode777.structlens.resources.game_goal_sway
import io.github.jerrycode777.structlens.resources.game_goal_wind
import io.github.jerrycode777.structlens.resources.game_learned
import io.github.jerrycode777.structlens.resources.game_stars
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal const val GAME_TEST_TAG = "game-test"
internal const val GAME_PHASES_TAG = "game-phases"
internal const val GAME_WHY_TAG = "game-why"

/**
 * What stands on the site is written dark on cream,
 * whatever the theme of the app: the signs are the same by day and at dusk.
 */
@Composable
internal fun HudTheme(content: @Composable () -> Unit) {
    StructLensTheme(darkTheme = false, content = content)
}

/** The sentence every screen of the game carries, in the language of the app: small, and always there. */
@Composable
internal fun GameNoticeLine(modifier: Modifier = Modifier) {
    val colors = gameColors()
    Text(
        text = gameNotice(LocalAppLanguage.current.content),
        style = MaterialTheme.typography.labelSmall,
        color = colors.sign,
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.ink.copy(alpha = NOTICE_ALPHA))
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xxs),
    )
}

/** The one big round button of a level: test what was built. */
@Composable
internal fun TestButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    big: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk by animateDpAsState(if (pressed && enabled) TEST_DEPTH else 0.dp)
    val side = if (big) TEST_BIG else TEST_SMALL
    val off = if (enabled) 1f else TEST_OFF
    Box(modifier.padding(top = TEST_DEPTH).size(side).background(colors.actionSide.copy(alpha = off), RoundShape)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier =
                Modifier
                    .offset(y = sunk - TEST_DEPTH)
                    .size(side)
                    .clip(RoundShape)
                    .background(if (enabled) colors.action else lerp(colors.action, colors.sign, TEST_FADED))
                    .border(TEST_EDGE, colors.ink.copy(alpha = off), RoundShape)
                    .testTag(GAME_TEST_TAG)
                    .clickable(
                        interaction,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick,
                    ),
        ) {
            Canvas(Modifier.size(side * PLAY_SIZE)) {
                // A triangle that points on: go.
                val path = Path()
                path.moveTo(size.width * PLAY_LEFT, 0f)
                path.lineTo(size.width, size.height / 2)
                path.lineTo(size.width * PLAY_LEFT, size.height)
                path.close()
                drawPath(path, colors.actionText.copy(alpha = off))
            }
            Text(text, style = GameType.label(), color = colors.actionText.copy(alpha = off), maxLines = 1)
        }
    }
}

@Composable
internal fun ToolButton(
    name: String,
    price: String?,
    description: String,
    selected: Boolean,
    width: Dp,
    roomy: Boolean,
    onClick: () -> Unit,
    target: TutorialTarget? = null,
    dear: Boolean = false,
    sign: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs, Alignment.CenterVertically),
        modifier =
            Modifier
                .width(width)
                .heightIn(min = if (roomy) ROOMY_TOOL else TOOL)
                .clip(ButtonShape)
                // The piece in hand lies on a lit plate with a thick edge; the others lie flat on the tray.
                .background(if (selected) colors.button else Color.Transparent)
                .border(if (selected) 2.5.dp else 0.dp, if (selected) colors.accent else Color.Transparent, ButtonShape)
                .then(if (target != null) Modifier.tutorialTarget(target) else Modifier)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(vertical = Spacing.Xs, horizontal = Spacing.Xxs),
    ) {
        Canvas(Modifier.size(if (roomy) 34.dp else 26.dp)) { sign() }
        Text(
            text = name,
            style = GameType.label(),
            color = colors.signText,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        // "3 a cell" may take a second line on a narrow piece rather than lose its words.
        if (price !=
            null
        ) {
            PriceTag(price, coin = 11.dp, color = if (dear) colors.refused else colors.signText, lines = 2)
        }
    }
}

/** A small picture of a part of [type], in its own material, for its place on the tray. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.partSign(
    type: PartType,
    colors: GameColors,
) {
    val side = size.minDimension
    val inset = side * SIGN_INSET
    when (type.kind) {
        PartKind.COLUMN -> {
            drawBar(type, Offset(side / 2, side - inset / 2), Offset(side / 2, inset / 2), side, colors.part, colors)
        }

        PartKind.BEAM -> {
            drawBar(type, Offset(inset / 2, side / 2), Offset(side - inset / 2, side / 2), side, colors.part, colors)
        }

        PartKind.BRACE -> {
            drawBar(
                type,
                Offset(inset, side - inset),
                Offset(side - inset, inset),
                side * SIGN_BRACE,
                colors.part,
                colors,
            )
        }

        PartKind.WALL -> {
            drawPanel(
                Path(),
                listOf(
                    Offset(inset, side - inset),
                    Offset(side - inset, side - inset),
                    Offset(side - inset, inset),
                    Offset(inset, inset),
                ),
                side * SIGN_WALL,
                colors.part,
                colors,
            )
        }
    }
}

/** One picture of a [PhaseStrip]: a load of the test and, for a building's sideways load, the way it comes [along]. */
internal data class PhaseMark(
    val phase: RunPhase,
    val along: Axis? = null,
)

/**
 * The loads of a test as a row of pictures, lit in turn: furniture, people, wind, quake, and in a
 * building each sideways load once along each way, with a small plan that shows which. Those
 * already applied stay lit, the one under way ([now], an index in [marks]) is ringed, and those to
 * come are faint. [words], the phase on screen in words, is what a screen reader hears.
 */
@Composable
internal fun PhaseStrip(
    marks: List<PhaseMark>,
    now: Int,
    words: String,
) {
    val colors = gameColors()
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = Modifier.testTag(GAME_PHASES_TAG).semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        marks.forEachIndexed { index, mark ->
            val done = index < now
            val here = index == now
            val ink = colors.signText.copy(alpha = if (done || here) 1f else PHASE_FAINT)
            val fill =
                when {
                    here -> colors.coin
                    done -> colors.coin.copy(alpha = PHASE_DONE)
                    else -> Color.Transparent
                }
            Box(Modifier.size(PHASE_ICON + if (mark.along != null) PHASE_BADGE_OUT else 0.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(PHASE_ICON)
                            .clip(RoundShape)
                            .background(fill)
                            .border(if (here) 2.5.dp else 1.5.dp, ink, RoundShape),
                ) {
                    Canvas(Modifier.size(PHASE_ICON * PHASE_PICTURE)) { phaseIcon(mark.phase, ink) }
                }
                mark.along?.let { along ->
                    Canvas(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(PHASE_BADGE)
                            .clip(RoundShape)
                            .background(colors.sign)
                            .border(1.dp, ink, RoundShape),
                    ) { wayIcon(along, ink) }
                }
            }
        }
    }
}

/**
 * The way a sideways load comes, as on the plan: a small square, and an arrow across it from side
 * to side along X, or from front to back (up the sheet) along Y.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.wayIcon(
    along: Axis,
    ink: Color,
) {
    val w = size.width
    val h = size.height
    val line = w * PHASE_LINE
    drawRect(
        ink.copy(alpha = PHASE_FAINT),
        Offset(w * 0.3f, h * 0.3f),
        androidx.compose.ui.geometry
            .Size(w * 0.4f, h * 0.4f),
        style = Stroke(line * 0.8f),
    )
    val (from, to) =
        if (along == Axis.X) {
            Offset(w * 0.18f, h / 2) to Offset(w * 0.82f, h / 2)
        } else {
            Offset(w / 2, h * 0.82f) to Offset(w / 2, h * 0.18f)
        }
    drawLine(ink, from, to, line, StrokeCap.Round)
    val back = (from - to) / (from - to).getDistance() * (w * 0.2f)
    val side = Offset(-back.y, back.x)
    drawLine(ink, to, to + back + side, line, StrokeCap.Round)
    drawLine(ink, to, to + back - side, line, StrokeCap.Round)
}

/** The goal of a level as small pictures: what it will carry and face, a space kept open, a sway limit; and the same in words. */
@Composable
internal fun GoalStrip(
    people: Boolean,
    wind: Boolean,
    quake: Boolean,
    open: Boolean,
    sway: Boolean,
) {
    val colors = gameColors()
    val phases =
        buildList {
            add(RunPhase.DEAD)
            if (people) add(RunPhase.LIVE)
            if (wind) add(RunPhase.WIND)
            if (quake) add(RunPhase.QUAKE)
        }
    val names =
        phases.map {
            when (it) {
                RunPhase.DEAD -> stringResource(Res.string.game_goal_furniture)
                RunPhase.LIVE -> stringResource(Res.string.game_goal_people)
                RunPhase.WIND -> stringResource(Res.string.game_goal_wind)
                RunPhase.QUAKE -> stringResource(Res.string.game_goal_quake)
            }
        } +
            listOfNotNull(
                stringResource(Res.string.game_goal_open).takeIf { open },
                stringResource(Res.string.game_goal_sway).takeIf { sway },
            )
    val words = stringResource(Res.string.game_goal, names.joinToString(", "))
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .padding(
                    top = Spacing.Xxs,
                ).semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        for (phase in phases) Canvas(Modifier.size(GOAL_ICON)) { phaseIcon(phase, colors.signTextSoft) }
        if (open) {
            Canvas(Modifier.size(GOAL_ICON)) {
                // A dashed box: a space that stays open.
                drawRect(
                    colors.open,
                    style =
                        Stroke(
                            size.minDimension * PHASE_LINE,
                            pathEffect =
                                androidx.compose.ui.graphics.PathEffect
                                    .dashPathEffect(floatArrayOf(3f, 2f)),
                        ),
                )
            }
        }
        if (sway) {
            Canvas(Modifier.size(GOAL_ICON)) {
                // A double arrow held short: it may move only so far.
                val y = size.height / 2
                val line = size.minDimension * PHASE_LINE
                val ink = colors.signTextSoft
                drawLine(ink, Offset(size.width * 0.15f, y), Offset(size.width * 0.85f, y), line, StrokeCap.Round)
                for (end in listOf(0.15f to 1f, 0.85f to -1f)) {
                    val x = size.width * end.first
                    drawLine(
                        ink,
                        Offset(x, y),
                        Offset(x + size.width * 0.18f * end.second, y - size.height * 0.2f),
                        line,
                        StrokeCap.Round,
                    )
                    drawLine(
                        ink,
                        Offset(x, y),
                        Offset(x + size.width * 0.18f * end.second, y + size.height * 0.2f),
                        line,
                        StrokeCap.Round,
                    )
                }
                drawLine(
                    ink,
                    Offset(size.width * 0.5f, size.height * 0.15f),
                    Offset(
                        size.width * 0.5f,
                        size.height * 0.85f,
                    ),
                    line,
                    StrokeCap.Round,
                )
            }
        }
    }
}

/** The small picture of a phase: a sofa, a person, the wind, the ground shaking. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.phaseIcon(
    phase: RunPhase,
    ink: Color,
) {
    val w = size.width
    val h = size.height
    val line = w * PHASE_LINE
    when (phase) {
        RunPhase.DEAD -> {
            drawRect(
                ink,
                Offset(w * 0.1f, h * 0.45f),
                androidx.compose.ui.geometry
                    .Size(w * 0.8f, h * 0.25f),
                style = Stroke(line),
            )
            drawRect(
                ink,
                Offset(w * 0.1f, h * 0.25f),
                androidx.compose.ui.geometry
                    .Size(w * 0.8f, h * 0.2f),
                style = Stroke(line),
            )
            drawLine(ink, Offset(w * 0.2f, h * 0.7f), Offset(w * 0.2f, h * 0.85f), line)
            drawLine(ink, Offset(w * 0.8f, h * 0.7f), Offset(w * 0.8f, h * 0.85f), line)
        }

        RunPhase.LIVE -> {
            drawCircle(ink, w * 0.14f, Offset(w / 2, h * 0.22f), style = Stroke(line))
            drawLine(ink, Offset(w / 2, h * 0.38f), Offset(w / 2, h * 0.65f), line, StrokeCap.Round)
            drawLine(ink, Offset(w / 2, h * 0.65f), Offset(w * 0.3f, h * 0.92f), line, StrokeCap.Round)
            drawLine(ink, Offset(w / 2, h * 0.65f), Offset(w * 0.7f, h * 0.92f), line, StrokeCap.Round)
            drawLine(ink, Offset(w * 0.25f, h * 0.48f), Offset(w * 0.75f, h * 0.48f), line, StrokeCap.Round)
        }

        RunPhase.WIND -> {
            for ((y, long) in listOf(0.28f to 0.75f, 0.5f to 0.9f, 0.72f to 0.6f)) {
                drawLine(ink, Offset(w * 0.08f, h * y), Offset(w * long, h * y), line, StrokeCap.Round)
            }
        }

        RunPhase.QUAKE -> {
            val path = Path()
            path.moveTo(0f, h * 0.55f)
            for (i in 1..6) path.lineTo(w * i / 6f, h * if (i % 2 == 0) 0.55f else 0.3f)
            drawPath(path, ink, style = Stroke(line, cap = StrokeCap.Round))
            drawLine(ink, Offset(0f, h * 0.8f), Offset(w, h * 0.8f), line, StrokeCap.Round)
        }
    }
}

/** What the level showed, on a narrow ribbon: learned, in a line or two. */
@Composable
internal fun LearnedRibbon(lesson: String) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(ButtonShape)
                .background(colors.coin.copy(alpha = NOTE_FILL))
                .border(1.5.dp, colors.coinEdge, ButtonShape)
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    ) {
        Text(stringResource(Res.string.game_learned), style = GameType.label(), color = colors.coinEdge)
        Text(lesson, style = GameType.label(), color = colors.signText)
    }
}

/** A short text of the game under its own heading, set apart from what the test and the coach say. */
@Composable
internal fun NoteCard(
    heading: String,
    text: String,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(ButtonShape)
                .background(colors.coin.copy(alpha = NOTE_FILL))
                .border(1.5.dp, colors.coinEdge, ButtonShape)
                .padding(Spacing.Md),
    ) {
        Text(heading, style = GameType.label(), color = colors.signTextSoft)
        Text(text, style = GameType.body(), color = colors.signText)
    }
}

/**
 * Three stars, [earned] of them filled, and the same in words. With [pop] each earned star lands
 * in its place with a small bounce, one after the other; without it they are simply there.
 */
@Composable
internal fun Stars(
    earned: Int,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    pop: Boolean = false,
) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val words = stringResource(Res.string.game_stars, earned)
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = words },
    ) {
        repeat(MOST_STARS) { index ->
            val grown = remember(earned, pop) { Animatable(if (pop && index < earned) 0f else 1f) }
            if (pop && index < earned) {
                LaunchedEffect(earned) {
                    delay(STAR_WAIT * index)
                    sounds.play(SoundCue.STAR)
                    grown.animateTo(1f, spring(dampingRatio = STAR_BOUNCE, stiffness = Spring.StiffnessMediumLow))
                }
            }
            Canvas(Modifier.size(size)) {
                val star = starPath(this.size.minDimension)
                // An empty star is its outline alone, so the count reads without colour.
                drawPath(star, colors.ink, style = Stroke(this.size.minDimension * STAR_EDGE))
                if (index < earned) {
                    scale(grown.value.coerceAtLeast(0f)) {
                        drawPath(star, colors.star)
                        drawPath(star, colors.ink, style = Stroke(this.size.minDimension * STAR_EDGE))
                    }
                }
            }
        }
    }
}

private fun starPath(side: Float): Path {
    val path = Path()
    val centre = side / 2
    for (i in 0 until STAR_POINTS * 2) {
        val radius = (if (i % 2 == 0) centre else centre * STAR_INNER) * STAR_FIT
        val angle = kotlin.math.PI * i / STAR_POINTS - kotlin.math.PI / 2
        val x = centre + radius * kotlin.math.cos(angle).toFloat()
        val y = centre + radius * kotlin.math.sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private val PHASE_ICON = 34.dp
private val PHASE_BADGE = 18.dp
private val PHASE_BADGE_OUT = 6.dp
private val GOAL_ICON = 18.dp
private const val PHASE_PICTURE = 0.62f
private const val PHASE_FAINT = 0.35f
private const val PHASE_DONE = 0.45f
private const val PHASE_LINE = 0.1f
private val TOOL = 64.dp
private val ROOMY_TOOL = 88.dp
private val TEST_BIG = 96.dp
private val TEST_SMALL = 76.dp
private val TEST_DEPTH = 6.dp
private val TEST_EDGE = 3.dp
private const val TEST_OFF = 0.45f
private const val TEST_FADED = 0.55f
private const val PLAY_SIZE = 0.3f
private const val PLAY_LEFT = 0.15f
private const val NOTICE_ALPHA = 0.72f
private const val NOTE_FILL = 0.18f
private const val SIGN_INSET = 0.16f
private const val SIGN_BRACE = 1.6f
private const val SIGN_WALL = 0.45f
private const val MOST_STARS = 3
private const val STAR_POINTS = 5
private const val STAR_INNER = 0.45f
private const val STAR_FIT = 0.9f
private const val STAR_EDGE = 0.07f
private const val STAR_WAIT = 220L
private const val STAR_BOUNCE = 0.42f
