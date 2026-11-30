package io.github.jerrycode777.structlens.features.settings

import androidx.compose.runtime.Composable
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

private const val LANGUAGES_KEY = "AppleLanguages"

internal actual fun systemLanguageTag(): String = NSLocale.preferredLanguages.firstOrNull() as? String ?: "en"

internal actual fun applyDefaultLocale(tag: String) {
    NSUserDefaults.standardUserDefaults.setObject(listOf(tag), LANGUAGES_KEY)
}

@Composable
internal actual fun platformConfiguration(): Any = Unit
