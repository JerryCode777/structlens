package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.free_add_opening
import io.github.jerrycode777.structlens.resources.free_back
import io.github.jerrycode777.structlens.resources.free_by_ai
import io.github.jerrycode777.structlens.resources.free_by_tidy
import io.github.jerrycode777.structlens.resources.free_column
import io.github.jerrycode777.structlens.resources.free_confirm
import io.github.jerrycode777.structlens.resources.free_confirmed
import io.github.jerrycode777.structlens.resources.free_consent
import io.github.jerrycode777.structlens.resources.free_counts
import io.github.jerrycode777.structlens.resources.free_edit_refused
import io.github.jerrycode777.structlens.resources.free_failed
import io.github.jerrycode777.structlens.resources.free_interpret
import io.github.jerrycode777.structlens.resources.free_narrower
import io.github.jerrycode777.structlens.resources.free_no_street
import io.github.jerrycode777.structlens.resources.free_nothing
import io.github.jerrycode777.structlens.resources.free_opening_door
import io.github.jerrycode777.structlens.resources.free_opening_unknown
import io.github.jerrycode777.structlens.resources.free_opening_wide
import io.github.jerrycode777.structlens.resources.free_opening_window
import io.github.jerrycode777.structlens.resources.free_reading
import io.github.jerrycode777.structlens.resources.free_remove
import io.github.jerrycode777.structlens.resources.free_retry
import io.github.jerrycode777.structlens.resources.free_review_description
import io.github.jerrycode777.structlens.resources.free_review_hint
import io.github.jerrycode777.structlens.resources.free_stale
import io.github.jerrycode777.structlens.resources.free_tidy
import io.github.jerrycode777.structlens.resources.free_unreadable
import io.github.jerrycode777.structlens.resources.free_wall_exterior
import io.github.jerrycode777.structlens.resources.free_wall_interior
import io.github.jerrycode777.structlens.resources.free_wider
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal const val FREE_REVIEW_TAG = "plan-review"

/** A proposal under review: what is proposed now, who proposed it first, and whether the owner changed it. */
private class Review(
    val proposal: PlanProposal,
    val source: PlanProposer,
    val edited: Boolean = false,
    /** Changes with every new reading, so the reveal plays again for a new one and not after an edit. */
    val reading: Int,
)

