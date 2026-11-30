package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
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
 * This function only hosts the app: [rememberAppState] holds what outlives a screen, [AppScaffold]
 * lays out the window, and the destination files wire each screen.
 */
@Composable
fun App(
    dataDirectory: String,
    settings: AppSettings = rememberAppSettings(dataDirectory),
    onSystemBarAppearanceChange: (SystemBarAppearance) -> Unit = {},
    agentOverride: VisionAgent? = null,
) {
    val state = rememberAppState(dataDirectory, settings, agentOverride)
    val language by settings.language.collectAsState()

    StructLensTheme {
        LocalizedContent(language) {
            SystemBackHandler(enabled = state.navigator.canGoBack, onBack = state.navigator::back)
            AppScaffold(state, language, onSystemBarAppearanceChange)
        }
    }
}
