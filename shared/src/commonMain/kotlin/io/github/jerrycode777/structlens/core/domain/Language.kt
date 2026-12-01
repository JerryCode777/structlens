package io.github.jerrycode777.structlens.core.domain

/**
 * Languages the rule engine, the inspection plan, the report and the demo case can write their own
 * text in. Only wording depends on it: ids, priorities, sources and ordering never do.
 */
enum class Language { ENGLISH, SPANISH }

/** The same piece of text, or list of texts, written once per [Language]. */
internal data class Localized<out T>(
    val english: T,
    val spanish: T,
) {
    operator fun get(language: Language): T =
        when (language) {
            Language.ENGLISH -> english
            Language.SPANISH -> spanish
        }
}

/** Chooses between two wordings written side by side, where the text depends on values known only at that point. */
internal fun <T> Language.text(
    english: T,
    spanish: T,
): T =
    when (this) {
        Language.ENGLISH -> english
        Language.SPANISH -> spanish
    }
