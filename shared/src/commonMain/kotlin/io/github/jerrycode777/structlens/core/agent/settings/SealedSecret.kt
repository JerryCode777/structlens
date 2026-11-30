package io.github.jerrycode777.structlens.core.agent.settings

/**
 * Layout of an encrypted secret file: a 12-byte nonce followed by the AES-GCM ciphertext, which
 * always ends with a 16-byte tag. Kept in shared code so the "is this file even complete" check is
 * the same everywhere and can be tested without a device.
 */
internal object SealedSecret {
    const val NONCE_BYTES = 12
    const val TAG_BYTES = 16

    fun join(
        nonce: ByteArray,
        ciphertext: ByteArray,
    ): ByteArray = nonce + ciphertext

    /**
     * Splits a file into nonce and ciphertext, or returns null when it is too short to be a
     * complete secret, as happens when a write was interrupted.
     */
    fun split(file: ByteArray): Pair<ByteArray, ByteArray>? {
        if (file.size < NONCE_BYTES + TAG_BYTES) return null
        return file.copyOfRange(0, NONCE_BYTES) to file.copyOfRange(NONCE_BYTES, file.size)
    }
}
