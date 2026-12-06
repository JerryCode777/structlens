package io.github.jerrycode777.structlens.core.agent.settings

import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentSettingsRepositoryTest {
    private val secrets = InMemorySecretStore()
    private val repository = AgentSettingsRepository(secrets)

    @Test
    fun nothingIsConfiguredUntilTheUserEntersAKey() =
        runTest {
            repository.load()

            assertNull(repository.current())
            assertEquals(AgentConfiguration(hasKey = false), repository.configuration.value)
        }

    @Test
    fun theKeyIsStoredTrimmedAndSurvivesANewRepository() =
        runTest {
            assertTrue(repository.saveKey("  sk-or-v1-example \n"))

            val reloaded = AgentSettingsRepository(secrets)
            val settings = assertNotNull(reloaded.current())
            assertEquals("sk-or-v1-example", settings.apiKey)
            assertEquals(OpenRouterSettings.DEFAULT_MODEL, settings.model)
            assertTrue(settings.denyDataCollection)
            assertTrue(reloaded.configuration.value.hasKey)
            assertFalse("sk-or-v1-example" in reloaded.configuration.value.toString())
        }

    @Test
    fun blankOrBrokenKeysAreNotStored() =
        runTest {
            assertFalse(repository.saveKey("   "))
            assertFalse(repository.saveKey("sk-or v1"))

            assertNull(repository.current())
        }

    @Test
    fun theModelAndDataPolicyAreSettingsAndCanBeReset() =
        runTest {
            repository.saveKey("sk-or-v1-example")
            repository.saveModel(" example/vision-model ")
            repository.saveDenyDataCollection(false)

            val changed = assertNotNull(repository.current())
            assertEquals("example/vision-model", changed.model)
            assertFalse(changed.denyDataCollection)

            repository.saveModel("")
            repository.saveDenyDataCollection(true)
            assertEquals(AgentConfiguration(hasKey = true), repository.configuration.value)
        }

    @Test
    fun theDemoAccessIsAWayToTheAiWithoutAKeyAndSurvivesANewRepository() =
        runTest {
            repository.saveModel("example/vision-model")
            repository.saveDenyDataCollection(false)
            repository.saveDemoAccess(true)

            val reloaded = AgentSettingsRepository(secrets)
            val settings = assertNotNull(reloaded.current())
            assertTrue(settings.usesDemoAccess)
            assertEquals("", settings.apiKey)
            // The demo access always uses the app's own model and only providers that keep nothing.
            assertEquals(OpenRouterSettings.DEFAULT_MODEL, settings.model)
            assertTrue(settings.denyDataCollection)
            val configuration = reloaded.configuration.value
            assertTrue(configuration.demoAccess)
            assertTrue(configuration.usesDemoAccess)
            assertTrue(configuration.aiAvailable)
            assertFalse(configuration.hasKey)

            reloaded.saveDemoAccess(false)
            assertNull(reloaded.current())
            assertNull(secrets.read("contest-demo-access"))
            assertFalse(reloaded.configuration.value.aiAvailable)
        }

    @Test
    fun anOwnKeyWinsOverTheDemoAccess() =
        runTest {
            repository.saveDemoAccess(true)
            repository.saveKey("sk-or-v1-example")

            val settings = assertNotNull(repository.current())
            assertEquals("sk-or-v1-example", settings.apiKey)
            assertFalse(settings.usesDemoAccess)
            assertTrue(repository.configuration.value.demoAccess)
            assertFalse(repository.configuration.value.usesDemoAccess)

            // Without the key, the demo access is used again.
            repository.clearKey()
            assertTrue(assertNotNull(repository.current()).usesDemoAccess)
        }

    @Test
    fun clearingTheKeyRemovesIt() =
        runTest {
            repository.saveKey("sk-or-v1-example")

            repository.clearKey()

            assertNull(repository.current())
            assertNull(secrets.read("openrouter-key"))
            assertFalse(repository.configuration.value.hasKey)
        }
}
