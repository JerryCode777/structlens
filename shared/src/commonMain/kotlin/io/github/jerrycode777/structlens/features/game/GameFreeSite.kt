package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.FreeSiteSize
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.levelText
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.systemPrefersReducedMotion
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_free_close
import io.github.jerrycode777.structlens.resources.game_free_people
import io.github.jerrycode777.structlens.resources.game_free_quake
import io.github.jerrycode777.structlens.resources.game_free_settings
import io.github.jerrycode777.structlens.resources.game_free_size_large
import io.github.jerrycode777.structlens.resources.game_free_size_medium
import io.github.jerrycode777.structlens.resources.game_free_size_small
import io.github.jerrycode777.structlens.resources.game_free_wind
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal const val FREE_SITE_SETTINGS_TAG = "game-free-settings"

/**
 * A free site: every part, coins enough for anything, no stars, and the test set by the player:
 * how hard the ground shakes, how hard the wind blows, and whether people come in. A change to the
 * test keeps what is built on the site; a change of size starts an empty site of that size.
 *
 * It is the level screen itself, so building, testing and the fall are the same as in a level.
 */
@Composable
fun GameFreeSiteScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = systemPrefersReducedMotion(),
) {
    var size by rememberSaveable { mutableStateOf(FreeSiteSize.MEDIUM) }
    var shake by rememberSaveable { mutableFloatStateOf(FreeSiteSize.DEFAULT_SHAKE.toFloat()) }
    var wind by rememberSaveable { mutableFloatStateOf(0f) }
    var people by rememberSaveable { mutableStateOf(true) }
    val level =
        remember(size, shake, wind, people) { GameLevels.freeSite(size, shake.toDouble(), people, wind.toDouble()) }
    val title = levelText(level, LocalAppLanguage.current.content).title
    BoxWithConstraints(modifier.fillMaxSize()) {
        // On a phone the settings fold behind a button, so the site is not hidden under them.
        val narrow = maxWidth < NARROW
        var open by rememberSaveable { mutableStateOf(!narrow) }
        // A new size is a new site: what was built on the old one does not fit it.
        key(size) {
            GameLevelScreen(
                level = level,
                title = title,
                brief = null,
                onBack = onBack,
                onResult = {},
                onNext = null,
                reducedMotion = reducedMotion,
            )
        }
        StructLensTheme(darkTheme = false) {
            if (!open) {
                GameButton(
                    text = stringResource(Res.string.game_free_settings),
                    onClick = { open = true },
                    modifier = Modifier.align(Alignment.TopStart).padding(start = Spacing.Sm, top = SETTINGS_TOP),
                )
                return@StructLensTheme
            }
            FreeSiteSettings(
                onClose = if (narrow) ({ open = false }) else null,
                size = size,
                onSize = { size = it },
                shake = shake,
                onShake = { shake = it },
                wind = wind,
                onWind = { wind = it },
                people = people,
                onPeople = { people = it },
                modifier = Modifier.align(Alignment.TopStart).padding(start = Spacing.Sm, top = SETTINGS_TOP),
            )
        }
    }
}

/** The test of a free site, set by the player: its size, the quake, the wind and the people. */
@Composable
private fun FreeSiteSettings(
    onClose: (() -> Unit)?,
    size: FreeSiteSize,
    onSize: (FreeSiteSize) -> Unit,
    shake: Float,
    onShake: (Float) -> Unit,
    wind: Float,
    onWind: (Float) -> Unit,
    people: Boolean,
    onPeople: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = colors.action,
            activeTrackColor = colors.action,
            inactiveTrackColor = colors.buttonSide,
        )
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .width(SETTINGS_WIDE)
                .testTag(FREE_SITE_SETTINGS_TAG)
                .signboard()
                .padding(Spacing.Sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs), verticalAlignment = Alignment.CenterVertically) {
            for (option in FreeSiteSize.entries) {
                val name =
                    stringResource(
                        when (option) {
                            FreeSiteSize.SMALL -> Res.string.game_free_size_small
                            FreeSiteSize.MEDIUM -> Res.string.game_free_size_medium
                            FreeSiteSize.LARGE -> Res.string.game_free_size_large
                        },
                    )
                val chosen = option == size
                // A small choice, one line each: the word is never broken.
                Text(
                    text = name,
                    style = GameType.label(),
                    color = if (chosen) colors.actionText else colors.signText,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(ButtonShape)
                            .background(if (chosen) colors.action else colors.button)
                            .border(2.dp, colors.ink, ButtonShape)
                            .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSize(option) })
                            .padding(vertical = Spacing.Xs),
                )
            }
            if (onClose != null) {
                GameIconButton(stringResource(Res.string.game_free_close), GameIcon.CLEAR, onClose)
            }
        }
        val quakeWords = stringResource(Res.string.game_free_quake, (shake * PERCENT).roundToInt())
        Text(quakeWords, style = GameType.label(), color = colors.signText)
        Slider(
            value = shake,
            onValueChange = onShake,
            valueRange = GameLevels.FREE_SHAKE.start.toFloat()..GameLevels.FREE_SHAKE.endInclusive.toFloat(),
            colors = sliderColors,
            modifier = Modifier.semantics { contentDescription = quakeWords },
        )
        val windWords = stringResource(Res.string.game_free_wind, wind.roundToInt())
        Text(windWords, style = GameType.label(), color = colors.signText)
        Slider(
            value = wind,
            onValueChange = onWind,
            valueRange = GameLevels.FREE_WIND.start.toFloat()..GameLevels.FREE_WIND.endInclusive.toFloat(),
            colors = sliderColors,
            modifier = Modifier.semantics { contentDescription = windWords },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.game_free_people),
                style = GameType.label(),
                color = colors.signText,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = people,
                onCheckedChange = onPeople,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.action, checkedThumbColor = colors.button),
            )
        }
    }
}

private val SETTINGS_TOP = 132.dp
private val NARROW = 600.dp
private val SETTINGS_WIDE = 250.dp
private const val PERCENT = 100
