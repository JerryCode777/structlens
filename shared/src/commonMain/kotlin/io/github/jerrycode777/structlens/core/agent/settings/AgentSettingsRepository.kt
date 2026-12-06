package io.github.jerrycode777.structlens.core.agent.settings

import io.github.jerrycode777.structlens.core.agent.openrouter.OpenRouterSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What a settings screen may show. It says whether a key exists, never the key itself. */
data class AgentConfiguration(
    val hasKey: Boolean = false,
    val model: String = OpenRouterSettings.DEFAULT_MODEL,
    val denyDataCollection: Boolean = true,
    /** The contest demo access is on: by default, until the user turns it off. It is used only while no own key is saved. */
    val demoAccess: Boolean = false,
) {
    /** True when requests go through the contest demo access: it is on, and no own key is saved. */
    val usesDemoAccess: Boolean get() = demoAccess && !hasKey

    /** True when an AI model can be asked: with the user's own key, or through the demo access. */
    val aiAvailable: Boolean get() = hasKey || demoAccess
}

/**
 * The user's AI settings: the OpenRouter key they typed in, the model id, the data policy and whether
 * the contest demo access is on. [current] is what the adapter reads before each call;
 * [configuration] is what the UI observes.
 *
 * The demo access is on until the user turns it off, which is stored: [demoAccessByDefault] is what
 * counts while nothing is stored. Tests that must never reach the author's server pass false.
 */
class AgentSettingsRepository(
    private val secrets: SecretStore,
    private val demoAccessByDefault: Boolean = true,
) {
    private val state = MutableStateFlow(AgentConfiguration(demoAccess = demoAccessByDefault))

    /** The current settings without the key, for a settings screen to observe. */
    val configuration: StateFlow<AgentConfiguration> = state.asStateFlow()

    /** Reads the stored settings. Call once at start-up. */
    suspend fun load() {
        current()
    }

    /**
     * The settings for the next provider call, or null while no key is stored and the demo access is
     * off. An own key always wins over the demo access.
     */
    suspend fun current(): OpenRouterSettings? {
        val key = secrets.read(KEY)
        val model = secrets.read(MODEL) ?: OpenRouterSettings.DEFAULT_MODEL
        val deny = secrets.read(ALLOW_DATA_COLLECTION) != true.toString()
        val demo =
            when (secrets.read(DEMO_ACCESS)) {
                true.toString() -> true
                false.toString() -> false
                else -> demoAccessByDefault
            }
        state.value =
            AgentConfiguration(hasKey = key != null, model = model, denyDataCollection = deny, demoAccess = demo)
        return when {
            key != null -> OpenRouterSettings(apiKey = key, model = model, denyDataCollection = deny)
            demo -> OpenRouterSettings.forDemoAccess()
            else -> null
        }
    }

    /** Stores the key the user typed. Returns false, storing nothing, when it is blank or has spaces inside. */
    suspend fun saveKey(key: String): Boolean {
        val trimmed = key.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        secrets.write(KEY, trimmed)
        current()
        return true
    }

    /** Removes the stored key. The live agent then answers NOT_CONFIGURED, unless the demo access is on. */
    suspend fun clearKey() {
        secrets.write(KEY, null)
        current()
    }

    /** Turns the contest demo access on or off, and keeps that choice. It needs no key and stores none. */
    suspend fun saveDemoAccess(on: Boolean) {
        secrets.write(DEMO_ACCESS, on.toString())
        current()
    }

    /** Sets the OpenRouter model id; a blank id restores the default. */
    suspend fun saveModel(model: String) {
        secrets.write(MODEL, model.trim().takeIf { it.isNotEmpty() && it != OpenRouterSettings.DEFAULT_MODEL })
        current()
    }

    /** Chooses whether to route only to providers that do not keep or train on the data sent. */
    suspend fun saveDenyDataCollection(deny: Boolean) {
        secrets.write(ALLOW_DATA_COLLECTION, if (deny) null else true.toString())
        current()
    }

    private companion object {
        const val KEY = "openrouter-key"
        const val MODEL = "openrouter-model"
        const val ALLOW_DATA_COLLECTION = "openrouter-allow-data-collection"
        const val DEMO_ACCESS = "contest-demo-access"
    }
}
