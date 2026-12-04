package io.github.jerrycode777.structlens.features.plan.freehand

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.sizeText
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.DoubleLineMeaning
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.MemberSizeAnswer
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SectionCm
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.NumberStepper
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.ask_answer_field
import io.github.jerrycode777.structlens.resources.ask_back
import io.github.jerrycode777.structlens.resources.ask_confirm
import io.github.jerrycode777.structlens.resources.ask_double_line_beam
import io.github.jerrycode777.structlens.resources.ask_double_line_wall
import io.github.jerrycode777.structlens.resources.ask_double_line_wall_with_beam
import io.github.jerrycode777.structlens.resources.ask_example
import io.github.jerrycode777.structlens.resources.ask_fewer
import io.github.jerrycode777.structlens.resources.ask_from_ai
import io.github.jerrycode777.structlens.resources.ask_from_app
import io.github.jerrycode777.structlens.resources.ask_from_example
import io.github.jerrycode777.structlens.resources.ask_metres_field
import io.github.jerrycode777.structlens.resources.ask_metres_hint
import io.github.jerrycode777.structlens.resources.ask_more
import io.github.jerrycode777.structlens.resources.ask_next
import io.github.jerrycode777.structlens.resources.ask_no
import io.github.jerrycode777.structlens.resources.ask_progress
import io.github.jerrycode777.structlens.resources.ask_recorded
import io.github.jerrycode777.structlens.resources.ask_recorded_unknown
import io.github.jerrycode777.structlens.resources.ask_roof_flat
import io.github.jerrycode777.structlens.resources.ask_roof_sloped
import io.github.jerrycode777.structlens.resources.ask_size_back
import io.github.jerrycode777.structlens.resources.ask_size_beam
import io.github.jerrycode777.structlens.resources.ask_size_column
import io.github.jerrycode777.structlens.resources.ask_size_height
import io.github.jerrycode777.structlens.resources.ask_size_not_a_size
import io.github.jerrycode777.structlens.resources.ask_size_other_side
import io.github.jerrycode777.structlens.resources.ask_size_progress
import io.github.jerrycode777.structlens.resources.ask_size_side
import io.github.jerrycode777.structlens.resources.ask_size_thickness
import io.github.jerrycode777.structlens.resources.ask_size_wall
import io.github.jerrycode777.structlens.resources.ask_size_width
import io.github.jerrycode777.structlens.resources.ask_size_yours
import io.github.jerrycode777.structlens.resources.ask_structure_bearing_walls
import io.github.jerrycode777.structlens.resources.ask_structure_both
import io.github.jerrycode777.structlens.resources.ask_structure_columns_and_beams
import io.github.jerrycode777.structlens.resources.ask_unknown
import io.github.jerrycode777.structlens.resources.ask_wall_marked
import io.github.jerrycode777.structlens.resources.ask_yes
import io.github.jerrycode777.structlens.resources.ask_yours_counts
import org.jetbrains.compose.resources.stringResource

internal const val PLAN_QUESTION_TAG = "plan-question"

