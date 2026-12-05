package io.github.jerrycode777.structlens.features.welcome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.QuietButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.Mentor
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_tutorial_skip
import io.github.jerrycode777.structlens.resources.pro_guide_back
import io.github.jerrycode777.structlens.resources.pro_guide_done
import io.github.jerrycode777.structlens.resources.pro_guide_draw_body
import io.github.jerrycode777.structlens.resources.pro_guide_draw_title
import io.github.jerrycode777.structlens.resources.pro_guide_findings_body
import io.github.jerrycode777.structlens.resources.pro_guide_findings_title
import io.github.jerrycode777.structlens.resources.pro_guide_next
import io.github.jerrycode777.structlens.resources.pro_guide_photos_body
import io.github.jerrycode777.structlens.resources.pro_guide_photos_title
import io.github.jerrycode777.structlens.resources.pro_guide_read_body
import io.github.jerrycode777.structlens.resources.pro_guide_read_title
import io.github.jerrycode777.structlens.resources.pro_guide_report_body
import io.github.jerrycode777.structlens.resources.pro_guide_report_title
import io.github.jerrycode777.structlens.resources.pro_guide_step
import io.github.jerrycode777.structlens.resources.pro_guide_what_body
import io.github.jerrycode777.structlens.resources.pro_guide_what_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// The guide to professional mode, told by the firm's senior as the game's tutorial is: a few cards,
// each pointing at the real control it is about. It is shown the first time the start board is
// opened and can be replayed from it. Its words are fixed copy; nothing here is said by an AI.

/** The controls of the start board a step of the guide can point at. */
internal enum class GuideSpot { TOOLS, SETTINGS, PHOTO, EXAMPLES, ASSESSMENTS }

/** One card of the guide: what it says, and the control it points at, if any. */
internal class GuideStep(
    val title: StringResource,
    val body: StringResource,
    val spot: GuideSpot?,
)

/** The guide, in order: what this mode is, then the steps of an assessment as the path walks them. */
internal val ProfessionalGuideSteps: List<GuideStep> =
    listOf(
        GuideStep(Res.string.pro_guide_what_title, Res.string.pro_guide_what_body, null),
        GuideStep(Res.string.pro_guide_draw_title, Res.string.pro_guide_draw_body, GuideSpot.TOOLS),
        GuideStep(Res.string.pro_guide_read_title, Res.string.pro_guide_read_body, GuideSpot.SETTINGS),
        GuideStep(Res.string.pro_guide_photos_title, Res.string.pro_guide_photos_body, GuideSpot.PHOTO),
        GuideStep(Res.string.pro_guide_findings_title, Res.string.pro_guide_findings_body, GuideSpot.EXAMPLES),
        GuideStep(Res.string.pro_guide_report_title, Res.string.pro_guide_report_body, GuideSpot.ASSESSMENTS),
    )

/** Where the controls the guide points at are, in the window; absent outside the guide's screen. */
internal val LocalGuideSpots = staticCompositionLocalOf<SnapshotStateMap<GuideSpot, Rect>?> { null }

/** Marks this control as the one [spot] of the guide points at. Does nothing where no guide listens. */
internal fun Modifier.guideSpot(spot: GuideSpot): Modifier =
    composed {
        val spots = LocalGuideSpots.current
        if (spots == null) this else onGloballyPositioned { spots[spot] = it.boundsInRoot() }
    }

/** A fresh map for the controls of one screen to be found in. */
@Composable
internal fun rememberGuideSpots(): SnapshotStateMap<GuideSpot, Rect> = remember { mutableStateMapOf() }

internal const val PRO_GUIDE_TAG = "pro-guide"
internal const val PRO_GUIDE_NEXT_TAG = "pro-guide-next"
internal const val PRO_GUIDE_SKIP_TAG = "pro-guide-skip"
internal const val PRO_GUIDE_RING_TAG = "pro-guide-ring"

/**
 * The guide over the start board: a ring around the control the card is about, drawn still so it
 * asks nothing of reduced motion, and the card itself, with the senior, the step, Back, Next and a
 * Skip that is always there. It leaves the line that says what StructLens is not in sight.
 */
@Composable
internal fun ProfessionalGuideOverlay(
    spots: Map<GuideSpot, Rect>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var at by remember { mutableStateOf(0) }
    val step = ProfessionalGuideSteps[at]
    val last = at == ProfessionalGuideSteps.lastIndex
    val colors = gameColors()
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val target = step.spot?.let { spots[it] }?.translate(-origin)
        if (target != null) {
            Canvas(Modifier.fillMaxSize().testTag(PRO_GUIDE_RING_TAG)) {
                val pad = RING_GAP.toPx()
                val ring = target.inflate(pad)
                val corner = CornerRadius(RING_CORNER.toPx())
                drawRoundRect(colors.ink, ring.topLeft, ring.size, corner, style = Stroke(RING_EDGE.toPx()))
                val inner = ring.deflate(RING_EDGE.toPx() / 2 + RING_WIDTH.toPx() / 2)
                drawRoundRect(colors.accent, inner.topLeft, inner.size, corner, style = Stroke(RING_WIDTH.toPx()))
            }
        }
        // The card stays clear of the control it points at: under it when that is high, over it when low.
        val high = target == null || target.center.y < constraints.maxHeight / 2f
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier =
                Modifier
                    .align(if (high) Alignment.Center else Alignment.TopCenter)
                    .padding(horizontal = Spacing.Md, vertical = if (high) Spacing.Lg else CARD_TOP)
                    .widthIn(max = CARD_WIDTH)
                    .fillMaxWidth()
                    .testTag(PRO_GUIDE_TAG)
                    .signboard()
                    .padding(Spacing.Md),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), verticalAlignment = Alignment.Top) {
                Mentor()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                    Text(
                        stringResource(Res.string.pro_guide_step, at + 1, ProfessionalGuideSteps.size),
                        style = GameType.label(),
                        color = colors.signTextSoft,
                    )
                    Text(
                        stringResource(step.title),
                        style = GameType.title(),
                        color = colors.signText,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(stringResource(step.body), style = GameType.body(), color = colors.signText)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            ) {
                QuietButton(
                    text = stringResource(Res.string.game_tutorial_skip),
                    onClick = onClose,
                    contentColor = colors.signTextSoft,
                    modifier = Modifier.testTag(PRO_GUIDE_SKIP_TAG),
                )
                Spacer(Modifier.weight(1f))
                if (at > 0) {
                    QuietButton(
                        text = stringResource(Res.string.pro_guide_back),
                        onClick = { at-- },
                        contentColor = colors.signText,
                    )
                }
                GameButton(
                    text = stringResource(if (last) Res.string.pro_guide_done else Res.string.pro_guide_next),
                    onClick = { if (last) onClose() else at++ },
                    kind = GameButtonKind.ACTION,
                    modifier = Modifier.testTag(PRO_GUIDE_NEXT_TAG),
                )
            }
        }
    }
}

/** A room for the guide over [content]: the controls inside it can be pointed at. */
@Composable
internal fun GuidedScreen(
    showGuide: Boolean,
    onCloseGuide: () -> Unit,
    content: @Composable () -> Unit,
) {
    val spots = rememberGuideSpots()
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalGuideSpots provides spots, content = content)
        if (showGuide) ProfessionalGuideOverlay(spots, onCloseGuide)
    }
}

private val RING_GAP = 6.dp
private val RING_EDGE = 2.dp
private val RING_WIDTH = 4.dp
private val RING_CORNER = 14.dp
private val CARD_WIDTH = 560.dp
private val CARD_TOP = 96.dp
