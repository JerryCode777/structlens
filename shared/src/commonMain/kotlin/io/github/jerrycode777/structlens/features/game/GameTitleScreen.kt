package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jerrycode777.structlens.core.game.MAX_PLAYER_NAME
import io.github.jerrycode777.structlens.core.game.firmName
import io.github.jerrycode777.structlens.core.game.playerNameOf
import io.github.jerrycode777.structlens.designsystem.SettingsButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.features.shell.LanguageToggle
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.game_back
import io.github.jerrycode777.structlens.resources.game_name
import io.github.jerrycode777.structlens.resources.game_name_cancel
import io.github.jerrycode777.structlens.resources.game_name_change
import io.github.jerrycode777.structlens.resources.game_name_field
import io.github.jerrycode777.structlens.resources.game_name_line
import io.github.jerrycode777.structlens.resources.game_name_none
import io.github.jerrycode777.structlens.resources.game_name_note
import io.github.jerrycode777.structlens.resources.game_name_question
import io.github.jerrycode777.structlens.resources.game_name_save
import io.github.jerrycode777.structlens.resources.game_name_skip
import io.github.jerrycode777.structlens.resources.game_name_start
import io.github.jerrycode777.structlens.resources.game_title_continue
import io.github.jerrycode777.structlens.resources.game_title_play
import io.github.jerrycode777.structlens.resources.game_title_play_next
import io.github.jerrycode777.structlens.resources.game_title_play_training
import io.github.jerrycode777.structlens.resources.game_title_story
import io.github.jerrycode777.structlens.resources.game_title_tagline
import io.github.jerrycode777.structlens.resources.game_title_tutorial
import io.github.jerrycode777.structlens.resources.nav_settings
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

internal const val GAME_TITLE_TAG = "game-title"
internal const val GAME_TITLE_PLAY_TAG = "game-title-play"
internal const val GAME_TITLE_STORY_TAG = "game-title-story"

/** Who the player is in the story: the name they gave, or null, and their rank at the firm, in words. */
internal data class GamePlayer(
    val name: String?,
    val rank: String,
)

/** Where the player has got to, as the line under Play says it. */
internal data class GameStanding(
    /** The next level to pass: the first open one not passed yet, or the last open one. */
    val nextLevel: Int,
    /** Every star earned so far. */
    val stars: Int,
    /** True while the tutorial has not been played: Play then leads to the training site. */
    val training: Boolean = false,
)

