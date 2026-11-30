package io.github.jerrycode777.structlens.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SegmentedAnswer
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.findings.Disclaimer
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.cancel
import io.github.jerrycode777.structlens.resources.language_engine_note
import io.github.jerrycode777.structlens.resources.language_label
import io.github.jerrycode777.structlens.resources.language_note
import io.github.jerrycode777.structlens.resources.settings_ai
import io.github.jerrycode777.structlens.resources.settings_ai_unavailable
import io.github.jerrycode777.structlens.resources.settings_data
import io.github.jerrycode777.structlens.resources.settings_data_note
import io.github.jerrycode777.structlens.resources.settings_delete_all
import io.github.jerrycode777.structlens.resources.settings_delete_body
import io.github.jerrycode777.structlens.resources.settings_delete_confirm
import io.github.jerrycode777.structlens.resources.settings_delete_title
import io.github.jerrycode777.structlens.resources.settings_nothing_to_delete
import io.github.jerrycode777.structlens.resources.settings_title
import org.jetbrains.compose.resources.stringResource

/** Settings: language, the state of AI analysis and the data kept on this device. */
@Composable
fun SettingsScreen(
    language: AppLanguage,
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
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxl),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(if (wide) Spacing.Section else Spacing.Xl),
        ) {
            ScreenHeader(
                overline = stringResource(Res.string.app_name).uppercase(),
                title = stringResource(Res.string.settings_title),
                backDescription = stringResource(Res.string.back),
                onBack = onBack.takeUnless { wide },
            )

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

            Section(stringResource(Res.string.settings_ai)) {
                StructLensCard(Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(Res.string.settings_ai_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.Lg),
                    )
                }
            }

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
