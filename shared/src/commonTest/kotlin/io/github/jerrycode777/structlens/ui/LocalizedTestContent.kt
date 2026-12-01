package io.github.jerrycode777.structlens.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent

/**
 * Shows [content] in [language], English unless a test asks for another one.
 *
 * The interface language is the default locale of the whole process, so whatever the previous test
 * class showed is still in force when the next one starts. A test that reads copy must therefore
 * say which language it expects: every composable test sets its content through this function
 * instead of `setContent`. `UiTestLanguageGuardTest` fails when one does not.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.setContentIn(
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit,
) {
    setContent { LocalizedContent(language, content) }
}