/**
 * The title of the game and the start of the app, as a game starts: a little site with a frame on it
 * that sways when the ground shakes and settles, the name, and one big Play, with where the player has
 * got to under it.
 *
 * Play leads into the town, where everything else is too: the level plots, the free site, and the
 * player's real home, where the professional mode begins. The player walks the engineer there. Nothing
 * the player meets first needs reading: a picture, and one verb on the button.
 *
 * Nothing on this screen judges a real building.
 *
 * @param player who the player is: shown at the top, and tapped to change the name with [onChangeName].
 * @param onReplayTutorial plays the tutorial again; null where there is none to replay.
 * @param onWatchStory shows the opening story again; null where it is not offered.
 * @param animated false to draw the scene still, for tests and still pictures.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GameTitleScreen(
    standing: GameStanding,
    onPlay: () -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    player: GamePlayer? = null,
    onChangeName: () -> Unit = {},
    onReplayTutorial: (() -> Unit)? = null,
    onWatchStory: (() -> Unit)? = null,
    animated: Boolean = true,
) {
    val colors = gameColors()
    // Seconds since the scene appeared. Still pictures, and tests, stay at a moment when the frame leans a little.
    var seconds by remember { mutableFloatStateOf(STILL_MOMENT) }
    if (animated) {
        LaunchedEffect(Unit) {
            // An endless animation: tests stop it, so they can wait for the screen to settle.
            val start = withInfiniteAnimationFrameNanos { it }
            while (true) seconds = STILL_MOMENT + withInfiniteAnimationFrameNanos { (it - start) / NANOS_IN_A_SECOND }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().background(colors.ground).testTag(GAME_TITLE_TAG)) {
        // Upright, the frame stands above the words; lying down, beside them.
        val upright = maxHeight >= maxWidth
        val roomy = maxWidth >= ROOMY
        val skyOverWords = maxHeight * (UPRIGHT_HORIZON - SKY_OVER_WORDS)
        // A picture of what the words already say.
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            drawTitleScene(
                colors = colors,
                seconds = seconds,
                horizon = if (upright) UPRIGHT_HORIZON else LYING_HORIZON,
                frameAt = if (upright) CENTRE else LYING_FRAME,
                sunAt = if (upright) UPRIGHT_SUN else LYING_SUN,
            )
        }
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            ) {
                if (player != null) PlayerSign(player, onChangeName)
                Box(Modifier.weight(1f))
                // The language and the settings, on a small sign: cream by day and at dusk.
                StructLensTheme(darkTheme = false) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        modifier = Modifier.signboard().padding(Spacing.Xs),
                    ) {
                        LanguageToggle(language = language, onLanguageChange = onLanguageChange, onInk = false)
                        SettingsButton(stringResource(Res.string.nav_settings), onOpenSettings)
                    }
                }
            }
            Column(
                horizontalAlignment = if (upright) Alignment.CenterHorizontally else Alignment.Start,
                // The name, Play and the two small buttons stand together in the middle of the room left.
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg, Alignment.CenterVertically),
                modifier =
                    Modifier
                        .weight(1f)
                        .then(
                            if (upright) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier.fillMaxWidth(LYING_WORDS).fillMaxHeight()
                            },
                        ).verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (upright) Spacing.Lg else Spacing.Section,
                            vertical = Spacing.Md,
                        ),
            ) {
                if (upright) {
                    // Room for the frame and its sky above the name.
                    Box(Modifier.size(1.dp, skyOverWords))
                }
                NameSign(upright, roomy)
                PlayButton(standing, upright, roomy, onPlay)
                if (onReplayTutorial != null || onWatchStory != null) {
                    // Small, side by side: the opening story and the tutorial, to see again.
                    FlowRow(
                        horizontalArrangement =
                            Arrangement.spacedBy(
                                Spacing.Sm,
                                if (upright) Alignment.CenterHorizontally else Alignment.Start,
                            ),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    ) {
                        if (onWatchStory != null) {
                            GameButton(
                                stringResource(Res.string.game_title_story),
                                onWatchStory,
                                Modifier.testTag(GAME_TITLE_STORY_TAG),
                            )
                        }
                        if (onReplayTutorial != null) {
                            GameButton(stringResource(Res.string.game_title_tutorial), onReplayTutorial)
                        }
                    }
                }
            }
            GameNoticeLine()
        }
    }
}

/** The name of the app and of the game, on a sign. */
@Composable
private fun NameSign(
    centred: Boolean,
    roomy: Boolean,
) {
    val colors = gameColors()
    val align = if (centred) TextAlign.Center else TextAlign.Start
    Column(
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        modifier =
            Modifier.signboard().padding(
                horizontal = Spacing.Xl,
                vertical = Spacing.Md,
            ),
    ) {
        Text(
            text = stringResource(Res.string.app_name).uppercase(),
            style = GameType.label(),
            color = colors.signTextSoft,
            textAlign = align,
        )
        Text(
            text = stringResource(Res.string.game_name),
            style =
                GameType.title().copy(
                    fontSize = if (roomy) NAME_LARGE else NAME_SMALL,
                    lineHeight = if (roomy) NAME_LARGE_LINE else NAME_SMALL_LINE,
                ),
            color = colors.signText,
            textAlign = align,
        )
        Text(
            text = stringResource(Res.string.game_title_tagline),
            style = GameType.body(),
            color = colors.signTextSoft,
            textAlign = align,
        )
    }
}

/**
 * The one big button, and under it where the player has got to: the first day while the tutorial is
 * ahead, else the next level to pass and the stars earned. Play itself leads into the town.
 */
@Composable
private fun PlayButton(
    standing: GameStanding,
    centred: Boolean,
    roomy: Boolean,
    onPlay: () -> Unit,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        BigPlay(stringResource(Res.string.game_title_play), roomy, onPlay)
        Text(
            text =
                if (standing.training) {
                    stringResource(Res.string.game_title_play_training)
                } else if (standing.stars == 0) {
                    stringResource(Res.string.game_title_play_next, standing.nextLevel)
                } else {
                    pluralStringResource(
                        Res.plurals.game_title_continue,
                        standing.stars,
                        standing.nextLevel,
                        standing.stars,
                    )
                },
            style = GameType.label().copy(fontSize = 14.sp),
            color = colors.signText,
            modifier = Modifier.signboard().padding(horizontal = Spacing.Md, vertical = Spacing.Xxs),
        )
    }
}