/**
 * One question about the drawing, over the drawing itself, with the stretch it is about marked.
 * The owner answers with a control made for the kind of question, or says they do not know, which
 * is an answer like any other and stays unknown.
 *
 * With [recorded] the step only shows a question that was already answered and what was answered,
 * as in the replay of an example: nothing can be changed, and [onAnswer] moves on with that answer.
 *
 * @param number the place of this question among [total], from 1.
 * @param onAnswer the owner's reply as they gave it; null is "I don't know".
 * @param isExample true when the questions and answers are synthetic, and said to be so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanQuestionStep(
    drawing: PlanDrawing,
    question: PlanQuestion,
    number: Int,
    total: Int,
    onAnswer: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    recorded: PlanAnswer? = null,
    isReplay: Boolean = false,
    isExample: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val inkColor = StructLensTheme.palette.drawingLine
    val ink = remember(drawing) { drawing.toInkDrawing() }
    val box = remember(drawing) { drawing.normalisedBox() }
    val unit = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(LocalDensity.current) { QUESTION_MARGIN.toPx() }
    val view =
        remember(ink, size, unit) {
            val bounds = ink.bounds()
            if (bounds == null || size == IntSize.Zero) {
                CanvasView(scale = unit)
            } else {
                // The question covers the lower part: the drawing is fitted into what is left above it.
                CanvasView.fitting(bounds, size.width.toFloat(), size.height * QUESTION_SHARE, margin, unit)
            }
        }
    val wall = question.wall
    val marked = stringResource(Res.string.ask_wall_marked)
    Box(modifier.background(scheme.surface)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .semantics { if (wall != null) contentDescription = marked },
        ) {
            drawDotGrid(view, scheme.outlineVariant, 1.dp.toPx(), 14.dp.toPx())
            val width = (QUESTION_INK_WIDTH * view.scale).coerceAtLeast(1.dp.toPx())
            ink.strokes.forEach { drawInkStroke(it, view, inkColor, width, alpha = QUESTION_INK_ALPHA) }
            if (wall != null && box != null) {
                val from = view.toScreen(box.toCanvas(wall.a).toInkPoint())
                val to = view.toScreen(box.toCanvas(wall.b).toInkPoint())
                val a = Offset(from.x, from.y)
                val b = Offset(to.x, to.y)
                // The stretch the question is about: a wide glow and a firm line, so it reads at a glance.
                drawLine(scheme.primary, a, b, MARK_GLOW.toPx(), StrokeCap.Round, alpha = MARK_GLOW_ALPHA)
                drawLine(scheme.primary, a, b, MARK_LINE.toPx(), StrokeCap.Round)
                drawCircle(scheme.primary, MARK_END.toPx(), a)
                drawCircle(scheme.primary, MARK_END.toPx(), b)
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Spacing.Sm)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clip(StructLensShapes.Card)
                    .background(scheme.surface)
                    .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                    .padding(Spacing.Lg)
                    .testTag(PLAN_QUESTION_TAG),
        ) {
            if (isExample) {
                Text(
                    text = stringResource(Res.string.ask_example),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.tertiary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text(
                    text = stringResource(Res.string.ask_progress, number, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { number / total.coerceAtLeast(1).toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = stringResource(if (isExample) Res.string.ask_from_example else Res.string.ask_from_ai),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Text(question.text, style = MaterialTheme.typography.titleLarge)
            if (isReplay) {
                val answer = recorded?.value
                Text(
                    text =
                        if (answer == null) {
                            stringResource(Res.string.ask_recorded_unknown)
                        } else {
                            stringResource(Res.string.ask_recorded, shownAnswer(question, answer))
                        },
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    PrimaryButton(stringResource(Res.string.ask_next), { onAnswer(answer) })
                    SecondaryButton(stringResource(Res.string.ask_back), onBack)
                }
            } else {
                AnswerControls(question, onAnswer)
                Text(
                    text = stringResource(Res.string.ask_yours_counts),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    // Not knowing is an answer: it is kept as unknown, and nothing fills it in.
                    SecondaryButton(stringResource(Res.string.ask_unknown), { onAnswer(null) })
                    SecondaryButton(stringResource(Res.string.ask_back), onBack)
                }
            }
        }
    }
}

/** A recorded answer as the owner would read it: yes and no in the screen's language, the rest as given. */
@Composable
private fun shownAnswer(
    question: PlanQuestion,
    value: String,
): String =
    when {
        question.kind == PlanQuestionKind.YES_NO && value == PlanAnswer.YES -> stringResource(Res.string.ask_yes)
        question.kind == PlanQuestionKind.YES_NO && value == PlanAnswer.NO -> stringResource(Res.string.ask_no)
        question.kind == PlanQuestionKind.LENGTH_METRES -> "$value m"
        question.kind == PlanQuestionKind.CHOICE -> choiceLabel(question.answers, value)
        else -> value
    }

/**
 * A stored choice in the owner's words. The choices of a question that settles a fact are stored as
 * language-free names; any other question's choices are the model's own words and are shown as they are.
 */
@Composable
internal fun choiceLabel(
    subject: PlanQuestionSubject?,
    stored: String,
): String =
    when (subject) {
        PlanQuestionSubject.ROOF_SHAPE -> {
            roofLabel(stored)
        }

        PlanQuestionSubject.STRUCTURAL_SYSTEM -> {
            when (stored) {
                StructuralSystem.COLUMNS_AND_BEAMS.name -> stringResource(Res.string.ask_structure_columns_and_beams)
                StructuralSystem.BEARING_WALLS.name -> stringResource(Res.string.ask_structure_bearing_walls)
                StructuralSystem.BOTH.name -> stringResource(Res.string.ask_structure_both)
                else -> stored
            }
        }

        PlanQuestionSubject.DOUBLE_LINES -> {
            when (stored) {
                DoubleLineMeaning.WALL.name -> stringResource(Res.string.ask_double_line_wall)
                DoubleLineMeaning.BEAM.name -> stringResource(Res.string.ask_double_line_beam)
                DoubleLineMeaning.WALL_WITH_BEAM.name -> stringResource(Res.string.ask_double_line_wall_with_beam)
                else -> stored
            }
        }

        PlanQuestionSubject.STOREYS, PlanQuestionSubject.STOREYS_ALIKE, null -> {
            stored
        }
    }

