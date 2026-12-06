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
 * Stores [draft] as the provider key: the one way a typed key is saved, from Settings and from the
 * card at the door of the player's real home. A storage failure is reported, never thrown.
 */
internal suspend fun AgentSettingsRepository.saveTypedKey(draft: String): KeySaving =
    try {
        if (saveKey(draft)) KeySaving.SAVED else KeySaving.REJECTED
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        KeySaving.FAILED
    }

/**
 * Turns the contest demo access on: the one way it is chosen, from Settings and from the card at the
 * door of the player's real home. Returns false, with nothing changed, when this device cannot store it.
 */
internal suspend fun AgentSettingsRepository.chooseDemoAccess(on: Boolean = true): Boolean =
    try {
        saveDemoAccess(on)
        true
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        false
    }

/**
 * Whether the AI can be asked right now, with a stored key or through the contest demo access, read
 * from storage rather than from what was loaded at start-up. Storage that cannot be read counts as neither.
 */
internal suspend fun AgentSettingsRepository.hasStoredAccess(): Boolean =
    try {
        current() != null
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        false
    }

// Generous bound: real keys are far shorter, and nothing unbounded reaches storage.
internal const val MAX_KEY_LENGTH = 512
