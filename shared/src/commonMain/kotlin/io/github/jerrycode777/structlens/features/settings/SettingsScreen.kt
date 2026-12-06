package io.github.jerrycode777.structlens.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.settings.AgentSettingsRepository
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SegmentedAnswer
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.designsystem.StructLensType.screenTitle
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.cancel
import io.github.jerrycode777.structlens.resources.demo_access_note
import io.github.jerrycode777.structlens.resources.language_label
import io.github.jerrycode777.structlens.resources.language_note
import io.github.jerrycode777.structlens.resources.settings_advanced_title
import io.github.jerrycode777.structlens.resources.settings_ai
import io.github.jerrycode777.structlens.resources.settings_ai_status_demo
import io.github.jerrycode777.structlens.resources.settings_ai_status_off
import io.github.jerrycode777.structlens.resources.settings_ai_status_own_key
import io.github.jerrycode777.structlens.resources.settings_consent_note
import io.github.jerrycode777.structlens.resources.settings_data
import io.github.jerrycode777.structlens.resources.settings_data_note
import io.github.jerrycode777.structlens.resources.settings_delete_all
import io.github.jerrycode777.structlens.resources.settings_delete_body
import io.github.jerrycode777.structlens.resources.settings_delete_busy
import io.github.jerrycode777.structlens.resources.settings_delete_confirm
import io.github.jerrycode777.structlens.resources.settings_delete_title
import io.github.jerrycode777.structlens.resources.settings_demo_model
import io.github.jerrycode777.structlens.resources.settings_demo_title
import io.github.jerrycode777.structlens.resources.settings_deny_note
import io.github.jerrycode777.structlens.resources.settings_deny_title
import io.github.jerrycode777.structlens.resources.settings_game
import io.github.jerrycode777.structlens.resources.settings_key_invalid
import io.github.jerrycode777.structlens.resources.settings_key_label
import io.github.jerrycode777.structlens.resources.settings_key_missing
import io.github.jerrycode777.structlens.resources.settings_key_missing_demo
import io.github.jerrycode777.structlens.resources.settings_key_note
import io.github.jerrycode777.structlens.resources.settings_key_remove
import io.github.jerrycode777.structlens.resources.settings_key_save
import io.github.jerrycode777.structlens.resources.settings_key_saved
import io.github.jerrycode777.structlens.resources.settings_model_label
import io.github.jerrycode777.structlens.resources.settings_model_note
import io.github.jerrycode777.structlens.resources.settings_model_save
import io.github.jerrycode777.structlens.resources.settings_nothing_to_delete
import io.github.jerrycode777.structlens.resources.settings_privacy
import io.github.jerrycode777.structlens.resources.settings_save_failed
import io.github.jerrycode777.structlens.resources.settings_sounds_note
import io.github.jerrycode777.structlens.resources.settings_sounds_title
import io.github.jerrycode777.structlens.resources.settings_title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The row that turns the game's sounds on and off. */
internal const val SETTINGS_SOUNDS_TAG = "settings-sounds"

/** The row that turns the contest demo access on and off. */
internal const val SETTINGS_DEMO_ACCESS_TAG = "settings-demo-access"

/** The row that opens and closes the advanced settings for an own AI provider key. */
internal const val SETTINGS_ADVANCED_TAG = "settings-advanced"

/** The card with the own key and the model, shown only while the advanced settings are open. */
internal const val SETTINGS_OWN_KEY_TAG = "settings-own-key"

/**
 * Settings: language, the game's sounds, the AI provider key with its model and data policy, and the
 * data kept on this device. The key is typed in and stored by [agentSettings]; it is never shown again.
 *
 * @param onAgentSettingsChange called after the key, the model or the data policy was changed.
 * @param deletingBlocked true while an analysis is running; assessments cannot be deleted under it.
 * @param sounds whether the game's sounds are on; [onSoundsChange] turns them on or off.
 */
