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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.memberWord
import io.github.jerrycode777.structlens.core.assessment.sizeText
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.PlanScale
import io.github.jerrycode777.structlens.core.domain.PlanSymbolKind
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.declaredLengthsOf
import io.github.jerrycode777.structlens.core.domain.planAnswerConflicts
import io.github.jerrycode777.structlens.core.domain.planScaleOf
import io.github.jerrycode777.structlens.core.domain.planSizeConflicts
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.ask_no
import io.github.jerrycode777.structlens.resources.ask_yes
import io.github.jerrycode777.structlens.resources.draw_start_example_read
import io.github.jerrycode777.structlens.resources.failure_consent_required
import io.github.jerrycode777.structlens.resources.failure_demo_busy
import io.github.jerrycode777.structlens.resources.failure_demo_closed
import io.github.jerrycode777.structlens.resources.failure_network
import io.github.jerrycode777.structlens.resources.failure_not_configured
import io.github.jerrycode777.structlens.resources.failure_provider_unavailable
import io.github.jerrycode777.structlens.resources.failure_rate_limited
import io.github.jerrycode777.structlens.resources.failure_unauthorized
import io.github.jerrycode777.structlens.resources.free_add_beam
import io.github.jerrycode777.structlens.resources.free_add_beam_hint
import io.github.jerrycode777.structlens.resources.free_add_column
import io.github.jerrycode777.structlens.resources.free_add_column_hint
import io.github.jerrycode777.structlens.resources.free_add_opening
import io.github.jerrycode777.structlens.resources.free_add_stairs
import io.github.jerrycode777.structlens.resources.free_add_stairs_hint
import io.github.jerrycode777.structlens.resources.free_add_wall
import io.github.jerrycode777.structlens.resources.free_add_wall_hint
import io.github.jerrycode777.structlens.resources.free_answer
import io.github.jerrycode777.structlens.resources.free_back
import io.github.jerrycode777.structlens.resources.free_beam
import io.github.jerrycode777.structlens.resources.free_by_ai
import io.github.jerrycode777.structlens.resources.free_by_tidy
import io.github.jerrycode777.structlens.resources.free_column
import io.github.jerrycode777.structlens.resources.free_confirm
import io.github.jerrycode777.structlens.resources.free_confirmed
import io.github.jerrycode777.structlens.resources.free_conflict_roof
import io.github.jerrycode777.structlens.resources.free_conflict_size
import io.github.jerrycode777.structlens.resources.free_conflict_storeys
import io.github.jerrycode777.structlens.resources.free_conflict_storeys_alike
import io.github.jerrycode777.structlens.resources.free_conflict_structural_system
import io.github.jerrycode777.structlens.resources.free_consent
import io.github.jerrycode777.structlens.resources.free_copy_details
import io.github.jerrycode777.structlens.resources.free_count_beams
import io.github.jerrycode777.structlens.resources.free_count_columns
import io.github.jerrycode777.structlens.resources.free_count_corners
import io.github.jerrycode777.structlens.resources.free_count_openings
import io.github.jerrycode777.structlens.resources.free_count_stairs
import io.github.jerrycode777.structlens.resources.free_count_walls
import io.github.jerrycode777.structlens.resources.free_details_copied
import io.github.jerrycode777.structlens.resources.free_drawing_changed
import io.github.jerrycode777.structlens.resources.free_edit_confirmed
import io.github.jerrycode777.structlens.resources.free_edit_refused
import io.github.jerrycode777.structlens.resources.free_editing
import io.github.jerrycode777.structlens.resources.free_interpret
import io.github.jerrycode777.structlens.resources.free_lengths_disagree
import io.github.jerrycode777.structlens.resources.free_missing_add_columns
import io.github.jerrycode777.structlens.resources.free_missing_add_stairs
import io.github.jerrycode777.structlens.resources.free_missing_columns
import io.github.jerrycode777.structlens.resources.free_missing_stairs
import io.github.jerrycode777.structlens.resources.free_narrower
import io.github.jerrycode777.structlens.resources.free_needs_ai
import io.github.jerrycode777.structlens.resources.free_no_street
import io.github.jerrycode777.structlens.resources.free_nothing
import io.github.jerrycode777.structlens.resources.free_open_settings
import io.github.jerrycode777.structlens.resources.free_opening_door
import io.github.jerrycode777.structlens.resources.free_opening_unknown
import io.github.jerrycode777.structlens.resources.free_opening_wide
import io.github.jerrycode777.structlens.resources.free_opening_window
import io.github.jerrycode777.structlens.resources.free_problem_credit
import io.github.jerrycode777.structlens.resources.free_problem_cut_off
import io.github.jerrycode777.structlens.resources.free_problem_drawing
import io.github.jerrycode777.structlens.resources.free_problem_no_images
import io.github.jerrycode777.structlens.resources.free_problem_no_tools
import io.github.jerrycode777.structlens.resources.free_problem_not_usable
import io.github.jerrycode777.structlens.resources.free_problem_refused
import io.github.jerrycode777.structlens.resources.free_problem_reply
import io.github.jerrycode777.structlens.resources.free_problem_retries
import io.github.jerrycode777.structlens.resources.free_problem_timeout
import io.github.jerrycode777.structlens.resources.free_problem_words
import io.github.jerrycode777.structlens.resources.free_reading
import io.github.jerrycode777.structlens.resources.free_reading_answers
import io.github.jerrycode777.structlens.resources.free_remove
import io.github.jerrycode777.structlens.resources.free_replay
import io.github.jerrycode777.structlens.resources.free_retry
import io.github.jerrycode777.structlens.resources.free_review_description
import io.github.jerrycode777.structlens.resources.free_review_hint
import io.github.jerrycode777.structlens.resources.free_stairs
import io.github.jerrycode777.structlens.resources.free_stale
import io.github.jerrycode777.structlens.resources.free_start_over
import io.github.jerrycode777.structlens.resources.free_unreadable
import io.github.jerrycode777.structlens.resources.free_wall_exterior
import io.github.jerrycode777.structlens.resources.free_wall_interior
import io.github.jerrycode777.structlens.resources.free_wider
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal const val FREE_REVIEW_TAG = "plan-review"
internal const val FREE_ACTIONS_TAG = "plan-actions"

