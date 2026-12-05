package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.CommissionText
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_story_mentor
import io.github.jerrycode777.structlens.resources.game_story_take_job
import org.jetbrains.compose.resources.stringResource

/*
 * The story of the game on the level screen: the client who asks for the building, and what they
 * say after the test. Every client is drawn from a few shapes and varied by colour, hair and hat;
 * none is anybody, and the same level always has the same face. The words are the game's
 * (GameStory); nothing here is said by an AI.
 */

internal const val CLIENT_DIALOGUE_TAG = "game-client-dialogue"
internal const val CLIENT_REACTION_TAG = "game-client-reaction"

/** How a client looks while they speak. */
internal enum class ClientMood { ASKING, PLEASED, DUSTY }

/**
 * A client's face, drawn: [seed] picks the skin, the hair and the hat, so a level's client always
 * looks the same. [mood] changes the mouth and, after a collapse, covers them in dust.
 */
@Composable
internal fun ClientPortrait(
    seed: String,
    mood: ClientMood,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val look = clientLookOf(seed)
    Canvas(modifier.clearAndSetSemantics { }) { drawClient(look, mood, colors) }
}

/** What a client looks like, chosen once from their seed. */
internal class ClientLook(
    val skin: Color,
    val hair: Color,
    val shirt: Color,
    /** 0 short, 1 in a bun, 2 long, 3 none. */
    val hairStyle: Int,
    /** 0 none, 1 a cap in the shirt's colour, 2 a brimmed hat in the hair's colour. */
    val hat: Int,
)

/**
 * What the client of [seed] (a level's id) looks like: the same seed always gives the same look,
 * so every view that draws them, flat or in 3D, draws the same person.
 */
internal fun clientLookOf(seed: String): ClientLook {
    // A small, fixed mix of the seed: no randomness, the same seed gives the same face.
    var mix = SEED
    for (c in seed) mix = mix * MULTIPLIER + c.code

    fun pick(
        count: Int,
        shift: Int,
    ): Int = ((mix ushr shift) and 0xFF) % count
    return ClientLook(
        skin = SKINS[pick(SKINS.size, 0)],
        hair = HAIRS[pick(HAIRS.size, 8)],
        shirt = SHIRTS[pick(SHIRTS.size, 16)],
        hairStyle = pick(HAIR_STYLES, 4),
        hat = pick(HATS, 20),
    )
}

private fun DrawScope.drawClient(
    look: ClientLook,
    mood: ClientMood,
    colors: GameColors,
) {
    val side = size.minDimension
    val line = side * LINE
    val ink = colors.ink
    val head = Offset(size.width / 2, size.height * HEAD_Y)
    val r = side * HEAD
    // Shoulders, then the head over them.
    val shoulders = Path()
    shoulders.moveTo(size.width * 0.12f, size.height)
    shoulders.cubicTo(
        size.width * 0.14f,
        size.height * 0.72f,
        size.width * 0.86f,
        size.height * 0.72f,
        size.width * 0.88f,
        size.height,
    )
    shoulders.close()
    drawPath(shoulders, look.shirt)
    drawPath(shoulders, ink, style = Stroke(line))
    // Hair behind the head for the long styles.
    if (look.hairStyle == HAIR_LONG) drawCircle(look.hair, r * 1.12f, head + Offset(0f, r * 0.25f))
    drawCircle(look.skin, r, head)
    drawCircle(ink, r, head, style = Stroke(line))
    when (look.hairStyle) {
        HAIR_SHORT -> {
            drawArc(look.hair, 180f, 180f, true, head - Offset(r, r), Size(r * 2, r * 1.2f))
        }

        HAIR_BUN -> {
            drawArc(look.hair, 180f, 180f, true, head - Offset(r, r), Size(r * 2, r * 1.1f))
            drawCircle(look.hair, r * 0.38f, head - Offset(0f, r * 1.05f))
            drawCircle(ink, r * 0.38f, head - Offset(0f, r * 1.05f), style = Stroke(line))
        }

        HAIR_LONG -> {
            drawArc(look.hair, 180f, 180f, true, head - Offset(r, r), Size(r * 2, r * 1.2f))
        }

        else -> {
            Unit
        }
    }
    when (look.hat) {
        HAT_CAP -> {
            drawArc(look.shirt, 180f, 180f, true, head - Offset(r * 0.95f, r * 1.05f), Size(r * 1.9f, r * 1.1f))
            drawLine(
                ink,
                head + Offset(-r * 0.2f, -r * 0.5f),
                head + Offset(r * 1.25f, -r * 0.5f),
                line * 2,
                StrokeCap.Round,
            )
        }

        HAT_BRIM -> {
            drawLine(
                ink,
                head + Offset(-r * 1.35f, -r * 0.55f),
                head + Offset(r * 1.35f, -r * 0.55f),
                line * 2.2f,
                StrokeCap.Round,
            )
            drawRect(look.hair, head + Offset(-r * 0.7f, -r * 1.25f), Size(r * 1.4f, r * 0.7f))
            drawRect(ink, head + Offset(-r * 0.7f, -r * 1.25f), Size(r * 1.4f, r * 0.7f), style = Stroke(line))
        }

        else -> {
            Unit
        }
    }
    // Eyes, and a mouth that says how it went.
    val eyeY = head.y + r * 0.05f
    drawCircle(ink, r * EYE, Offset(head.x - r * 0.38f, eyeY))
    drawCircle(ink, r * EYE, Offset(head.x + r * 0.38f, eyeY))
    val mouth = head + Offset(0f, r * 0.5f)
    when (mood) {
        ClientMood.ASKING -> {
            drawLine(ink, mouth - Offset(r * 0.22f, 0f), mouth + Offset(r * 0.22f, 0f), line, StrokeCap.Round)
        }

        ClientMood.PLEASED -> {
            drawArc(
                ink,
                10f,
                160f,
                false,
                mouth - Offset(r * 0.35f, r * 0.3f),
                Size(
                    r * 0.7f,
                    r * 0.5f,
                ),
                style = Stroke(line, cap = StrokeCap.Round),
            )
        }

        ClientMood.DUSTY -> {
            drawCircle(ink, r * 0.14f, mouth)
            // Dust on the face and in the air: it fell near them, and they are fine.
            for ((dx, dy, size) in DUST) {
                drawCircle(colors.dust.copy(alpha = DUST_ALPHA), r * size, head + Offset(r * dx, r * dy))
            }
        }
    }
}