/**
 * The one big button of the title: the coral slab of the game's next action, larger than any other,
 * with its side showing, which sinks onto that side while it is pressed.
 */
@Composable
private fun BigPlay(
    label: String,
    roomy: Boolean,
    onClick: () -> Unit,
) {
    val colors = gameColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(PLAY_CORNER)
    Box(
        Modifier
            .padding(top = PLAY_DEPTH)
            .background(colors.actionSide, shape)
            .border(PLAY_EDGE, colors.ink, shape),
        propagateMinConstraints = true,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .offset(y = if (pressed) 0.dp else -PLAY_DEPTH)
                    .defaultMinSize(
                        minWidth = if (roomy) PLAY_WIDTH_ROOMY else PLAY_WIDTH,
                        minHeight = if (roomy) PLAY_HEIGHT_ROOMY else PLAY_HEIGHT,
                    ).clip(shape)
                    .background(colors.action)
                    .border(PLAY_EDGE, colors.ink, shape)
                    .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                    .testTag(GAME_TITLE_PLAY_TAG)
                    .padding(horizontal = Spacing.Xl),
        ) {
            Text(
                text = label,
                style = GameType.title().copy(fontSize = if (roomy) PLAY_TYPE_ROOMY else PLAY_TYPE),
                color = colors.actionText,
            )
        }
    }
}

/** Who the player is: the builder's face, their name and their rank. Tapped, the name can be changed. */
@Composable
private fun PlayerSign(
    player: GamePlayer,
    onChangeName: () -> Unit,
) {
    val colors = gameColors()
    val change = stringResource(Res.string.game_name_change)
    val name = player.name ?: stringResource(Res.string.game_name_none)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            Modifier
                .testTag(GAME_PLAYER_TAG)
                .signboard()
                .clickable(onClickLabel = change, role = Role.Button, onClick = onChangeName)
                .semantics(mergeDescendants = true) { contentDescription = "$name, ${player.rank}. $change" }
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    ) {
        GameMascot(Modifier.size(MASCOT))
        Column {
            Text(name, style = GameType.button(), color = colors.signText, maxLines = 1)
            Text(player.rank, style = GameType.label(), color = colors.signTextSoft, maxLines = 1)
        }
    }
}

/**
 * The card that asks the player's name, over the title. The first time, before the tutorial, it can
 * be skipped, and the story then calls the player "colleague"; later it changes the name, or not. The
 * name is kept on this device only, and the card says so.
 *
 * @param firstTime true before the first day at the firm: the buttons are Start and Skip, else Save and Cancel.
 * @param onDone the name as typed, or null when skipped or left empty: the story then uses its default.
 */
@Composable
internal fun GameNameCard(
    initial: String?,
    firstTime: Boolean,
    onDone: (String?) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    var typed by remember { mutableStateOf(initial.orEmpty()) }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.ink.copy(alpha = SCRIM))
                // A tap beside the card does nothing: the card is answered with its buttons.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .testTag(GAME_NAME_CARD_TAG),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier =
                Modifier
                    .padding(Spacing.Lg)
                    .widthIn(max = NAME_CARD_WIDTH)
                    .signboard()
                    .padding(Spacing.Lg),
        ) {
            GameMascot(Modifier.size(NAME_MASCOT))
            Text(
                text = stringResource(Res.string.game_name_question),
                style = GameType.title(),
                color = colors.signText,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.game_name_line, firmName(LocalAppLanguage.current.content)),
                style = GameType.body(),
                color = colors.signTextSoft,
                textAlign = TextAlign.Center,
            )
            // A field of the app, light on the cream sign by day and at dusk.
            StructLensTheme(darkTheme = false) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(MAX_PLAYER_NAME) },
                    label = { Text(stringResource(Res.string.game_name_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag(GAME_NAME_FIELD_TAG),
                )
            }
            Text(
                text = stringResource(Res.string.game_name_note),
                style = GameType.label(),
                color = colors.signTextSoft,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                GameButton(
                    text = stringResource(if (firstTime) Res.string.game_name_skip else Res.string.game_name_cancel),
                    onClick = { if (firstTime) onDone(null) else onCancel() },
                )
                GameButton(
                    text = stringResource(if (firstTime) Res.string.game_name_start else Res.string.game_name_save),
                    onClick = { onDone(playerNameOf(typed)) },
                    kind = GameButtonKind.ACTION,
                )
            }
        }
    }
}

