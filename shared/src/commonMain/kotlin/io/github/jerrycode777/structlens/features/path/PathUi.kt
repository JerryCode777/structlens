package io.github.jerrycode777.structlens.features.path

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SettingsButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.SquareIconButton
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.nav_settings
import io.github.jerrycode777.structlens.resources.path_back_to_overview
import io.github.jerrycode777.structlens.resources.path_details
import io.github.jerrycode777.structlens.resources.path_findings
import io.github.jerrycode777.structlens.resources.path_floor_plan
import io.github.jerrycode777.structlens.resources.path_model
import io.github.jerrycode777.structlens.resources.path_next
import io.github.jerrycode777.structlens.resources.path_overview
import io.github.jerrycode777.structlens.resources.path_photos
import io.github.jerrycode777.structlens.resources.path_previous
import io.github.jerrycode777.structlens.resources.path_reason_answers_complete
import io.github.jerrycode777.structlens.resources.path_reason_answers_missing
import io.github.jerrycode777.structlens.resources.path_reason_basics_answered
import io.github.jerrycode777.structlens.resources.path_reason_drawings_declared
import io.github.jerrycode777.structlens.resources.path_reason_findings
import io.github.jerrycode777.structlens.resources.path_reason_model
import io.github.jerrycode777.structlens.resources.path_reason_model_coloured
import io.github.jerrycode777.structlens.resources.path_reason_model_example
import io.github.jerrycode777.structlens.resources.path_reason_no_photos
import io.github.jerrycode777.structlens.resources.path_reason_no_sheets
import io.github.jerrycode777.structlens.resources.path_reason_optional_missing
import io.github.jerrycode777.structlens.resources.path_reason_photos
import io.github.jerrycode777.structlens.resources.path_reason_plan_drawn
import io.github.jerrycode777.structlens.resources.path_reason_plan_optional
import io.github.jerrycode777.structlens.resources.path_reason_plan_started
import io.github.jerrycode777.structlens.resources.path_reason_report
import io.github.jerrycode777.structlens.resources.path_reason_sheets
import io.github.jerrycode777.structlens.resources.path_report
import io.github.jerrycode777.structlens.resources.path_state_done
import io.github.jerrycode777.structlens.resources.path_state_next
import io.github.jerrycode777.structlens.resources.path_state_optional
import io.github.jerrycode777.structlens.resources.path_state_todo
import io.github.jerrycode777.structlens.resources.path_step_of
import io.github.jerrycode777.structlens.resources.path_steps
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val StepBadgeSize = 26.dp

@Composable
internal fun PathStepId.label(): String =
    stringResource(
        when (this) {
            PathStepId.PHOTOS -> Res.string.path_photos
            PathStepId.DETAILS -> Res.string.path_details
            PathStepId.FLOOR_PLAN -> Res.string.path_floor_plan
            PathStepId.MODEL -> Res.string.path_model
            PathStepId.FINDINGS -> Res.string.path_findings
            PathStepId.REPORT -> Res.string.path_report
        },
    )

@Composable
internal fun StepState.label(): String =
    stringResource(
        when (this) {
            StepState.DONE -> Res.string.path_state_done
            StepState.NEXT -> Res.string.path_state_next
            StepState.TODO -> Res.string.path_state_todo
            StepState.OPTIONAL -> Res.string.path_state_optional
        },
    )

/** The one line that says why a step is where it is. */
@Composable
internal fun StepReason.text(): String =
    when (this) {
        is StepReason.Photos -> {
            if (taken == 0) {
                stringResource(Res.string.path_reason_no_photos)
            } else {
                stringResource(Res.string.path_reason_photos, taken, planned)
            }
        }

        is StepReason.Answers -> {
            when {
                missing == 0 -> {
                    stringResource(Res.string.path_reason_answers_complete)
                }

                // The step is done; what is left is said to be optional, so the two do not contradict.
                basicsKnown -> {
                    val optional = pluralStringResource(Res.plurals.path_reason_optional_missing, missing, missing)
                    "${stringResource(Res.string.path_reason_basics_answered)} · $optional"
                }

                else -> {
                    pluralStringResource(Res.plurals.path_reason_answers_missing, missing, missing)
                }
            }
        }

        is StepReason.FloorPlan -> {
            if (drawingsDeclared && sheets == 0) {
                stringResource(Res.string.path_reason_drawings_declared)
            } else {
                "${sketchText()} · ${sheetsText()}"
            }
        }

        is StepReason.Model -> {
            stringResource(
                when {
                    // An example's colours come from no photograph of anyone's: it says so.
                    coloured && example -> Res.string.path_reason_model_example

                    coloured -> Res.string.path_reason_model_coloured

                    else -> Res.string.path_reason_model
                },
            )
        }

        is StepReason.ThingsToReview -> {
            pluralStringResource(Res.plurals.path_reason_findings, count, count)
        }

        StepReason.ReportToRead -> {
            stringResource(Res.string.path_reason_report)
        }
    }