/** A roof shape as it is stored, said in the screen's language; anything else is shown as it is. */
@Composable
internal fun roofLabel(stored: String): String =
    when (stored) {
        RoofShape.FLAT.name -> stringResource(Res.string.ask_roof_flat)
        RoofShape.SLOPED.name -> stringResource(Res.string.ask_roof_sloped)
        else -> stored
    }

/** The control that fits the kind of question. Every one of them hands back the reply as text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswerControls(
    question: PlanQuestion,
    onAnswer: (String?) -> Unit,
) {
    when (question.kind) {
        PlanQuestionKind.COUNT -> {
            // A building has at least one storey and not more than the details take; anything else counts from none.
            val range =
                if (question.answers ==
                    PlanQuestionSubject.STOREYS
                ) {
                    BuildingProfile.STOREYS_RANGE
                } else {
                    0..PlanQuestion.MAX_COUNT
                }
            var count by rememberSaveable(question.id) { mutableStateOf(range.first) }
            NumberStepper(
                value = count,
                unknownLabel = "",
                decreaseDescription = stringResource(Res.string.ask_fewer),
                increaseDescription = stringResource(Res.string.ask_more),
                onDecrease = { count = (count - 1).coerceAtLeast(range.first) },
                onIncrease = { count = (count + 1).coerceAtMost(range.last) },
            )
            PrimaryButton(stringResource(Res.string.ask_confirm), { onAnswer(count.toString()) })
        }

        PlanQuestionKind.LENGTH_METRES -> {
            var text by rememberSaveable(question.id) { mutableStateOf("") }
            val valid = PlanDimension.parseMetres(text) != null
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_TYPED) },
                label = { Text(stringResource(Res.string.ask_metres_field)) },
                supportingText = { Text(stringResource(Res.string.ask_metres_hint)) },
                suffix = { Text("m") },
                isError = text.isNotBlank() && !valid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(stringResource(Res.string.ask_confirm), { onAnswer(text) }, enabled = valid)
        }

        PlanQuestionKind.YES_NO -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                PrimaryButton(stringResource(Res.string.ask_yes), { onAnswer(PlanAnswer.YES) })
                PrimaryButton(stringResource(Res.string.ask_no), { onAnswer(PlanAnswer.NO) })
            }
        }

        PlanQuestionKind.CHOICE -> {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                // The answer goes back as it is stored; the choices of a subject are shown in the owner's language.
                question.choices.forEach { choice ->
                    PrimaryButton(choiceLabel(question.answers, choice), { onAnswer(choice) })
                }
            }
        }

        PlanQuestionKind.FREE_TEXT -> {
            var text by rememberSaveable(question.id) { mutableStateOf("") }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(PlanQuestion.MAX_FREE_TEXT_LENGTH) },
                label = { Text(stringResource(Res.string.ask_answer_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(stringResource(Res.string.ask_confirm), { onAnswer(text) }, enabled = text.isNotBlank())
        }
    }
}

/**
 * One of the app's own questions on the way to a plan: the typical size of the columns, the beams or
 * the walls of the home, in whole centimetres. It comes after the model's questions and is said to be
 * the app's, not the AI's: the words are fixed and the same for every home.
 *
 * The size is taken only in the form the owner's details keep it in ([MemberSizes.canonical]); what
 * is typed and is not such a size is said to be so and nothing is kept. "I don't know" is always
 * there and stays unknown.
 *
 * With [isReplay] the step only shows a size that was already asked and what was replied
 * ([recorded]), as in the replay of how a plan was read: nothing can be changed, and [onAnswer]
 * moves on.
 *
 * @param number the place of this size among [total], from 1.
 * @param isExample true when the replies are synthetic, and said to be so.
 * @param onAnswer the size as the details store it, or null for "I don't know".
 * @param onBack goes one step back; what that is depends on the caller.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanSizeStep(
    drawing: PlanDrawing,
    member: MemberKind,
    number: Int,
    total: Int,
    onAnswer: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    recorded: MemberSizeAnswer? = null,
    isReplay: Boolean = false,
    isExample: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val inkColor = StructLensTheme.palette.drawingLine
    val ink = remember(drawing) { drawing.toInkDrawing() }
    val unit = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(LocalDensity.current) { QUESTION_MARGIN.toPx() }
    val view =
        remember(ink, size, unit) {
            val bounds = ink.bounds()
            if (bounds == null || size == IntSize.Zero) {
                CanvasView(scale = unit)
            } else {
                CanvasView.fitting(bounds, size.width.toFloat(), size.height * SIZE_SHARE, margin, unit)
            }
        }
    Box(modifier.background(scheme.surface)) {
        Canvas(Modifier.fillMaxSize().onSizeChanged { size = it }) {
            drawDotGrid(view, scheme.outlineVariant, 1.dp.toPx(), 14.dp.toPx())
            val width = (QUESTION_INK_WIDTH * view.scale).coerceAtLeast(1.dp.toPx())
            ink.strokes.forEach { drawInkStroke(it, view, inkColor, width, alpha = QUESTION_INK_ALPHA) }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Spacing.Sm)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clip(StructLensShapes.Card)
                    .background(scheme.surface)
                    .border(Dimens.Hairline, scheme.outlineVariant, StructLensShapes.Card)
                    .padding(Spacing.Lg)
                    .testTag(PLAN_SIZE_TAG),
        ) {
            if (isExample) {
                Text(
                    text = stringResource(Res.string.ask_example),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.tertiary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text(
                    text = stringResource(Res.string.ask_size_progress, number, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { number / total.coerceAtLeast(1).toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = stringResource(Res.string.ask_from_app),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Text(
                text =
                    stringResource(
                        when (member) {
                            MemberKind.COLUMN -> Res.string.ask_size_column
                            MemberKind.BEAM -> Res.string.ask_size_beam
                            MemberKind.WALL -> Res.string.ask_size_wall
                        },
                    ),
                style = MaterialTheme.typography.titleLarge,
            )
            if (isReplay) {
                val value = recorded?.value
                Text(
                    text =
                        if (value == null) {
                            stringResource(Res.string.ask_recorded_unknown)
                        } else {
                            stringResource(Res.string.ask_recorded, sizeText(member, value))
                        },
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    PrimaryButton(stringResource(Res.string.ask_next), { onAnswer(value) })
                    SecondaryButton(stringResource(Res.string.ask_size_back), onBack)
                }
            } else {
                // One number for the thickness of a wall, two for the section of a column or a beam.
                val isWall = member == MemberKind.WALL
                var first by rememberSaveable(member) { mutableStateOf("") }
                var second by rememberSaveable(member) { mutableStateOf("") }
                val typed = if (isWall) first else "${first.trim()}x${second.trim()}"
                val stored = MemberSizes.canonical(member, typed)
                val started = if (isWall) first.isNotBlank() else first.isNotBlank() && second.isNotBlank()
                val range = if (isWall) MemberSizes.WALL_THICKNESS_RANGE_CM else SectionCm.SIDE_RANGE_CM
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    val labels =
                        when (member) {
                            MemberKind.COLUMN -> listOf(Res.string.ask_size_side, Res.string.ask_size_other_side)
                            MemberKind.BEAM -> listOf(Res.string.ask_size_width, Res.string.ask_size_height)
                            MemberKind.WALL -> listOf(Res.string.ask_size_thickness)
                        }
                    labels.forEachIndexed { index, label ->
                        OutlinedTextField(
                            value = if (index == 0) first else second,
                            onValueChange = { text ->
                                val digits = text.filter(Char::isDigit).take(MAX_SIZE_DIGITS)
                                if (index == 0) first = digits else second = digits
                            },
                            label = { Text(stringResource(label)) },
                            suffix = { Text("cm") },
                            isError = started && stored == null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag(PLAN_SIZE_FIELD_TAG + index),
                        )
                    }
                }
                if (started && stored == null) {
                    Text(
                        text = stringResource(Res.string.ask_size_not_a_size, range.first, range.last),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                    )
                }
                Text(
                    text = stringResource(Res.string.ask_size_yours),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    PrimaryButton(
                        text = stringResource(Res.string.ask_confirm),
                        onClick = { onAnswer(stored) },
                        enabled = stored != null,
                    )
                    // Not knowing is an answer: it is kept as unknown, and nothing fills it in.
                    SecondaryButton(stringResource(Res.string.ask_unknown), { onAnswer(null) })
                    SecondaryButton(stringResource(Res.string.ask_size_back), onBack)
                }
            }
        }
    }
}

internal const val PLAN_SIZE_TAG = "plan-size"
internal const val PLAN_SIZE_FIELD_TAG = "plan-size-field-"
private const val MAX_SIZE_DIGITS = 3
private const val SIZE_SHARE = 0.4f
private val QUESTION_MARGIN = 56.dp
private val MARK_GLOW = 18.dp
private val MARK_LINE = 5.dp
private val MARK_END = 7.dp
private const val MARK_GLOW_ALPHA = 0.3f
private const val QUESTION_SHARE = 0.55f
private const val QUESTION_INK_WIDTH = 2.4f
private const val QUESTION_INK_ALPHA = 0.85f
private const val MAX_TYPED = 12
