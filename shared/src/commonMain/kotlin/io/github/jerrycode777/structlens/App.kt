package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.sound.SoundPlayer
import io.github.jerrycode777.structlens.core.sound.rememberSoundPlayer
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.game.LocalGameSounds
import io.github.jerrycode777.structlens.features.game.SwitchableGameSounds
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import io.github.jerrycode777.structlens.features.settings.rememberAppSettings
import io.github.jerrycode777.structlens.features.shell.SystemBackHandler
import io.github.jerrycode777.structlens.features.shell.SystemBarAppearance

/**
 * Single entry point shared by every platform. The platform says where files may be stored and, if
 * it has system bars, applies the icon color the current screen needs.
 *
 * [settings] holds the chosen language; pass a shared instance when another component (for example
 * the AI agent) must answer in the same language.
 *
 * [agentOverride] replaces the configured AI provider with another agent. It exists for tests, which
 * pass a scripted agent to drive screens that need a turn in progress; launchers leave it null.
 *
 * [demoAccessByDefault] is whether the contest demo access is on while the user has neither saved a
 * key nor turned it off. Launchers leave it on, so AI Vision works with no key; tests turn it off, so
 * that nothing they do can reach the author's server.
 *
 * [soundPlayer] replaces the platform's player of the game's sounds; tests pass one that records the
 * cues instead of playing them. Launchers leave it null.
 *
 * This function only hosts the app: [rememberAppState] holds what outlives a screen, [AppScaffold]
 * lays out the window, and the destination files wire each screen.
 */
@Composable
fun App(
    dataDirectory: String,
    settings: AppSettings = rememberAppSettings(dataDirectory),
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit = {},
    agentOverride: VisionAgent? = null,
    soundPlayer: SoundPlayer? = null,
    demoAccessByDefault: Boolean = true,
) {
    val state = rememberAppState(dataDirectory, settings, agentOverride, demoAccessByDefault)
    val language by settings.language.collectAsState()
    val player = soundPlayer ?: rememberSoundPlayer()
    val sounds = remember(player) { SwitchableGameSounds(player) }
    val soundsOn by settings.sounds.collectAsState()
    sounds.enabled = soundsOn

    StructLensTheme {
        CompositionLocalProvider(LocalGameSounds provides sounds) {
            LocalizedContent(language) {
                SystemBackHandler(enabled = state.navigator.canGoBack, onBack = state.navigator::back)
                AppScaffold(state, language, onSystemBarAppearanceChange)
            }
        }
    }
}
