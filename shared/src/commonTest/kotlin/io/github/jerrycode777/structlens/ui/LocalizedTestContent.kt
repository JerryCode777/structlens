package io.github.jerrycode777.structlens.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.LocalizedContent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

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

/**
 * How long a UI test may take in real time. The default of a minute is enough on a laptop, but a shared
 * CI machine can be several times slower at playing the same frames, so the longer flows get five.
 */
val UI_TEST_TIMEOUT: Duration = 5.minutes