/**
 * The floor plan drawn by hand, from ink to confirmed plan.
 *
 * The owner draws on the whiteboard. "Interpret my drawing" asks a model what the drawing shows,
 * when one is set up; "Tidy my drawing" asks the app's own geometry, which needs no key. Either
 * answer is shown over the ink as a proposal, revealed as if it were being read, and the owner
 * corrects it (tap a wall, an opening or a column to change or remove it, drag the ends of a wall),
 * rejects it, or confirms it. Only a confirmed plan is handed to [onConfirm], with who proposed it;
 * a proposal the owner corrected is recorded as the owner's edit.
 *
 * The composable stores nothing: [drawing] and [confirmed] are what is shown, and every change goes
 * out through [onDrawingChange] and [onConfirm].
 *
 * @param stale true when the drawing changed after [confirmed] was made from it.
 * @param interpret asks the model; null when none is set up, and the button is then not shown.
 * @param sendsToProvider true when asking the model sends the drawing to a live provider.
 * @param animated false to show a proposal at once, for tests and still pictures.
 * @param startWith a proposal to open on, already under review, for still pictures.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreehandPlan(
    drawing: PlanDrawing?,
    confirmed: ConfirmedPlan?,
    stale: Boolean,
    onDrawingChange: (PlanDrawing?) -> Unit,
    interpret: (suspend () -> PlanReadOutcome)?,
    tidy: (PlanDrawing?) -> PlanReadOutcome,
    onConfirm: (PlanProposal, PlanProposer) -> Unit,
    modifier: Modifier = Modifier,
    sendsToProvider: Boolean = false,
    enabled: Boolean = true,
    animated: Boolean = true,
    startWith: PlanReadOutcome.Proposed? = null,
) {
    val scope = rememberCoroutineScope()
    var review by remember { mutableStateOf(startWith?.let { Review(it.proposal, it.by, reading = 0) }) }
    var readings by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<PlanReadOutcome?>(null) }
    var lastAsked by remember { mutableStateOf<PlanProposer?>(null) }

    fun take(
        outcome: PlanReadOutcome,
        asked: PlanProposer,
    ) {
        lastAsked = asked
        if (outcome is PlanReadOutcome.Proposed) {
            notice = null
            review = Review(outcome.proposal, outcome.by, reading = ++readings)
        } else {
            notice = outcome
        }
    }

    fun askModel() {
        val ask = interpret ?: return
        busy = true
        scope.launch {
            try {
                take(ask(), PlanProposer.AI_INFERENCE)
            } finally {
                busy = false
            }
        }
    }

    fun askTidy() = take(tidy(drawing), PlanProposer.LOCAL_TIDY)

    val reviewing = review
    val box = drawing?.normalisedBox()
    if (reviewing != null && drawing != null && box != null) {
        ProposalReview(
            drawing = drawing,
            review = reviewing,
            animated = animated,
            onChange = { next -> review = Review(next, reviewing.source, edited = true, reading = reviewing.reading) },
            onConfirm = {
                onConfirm(reviewing.proposal, if (reviewing.edited) PlanProposer.OWNER_EDIT else reviewing.source)
                review = null
            },
            onRetry = {
                review = null
                if (reviewing.source == PlanProposer.AI_INFERENCE && interpret != null) askModel() else askTidy()
            },
            onBack = { review = null },
            modifier = modifier,
        )
        return
    }
    val colors = proposalColors()
    Box(modifier) {
        FreehandPlanEditor(
            drawing = drawing,
            onDrawingChange = {
                notice = null
                onDrawingChange(it)
            },
            modifier = Modifier.fillMaxSize(),
            enabled = enabled && !busy,
            // The confirmed plan stays in sight, faintly, while the drawing it came from is unchanged.
            overlay =
                if (confirmed != null && !stale && box != null) {
                    { view -> drawProposal(confirmed.proposal, box, view, colors) }
                } else {
                    null
                },
        )
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.Sm).widthIn(max = 340.dp),
        ) {
            val needsStreet = box != null && drawing?.frontMarker == null && confirmed == null
            statusText(confirmed, stale, busy, notice, needsStreet)?.let { (text, isError) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier =
                        Modifier
                            .clip(StructLensShapes.Control)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(Spacing.Sm),
                )
            }
            val hasInk = box != null
            if (!enabled) {
                // Read-only, as for a built-in example: the drawing and its reading are only looked at.
            } else if (interpret != null) {
                PrimaryButton(
                    stringResource(Res.string.free_interpret),
                    ::askModel,
                    enabled =
                        enabled && hasInk && !busy,
                )
                SecondaryButton(stringResource(Res.string.free_tidy), ::askTidy, enabled = enabled && hasInk && !busy)
                if (sendsToProvider) {
                    Text(
                        text = stringResource(Res.string.free_consent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                PrimaryButton(stringResource(Res.string.free_tidy), ::askTidy, enabled = enabled && hasInk)
            }
        }
    }
}

/** What to say beside the buttons, and whether it is a problem: the reading under way, its outcome, or the plan's state. */
@Composable
private fun statusText(
    confirmed: ConfirmedPlan?,
    stale: Boolean,
    busy: Boolean,
    notice: PlanReadOutcome?,
    needsStreet: Boolean,
): Pair<String, Boolean>? =
    when {
        busy -> stringResource(Res.string.free_reading) to false

        notice == PlanReadOutcome.Unreadable -> stringResource(Res.string.free_unreadable) to true

        notice == PlanReadOutcome.NothingDrawn -> stringResource(Res.string.free_nothing) to true

        notice is PlanReadOutcome.Failed -> stringResource(Res.string.free_failed) to true

        confirmed != null && stale -> stringResource(Res.string.free_stale) to false

        confirmed != null -> stringResource(Res.string.free_confirmed) to false

        // Without the mark the bottom of the drawing is taken as the front, and the report says so.
        needsStreet -> stringResource(Res.string.free_no_street) to false

        else -> null
    }

@Composable
private fun proposalColors(): ProposalColors {
    val scheme = MaterialTheme.colorScheme
    return ProposalColors(
        paper = scheme.surface,
        ink = StructLensTheme.palette.drawingLine,
        accent = scheme.primary,
        fill = scheme.primary.copy(alpha = FILL_ALPHA),
    )
}

