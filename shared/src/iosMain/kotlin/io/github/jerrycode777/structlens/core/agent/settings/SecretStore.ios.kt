package io.github.jerrycode777.structlens.core.agent.settings

/**
 * There is no iOS launcher yet, so the key is kept only for the lifetime of the process rather
 * than written somewhere less protected than the Keychain.
 */
actual fun createSecretStore(directory: String): SecretStore = InMemorySecretStore()