/**
 * The step's number in a circle: filled with a tick when done, filled when it is the step to do or
 * the one on screen, outlined otherwise. The state is never told by color alone: the tick and the
 * state's word say it too.
 */
@Composable
internal fun StepBadge(
    step: PathStep,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val filled = emphasized || step.state == StepState.DONE || step.state == StepState.NEXT
    val content = if (filled) scheme.onPrimary else scheme.onSurfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(StepBadgeSize)
                .clip(CircleShape)
                .then(
                    if (filled) {
                        Modifier.background(
                            if (step.state == StepState.DONE &&
                                !emphasized
                            ) {
                                scheme.secondary
                            } else {
                                scheme.primary
                            },
                        )
                    } else {
                        Modifier.border(Dimens.Hairline, StructLensTheme.palette.controlBorder, CircleShape)
                    },
                ),
    ) {
        if (step.state == StepState.DONE) {
            androidx.compose.foundation.Canvas(Modifier.size(StepBadgeSize)) { tick(content) }
        } else {
            Text(text = step.number.toString(), style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
}

private fun DrawScope.tick(color: Color) {
    val stroke = 2.dp.toPx()
    val w = size.width
    val h = size.height
    drawLine(color, Offset(w * 0.30f, h * 0.52f), Offset(w * 0.44f, h * 0.66f), stroke, StrokeCap.Round)
    drawLine(color, Offset(w * 0.44f, h * 0.66f), Offset(w * 0.71f, h * 0.36f), stroke, StrokeCap.Round)
}

private fun DrawScope.chevron(
    color: Color,
    forward: Boolean,
) {
    val stroke = 1.8.dp.toPx()
    val w = size.width
    val h = size.height
    val tip = if (forward) 0.58f else 0.42f
    val tail = if (forward) 0.44f else 0.56f
    drawLine(color, Offset(w * tail, h * 0.36f), Offset(w * tip, h * 0.5f), stroke, StrokeCap.Round)
    drawLine(color, Offset(w * tip, h * 0.5f), Offset(w * tail, h * 0.64f), stroke, StrokeCap.Round)
}

/**
 * The steps of the assessment, on every one of its screens. Where there is room all five are
 * shown and any of them can be tapped; in a narrow window it says which step this is and offers
 * the one before and the one after. Either way the overview is one tap away.
 *
 * It is the header of a framed screen by itself: it names the assessment and leads back to its
 * summary, so the screen below needs neither a title nor a back button of its own.
 *
 * @param title the name of the assessment.
 * @param onOpenSettings shown where no rail offers the settings; null hides it.
 * @param showNext true to offer the step that follows here, for a screen that has no room for it below.
 */
@Composable
fun StepBar(
    title: String,
    path: List<PathStep>,
    current: PathStepId,
    wide: Boolean,
    onStep: (PathStepId) -> Unit,
    onOverview: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    showNext: Boolean = false,
) {
    // No fill of its own: the bar stands on the sky the page is drawn under.
    Column(modifier.fillMaxWidth()) {
        // Where the screen below ends in a bar of its own, the way on is offered here instead.
        val next = current.following().takeIf { showNext }
        val currentDone = path.first { it.id == current }.state == StepState.DONE
        if (wide) {
            FullStepBar(title, path, current, onStep, onOverview, next, currentDone)
        } else {
            CompactStepBar(title, path, current, onStep, onOverview, onOpenSettings)
            if (next != null) {
                NextStepButton(
                    next = next,
                    prominent = currentDone,
                    onClick = { onStep(next) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.Xl)
                            .padding(bottom = Spacing.Xs)
                            .height(Dimens.TouchTarget),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(Dimens.Edge).background(StructLensTheme.palette.edge))
    }
}

@Composable
private fun FullStepBar(
    title: String,
    path: List<PathStep>,
    current: PathStepId,
    onStep: (PathStepId) -> Unit,
    onOverview: () -> Unit,
    next: PathStepId?,
    currentDone: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(Res.string.path_steps)
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = scheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = Spacing.Xl, end = Spacing.Xl, top = Spacing.Sm),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Xl, vertical = Spacing.Xs),
    ) {
        SecondaryButton(
            text = stringResource(Res.string.path_overview),
            onClick = onOverview,
            modifier = Modifier.height(Dimens.TouchTarget),
        )
        BoxWithConstraints(Modifier.weight(1f)) {
            val names = path.map { it.id.label() }
            val nameStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            val measurer = rememberTextMeasurer()
            // The least room in which each name stands on its two lines without a word being broken.
            val wordWidths =
                with(LocalDensity.current) {
                    names.map { name ->
                        twoLineSplits(name)
                            .minOf { lines ->
                                lines.maxOf { measurer.measure(it, nameStyle, softWrap = false).size.width }
                            }.toDp() + NAME_SLACK
                    }
                }
            val fit = stepBarFit(wordWidths.map { it.value }, maxWidth.value)
            val pad = if (fit == StepBarFit.ROOMY) Spacing.Sm else Spacing.Xxs
            val others = path.size - 1
            val roomForOneName = maxWidth.value - others * (NUMBER_STEP.value + Spacing.Xxs.value)
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                modifier = Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = description },
            ) {
                path.forEachIndexed { index, step ->
                    val selected = step.id == current
                    val state = step.state.label()
                    val name = names[index]
                    // Where the names do not all fit, only the step on screen keeps its name beside its number.
                    // And where not even that one name has room for its widest word, it goes too.
                    val named =
                        fit != StepBarFit.NUMBERS ||
                            (selected && TIGHT_STEP_CHROME + wordWidths[index].value <= roomForOneName)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(pad, Alignment.CenterHorizontally),
                        modifier =
                            Modifier
                                .then(
                                    when {
                                        // A number alone takes what a number needs, and the one name gets the rest.
                                        !named -> Modifier.width(NUMBER_STEP)

                                        fit == StepBarFit.NUMBERS -> Modifier.weight(1f)

                                        // Room by what each name needs, so a long word is never broken in two.
                                        else -> Modifier.weight(STEP_CHROME + wordWidths[index].value)
                                    },
                                ).clip(StructLensShapes.Control)
                                .background(if (selected) scheme.primaryContainer else Color.Transparent)
                                .selectable(selected = selected, role = Role.Tab, onClick = { onStep(step.id) })
                                .semantics {
                                    stateDescription = state
                                    if (!named) contentDescription = name
                                }.heightIn(min = Dimens.TouchTarget)
                                .padding(horizontal = pad),
                    ) {
                        StepBadge(step, emphasized = selected)
                        if (named) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                // A name of several words takes two lines rather than being cut.
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
        if (next != null) {
            NextStepButton(
                next,
                currentDone,
                onClick = { onStep(next) },
                modifier = Modifier.height(Dimens.TouchTarget),
            )
        }
    }
}

/**
 * The ways [name] can stand on at most two lines with its words whole: on one line when it is a
 * single word, and otherwise broken after each of its words in turn.
 */
internal fun twoLineSplits(name: String): List<List<String>> {
    val words = name.split(' ')
    if (words.size == 1) return listOf(words)
    return (1 until words.size).map { at ->
        listOf(words.take(at).joinToString(" "), words.drop(at).joinToString(" "))
    }
}

/** Room for the rounding of a measured width, so a name that just fits is not wrapped once more. */
private val NAME_SLACK = 2.dp

/** How the steps of the wide bar are shown, by the room there is for their names. */
internal enum class StepBarFit {
    /** Every step with its name and room to spare around it. */
    ROOMY,

    /** Every step with its name, drawn close. */
    TIGHT,

    /** Numbers only, and the name of the step on screen. */
    NUMBERS,
}

/**
 * How to show steps whose names have widest words of [wordWidths] dp in a bar [available] dp wide.
 * A name is never given less room than its widest word needs: where even drawing the steps close
 * together cannot give every name that, the names go and the numbers stay.
 */
internal fun stepBarFit(
    wordWidths: List<Float>,
    available: Float,
): StepBarFit {
    val gaps = (wordWidths.size - 1) * Spacing.Xxs.value
    val words = wordWidths.sum() + gaps
    return when {
        words + wordWidths.size * STEP_CHROME <= available -> StepBarFit.ROOMY
        words + wordWidths.size * TIGHT_STEP_CHROME <= available -> StepBarFit.TIGHT
        else -> StepBarFit.NUMBERS
    }
}

/** What a step takes beside its name, in dp: its number, the gap after it and the room at both ends. */
private val STEP_CHROME = StepBadgeSize.value + 3 * Spacing.Sm.value + 2f

/** The width of a step shown only by its number. */
private val NUMBER_STEP = 36.dp

/** The same with the step drawn close. */
private val TIGHT_STEP_CHROME = StepBadgeSize.value + 3 * Spacing.Xxs.value + 2f

/**
 * The way to the step that follows. It is the main action only once the step on screen is done;
 * until then that step's own action is, and this stays an outline.
 */
@Composable
private fun NextStepButton(
    next: PathStepId,
    prominent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = stringResource(Res.string.path_next, next.label())
    if (prominent) PrimaryButton(text, onClick, modifier) else SecondaryButton(text, onClick, modifier)
}

@Composable
private fun CompactStepBar(
    title: String,
    path: List<PathStep>,
    current: PathStepId,
    onStep: (PathStepId) -> Unit,
    onOverview: () -> Unit,
    onOpenSettings: (() -> Unit)?,
) {
    val step = path.first { it.id == current }
    val previous = current.preceding()
    val next = current.following()
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
    ) {
        // The way back to the summary of all the steps, where a header's back arrow would be.
        BackButton(stringResource(Res.string.path_back_to_overview), onOverview)
        // The name of the assessment and which step this is; tapping it also opens the summary.
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .clip(StructLensShapes.Control)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(Res.string.path_overview),
                        onClick = onOverview,
                    ).heightIn(min = Dimens.TouchTarget)
                    .padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(Res.string.path_step_of, step.number, path.size, step.id.label()),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                // On the narrowest phones the step's name wraps rather than being cut.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (previous != null) {
            SquareIconButton(
                stringResource(Res.string.path_previous, previous.label()),
                { onStep(previous) },
            ) { color ->
                chevron(color, forward = false)
            }
        }
        if (next != null) {
            SquareIconButton(stringResource(Res.string.path_next, next.label()), { onStep(next) }) { color ->
                chevron(color, forward = true)
            }
        }
        if (onOpenSettings != null) SettingsButton(stringResource(Res.string.nav_settings), onOpenSettings)
    }
}

