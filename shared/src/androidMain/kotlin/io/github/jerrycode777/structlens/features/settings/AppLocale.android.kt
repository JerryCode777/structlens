package io.github.jerrycode777.structlens.features.settings

import java.util.Locale

internal actual fun systemLanguageTag(): String = Locale.getDefault().toLanguageTag()

internal actual fun applyDefaultLocale(tag: String) {
    Locale.setDefault(Locale.forLanguageTag(tag))
}