internal const val GAME_PLAYER_TAG = "game-player"
internal const val GAME_NAME_CARD_TAG = "game-name-card"
internal const val GAME_NAME_FIELD_TAG = "game-name-field"

/** A concrete part from [a] to [b]: outlined in ink, as the game draws its parts. */
private fun DrawScope.part(
    a: Offset,
    b: Offset,
    colors: GameColors,
    width: Float,
) {
    drawLine(colors.ink, a, b, width + width * 0.5f, StrokeCap.Round)
    drawLine(colors.part, a, b, width, StrokeCap.Round)
}

/**
 * The scene behind the title, in the game's look: sky, sun, two lines of hills, grass and the ground
 * cut open, and a frame of three storeys with brick in one bay that leans one way and the other when
 * the ground shakes and comes to rest before the next shake. [horizon] is where the ground starts, as a
 * share of the height; [frameAt] and [sunAt] where the frame and the sun stand, as shares of the width.
 */
private fun DrawScope.drawTitleScene(
    colors: GameColors,
    seconds: Float,
    horizon: Float,
    frameAt: Float,
    sunAt: Float,
) {
    val ground = size.height * horizon
    drawRect(Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom), endY = ground))
    drawCircle(colors.sun, size.minDimension * SUN_SIZE, Offset(size.width * sunAt, ground * SUN_HEIGHT))
    hills(ground, size.height * FAR_HILLS, FAR_HILL_WAVES, colors.hillFar)
    hills(ground, size.height * NEAR_HILLS, NEAR_HILL_WAVES, colors.hillNear)
    val grass = size.height * GRASS_STRIP
    drawRect(colors.grass, Offset(0f, ground), Size(size.width, grass))
    drawRect(colors.ground, Offset(0f, ground + grass), Size(size.width, size.height - ground - grass))
    drawRect(colors.groundDeep, Offset(0f, ground + grass * DEEP), Size(size.width, size.height))

    // Each shake starts strong and dies away; the frame then stands still until the next one.
    val sinceShake = seconds % SHAKE_EVERY
    val lean = SWAY * exp(-sinceShake * SETTLING) * sin(2 * PI.toFloat() * sinceShake / SWAY_PERIOD)
    val bay = (ground * FRAME_HEIGHT / STOREYS).coerceAtMost(size.width * FRAME_WIDTH / BAYS)
    val left = size.width * frameAt - bay * BAYS / 2
    val width = (bay * PART_WIDTH).coerceAtLeast(3f)

    fun joint(
        column: Int,
        storey: Int,
    ): Offset {
        // The higher the storey, the further it leans, a little more than in a straight line.
        val shift = lean * bay * (storey / STOREYS.toFloat()).pow(LEAN_CURVE) * STOREYS
        return Offset(left + column * bay + shift, ground - storey * bay)
    }
    // The footings, set in the ground.
    for (column in 0..BAYS) {
        val at = joint(column, 0)
        drawRect(colors.foundation, Offset(at.x - width * 1.4f, at.y), Size(width * 2.8f, width * 1.6f))
        val footing = Size(width * 2.8f, width * 1.6f)
        drawRect(colors.ink, Offset(at.x - width * 1.4f, at.y), footing, style = Stroke(width * 0.3f))
    }
    // Brick in the lower right bay: a wall, with its courses.
    val brick = Path()
    listOf(joint(1, 0), joint(2, 0), joint(2, 1), joint(1, 1)).forEachIndexed { index, corner ->
        if (index == 0) brick.moveTo(corner.x, corner.y) else brick.lineTo(corner.x, corner.y)
    }
    brick.close()
    drawPath(brick, colors.brick)
    for (course in 1 until COURSES) {
        val share = course / COURSES.toFloat()
        val from = lerpOffset(joint(1, 0), joint(1, 1), share)
        val to = lerpOffset(joint(2, 0), joint(2, 1), share)
        drawLine(colors.mortar, from, to, width * 0.25f)
    }
    for (storey in 0 until STOREYS) {
        for (column in 0..BAYS) part(joint(column, storey), joint(column, storey + 1), colors, width)
        for (column in 0 until BAYS) part(joint(column, storey + 1), joint(column + 1, storey + 1), colors, width)
    }
    // A steel brace in the lower left bay: the thin line that makes the difference in the game.
    drawLine(colors.ink, joint(0, 0), joint(1, 1), width * 0.75f, StrokeCap.Round)
    drawLine(colors.steel, joint(0, 0), joint(1, 1), width * 0.45f, StrokeCap.Round)
    for (storey in 0..STOREYS) {
        for (column in 0..BAYS) {
            drawCircle(colors.joint, width * JOINT, joint(column, storey))
            drawCircle(colors.ink, width * JOINT, joint(column, storey), style = Stroke(width * 0.22f))
        }
    }
}

