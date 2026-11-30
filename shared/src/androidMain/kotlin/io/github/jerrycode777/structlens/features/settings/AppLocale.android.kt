package io.github.jerrycode777.structlens.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

internal actual fun systemLanguageTag(): String = Locale.getDefault().toLanguageTag()

internal actual fun applyDefaultLocale(tag: String) {
    Locale.setDefault(Locale.forLanguageTag(tag))
}

@Composable
internal actual fun platformConfiguration(): Any = LocalConfiguration.current
