package io.github.jerrycode777.structlens.features.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.language_group
import org.jetbrains.compose.resources.stringResource

private val ToggleKeyShape = RoundedCornerShape(9.dp)

/**
 * Compact EN / ES switch. Language codes are not translated.
 *
 * @param onInk true on the dark ink surfaces, whatever the theme; false on a page, where
 *   it takes the colours of the theme so that both codes can be read in the light theme too.
 */
@Composable
fun LanguageToggle(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    onInk: Boolean = true,
) {
    val groupLabel = stringResource(Res.string.language_group)
    val scheme = MaterialTheme.colorScheme
    val border = if (onInk) StructLensColors.InkBorder else StructLensTheme.palette.controlBorder
    val chosen = if (onInk) StructLensColors.OnInk else scheme.primary
    val onChosen = if (onInk) StructLensColors.Ink else scheme.onPrimary
    val other = if (onInk) StructLensColors.OnInkMuted else scheme.onSurfaceVariant
    Row(
        modifier =
            modifier
                .border(Dimens.Hairline, border, StructLensShapes.Control)
                .padding(3.dp)
                .selectableGroup()
                .semantics { contentDescription = groupLabel },
    ) {
        AppLanguage.entries.forEach { option ->
            val selected = option == language
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(width = Dimens.TouchTarget, height = Dimens.TouchTarget)
                        .clip(ToggleKeyShape)
                        .background(if (selected) chosen else Color.Transparent)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onLanguageChange(option) },
                        ),
            ) {
                Text(
                    text = option.tag.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) onChosen else other,
                )
            }
        }
    }
}