@Composable
fun SettingsScreen(
    language: AppLanguage,
    agentSettings: AgentSettingsRepository,
    onAgentSettingsChange: () -> Unit,
    savedAssessments: Int,
    deletingBlocked: Boolean,
    wide: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
    sounds: Boolean = true,
    onSoundsChange: (Boolean) -> Unit = {},
) {
    var confirmingDelete by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xl),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(if (wide) Spacing.Section else Spacing.Xl),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                if (!wide) BackButton(contentDescription = stringResource(Res.string.back), onClick = onBack)
                Text(
                    text = stringResource(Res.string.settings_title),
                    style = MaterialTheme.typography.screenTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Section(stringResource(Res.string.language_label)) {
                // Language names are shown in their own language, so they are not translated.
                SegmentedAnswer(
                    options = AppLanguage.entries,
                    selected = language,
                    labelOf = { it.nativeName },
                    onSelect = onLanguageChange,
                )
                Note(stringResource(Res.string.language_note))
            }

            Section(stringResource(Res.string.settings_game)) {
                StructLensCard(Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                        modifier =
                            Modifier
                                .toggleable(value = sounds, role = Role.Switch, onValueChange = onSoundsChange)
                                .testTag(SETTINGS_SOUNDS_TAG)
                                .padding(Spacing.Lg),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.settings_sounds_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Note(stringResource(Res.string.settings_sounds_note))
                        }
                        // The row is the control; the switch only shows its state.
                        Switch(checked = sounds, onCheckedChange = null)
                    }
                }
            }

            AiSettings(agentSettings, onAgentSettingsChange)

            Section(stringResource(Res.string.settings_data)) {
                Note(stringResource(Res.string.settings_data_note))
                if (savedAssessments > 0) {
                    SecondaryButton(
                        text = stringResource(Res.string.settings_delete_all),
                        onClick = { confirmingDelete = true },
                        // An analysis in flight would write into an assessment that is being deleted.
                        enabled = !deletingBlocked,
                        contentColor = MaterialTheme.colorScheme.error,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (deletingBlocked) Note(stringResource(Res.string.settings_delete_busy))
                } else {
                    Note(stringResource(Res.string.settings_nothing_to_delete))
                }
            }

            Disclaimer()
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(Res.string.settings_delete_title)) },
            text = { Text(stringResource(Res.string.settings_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        onDeleteAll()
                    },
                ) {
                    Text(stringResource(Res.string.settings_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}

// A generous bound: real model ids are far shorter, and nothing unbounded reaches storage.
private const val MAX_MODEL_LENGTH = 200

// A key is typed like a password: hidden, and never corrected.
private val KEY_KEYBOARD = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)

/**
 * The demo access with one status line, an own provider key and its model behind "Advanced", and privacy.
 * Only whether a key exists is ever read back, never the key.
 */
@Composable
private fun AiSettings(
    agentSettings: AgentSettingsRepository,
    onChange: () -> Unit,
) {
    val configuration by agentSettings.configuration.collectAsState()
    val scope = rememberCoroutineScope()
    var saveFailed by remember { mutableStateOf(false) }

    /** Applies one change to the stored settings; a storage failure is shown, never thrown. */
    fun change(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                saveFailed = false
                onChange()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                saveFailed = true
            }
        }
    }
    var keyDraft by remember { mutableStateOf("") }
    var keyRejected by remember { mutableStateOf(false) }
    var modelDraft by remember(configuration.model) { mutableStateOf(configuration.model) }
    val accent = StructLensTheme.palette.investigate
    // Closed until asked for, but open while a key is saved, so that it can be seen and removed.
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(configuration.hasKey) { if (configuration.hasKey) advancedOpen = true }

    Section(stringResource(Res.string.settings_ai)) {
        // The contest demo access: no key, the requests pass through the author's server, which keeps nothing.
        StructLensCard(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                modifier =
                    Modifier
                        .toggleable(
                            value = configuration.demoAccess,
                            role = Role.Switch,
                            onValueChange = { on -> change { agentSettings.saveDemoAccess(on) } },
                        ).testTag(SETTINGS_DEMO_ACCESS_TAG)
                        .padding(Spacing.Lg),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.settings_demo_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Note(stringResource(Res.string.demo_access_note))
                    // One line says what AI Vision uses now: an own key always wins over the demo access.
                    val status =
                        when {
                            configuration.hasKey -> Res.string.settings_ai_status_own_key
                            configuration.usesDemoAccess -> Res.string.settings_ai_status_demo
                            else -> Res.string.settings_ai_status_off
                        }
                    Text(
                        text = stringResource(status),
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            if (configuration.hasKey || configuration.usesDemoAccess) {
                                accent.content
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                // The row is the control; the switch only shows its state.
                Switch(checked = configuration.demoAccess, onCheckedChange = null)
            }
        }
        // An own key is for after the judging, when the demo access closes; it stays out of the way until asked for.
        StructLensCard(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { advancedOpen = !advancedOpen }
                        .testTag(SETTINGS_ADVANCED_TAG)
                        .padding(Spacing.Lg),
            ) {
                Text(
                    text = stringResource(Res.string.settings_advanced_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                // Only a sign of the state, which the row itself carries.
                Text(
                    text = if (advancedOpen) "▴" else "▾",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
        if (advancedOpen) {
            StructLensCard(Modifier.fillMaxWidth().testTag(SETTINGS_OWN_KEY_TAG)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                    modifier = Modifier.padding(Spacing.Lg),
                ) {
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = {
                            keyDraft = it.take(MAX_KEY_LENGTH)
                            keyRejected = false
                        },
                        label = { Text(stringResource(Res.string.settings_key_label)) },
                        singleLine = true,
                        isError = keyRejected,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KEY_KEYBOARD,
                        shape = StructLensShapes.Control,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (keyRejected) Note(stringResource(Res.string.settings_key_invalid))
                    Note(stringResource(Res.string.settings_key_note))
                    // One above the other: side by side the Spanish labels do not fit at large font sizes.
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                        PrimaryButton(
                            text = stringResource(Res.string.settings_key_save),
                            enabled = keyDraft.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    when (agentSettings.saveTypedKey(keyDraft)) {
                                        KeySaving.SAVED -> {
                                            // The draft is cleared as soon as it is stored, so the key does not stay on screen.
                                            keyDraft = ""
                                            saveFailed = false
                                            onChange()
                                        }

                                        KeySaving.REJECTED -> {
                                            keyRejected = true
                                        }

                                        KeySaving.FAILED -> {
                                            saveFailed = true
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (configuration.hasKey) {
                            SecondaryButton(
                                text = stringResource(Res.string.settings_key_remove),
                                onClick = { change { agentSettings.clearKey() } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    val keyStatus =
                        when {
                            configuration.hasKey -> Res.string.settings_key_saved
                            configuration.usesDemoAccess -> Res.string.settings_key_missing_demo
                            else -> Res.string.settings_key_missing
                        }
                    Text(
                        text = stringResource(keyStatus),
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            if (configuration.hasKey) {
                                accent.content
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )

                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it.take(MAX_MODEL_LENGTH) },
                        label = { Text(stringResource(Res.string.settings_model_label)) },
                        singleLine = true,
                        shape = StructLensShapes.Control,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Note(stringResource(Res.string.settings_model_note))
                    if (configuration.usesDemoAccess) Note(stringResource(Res.string.settings_demo_model))
                    if (modelDraft.trim() != configuration.model) {
                        SecondaryButton(
                            text = stringResource(Res.string.settings_model_save),
                            onClick = { change { agentSettings.saveModel(modelDraft) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    Section(stringResource(Res.string.settings_privacy)) {
        StructLensCard(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                modifier =
                    Modifier
                        .toggleable(
                            value = configuration.denyDataCollection,
                            role = Role.Switch,
                            onValueChange = { deny -> change { agentSettings.saveDenyDataCollection(deny) } },
                        ).padding(Spacing.Lg),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.settings_deny_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Note(stringResource(Res.string.settings_deny_note))
                }
                // The row is the control; the switch only shows its state.
                Switch(checked = configuration.denyDataCollection, onCheckedChange = null)
            }
        }
        Note(stringResource(Res.string.settings_consent_note))
        if (saveFailed) Note(stringResource(Res.string.settings_save_failed))
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MonoLabel(title)
        content()
    }
}

@Composable
private fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