/**
 * The client asks for the building: their face, their name and one line about them, what they want
 * in a speech bubble, and the one thing they insist on. [onStart] when the player takes the job.
 */
@Composable
internal fun ClientDialogue(
    story: CommissionText,
    seed: String,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .widthIn(max = 460.dp)
                .testTag(CLIENT_DIALOGUE_TAG)
                .signboard()
                .padding(Spacing.Md),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            ClientPortrait(seed, ClientMood.ASKING, Modifier.size(PORTRAIT))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text(story.client, style = GameType.title(), color = colors.signText)
                Text(story.clientNote, style = GameType.label(), color = colors.signTextSoft)
                SpeechBubble(story.request)
            }
        }
        DemandLine(story.demand)
        GameButton(
            stringResource(Res.string.game_story_take_job),
            onStart,
            Modifier.fillMaxWidth(),
            GameButtonKind.ACTION,
        )
    }
}

/** What the client says after the test: pleased under a building that stood, dusty beside one that fell. */
@Composable
internal fun ClientReaction(
    story: CommissionText,
    seed: String,
    stood: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = modifier.fillMaxWidth().testTag(CLIENT_REACTION_TAG),
    ) {
        ClientPortrait(seed, if (stood) ClientMood.PLEASED else ClientMood.DUSTY, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) { SpeechBubble(if (stood) story.afterWin else story.afterCollapse) }
    }
}

/** A white bubble with a tail on its left, as a line that someone says. */
@Composable
private fun SpeechBubble(text: String) {
    val colors = gameColors()
    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
    Text(
        text = text,
        style = GameType.body(),
        color = colors.signText,
        modifier =
            Modifier
                .clip(shape)
                .background(colors.button)
                .border(2.dp, colors.ink, shape)
                .padding(horizontal = Spacing.Md, vertical = Spacing.Xs),
    )
}

/** The client's one demand, with a marker pin: the thing the level is about, from their side. */
@Composable
private fun DemandLine(text: String) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(ButtonShape)
                .background(colors.coin.copy(alpha = DEMAND_FILL))
                .border(1.5.dp, colors.coinEdge, ButtonShape)
                .padding(Spacing.Sm),
    ) {
        Canvas(Modifier.size(18.dp)) {
            val tip = Offset(size.width / 2, size.height)
            val pin = Path()
            pin.moveTo(tip.x, tip.y)
            pin.cubicTo(-size.width * 0.1f, size.height * 0.45f, size.width * 0.2f, 0f, size.width / 2, 0f)
            pin.cubicTo(size.width * 0.8f, 0f, size.width * 1.1f, size.height * 0.45f, tip.x, tip.y)
            drawPath(pin, colors.refused)
            drawPath(pin, colors.ink, style = Stroke(size.minDimension * 0.08f))
            drawCircle(colors.button, size.minDimension * 0.14f, Offset(size.width / 2, size.height * 0.33f))
        }
        Text(text, style = GameType.body(), color = colors.signText)
    }
}

/** The firm's senior engineer, who mentors the player: the coach's face with its title under it. */
@Composable
internal fun Mentor(size: Dp = 44.dp) {
    val colors = gameColors()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GameMascot(Modifier.size(size))
        Text(
            stringResource(Res.string.game_story_mentor),
            style = GameType.label(),
            color = colors.signTextSoft,
            maxLines = 2,
        )
    }
}

private val PORTRAIT = 64.dp
private const val SEED = 7
private const val MULTIPLIER = 131
private const val HAIR_STYLES = 4
private const val HAIR_SHORT = 0
private const val HAIR_BUN = 1
private const val HAIR_LONG = 2
private const val HATS = 3
private const val HAT_CAP = 1
private const val HAT_BRIM = 2
private const val LINE = 0.04f
private const val HEAD_Y = 0.42f
private const val HEAD = 0.26f
private const val EYE = 0.09f
private const val DUST_ALPHA = 0.55f
private const val DEMAND_FILL = 0.18f
private val DUST =
    listOf(
        Triple(-0.6f, -0.3f, 0.18f),
        Triple(0.55f, 0.35f, 0.14f),
        Triple(0.2f, -0.75f, 0.12f),
        Triple(-0.9f, 0.6f, 0.22f),
        Triple(1.0f, -0.4f, 0.2f),
    )
private val SKINS = listOf(Color(0xFFF2D0B1), Color(0xFFD9A57C), Color(0xFFB07A52), Color(0xFF7A4E33))
private val HAIRS = listOf(Color(0xFF2B2F3A), Color(0xFF6B4A2E), Color(0xFFB8B2A6), Color(0xFFC0582E))
private val SHIRTS =
    listOf(Color(0xFF5E7FA6), Color(0xFF7DBE8A), Color(0xFFE2A54A), Color(0xFFCF6F52), Color(0xFF8A6FB0))
