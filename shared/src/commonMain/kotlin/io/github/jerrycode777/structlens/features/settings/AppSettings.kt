package io.github.jerrycode777.structlens.features.settings

import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Languages the app is translated into. [tag] is the BCP 47 language tag. */
enum class AppLanguage(
    val tag: String,
    /** The language's own name for itself; shown untranslated in the language picker. */
    val nativeName: String,
    /** The language's name in English, as an AI model is told which language to answer in. */
    val englishName: String,
    /** The language the rule engine, the inspection plan, the report and the demo case write in. */
    val content: Language,
) {
    ENGLISH("en", "English", "English", Language.ENGLISH),
    SPANISH("es", "Español", "Spanish", Language.SPANISH),
    ;

    companion object {
        /** Maps a system locale tag such as "es-PE" to a supported language, English by default. */
        fun fromTag(tag: String): AppLanguage = entries.firstOrNull { tag.lowercase().startsWith(it.tag) } ?: ENGLISH
    }
}

/**
 * User preferences every screen and the AI agent can observe. The agent reads [language] to answer
 * in the same language the interface is shown in.
 */
class AppSettings(
    initialLanguage: AppLanguage = AppLanguage.ENGLISH,
    initialSounds: Boolean = true,
) {
    private val selectedLanguage = MutableStateFlow(initialLanguage)
    private val soundsWanted = MutableStateFlow(initialSounds)

    /** Whether the game plays its sounds (and its light vibrations). On unless the owner turned them off. */
    val sounds: StateFlow<Boolean> = soundsWanted.asStateFlow()

    /** Turns the game's sounds on or off. Professional mode is silent either way. */
    fun selectSounds(on: Boolean) {
        soundsWanted.value = on
    }

    /** The language the interface is shown in right now. */
    val language: StateFlow<AppLanguage> = selectedLanguage.asStateFlow()

    /** Switches the interface, and whoever observes [language], to another language. */
    fun selectLanguage(language: AppLanguage) {
        selectedLanguage.value = language
    }
}
