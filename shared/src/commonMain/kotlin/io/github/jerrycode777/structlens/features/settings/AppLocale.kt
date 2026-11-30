package io.github.jerrycode777.structlens.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember

/** Language tag of the device, for example "es-PE". Used once to choose the initial language. */
internal expect fun systemLanguageTag(): String

/**
 * Makes [tag] the default locale of the process. Compose string resources resolve against the
 * platform default locale, and each platform has its own way of setting it.
 */
internal expect fun applyDefaultLocale(tag: String)

/**
 * Shows [content] in [language]. The whole subtree is recreated when the language changes, so state
 * that must survive a switch (navigation, form drafts) has to live above this call.
 */
@Composable
internal fun LocalizedContent(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    key(language) {
        // Applied during composition, before any string below is read.
        remember { applyDefaultLocale(language.tag) }
        content()
    }
}
