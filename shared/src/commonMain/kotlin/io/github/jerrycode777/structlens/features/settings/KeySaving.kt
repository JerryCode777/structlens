package io.github.jerrycode777.structlens.features.settings

import io.github.jerrycode777.structlens.core.agent.settings.AgentSettingsRepository
import kotlinx.coroutines.CancellationException

/** What came of storing a key the user typed. */
internal enum class KeySaving {
    /** The key is stored; the draft can be cleared. */
    SAVED,

    /** It does not look like a key: empty, or with spaces inside. Nothing was stored. */
    REJECTED,

    /** This device could not store it. Nothing was changed. */
    FAILED,
}

/**
 * Stores [draft] as the provider key: the way Settings saves a typed key. A storage failure is reported, never thrown.
 */
internal suspend fun AgentSettingsRepository.saveTypedKey(draft: String): KeySaving =
    try {
        if (saveKey(draft)) KeySaving.SAVED else KeySaving.REJECTED
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        KeySaving.FAILED
    }

// Generous bound: real keys are far shorter, and nothing unbounded reaches storage.
internal const val MAX_KEY_LENGTH = 512
