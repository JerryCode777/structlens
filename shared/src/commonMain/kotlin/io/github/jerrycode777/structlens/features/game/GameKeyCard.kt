package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.KeySaving
import io.github.jerrycode777.structlens.features.settings.MAX_KEY_LENGTH
import io.github.jerrycode777.structlens.features.shell.SystemBackHandler
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.cancel
import io.github.jerrycode777.structlens.resources.demo_access_note
import io.github.jerrycode777.structlens.resources.game_key_demo
import io.github.jerrycode777.structlens.resources.game_key_enter
import io.github.jerrycode777.structlens.resources.game_key_example
import io.github.jerrycode777.structlens.resources.game_key_line
import io.github.jerrycode777.structlens.resources.game_key_own
import io.github.jerrycode777.structlens.resources.game_key_title
import io.github.jerrycode777.structlens.resources.settings_key_invalid
import io.github.jerrycode777.structlens.resources.settings_key_label
import io.github.jerrycode777.structlens.resources.settings_save_failed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The card at the door of the player's real home, over the town, while no way to the AI is set up:
 * AI Vision reads the plan and the photos inside, so the card asks how first. The first answer is the
 * contest demo access, handed to [useDemoAccess], which needs no key: the requests pass through the
 * author's server, and the card says so. The other is the player's own key, typed masked and handed
 * to [save], the way Settings saves it. Either way, once it is stored the home opens with [onEntered].
 * [onCancel] leaves the player in the town, and [onSeeExample] opens the labelled, synthetic example.
 */
@Composable
internal fun GameKeyCard(
    save: suspend (String) -> KeySaving,
    onEntered: () -> Unit,
    onCancel: () -> Unit,
    onSeeExample: () -> Unit,
    useDemoAccess: suspend () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var outcome by remember { mutableStateOf<KeySaving?>(null) }
    var saving by remember { mutableStateOf(false) }
    // Back closes the card, as Cancel does, instead of leaving the town under it.
    SystemBackHandler(enabled = true, onBack = onCancel)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.ink.copy(alpha = SCRIM))
                // A tap beside the card does nothing: the card is answered with its buttons.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .testTag(GAME_KEY_CARD_TAG),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            modifier =
                Modifier
                    .padding(Spacing.Lg)
                    .widthIn(max = CARD_WIDTH)
                    .signboard()
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.Lg),
        ) {
            Text(
                text = stringResource(Res.string.game_key_title),
                style = GameType.title(),
                color = colors.signText,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.game_key_line),
                style = GameType.body(),
                color = colors.signTextSoft,
                textAlign = TextAlign.Center,
            )
            // The way in without a key, first and in the colour of the one thing to do next.
            GameButton(
                text = stringResource(Res.string.game_key_demo),
                enabled = !saving,
                onClick = {
                    saving = true
                    scope.launch {
                        val chosen = useDemoAccess()
                        saving = false
                        outcome = if (chosen) null else KeySaving.FAILED
                        if (chosen) onEntered()
                    }
                },
                kind = GameButtonKind.ACTION,
                modifier = Modifier.fillMaxWidth().testTag(GAME_KEY_DEMO_TAG),
            )
            Text(
                text = stringResource(Res.string.demo_access_note),
                style = GameType.label(),
                color = colors.signTextSoft,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.game_key_own),
                style = GameType.body(),
                color = colors.signText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.Sm),
            )
            // A field of the app, light on the cream sign by day and at dusk.
            StructLensTheme(darkTheme = false) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = {
                        typed = it.take(MAX_KEY_LENGTH)
                        outcome = null
                    },
                    label = { Text(stringResource(Res.string.settings_key_label)) },
                    singleLine = true,
                    isError = outcome == KeySaving.REJECTED,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().testTag(GAME_KEY_FIELD_TAG),
                )
            }
            when (outcome) {
                KeySaving.REJECTED -> Problem(stringResource(Res.string.settings_key_invalid))
                KeySaving.FAILED -> Problem(stringResource(Res.string.settings_save_failed))
                KeySaving.SAVED, null -> Unit
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                GameButton(text = stringResource(Res.string.cancel), onClick = onCancel)
                GameButton(
                    text = stringResource(Res.string.game_key_enter),
                    enabled = typed.isNotBlank() && !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            val result = save(typed)
                            saving = false
                            outcome = result
                            if (result == KeySaving.SAVED) {
                                // The key does not stay on screen once it is stored.
                                typed = ""
                                onEntered()
                            }
                        }
                    },
                    modifier = Modifier.testTag(GAME_KEY_ENTER_TAG),
                )
            }
            Text(
                text = stringResource(Res.string.game_key_example),
                style = GameType.label().copy(textDecoration = TextDecoration.Underline),
                color = colors.signTextSoft,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .clickable(role = Role.Button, onClick = onSeeExample)
                        .padding(Spacing.Xs)
                        .testTag(GAME_KEY_EXAMPLE_TAG),
            )
        }
    }
}

/** What went wrong with the key, in the colour the game gives to what was refused. */
@Composable
private fun Problem(text: String) {
    Text(text = text, style = GameType.label(), color = gameColors().refused, textAlign = TextAlign.Center)
}

internal const val GAME_KEY_CARD_TAG = "game-key-card"
internal const val GAME_KEY_FIELD_TAG = "game-key-field"
internal const val GAME_KEY_ENTER_TAG = "game-key-enter"
internal const val GAME_KEY_DEMO_TAG = "game-key-demo"
internal const val GAME_KEY_EXAMPLE_TAG = "game-key-example"
private val CARD_WIDTH = 460.dp
private const val SCRIM = 0.45f
