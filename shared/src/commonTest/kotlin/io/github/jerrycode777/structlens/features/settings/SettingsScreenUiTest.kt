package io.github.jerrycode777.structlens.features.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.agent.settings.AgentSettingsRepository
import io.github.jerrycode777.structlens.core.agent.settings.InMemorySecretStore
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The AI section shows the contest demo access and one line about what AI Vision uses; an own key
 * and its model wait behind "Advanced", closed until asked for, and open while a key is saved.
 */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenUiTest {
    private fun ComposeUiTest.show(
        agentSettings: AgentSettingsRepository,
        language: AppLanguage = AppLanguage.ENGLISH,
    ) {
        setContentIn(language) {
            StructLensTheme {
                Box(Modifier.requiredSize(480.dp, 740.dp)) {
                    SettingsScreen(
                        language = language,
                        agentSettings = agentSettings,
                        onAgentSettingsChange = {},
                        savedAssessments = 0,
                        deletingBlocked = false,
                        wide = false,
                        onLanguageChange = {},
                        onDeleteAll = {},
                        onBack = {},
                    )
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.count(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private fun ComposeUiTest.ownKeyCards() = onAllNodes(hasTestTag(SETTINGS_OWN_KEY_TAG)).fetchSemanticsNodes().size

    @Test
    fun theOwnKeyWaitsBehindAdvancedClosedByDefault() {
        for ((language, words) in listOf(
            AppLanguage.ENGLISH to
                listOf("AI Vision: contest demo access", "Advanced: use your own AI key", "Your AI provider key"),
            AppLanguage.SPANISH to
                listOf(
                    "Visión IA: acceso de demostración del concurso",
                    "Avanzado: usar tu propia clave de IA",
                    "Tu clave del proveedor de IA",
                ),
        )) {
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                val (status, advanced, keyLabel) = words
                show(AgentSettingsRepository(InMemorySecretStore()), language)

                assertEquals(1, count(status))
                assertEquals(1, count(advanced))
                assertEquals(0, ownKeyCards())
                assertEquals(0, count(keyLabel))

                onNodeWithTag(SETTINGS_ADVANCED_TAG).performScrollTo().performClick()
                waitForIdle()
                assertEquals(1, ownKeyCards())
                assertEquals(1, count(keyLabel))

                onNodeWithTag(SETTINGS_ADVANCED_TAG).performScrollTo().performClick()
                waitForIdle()
                assertEquals(0, ownKeyCards())
            }
        }
    }

    @Test
    fun withAKeySavedAdvancedOpensSoTheKeyCanBeRemoved() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agentSettings = AgentSettingsRepository(InMemorySecretStore())
            agentSettings.saveKey("sk-test-not-a-real-key")
            show(agentSettings)

            assertEquals(1, count("AI Vision: your own key"))
            assertEquals(1, ownKeyCards())
            assertEquals(1, count("Remove key"))
            assertEquals(1, count("Key saved · live analysis available"))
        }
}
