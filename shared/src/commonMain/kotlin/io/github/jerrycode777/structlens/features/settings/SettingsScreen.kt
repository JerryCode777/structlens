package io.github.jerrycode777.structlens.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.settings.AgentSettingsRepository
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.Dimens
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
import io.github.jerrycode777.structlens.resources.language_engine_note
import io.github.jerrycode777.structlens.resources.language_label
import io.github.jerrycode777.structlens.resources.language_note
import io.github.jerrycode777.structlens.resources.settings_ai
import io.github.jerrycode777.structlens.resources.settings_consent_note
import io.github.jerrycode777.structlens.resources.settings_data
import io.github.jerrycode777.structlens.resources.settings_data_note
import io.github.jerrycode777.structlens.resources.settings_delete_all
import io.github.jerrycode777.structlens.resources.settings_delete_body
import io.github.jerrycode777.structlens.resources.settings_delete_confirm
import io.github.jerrycode777.structlens.resources.settings_delete_title
import io.github.jerrycode777.structlens.resources.settings_deny_note
import io.github.jerrycode777.structlens.resources.settings_deny_title
import io.github.jerrycode777.structlens.resources.settings_key_invalid
import io.github.jerrycode777.structlens.resources.settings_key_label
import io.github.jerrycode777.structlens.resources.settings_key_missing
import io.github.jerrycode777.structlens.resources.settings_key_note
import io.github.jerrycode777.structlens.resources.settings_key_remove
import io.github.jerrycode777.structlens.resources.settings_key_save
import io.github.jerrycode777.structlens.resources.settings_key_saved
import io.github.jerrycode777.structlens.resources.settings_model_label
import io.github.jerrycode777.structlens.resources.settings_model_note
import io.github.jerrycode777.structlens.resources.settings_model_save
import io.github.jerrycode777.structlens.resources.settings_nothing_to_delete
import io.github.jerrycode777.structlens.resources.settings_privacy
import io.github.jerrycode777.structlens.resources.settings_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Settings: language, the AI provider key with its model and data policy, and the data kept on this
 * device. The key is typed in and stored by [agentSettings]; it is never shown again.
 */
@Composable
fun SettingsScreen(
    language: AppLanguage,
    agentSettings: AgentSettingsRepository,
    savedAssessments: Int,
    wide: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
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
                Note(stringResource(Res.string.language_engine_note))
            }

            AiSettings(agentSettings)

            Section(stringResource(Res.string.settings_data)) {
                Note(stringResource(Res.string.settings_data_note))
                if (savedAssessments > 0) {
                    SecondaryButton(
                        text = stringResource(Res.string.settings_delete_all),
                        onClick = { confirmingDelete = true },
                        contentColor = MaterialTheme.colorScheme.error,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth(),
                    )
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

/** Provider key, model and privacy. Only whether a key exists is ever read back, never the key. */
@Composable
private fun AiSettings(agentSettings: AgentSettingsRepository) {
    val configuration by agentSettings.configuration.collectAsState()
    val scope = rememberCoroutineScope()
    var keyDraft by remember { mutableStateOf("") }
    var keyRejected by remember { mutableStateOf(false) }
    var modelDraft by remember(configuration.model) { mutableStateOf(configuration.model) }
    val accent = StructLensTheme.palette.investigate

    Section(stringResource(Res.string.settings_ai)) {
        StructLensCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.padding(Spacing.Lg)) {
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = {
                        keyDraft = it
                        keyRejected = false
                    },
                    label = { Text(stringResource(Res.string.settings_key_label)) },
                    singleLine = true,
                    isError = keyRejected,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    shape = StructLensShapes.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (keyRejected) Note(stringResource(Res.string.settings_key_invalid))
                Note(stringResource(Res.string.settings_key_note))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    PrimaryButton(
                        text = stringResource(Res.string.settings_key_save),
                        enabled = keyDraft.isNotBlank(),
                        onClick = {
                            scope.launch {
                                // The draft is cleared as soon as it is stored, so the key does not stay on screen.
                                if (agentSettings.saveKey(keyDraft)) keyDraft = "" else keyRejected = true
                            }
                        },
                        modifier = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight),
                    )
                    if (configuration.hasKey) {
                        SecondaryButton(
                            text = stringResource(Res.string.settings_key_remove),
                            onClick = { scope.launch { agentSettings.clearKey() } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val keyStatus =
                    if (configuration.hasKey) Res.string.settings_key_saved else Res.string.settings_key_missing
                Text(
                    text = stringResource(keyStatus),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (configuration.hasKey) accent.content else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = modelDraft,
                    onValueChange = { modelDraft = it },
                    label = { Text(stringResource(Res.string.settings_model_label)) },
                    singleLine = true,
                    shape = StructLensShapes.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Note(stringResource(Res.string.settings_model_note))
                if (modelDraft.trim() != configuration.model) {
                    SecondaryButton(
                        text = stringResource(Res.string.settings_model_save),
                        onClick = { scope.launch { agentSettings.saveModel(modelDraft) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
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
                            onValueChange = { deny -> scope.launch { agentSettings.saveDenyDataCollection(deny) } },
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