/** A proposal under review: what is proposed now, who proposed it first, and whether the owner changed it. */
private class Review(
    val proposal: PlanProposal,
    val source: PlanProposer,
    val edited: Boolean = false,
    /** Changes with every new reading, so the reveal plays again for a new one and not after an edit. */
    val reading: Int,
    /** True when this is the plan the owner had already confirmed, opened again to be corrected. */
    val isStored: Boolean = false,
    /** What was asked and answered on the way to this proposal, kept in step with the owner's edits. */
    val interview: PlanInterview? = null,
    /** The fingerprint of the drawing the proposal was read from, when that is known. */
    val readFrom: Long? = null,
    /**
     * False while the app still has its own questions to put before the proposal is looked at: the
     * typical sizes of the kinds of member the plan shows. True once they were asked, or where they
     * are not asked at all, as for a plan opened again to be corrected.
     */
    val sizesAsked: Boolean = true,
) {
    fun with(
        proposal: PlanProposal = this.proposal,
        edited: Boolean = this.edited,
        interview: PlanInterview? = this.interview,
        sizesAsked: Boolean = this.sizesAsked,
    ) = Review(proposal, source, edited, reading, isStored, interview, readFrom, sizesAsked)
}

/** The order the app asks the sizes in: what stands first, then what spans, then what closes. */
private val SIZE_ORDER = listOf(MemberKind.COLUMN, MemberKind.BEAM, MemberKind.WALL)

