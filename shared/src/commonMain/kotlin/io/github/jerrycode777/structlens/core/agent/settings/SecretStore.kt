package io.github.jerrycode777.structlens.core.agent.settings

/**
 * Port for small secrets kept on the device, such as the provider key. Each platform stores them
 * the best way it offers; nothing stored here is ever bundled with the app or written to a log.
 */
interface SecretStore {
    /** Returns the secret stored under [name], or null when there is none or it cannot be read. */
    suspend fun read(name: String): String?

    /** Stores [value] under [name]; null removes it. */
    suspend fun write(
        name: String,
        value: String?,
    )
}

/**
 * The platform's [SecretStore], keeping its files in [directory].
 *
 * - Android: encrypted with a key held by the Android Keystore.
 * - Desktop: a file readable only by the current user.
 * - iOS: kept in memory only until the app has an iOS launcher with Keychain access.
 */
expect fun createSecretStore(directory: String): SecretStore

/** Keeps secrets for the lifetime of the process. Used by tests and where no storage exists yet. */
class InMemorySecretStore : SecretStore {
    private val values = mutableMapOf<String, String>()

    override suspend fun read(name: String): String? = values[name]

    override suspend fun write(
        name: String,
        value: String?,
    ) {
        if (value == null) values.remove(name) else values[name] = value
    }
}
