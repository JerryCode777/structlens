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
) {
    private val selectedLanguage = MutableStateFlow(initialLanguage)

    /** The language the interface is shown in right now. */
    val language: StateFlow<AppLanguage> = selectedLanguage.asStateFlow()

    /** Switches the interface, and whoever observes [language], to another language. */
    fun selectLanguage(language: AppLanguage) {
        selectedLanguage.value = language
    }
}