/**
 * The floor plan drawn by hand, from ink to confirmed plan.
 *
 * The owner draws on the whiteboard. "Interpret my drawing" asks a model what the drawing shows;
 * the model may first ask the owner a few questions, answered one at a time over the drawing. The
 * app then asks, in its own fixed words, the typical size of the columns, beams and walls the
 * proposal shows, unless the owner's details already hold it; "I don't know" is an answer. The
 * proposal is shown over the ink, revealed as if it were being read, and the owner corrects it (tap
 * a wall, a beam, an opening or a column to change or remove it, drag the ends of a wall or a beam),
 * rejects it, or
 * confirms it. Only a confirmed plan is handed to [onConfirm], with who proposed it; a proposal the
 * owner corrected is recorded as the owner's edit.
 *
 * A plan is confirmed only for the drawing it was read from: the fingerprint of that drawing goes
 * out with it, and when the ink on screen is no longer that ink the board says so and confirms
 * nothing.
 *
 * The composable stores nothing: [drawing] and [confirmed] are what is shown, and every change goes
 * out through [onDrawingChange] and [onConfirm].
 *
 * @param stale true when the drawing changed after [confirmed] was made from it.
 * @param interpret asks the model; null when none is set up: the board then says that reading the
 *   drawing needs the AI and offers the way to the settings. The drawing is kept either way.
 * @param onOpenSettings opens the settings, where the AI is set up; null where there is no way there.
 * @param interview the questions a model asked about this drawing and the replies so far, as stored.
 * @param onAnswer stores the owner's reply to one question (null is "I don't know") and returns the
 *   interview as it is then; null when the reply could not be stored.
 * @param onStartOver forgets the questions asked so far; null where that is not offered.
 * @param isExample true for a built-in example: what is replayed is synthetic, and labelled so.
 * @param startAsking true to open on the question that waits, for still pictures.
 * @param onCopyDetails takes the technical record of a reading that failed when the owner asks for a
 *   copy; null to put it on the clipboard.
 * @param profile what the owner already declared about the building; the review says when an answer
 *   about the drawing disagrees with it. Null where that is not known here.
 * @param onSeeExample opens a built-in example whose reading is replayed step by step; offered beside
 *   the way to the settings while no AI is set up. Null where there is no way there.
 * @param askSizes false to go from the model's proposal straight to its review, without the app's
 *   questions about sizes, for tests of the other steps and for still pictures.
 * @param startSizing true to open [startWith] on the app's questions about sizes, for still pictures.
 * @param startNotice what the board says at first about a reading, for still pictures.
 * @param startReading true to ask the model at once on entry, as pressing the button would: the owner
 *   asked for the reading before arriving here, and that was their agreement to send the drawing. It
 *   happens once, and only when there is ink, a model, no questions already asked and no confirmed plan.
 * @param sendsToProvider true when asking the model sends the drawing to a live provider.
 * @param animated false to show a proposal at once, for tests and still pictures.
 * @param startWith a proposal to open on, already under review, for still pictures.
 * @param startSelected what is selected in that proposal at first, for still pictures.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreehandPlan(
    drawing: PlanDrawing?,
    confirmed: ConfirmedPlan?,
    stale: Boolean,
    onDrawingChange: (PlanDrawing?) -> Unit,
    interpret: (suspend () -> PlanReadOutcome)?,
    onConfirm: (PlanProposal, PlanProposer, PlanInterview?, readFrom: Long?) -> Unit,
    modifier: Modifier = Modifier,
    sendsToProvider: Boolean = false,
    enabled: Boolean = true,
    animated: Boolean = true,
    startWith: PlanReadOutcome.Proposed? = null,
    startSelected: PlanElement? = null,
    onOpenSettings: (() -> Unit)? = null,
    interview: PlanInterview? = null,
    onAnswer: suspend (questionId: String, raw: String?) -> PlanInterview? = { _, _ -> null },
    onStartOver: (() -> Unit)? = null,
    isExample: Boolean = false,
    startAsking: Boolean = false,
    startReading: Boolean = false,
    onCopyDetails: ((String) -> Unit)? = null,
    startNotice: PlanReadOutcome? = null,
    profile: BuildingProfile? = null,
    onSeeExample: (() -> Unit)? = null,
    askSizes: Boolean = true,
    startSizing: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    var review by remember {
        mutableStateOf(
            startWith?.let {
                Review(
                    it.proposal,
                    it.by,
                    reading = 0,
                    interview = it.interview,
                    readFrom = it.readFrom,
                    sizesAsked = !startSizing,
                )
            },
        )
    }
    var readings by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf(startNotice) }
    // The questions as last heard of: from the store, or straight from the answer just given.
    var asked by remember(interview) { mutableStateOf(interview) }
    // True while the owner is answering, one question at a time.
    var asking by remember { mutableStateOf(startAsking) }
    // The place in the replay of how a confirmed plan was read; null when it is not being replayed.
    var replayAt by remember { mutableStateOf<Int?>(null) }

    fun take(outcome: PlanReadOutcome) {
        when (outcome) {
            is PlanReadOutcome.Proposed -> {
                notice = null
                asking = false
                review =
                    Review(
                        outcome.proposal,
                        outcome.by,
                        reading = ++readings,
                        interview = outcome.interview,
                        readFrom = outcome.readFrom,
                        // The app's own questions about sizes come before the proposal is looked at.
                        sizesAsked = !askSizes,
                    )
            }

            is PlanReadOutcome.Asking -> {
                notice = null
                asked = outcome.interview
                asking = true
            }

            else -> {
                asking = false
                notice = outcome
            }
        }
    }

    fun askModel() {
        val ask = interpret ?: return
        busy = true
        scope.launch {
            try {
                take(ask())
            } finally {
                busy = false
            }
        }
    }

    // Asked for before arriving: the reading starts by itself, once. It is remembered across
    // recomposition and across leaving and coming back, so it never starts a second time.
    var startedOnEntry by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val readable = drawing?.normalisedBox() != null
        if (startReading && !startedOnEntry && enabled && interpret != null && readable) {
            startedOnEntry = true
            // Questions that wait are answered, not asked again; a confirmed plan is not read over.
            if (interview == null && confirmed == null && review == null) askModel()
        }
    }

    /** Stores one reply; once nothing waits for the owner, the model is asked again with the answers. */
    fun answer(
        question: PlanQuestion,
        raw: String?,
    ) {
        busy = true
        scope.launch {
            try {
                val next = onAnswer(question.id, raw)
                if (next != null) {
                    asked = next
                    val ask = interpret
                    if (next.isComplete && ask != null) take(ask())
                }
            } finally {
                busy = false
            }
        }
    }

    val reviewing = review
    val box = drawing?.normalisedBox()
    val waiting = asked?.pending?.firstOrNull()
    // The replay goes through the model's questions and then the sizes the app asked, in that order.
    val replayedExchanges = confirmed?.interview?.exchanges.orEmpty()
    val replayedSizes = confirmed?.interview?.sizes.orEmpty()
    val replaySteps = replayedExchanges.size + replayedSizes.size
    val replaying = replayAt?.takeIf { it in 0 until replaySteps && drawing != null && reviewing == null }
    if (replaying != null && drawing != null) {
        val forward = { replayAt = (replaying + 1).takeIf { it < replaySteps } }
        val back = { replayAt = (replaying - 1).takeIf { it >= 0 } }
        val exchange = replayedExchanges.getOrNull(replaying)
        if (exchange != null) {
            PlanQuestionStep(
                drawing = drawing,
                question = exchange.question,
                number = replaying + 1,
                total = replayedExchanges.size,
                onAnswer = { forward() },
                onBack = back,
                modifier = modifier,
                recorded = exchange.answer,
                isReplay = true,
                isExample = isExample,
            )
        } else {
            val at = replaying - replayedExchanges.size
            val size = replayedSizes[at]
            PlanSizeStep(
                drawing = drawing,
                member = size.member,
                number = at + 1,
                total = replayedSizes.size,
                onAnswer = { forward() },
                onBack = back,
                modifier = modifier,
                recorded = size,
                isReplay = true,
                isExample = isExample,
            )
        }
        return
    }
    if (asking && !busy && waiting != null && drawing != null && reviewing == null && enabled) {
        val all = asked?.exchanges.orEmpty()
        PlanQuestionStep(
            drawing = drawing,
            question = waiting,
            number = all.indexOfFirst { it.question.id == waiting.id } + 1,
            total = all.size,
            onAnswer = { answer(waiting, it) },
            onBack = { asking = false },
            modifier = modifier,
        )
        return
    }
    // After the model's questions the app asks its own: one typical size for each kind of member the
    // proposal shows, unless the owner's details already hold it.
    val sizesWanted =
        if (reviewing == null || reviewing.sizesAsked || !enabled) {
            emptyList()
        } else {
            SIZE_ORDER.filter { it in reviewing.proposal.memberKinds && profile?.memberSizes?.stored(it) == null }
        }
    val sizeNext = sizesWanted.firstOrNull { reviewing?.interview?.sizeOf(it) == null }
    if (reviewing != null && drawing != null && box != null && sizeNext != null) {
        val at = sizesWanted.indexOf(sizeNext)
        PlanSizeStep(
            drawing = drawing,
            member = sizeNext,
            number = at + 1,
            total = sizesWanted.size,
            onAnswer = { raw ->
                val replied = (reviewing.interview ?: PlanInterview()).answeringSize(sizeNext, raw)
                // After the last one the proposal is looked at, and no size is asked again from there.
                if (replied != null) {
                    review = reviewing.with(interview = replied, sizesAsked = at == sizesWanted.lastIndex)
                }
            },
            onBack = {
                // One size back; from the first, back to the drawing, as from the proposal itself.
                val before = sizesWanted.getOrNull(at - 1)
                review =
                    before?.let { previous ->
                        val kept = reviewing.interview ?: PlanInterview()
                        reviewing.with(interview = kept.copy(sizes = kept.sizes.filter { it.member != previous }))
                    }
            },
            modifier = modifier,
        )
        return
    }
    if (reviewing != null && drawing != null && box != null) {
        ProposalReview(
            drawing = drawing,
            review = reviewing,
            animated = animated,
            startSelected = startSelected,
            profile = profile,
            onChange = { next ->
                review =
                    reviewing.with(
                        proposal = next,
                        edited = true,
                        // An edit that adds the first beam or column does not send the owner back to the sizes.
                        sizesAsked = true,
                        // A removed wall takes its question's tie with it; the others follow their walls.
                        interview = reviewing.interview?.afterEdit(reviewing.proposal, next),
                    )
            },
            onConfirm = {
                if (reviewing.readFrom != null && drawing.fingerprint() != reviewing.readFrom) {
                    // The ink is not the ink this plan was read from: it is said, and nothing is confirmed.
                    notice = PlanReadOutcome.DrawingChanged
                } else {
                    onConfirm(
                        reviewing.proposal,
                        if (reviewing.edited) PlanProposer.OWNER_EDIT else reviewing.source,
                        reviewing.interview,
                        reviewing.readFrom,
                    )
                }
                review = null
            },
            // A plan that was already confirmed is corrected here, not read again; that is on the board.
            onRetry =
                if (reviewing.isStored || interpret == null) {
                    null
                } else {
                    {
                        review = null
                        askModel()
                    }
                },
            onBack = { review = null },
            modifier = modifier,
        )
        return
    }
    val colors = proposalColors()
    // The whiteboard keeps its whole area and its own tools: what is said about the reading, and the
    // actions on it, sit in a strip below the board, never over it, however long the sentence is.
    Column(modifier) {
        FreehandPlanEditor(
            drawing = drawing,
            onDrawingChange = {
                notice = null
                onDrawingChange(it)
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            enabled = enabled && !busy,
            // The confirmed plan stays in sight, faintly, while the drawing it came from is unchanged.
            overlay =
                if (confirmed != null && !stale && box != null) {
                    { view -> drawProposal(confirmed.proposal, box, view, colors) }
                } else {
                    null
                },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(Spacing.Sm).testTag(FREE_ACTIONS_TAG),
        ) {
            val needsStreet = box != null && drawing?.frontMarker == null && confirmed == null
            statusText(confirmed, stale, busy, notice, needsStreet, asking)?.let { (text, isError) ->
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
            val failed = (notice as? PlanReadOutcome.Failed)?.takeUnless { busy }
            val details = failed?.details
            if (details != null) {
                // A short technical record for whoever helps the owner: no key, no picture, no drawing.
                val clipboard = LocalClipboardManager.current
                var copied by remember(details) { mutableStateOf(false) }
                SecondaryButton(
                    text = stringResource(if (copied) Res.string.free_details_copied else Res.string.free_copy_details),
                    onClick = {
                        if (onCopyDetails !=
                            null
                        ) {
                            onCopyDetails(details)
                        } else {
                            clipboard.setText(AnnotatedString(details))
                        }
                        copied = true
                    },
                )
            }
            if (failed?.problem?.pointsToSettings == true && onOpenSettings != null && interpret != null) {
                SecondaryButton(stringResource(Res.string.free_open_settings), onOpenSettings)
            }
            val hasInk = box != null
            if (enabled && confirmed != null && !stale && !busy) {
                // A small fix does not need the drawing to be read again.
                SecondaryButton(
                    text = stringResource(Res.string.free_edit_confirmed),
                    onClick = {
                        notice = null
                        review =
                            Review(
                                confirmed.proposal,
                                confirmed.proposedBy,
                                reading = ++readings,
                                isStored = true,
                                interview = confirmed.interview,
                                readFrom = confirmed.drawingFingerprint,
                            )
                    },
                )
            }
            if (!busy && hasInk && confirmed != null && !stale && replaySteps > 0) {
                // What was asked and answered on the way to this plan can be looked at again, step by step.
                SecondaryButton(stringResource(Res.string.free_replay), onClick = { replayAt = 0 })
            }
            if (!enabled) {
                // Read-only, as for a built-in example: the drawing and its reading are only looked at.
            } else if (interpret != null && waiting != null) {
                // Questions already asked wait here: answering them sends nothing and costs nothing.
                PrimaryButton(stringResource(Res.string.free_answer), { asking = true }, enabled = !busy)
                if (onStartOver != null) {
                    SecondaryButton(stringResource(Res.string.free_start_over), onStartOver, enabled = !busy)
                }
            } else if (interpret != null) {
                // With a confirmed plan the drawing has been read: reading it again is offered, not urged.
                if (confirmed != null && !stale) {
                    SecondaryButton(stringResource(Res.string.free_interpret), ::askModel, enabled = hasInk && !busy)
                } else {
                    PrimaryButton(stringResource(Res.string.free_interpret), ::askModel, enabled = hasInk && !busy)
                }
                if (sendsToProvider) {
                    Text(
                        text = stringResource(Res.string.free_consent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (confirmed != null && !stale) {
                // The plan of this drawing is confirmed: nothing here waits for the AI, so the board
                // does not ask for it. What applies now is said above, with the way to correct the plan.
            } else {
                // Only the AI reads a drawing. Without it the drawing is kept, and the way to set it up is here.
                Text(
                    text = stringResource(Res.string.free_needs_ai),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier =
                        Modifier
                            .clip(StructLensShapes.Control)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(Spacing.Sm),
                )
                if (onOpenSettings != null) {
                    PrimaryButton(stringResource(Res.string.free_open_settings), onOpenSettings)
                }
                if (onSeeExample != null) {
                    // What a reading looks like can be seen without a key: a synthetic example, replayed.
                    SecondaryButton(stringResource(Res.string.draw_start_example_read), onSeeExample)
                }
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
    answering: Boolean,
): Pair<String, Boolean>? =
    when {
        busy && answering -> stringResource(Res.string.free_reading_answers) to false

        busy -> stringResource(Res.string.free_reading) to false

        notice == PlanReadOutcome.DrawingChanged -> stringResource(Res.string.free_drawing_changed) to true

        notice == PlanReadOutcome.Unreadable -> stringResource(Res.string.free_unreadable) to true

        notice == PlanReadOutcome.NothingDrawn -> stringResource(Res.string.free_nothing) to true

        notice is PlanReadOutcome.Failed -> stringResource(notice.problem.message()) to true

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

/** What a touch on the proposal does. */
private enum class ReviewMode { SELECT, ADD_WALL, ADD_BEAM, ADD_COLUMN, ADD_STAIRS }

/** What is being dragged on the proposal. */
private sealed interface Drag {
    data class End(
        val wall: Int,
        val end: WallEnd,
    ) : Drag

    data class Corner(
        val index: Int,
    ) : Drag

    data class NewWall(
        val from: PlanPoint,
    ) : Drag

    data class BeamEnd(
        val beam: Int,
        val end: WallEnd,
    ) : Drag

    data class NewBeam(
        val from: PlanPoint,
    ) : Drag
}

/**
 * The proposal over the faded ink, with what can be done about it. A tap selects a wall, an opening
 * or a column; a drag that starts on an end of the selected wall moves that end, and one that starts
 * on a corner of the outline moves the corner. A beam is selected and dragged by its ends in the same
 * way; where it runs along a wall, tapping the place again goes from one to the other. "Add a wall"
 * and "Add a beam" take the next drag as a new one, from where it starts to where it ends, and "Add a
 * column" the next tap. What is dragged lands on
 * corners, wall ends, sides and walls nearby. A correction that would break the plan is not made,
 * and the panel says so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProposalReview(
    drawing: PlanDrawing,
    review: Review,
    animated: Boolean,
    startSelected: PlanElement?,
    profile: BuildingProfile?,
    onChange: (PlanProposal) -> Unit,
    onConfirm: () -> Unit,
    onRetry: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = proposalColors()
    val ink = remember(drawing) { drawing.toInkDrawing() }
    val box = remember(drawing) { drawing.normalisedBox() } ?: return
    val unit = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    var selected by remember(review.reading) { mutableStateOf(startSelected) }
    var refused by remember(review.reading) { mutableStateOf(false) }
    var mode by remember(review.reading) { mutableStateOf(ReviewMode.SELECT) }
    // Where along the selected wall the owner last tapped: a new opening goes there.
    var tappedShare by remember(review.reading) { mutableStateOf(MIDDLE_OF_WALL) }
    // While something is dragged it follows the finger; the proposal itself changes on release.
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
    val reveal = remember(review.reading) { Animatable(if (animated && !review.isStored) 0f else 1f) }
    LaunchedEffect(review.reading) {
        if (animated && !review.isStored) reveal.animateTo(1f, tween(REVEAL_MILLIS, easing = LinearEasing))
    }
    val shown = dragged ?: review.proposal
    val counts =
        listOf(
            pluralStringResource(Res.plurals.free_count_corners, shown.outline.size, shown.outline.size),
            pluralStringResource(Res.plurals.free_count_walls, shown.walls.size, shown.walls.size),
            pluralStringResource(Res.plurals.free_count_openings, shown.openings.size, shown.openings.size),
            pluralStringResource(Res.plurals.free_count_columns, shown.columns.size, shown.columns.size),
            // Beams and stairs are said only when there are any: many drawings show none.
            shown.beams.size
                .takeIf { it > 0 }
                ?.let { pluralStringResource(Res.plurals.free_count_beams, it, it) },
            shown.stairs.size
                .takeIf { it > 0 }
                ?.let { pluralStringResource(Res.plurals.free_count_stairs, it, it) },
        ).filterNotNull().joinToString(" · ")
    val description = stringResource(Res.string.free_review_description, counts)
    val missing = remember(drawing, shown) { shown.stampsNotShown(drawing) }

    Box(modifier.background(scheme.surface)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .testTag(FREE_REVIEW_TAG)
                .semantics { contentDescription = description }
                .pointerInput(view, box, mode) {
                    val reach = (TOUCH_REACH.toPx() / (view.scale * box.side.toFloat())).toDouble()

                    fun planPoint(
                        x: Float,
                        y: Float,
                    ): PlanPoint = box.toNormalised(view.toCanvas(x, y).toPlanPoint())
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val start = planPoint(down.position.x, down.position.y)
                        val wall = (selected as? PlanElement.Wall)?.index
                        val beam = (selected as? PlanElement.Beam)?.index
                        val drag: Drag? =
                            when (mode) {
                                ReviewMode.ADD_WALL -> {
                                    Drag.NewWall(proposal.snappedTo(start, reach))
                                }

                                ReviewMode.ADD_BEAM -> {
                                    Drag.NewBeam(proposal.snappedTo(start, reach, toColumns = true))
                                }

                                ReviewMode.ADD_COLUMN, ReviewMode.ADD_STAIRS -> {
                                    null
                                }

                                ReviewMode.SELECT -> {
                                    wall?.let { index ->
                                        proposal.wallEndAt(index, start, reach)?.let { Drag.End(index, it) }
                                    }
                                        ?: beam?.let { index ->
                                            proposal.beamEndAt(index, start, reach)?.let { Drag.BeamEnd(index, it) }
                                        }
                                        ?: proposal.outlineCornerAt(start, reach)?.let { Drag.Corner(it) }
                                }
                            }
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
                                if (moved && drag != null) {
                                    // Shown only where the plan stays valid; elsewhere it waits at its last good place.
                                    val next =
                                        when (drag) {
                                            is Drag.End -> {
                                                val target = proposal.snappedTo(at, reach, exceptWall = drag.wall)
                                                proposal.withWallEnd(drag.wall, drag.end, target)
                                            }

                                            is Drag.Corner -> {
                                                proposal.withOutlineCorner(drag.index, at)
                                            }

                                            is Drag.NewWall -> {
                                                proposal.withWall(drag.from, proposal.snappedTo(at, reach))
                                            }

                                            // The end of a beam lands on a column first: that is where beams go.
                                            is Drag.BeamEnd -> {
                                                val target = proposal.snappedTo(at, reach, toColumns = true)
                                                proposal.withBeamEnd(drag.beam, drag.end, target)
                                            }

                                            is Drag.NewBeam -> {
                                                proposal.withBeam(
                                                    drag.from,
                                                    proposal.snappedTo(at, reach, toColumns = true),
                                                )
                                            }
                                        }
                                    next?.let { dragged = it }
                                    finger.consume()
                                }
                                continue
                            }
                            val result = dragged
                            dragged = null
                            when {
                                moved && drag != null -> {
                                    refused = result == null
                                    if (result != null) {
                                        if (drag is Drag.NewWall) selected = PlanElement.Wall(result.walls.lastIndex)
                                        if (drag is Drag.NewBeam) selected = PlanElement.Beam(result.beams.lastIndex)
                                        change(result)
                                    }
                                    if (drag is Drag.NewWall || drag is Drag.NewBeam) mode = ReviewMode.SELECT
                                }

                                !moved && mode == ReviewMode.ADD_COLUMN -> {
                                    val added = proposal.withColumn(at)
                                    refused = added == null
                                    if (added != null) {
                                        selected = PlanElement.Column(added.columns.lastIndex)
                                        change(added)
                                    }
                                    mode = ReviewMode.SELECT
                                }

                                !moved && mode == ReviewMode.ADD_STAIRS -> {
                                    val added = proposal.withStairs(at)
                                    refused = added == null
                                    if (added != null) {
                                        selected = PlanElement.Stairs(added.stairs.lastIndex)
                                        change(added)
                                    }
                                    mode = ReviewMode.SELECT
                                }

                                !moved && mode == ReviewMode.SELECT -> {
                                    val element = proposal.elementAt(at, reach, current = selected)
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
            drawProposal(shown, box, view, colors, selected, reveal.value, showCorners = true)
            // Where the drawing has a stamp the plan does not show: a ring, so "here" can be seen.
            missing.forEach { stamp ->
                val at = view.toScreen(box.toCanvas(stamp.at).toInkPoint())
                drawCircle(colors.accent, MISSING_RING.toPx(), Offset(at.x, at.y), style = Stroke(MISSING_LINE.toPx()))
            }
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
                        when {
                            review.isStored -> Res.string.free_editing
                            review.source == PlanProposer.AI_INFERENCE -> Res.string.free_by_ai
                            else -> Res.string.free_by_tidy
                        },
                    ),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(counts, style = MaterialTheme.typography.bodyMedium)
            Text(
                text =
                    stringResource(
                        when {
                            refused -> Res.string.free_edit_refused
                            mode == ReviewMode.ADD_WALL -> Res.string.free_add_wall_hint
                            mode == ReviewMode.ADD_BEAM -> Res.string.free_add_beam_hint
                            mode == ReviewMode.ADD_COLUMN -> Res.string.free_add_column_hint
                            mode == ReviewMode.ADD_STAIRS -> Res.string.free_add_stairs_hint
                            else -> Res.string.free_review_hint
                        },
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = if (refused) scheme.error else scheme.onSurfaceVariant,
            )
            // Two lengths the owner gave that put the plan at very different sizes: said here, before
            // anything is confirmed, and never settled by the app.
            val disagree =
                remember(drawing, review.proposal, review.interview) {
                    planScaleOf(declaredLengthsOf(drawing, review.proposal, review.interview)) is PlanScale.Disagreeing
                }
            if (disagree) {
                Text(
                    text = stringResource(Res.string.free_lengths_disagree),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
            // An answer about the drawing that says something else than the owner's details: said here,
            // not settled. The details stay as they are, and the app asks which is right later.
            profile?.planAnswerConflicts(review.interview)?.forEach { conflict ->
                Text(
                    text =
                        when (conflict.subject) {
                            PlanQuestionSubject.STOREYS -> {
                                stringResource(Res.string.free_conflict_storeys, conflict.answered, conflict.declared)
                            }

                            PlanQuestionSubject.ROOF_SHAPE -> {
                                stringResource(
                                    Res.string.free_conflict_roof,
                                    roofLabel(conflict.answered),
                                    roofLabel(conflict.declared),
                                )
                            }

                            PlanQuestionSubject.STOREYS_ALIKE -> {
                                stringResource(
                                    Res.string.free_conflict_storeys_alike,
                                    yesNoLabel(conflict.answered),
                                    yesNoLabel(conflict.declared),
                                )
                            }

                            PlanQuestionSubject.STRUCTURAL_SYSTEM -> {
                                stringResource(
                                    Res.string.free_conflict_structural_system,
                                    choiceLabel(conflict.subject, conflict.answered),
                                    choiceLabel(conflict.subject, conflict.declared),
                                )
                            }

                            // What the double lines are is no fact of the details, so it never differs from them.
                            PlanQuestionSubject.DOUBLE_LINES -> {
                                ""
                            }
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
            // A size given here that differs from the one in the owner's details: said in the same way.
            val language = LocalAppLanguage.current.content
            profile?.planSizeConflicts(review.interview)?.forEach { conflict ->
                Text(
                    text =
                        stringResource(
                            Res.string.free_conflict_size,
                            memberWord(conflict.member, language),
                            sizeText(conflict.member, conflict.answered),
                            sizeText(conflict.member, conflict.declared),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
            // Stairs or columns the owner stamped on the drawing that the plan does not show: said, and
            // added only if the owner says so. Nothing is copied from the drawing without being asked.
            for (kind in listOf(PlanSymbolKind.STAIRS, PlanSymbolKind.COLUMN)) {
                val here = missing.filter { it.kind == kind }
                if (here.isEmpty()) continue
                val isStairs = kind == PlanSymbolKind.STAIRS
                val addStairs = Res.string.free_missing_add_stairs
                val addColumns = Res.string.free_missing_add_columns
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    Text(
                        text =
                            pluralStringResource(
                                if (isStairs) Res.plurals.free_missing_stairs else Res.plurals.free_missing_columns,
                                here.size,
                                here.size,
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = stringResource(if (isStairs) addStairs else addColumns),
                        onClick = {
                            val added = review.proposal.withStamps(here)
                            refused = added == null
                            if (added != null) onChange(added)
                        },
                    )
                }
            }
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
                modifier = Modifier.selectableGroup(),
            ) {
                // What the ink did not show, or the reading missed, is added by hand.
                ChoicePill(
                    label = stringResource(Res.string.free_add_wall),
                    selected = mode == ReviewMode.ADD_WALL,
                    onClick = {
                        mode = if (mode == ReviewMode.ADD_WALL) ReviewMode.SELECT else ReviewMode.ADD_WALL
                        refused = false
                    },
                )
                ChoicePill(
                    label = stringResource(Res.string.free_add_beam),
                    selected = mode == ReviewMode.ADD_BEAM,
                    onClick = {
                        mode = if (mode == ReviewMode.ADD_BEAM) ReviewMode.SELECT else ReviewMode.ADD_BEAM
                        refused = false
                    },
                )
                ChoicePill(
                    label = stringResource(Res.string.free_add_column),
                    selected = mode == ReviewMode.ADD_COLUMN,
                    onClick = {
                        mode = if (mode == ReviewMode.ADD_COLUMN) ReviewMode.SELECT else ReviewMode.ADD_COLUMN
                        refused = false
                    },
                )
                ChoicePill(
                    label = stringResource(Res.string.free_add_stairs),
                    selected = mode == ReviewMode.ADD_STAIRS,
                    onClick = {
                        mode = if (mode == ReviewMode.ADD_STAIRS) ReviewMode.SELECT else ReviewMode.ADD_STAIRS
                        refused = false
                    },
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                PrimaryButton(stringResource(Res.string.free_confirm), onConfirm)
                if (onRetry != null) SecondaryButton(stringResource(Res.string.free_retry), onRetry)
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
        is PlanElement.Stairs -> index in proposal.stairs.indices
        is PlanElement.Beam -> index in proposal.beams.indices
        is PlanElement.Corner -> index in proposal.outline.indices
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
    if (selected == null || selected is PlanElement.Corner || !selected.existsIn(proposal)) return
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

            is PlanElement.Stairs -> {
                Text(stringResource(Res.string.free_stairs), style = MaterialTheme.typography.labelLarge)
                SecondaryButton(
                    stringResource(Res.string.free_remove),
                    { onChange(proposal.withoutStairs(selected.index)) },
                )
            }

            is PlanElement.Beam -> {
                Text(stringResource(Res.string.free_beam), style = MaterialTheme.typography.labelLarge)
                SecondaryButton(
                    stringResource(Res.string.free_remove),
                    { onChange(proposal.withoutBeam(selected.index)) },
                )
            }

            is PlanElement.Corner -> {
                Unit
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

/** What the board says for each way a reading can come to nothing: what happened, and what to do. */
private fun PlanReadProblem.message(): StringResource =
    when (this) {
        PlanReadProblem.NOT_SET_UP -> Res.string.failure_not_configured
        PlanReadProblem.AGREEMENT_NEEDED -> Res.string.failure_consent_required
        PlanReadProblem.DRAWING_UNAVAILABLE -> Res.string.free_problem_drawing
        PlanReadProblem.KEY_REFUSED -> Res.string.failure_unauthorized
        PlanReadProblem.NO_CREDIT -> Res.string.free_problem_credit
        PlanReadProblem.TOO_MANY_REQUESTS -> Res.string.failure_rate_limited
        PlanReadProblem.MODEL_CANNOT_SEE_IMAGES -> Res.string.free_problem_no_images
        PlanReadProblem.MODEL_CANNOT_USE_TOOLS -> Res.string.free_problem_no_tools
        PlanReadProblem.REQUEST_REFUSED -> Res.string.free_problem_refused
        PlanReadProblem.NOT_RESPONDING -> Res.string.failure_provider_unavailable
        PlanReadProblem.TIMED_OUT -> Res.string.free_problem_timeout
        PlanReadProblem.NO_CONNECTION -> Res.string.failure_network
        PlanReadProblem.ANSWERED_IN_WORDS -> Res.string.free_problem_words
        PlanReadProblem.ANSWER_NOT_USABLE -> Res.string.free_problem_not_usable
        PlanReadProblem.GAVE_UP_AFTER_RETRIES -> Res.string.free_problem_retries
        PlanReadProblem.ANSWER_CUT_OFF -> Res.string.free_problem_cut_off
        PlanReadProblem.UNUSABLE_REPLY -> Res.string.free_problem_reply
        PlanReadProblem.DEMO_CLOSED -> Res.string.failure_demo_closed
        PlanReadProblem.DEMO_BUSY -> Res.string.failure_demo_busy
    }

/** YES or NO as it is stored, said in the screen's language. */
@Composable
private fun yesNoLabel(stored: String): String =
    stringResource(if (stored == Answer.YES.name) Res.string.ask_yes else Res.string.ask_no)

private val MISSING_RING = 16.dp
private val MISSING_LINE = 2.dp
