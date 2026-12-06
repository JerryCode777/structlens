package io.github.jerrycode777.structlens.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext

/** Language tag of the device, for example "es-PE". Used once to choose the initial language. */
internal expect fun systemLanguageTag(): String

/**
 * Something that changes whenever the platform's configuration does (orientation, dark mode, font
 * scale on Android); a constant where the platform never resets the process locale.
 */
@Composable
internal expect fun platformConfiguration(): Any

/**
 * Makes [tag] the default locale of the process. Compose string resources resolve against the
 * platform default locale, and each platform has its own way of setting it.
 */
internal expect fun applyDefaultLocale(tag: String)

/**
 * Settings that start from the saved language (or the device language on first launch) and write
 * every later choice back to [dataDirectory], so the app reopens in the language it was left in.
 */
@Composable
fun rememberAppSettings(dataDirectory: String): AppSettings {
    val storage = remember(dataDirectory) { AppSettingsStorage.besideAssessments(dataDirectory) }
    // Read synchronously: the file is a few bytes and the first frame must already be in the right language.
    val settings =
        remember(storage) {
            AppSettings(
                initialLanguage = storage.loadLanguage() ?: AppLanguage.fromTag(systemLanguageTag()),
                initialSounds = storage.loadSounds() ?: true,
            )
        }
    LaunchedEffect(settings, storage) {
        settings.language.drop(1).collect { language ->
            withContext(Dispatchers.Default) { storage.saveLanguage(language) }
        }
    }
    LaunchedEffect(settings, storage) {
        settings.sounds.drop(1).collect { on ->
            withContext(Dispatchers.Default) { storage.saveSounds(on) }
        }
    }
    return settings
}

/** The language the interface is shown in; speech input and output use it too. */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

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
        // Applied during composition, before any string below is read, and again after every
        // configuration change: on Android a rotation or a dark-mode switch resets the process
        // locale to the system's, and the activity is no longer recreated to set it back.
        val configuration = platformConfiguration()
        remember(configuration) { applyDefaultLocale(language.tag) }
        CompositionLocalProvider(LocalAppLanguage provides language, content = content)
    }
}