/**
 * The proposal over the faded ink, with what can be done about it. A tap selects a wall, an opening
 * or a column; a drag that starts on an end of the selected wall moves that end. A correction that
 * would break the plan is not made, and the panel says so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProposalReview(
    drawing: PlanDrawing,
    review: Review,
    animated: Boolean,
    onChange: (PlanProposal) -> Unit,
    onConfirm: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = proposalColors()
    val ink = remember(drawing) { drawing.toInkDrawing() }
    val box = remember(drawing) { drawing.normalisedBox() } ?: return
    val unit = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    var selected by remember(review.reading) { mutableStateOf<PlanElement?>(null) }
    var refused by remember(review.reading) { mutableStateOf(false) }
    // Where along the selected wall the owner last tapped: a new opening goes there.
    var tappedShare by remember(review.reading) { mutableStateOf(MIDDLE_OF_WALL) }
    // While an end is dragged the wall follows the finger; the proposal itself changes on release.
    var dragged by remember { mutableStateOf<PlanProposal?>(null) }
    val proposal by rememberUpdatedState(review.proposal)
    val change by rememberUpdatedState(onChange)
    val margin = with(LocalDensity.current) { REVIEW_MARGIN.toPx() }
    val view =
        remember(ink, size, unit) {
            val bounds = ink.bounds()
            if (bounds == null || size == IntSize.Zero) {
                CanvasView(scale = unit)
            } else {
                // The panel covers the lower part: the drawing is fitted into what is left above it.
                CanvasView.fitting(bounds, size.width.toFloat(), size.height * REVIEW_SHARE, margin, unit)
            }
        }
    val reveal = remember(review.reading) { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(review.reading) {
        if (animated) reveal.animateTo(1f, tween(REVEAL_MILLIS, easing = LinearEasing))
    }
    val shown = dragged ?: review.proposal
    val counts =
        stringResource(
            Res.string.free_counts,
            shown.outline.size,
            shown.walls.size,
            shown.openings.size,
            shown.columns.size,
        )
    val description = stringResource(Res.string.free_review_description, counts)

    Box(modifier.background(scheme.surface)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .testTag(FREE_REVIEW_TAG)
                .semantics { contentDescription = description }
                .pointerInput(view, box) {
                    val reach = TOUCH_REACH.toPx() / (view.scale * box.side.toFloat())

                    fun planPoint(
                        x: Float,
                        y: Float,
                    ): PlanPoint = box.toNormalised(view.toCanvas(x, y).toPlanPoint())
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val start = planPoint(down.position.x, down.position.y)
                        val wall = (selected as? PlanElement.Wall)?.index
                        val end = wall?.let { proposal.wallEndAt(it, start, reach.toDouble()) }
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                            val at = planPoint(finger.position.x, finger.position.y)
                            if (finger.pressed) {
                                if ((finger.position - down.position).getDistance() >
                                    viewConfiguration.touchSlop
                                ) {
                                    moved = true
                                }
                                if (moved && wall != null && end != null) {
                                    val target = proposal.snappedTo(at, reach.toDouble(), exceptWall = wall)
                                    // Shown only where the plan stays valid; elsewhere the wall waits at its last good place.
                                    proposal.withWallEnd(wall, end, target)?.let { dragged = it }
                                    finger.consume()
                                }
                                continue
                            }
                            val result = dragged
                            dragged = null
                            when {
                                moved && end != null -> {
                                    refused = result == null
                                    result?.let(change)
                                }

                                !moved -> {
                                    val element = proposal.elementAt(at, reach.toDouble())
                                    selected = element
                                    if (element is PlanElement.Wall) {
                                        tappedShare =
                                            proposal.shareAlongWall(element.index, at)
                                    }
                                    refused = false
                                }
                            }
                            break
                        }
                    }
                },
        ) {
            drawDotGrid(view, scheme.outlineVariant, 1.dp.toPx(), 14.dp.toPx())
            val width = (REVIEW_INK_WIDTH * view.scale).coerceAtLeast(1.dp.toPx())
            // The owner's own ink stays underneath, faded: it is what the proposal is checked against.
            ink.strokes.forEach { drawInkStroke(it, view, colors.ink, width, alpha = INK_ALPHA) }
            drawProposal(shown, box, view, colors, selected, reveal.value)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Spacing.Sm)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clip(StructLensShapes.Card)
                    .background(scheme.surface)
                    .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                    .padding(Spacing.Md),
        ) {
            Text(
                text =
                    stringResource(
                        if (review.source ==
                            PlanProposer.AI_INFERENCE
                        ) {
                            Res.string.free_by_ai
                        } else {
                            Res.string.free_by_tidy
                        },
                    ),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(counts, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = stringResource(if (refused) Res.string.free_edit_refused else Res.string.free_review_hint),
                style = MaterialTheme.typography.bodySmall,
                color = if (refused) scheme.error else scheme.onSurfaceVariant,
            )
            SelectedElement(review.proposal, selected, tappedShare) { next ->
                if (next == null) {
                    refused = true
                } else {
                    refused = false
                    val added = next.openings.size > review.proposal.openings.size
                    // A new opening is selected at once, so its kind can be said; anything else that
                    // was pointed at may be gone or renumbered after the change.
                    selected =
                        if (added) {
                            PlanElement.Opening(
                                next.openings.lastIndex,
                            )
                        } else {
                            selected?.takeIf { it.existsIn(next) }
                        }
                    onChange(next)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                PrimaryButton(stringResource(Res.string.free_confirm), onConfirm)
                SecondaryButton(stringResource(Res.string.free_retry), onRetry)
                SecondaryButton(stringResource(Res.string.free_back), onBack)
            }
        }
    }
}

private fun PlanElement.existsIn(proposal: PlanProposal): Boolean =
    when (this) {
        is PlanElement.Wall -> index in proposal.walls.indices
        is PlanElement.Opening -> index in proposal.openings.indices
        is PlanElement.Column -> index in proposal.columns.indices
    }

/** What can be done with the selected wall, opening or column. [onChange] gets null when the change is refused. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedElement(
    proposal: PlanProposal,
    selected: PlanElement?,
    tappedShare: Double,
    onChange: (PlanProposal?) -> Unit,
) {
    if (selected == null || !selected.existsIn(proposal)) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = Modifier.selectableGroup(),
    ) {
        when (selected) {
            is PlanElement.Wall -> {
                val kind = proposal.walls[selected.index].kind
                WallKind.entries.forEach { option ->
                    ChoicePill(
                        label =
                            stringResource(
                                if (option ==
                                    WallKind.EXTERIOR
                                ) {
                                    Res.string.free_wall_exterior
                                } else {
                                    Res.string.free_wall_interior
                                },
                            ),
                        selected = kind == option,
                        onClick = { if (kind != option) onChange(proposal.withWallKind(selected.index, option)) },
                    )
                }
                // A door, a window or an open front the ink did not show is marked by hand, where the wall was tapped.
                SecondaryButton(
                    text = stringResource(Res.string.free_add_opening),
                    onClick = { onChange(proposal.withOpening(selected.index, tappedShare)) },
                )
                SecondaryButton(
                    stringResource(Res.string.free_remove),
                    { onChange(proposal.withoutWall(selected.index)) },
                )
            }

            is PlanElement.Opening -> {
                val kind = proposal.openings[selected.index].kind
                OpeningKind.entries.forEach { option ->
                    ChoicePill(
                        label = option.label(),
                        selected = kind == option,
                        onClick = { if (kind != option) onChange(proposal.withOpeningKind(selected.index, option)) },
                    )
                }
                SecondaryButton(
                    text = stringResource(Res.string.free_wider),
                    onClick = { onChange(proposal.withOpeningResized(selected.index, OPENING_STEP)) },
                )
                SecondaryButton(
                    text = stringResource(Res.string.free_narrower),
                    onClick = { onChange(proposal.withOpeningResized(selected.index, -OPENING_STEP)) },
                )
                SecondaryButton(
                    stringResource(Res.string.free_remove),
                    { onChange(proposal.withoutOpening(selected.index)) },
                )
            }

            is PlanElement.Column -> {
                Text(stringResource(Res.string.free_column), style = MaterialTheme.typography.labelLarge)
                SecondaryButton(
                    stringResource(Res.string.free_remove),
                    { onChange(proposal.withoutColumn(selected.index)) },
                )
            }
        }
    }
}

@Composable
private fun OpeningKind.label(): String =
    stringResource(
        when (this) {
            OpeningKind.DOOR -> Res.string.free_opening_door
            OpeningKind.WINDOW -> Res.string.free_opening_window
            OpeningKind.WIDE_OPENING -> Res.string.free_opening_wide
            OpeningKind.UNKNOWN -> Res.string.free_opening_unknown
        },
    )

private const val FILL_ALPHA = 0.08f
private const val MIDDLE_OF_WALL = 0.5
private const val INK_ALPHA = 0.3f
private const val REVIEW_INK_WIDTH = 2.6f
private const val REVIEW_SHARE = 0.62f
private const val REVEAL_MILLIS = 1100
private val REVIEW_MARGIN = 56.dp
private val TOUCH_REACH = 22.dp
