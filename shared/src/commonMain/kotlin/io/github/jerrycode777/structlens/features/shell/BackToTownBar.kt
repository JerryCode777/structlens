package io.github.jerrycode777.structlens.features.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back_to_town
import io.github.jerrycode777.structlens.resources.back_to_town_where
import io.github.jerrycode777.structlens.resources.nav_settings
import org.jetbrains.compose.resources.stringResource

/** Tag of the button that leads from the professional mode back to the town. */
const val BACK_TO_TOWN_TAG = "back-to-town"

/**
 * The strip of the game over the professional mode: where the player is, their real home in the town,
 * and a button of the game back to the town. The professional mode is one of the town's houses, not
 * another app. On a wide window, where nothing else offers them, it also carries the language and the
 * settings: [language] null leaves the switch out, [onOpenSettings] null the settings.
 */
@Composable
internal fun BackToTownBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    language: AppLanguage? = null,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.skyTop)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
    ) {
        GameButton(
            text = "← " + stringResource(Res.string.back_to_town),
            onClick = onClick,
            modifier = Modifier.testTag(BACK_TO_TOWN_TAG),
        )
        Text(
            text = stringResource(Res.string.back_to_town_where),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.signText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (language != null) LanguageToggle(language, onLanguageChange, onInk = false)
        if (onOpenSettings != null) GameButton(stringResource(Res.string.nav_settings), onOpenSettings)
    }
}