private fun lerpOffset(
    a: Offset,
    b: Offset,
    share: Float,
) = Offset(a.x + (b.x - a.x) * share, a.y + (b.y - a.y) * share)

/** A line of hills along the horizon, [height] tall at its crests, with [waves] crests across the width. */
private fun DrawScope.hills(
    ground: Float,
    height: Float,
    waves: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val path = Path()
    path.moveTo(0f, ground)
    for (step in 0..HILL_STEPS) {
        val x = size.width * step / HILL_STEPS
        val wave = (sin(2 * PI.toFloat() * waves * step / HILL_STEPS + waves) + 1) / 2
        path.lineTo(x, ground - height * (HILL_FLOOR + (1 - HILL_FLOOR) * wave))
    }
    path.lineTo(size.width, ground)
    path.close()
    drawPath(path, color)
}

/**
 * A round button with an arrow that points back, in the game's look: the way back from a screen of
 * the game.
 */
@Composable
internal fun GameBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val description = stringResource(Res.string.game_back)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(BACK_SIZE)
                .clip(RoundShape)
                .background(colors.button)
                .border(2.dp, colors.ink, RoundShape)
                .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
                .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.size(BACK_SIZE / 2)) {
            val line = size.width * 0.16f
            val tip = Offset(size.width * 0.3f, size.height / 2)
            drawLine(colors.ink, tip, Offset(size.width * 0.66f, size.height * 0.16f), line, StrokeCap.Round)
            drawLine(colors.ink, tip, Offset(size.width * 0.66f, size.height * 0.84f), line, StrokeCap.Round)
        }
    }
}

private const val NANOS_IN_A_SECOND = 1_000_000_000f
private const val STILL_MOMENT = 0.35f
private const val UPRIGHT_HORIZON = 0.46f
private const val LYING_HORIZON = 0.72f
private const val SKY_OVER_WORDS = 0.1f
private const val CENTRE = 0.5f
private const val LYING_FRAME = 0.76f
private const val LYING_WORDS = 0.56f
private const val UPRIGHT_SUN = 0.18f
private const val LYING_SUN = 0.92f
private const val SUN_SIZE = 0.06f
private const val SUN_HEIGHT = 0.5f
private const val FAR_HILLS = 0.08f
private const val NEAR_HILLS = 0.045f
private const val FAR_HILL_WAVES = 1.6f
private const val NEAR_HILL_WAVES = 2.7f
private const val HILL_FLOOR = 0.35f
private const val HILL_STEPS = 48
private const val GRASS_STRIP = 0.018f
private const val DEEP = 6f
private const val SHAKE_EVERY = 6f
private const val SETTLING = 0.9f
private const val SWAY = 0.09f
private const val SWAY_PERIOD = 1.1f
private const val LEAN_CURVE = 1.3f
private const val STOREYS = 3
private const val BAYS = 2
private const val COURSES = 6
private const val FRAME_HEIGHT = 0.6f
private const val FRAME_WIDTH = 0.44f
private const val PART_WIDTH = 0.1f
private const val JOINT = 0.55f
private val ROOMY = 600.dp
private val NAME_LARGE = 40.sp
private val NAME_LARGE_LINE = 44.sp
private val NAME_SMALL = 30.sp
private val NAME_SMALL_LINE = 34.sp
private val MASCOT = 34.dp
private val NAME_MASCOT = 64.dp
private val NAME_CARD_WIDTH = 440.dp
private const val SCRIM = 0.45f
private val BACK_SIZE: Dp = 44.dp
private val PLAY_CORNER = 20.dp
private val PLAY_DEPTH = 7.dp
private val PLAY_EDGE = 3.dp
private val PLAY_WIDTH = 240.dp
private val PLAY_HEIGHT = 80.dp
private val PLAY_TYPE = 38.sp
private val PLAY_WIDTH_ROOMY = 300.dp
private val PLAY_HEIGHT_ROOMY = 96.dp
private val PLAY_TYPE_ROOMY = 46.sp
