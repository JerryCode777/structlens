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
    fun theDemoAccessIsOnWhileNothingIsStored() =
        runTest {
            // Before anything is read, the screens already see it on, as they will after reading.
            assertTrue(repository.configuration.value.usesDemoAccess)

            repository.load()

            val settings = assertNotNull(repository.current())
            assertTrue(settings.usesDemoAccess)
            assertEquals("", settings.apiKey)
            assertEquals(AgentConfiguration(hasKey = false, demoAccess = true), repository.configuration.value)
            assertTrue(repository.configuration.value.aiAvailable)
            // Nothing is written for the default: only the user's own choice is stored.
            assertNull(secrets.read("contest-demo-access"))
        }

    @Test
    fun withoutTheDefaultNothingIsConfiguredUntilTheUserEntersAKey() =
        runTest {
            val off = AgentSettingsRepository(secrets, demoAccessByDefault = false)
            off.load()

            assertNull(off.current())
            assertEquals(AgentConfiguration(hasKey = false), off.configuration.value)
            assertFalse(off.configuration.value.aiAvailable)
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

            assertNull(secrets.read("openrouter-key"))
            assertFalse(repository.configuration.value.hasKey)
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
            assertEquals(AgentConfiguration(hasKey = true, demoAccess = true), repository.configuration.value)
        }

    @Test
    fun theDemoAccessIsAWayToTheAiWithoutAKey() =
        runTest {
            repository.saveModel("example/vision-model")
            repository.saveDenyDataCollection(false)

            val settings = assertNotNull(repository.current())
            assertTrue(settings.usesDemoAccess)
            assertEquals("", settings.apiKey)
            // The demo access always uses the app's own model and only providers that keep nothing.
            assertEquals(OpenRouterSettings.DEFAULT_MODEL, settings.model)
            assertTrue(settings.denyDataCollection)
            val configuration = repository.configuration.value
            assertTrue(configuration.demoAccess)
            assertTrue(configuration.usesDemoAccess)
            assertTrue(configuration.aiAvailable)
            assertFalse(configuration.hasKey)
        }

    @Test
    fun turningTheDemoAccessOffIsKeptAcrossANewRepository() =
        runTest {
            repository.saveDemoAccess(false)

            assertNull(repository.current())
            assertFalse(repository.configuration.value.aiAvailable)
            val reloaded = AgentSettingsRepository(secrets)
            assertNull(reloaded.current())
            assertFalse(reloaded.configuration.value.demoAccess)

            // Turned on again, it is on in a new repository too, even one whose default is off.
            reloaded.saveDemoAccess(true)
            val strict = AgentSettingsRepository(secrets, demoAccessByDefault = false)
            assertTrue(assertNotNull(strict.current()).usesDemoAccess)
        }

    @Test
    fun anOwnKeyWinsOverTheDemoAccess() =
        runTest {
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
    fun anOwnKeyWorksWithTheDemoAccessOff() =
        runTest {
            repository.saveDemoAccess(false)
            repository.saveKey("sk-or-v1-example")

            assertEquals("sk-or-v1-example", assertNotNull(repository.current()).apiKey)
            assertTrue(repository.configuration.value.aiAvailable)
        }

    @Test
    fun clearingTheKeyRemovesIt() =
        runTest {
            repository.saveKey("sk-or-v1-example")

            repository.clearKey()

            assertTrue(assertNotNull(repository.current()).usesDemoAccess)
            assertNull(secrets.read("openrouter-key"))
            assertFalse(repository.configuration.value.hasKey)
        }
}
