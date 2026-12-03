package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import io.github.jerrycode777.structlens.core.voice.Dictation
import io.github.jerrycode777.structlens.core.voice.SpeechInput
import io.github.jerrycode777.structlens.core.voice.SpeechOutput
import io.github.jerrycode777.structlens.core.voice.SpeechResult
import io.github.jerrycode777.structlens.core.voice.rememberSpeechInput
import io.github.jerrycode777.structlens.core.voice.rememberSpeechOutput
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.SquareIconButton
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.ai_needs_key
import io.github.jerrycode777.structlens.resources.ai_needs_key_line
import io.github.jerrycode777.structlens.resources.inspection_answer_hint
import io.github.jerrycode777.structlens.resources.inspection_open_settings
import io.github.jerrycode777.structlens.resources.inspection_send_short
import io.github.jerrycode777.structlens.resources.voice_dictate
import io.github.jerrycode777.structlens.resources.voice_failed
import io.github.jerrycode777.structlens.resources.voice_note
import io.github.jerrycode777.structlens.resources.voice_nothing_heard
import io.github.jerrycode777.structlens.resources.voice_read_aloud
import io.github.jerrycode777.structlens.resources.voice_stop
import org.jetbrains.compose.resources.stringResource

/**
 * The owner's answer: a text field, a send button and, where the platform can dictate, a microphone.
 * Dictated text is only added to the field. Nothing is sent until the owner presses send, so they
 * can read and correct what the speech service understood.
 *
 * The field is stateless: the caller keeps [value], so the text survives rotation, a language
 * switch and a resized window, and decides when to clear it (only once it was recorded).
 */
@Composable
internal fun AnswerField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onSend: () -> Unit,
    hint: String = stringResource(Res.string.inspection_answer_hint),
    speechInput: SpeechInput = rememberSpeechInput(),
) {
    var lastDictation by remember { mutableStateOf<SpeechResult?>(null) }
    val languageTag = LocalAppLanguage.current.tag
    val currentValue by rememberUpdatedState(value)

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(hint) },
                shape = StructLensShapes.Control,
                maxLines = 4,
                modifier = Modifier.weight(1f),
            )
            if (speechInput.isAvailable) {
                MicrophoneButton(
                    onClick = {
                        speechInput.listen(languageTag) { result ->
                            lastDictation = result
                            if (result is SpeechResult.Recognised) {
                                onValueChange(Dictation.appendTo(currentValue, result.text))
                            }
                        }
                    },
                )
            }
            PrimaryButton(
                text = stringResource(Res.string.inspection_send_short),
                onClick = {
                    onSend()
                    lastDictation = null
                },
                enabled = enabled && value.isNotBlank(),
            )
        }
        if (speechInput.isAvailable) {
            Note(
                stringResource(
                    when (lastDictation) {
                        SpeechResult.NothingHeard -> Res.string.voice_nothing_heard
                        SpeechResult.Failed -> Res.string.voice_failed
                        is SpeechResult.Recognised, null -> Res.string.voice_note
                    },
                ),
            )
        }
    }
}

/** Microphone glyph in a 44 dp square, drawn in code like the other icons. */
@Composable
private fun MicrophoneButton(onClick: () -> Unit) {
    SquareIconButton(contentDescription = stringResource(Res.string.voice_dictate), onClick = onClick) { color ->
        val unit = size.width / 20f
        val stroke = Stroke(width = 1.6f * unit, cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(7.5f * unit, 3f * unit),
            size = Size(5f * unit, 9f * unit),
            cornerRadius = CornerRadius(2.5f * unit),
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(4.5f * unit, 4.5f * unit),
            size = Size(11f * unit, 11f * unit),
            style = stroke,
        )
        drawLine(color, Offset(10f * unit, 15.5f * unit), Offset(10f * unit, 18f * unit), stroke.width, StrokeCap.Round)
    }
}

/**
 * Reading the assistant's words aloud, on request only. One text is read at a time; asking for the
 * text that is being read stops it.
 */
@Stable
class ReadAloud internal constructor(
    private val output: SpeechOutput,
    private val languageTag: String,
) {
    val isAvailable: Boolean get() = output.isAvailable

    /** The text being read right now, as far as the platform reports when it finishes. */
    var speaking by mutableStateOf<String?>(null)
        private set

    fun toggle(text: String) {
        if (speaking == text) {
            output.stop()
            speaking = null
        } else {
            speaking = text
            output.speak(text, languageTag) { if (speaking == text) speaking = null }
        }
    }
}

/** The read-aloud control of the current screen, or null where there is none. */
internal val LocalReadAloud = staticCompositionLocalOf<ReadAloud?> { null }

/** Makes read-aloud available to [content] in the app language. The engine is released with the screen. */
@Composable
internal fun WithReadAloud(
    output: SpeechOutput = rememberSpeechOutput(),
    content: @Composable () -> Unit,
) {
    val languageTag = LocalAppLanguage.current.tag
    val readAloud = remember(output, languageTag) { ReadAloud(output, languageTag) }
    CompositionLocalProvider(LocalReadAloud provides readAloud, content = content)
}

/** "Read aloud" under one of the assistant's messages. Hidden where the platform cannot speak. */
@Composable
internal fun ReadAloudButton(
    text: String,
    modifier: Modifier = Modifier,
) {
    val readAloud = LocalReadAloud.current?.takeIf { it.isAvailable } ?: return
    val speaking = readAloud.speaking == text
    Text(
        text = stringResource(if (speaking) Res.string.voice_stop else Res.string.voice_read_aloud),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier =
            modifier
                .clickable(role = Role.Button) { readAloud.toggle(text) }
                .defaultMinSize(minHeight = Dimens.TouchTarget)
                .wrapContentHeight(Alignment.CenterVertically),
    )
}

/**
 * Said next to an AI action that is switched off because no provider key is saved, with the way
 * to add one where the screen was given it. The action stays visible: a feature that silently
 * disappears cannot be found.
 */
@Composable
internal fun NeedsKeyNote(
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = modifier) {
        Note(stringResource(Res.string.ai_needs_key))
        if (onOpenSettings != null) {
            SecondaryButton(text = stringResource(Res.string.inspection_open_settings), onClick = onOpenSettings)
        }
    }
}

/**
 * The same thing said in passing: one quiet line where the assistant would otherwise be at work,
 * with the way to Settings as a link inside it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NeedsKeyLine(
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.Center,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(Res.string.ai_needs_key_line),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        if (onOpenSettings != null) {
            Text(
                text = stringResource(Res.string.inspection_open_settings),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .clickable(role = Role.Button, onClick = onOpenSettings)
                        .defaultMinSize(minHeight = Dimens.TouchTarget)
                        .wrapContentHeight(Alignment.CenterVertically),
            )
        }
    }
}