/**
 * The end of every screen of an assessment: one button to the step that follows, so there is never
 * a question of where to go. After the last step it leads back to the summary.
 *
 * @param currentDone false while the step on screen still has something to do: the button is then an outline.
 */
@Composable
fun NextStepFooter(
    current: PathStepId,
    onStep: (PathStepId) -> Unit,
    onOverview: () -> Unit,
    modifier: Modifier = Modifier,
    currentDone: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val next = current.following()
    Column(modifier.fillMaxWidth().background(scheme.surface)) {
        Box(Modifier.fillMaxWidth().height(Dimens.Edge).background(StructLensTheme.palette.edge))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Xl, vertical = Spacing.Sm),
        ) {
            if (next != null) {
                NextStepButton(next, currentDone, { onStep(next) }, Modifier.widthIn(max = 560.dp).fillMaxWidth())
            } else {
                PrimaryButton(
                    text = stringResource(Res.string.path_back_to_overview),
                    onClick = onOverview,
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                )
            }
        }
    }
}

/** Whether a floor plan sketch exists, in a few words. */
@Composable
internal fun StepReason.FloorPlan.sketchText(): String =
    stringResource(
        when {
            startedOnly -> Res.string.path_reason_plan_started
            drawn -> Res.string.path_reason_plan_drawn
            else -> Res.string.path_reason_plan_optional
        },
    )

/** How many sheets of drawings are attached, in a few words. */
@Composable
internal fun StepReason.FloorPlan.sheetsText(): String =
    if (sheets == 0) {
        stringResource(Res.string.path_reason_no_sheets)
    } else {
        pluralStringResource(Res.plurals.path_reason_sheets, sheets, sheets)
    }
