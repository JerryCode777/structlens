package io.github.jerrycode777.structlens.core.agent.settings

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SealedSecretTest {
    @Test
    fun aFileCutShortByAnInterruptedWriteIsReportedAsUnreadableInsteadOfThrowing() {
        for (size in 0 until SealedSecret.NONCE_BYTES + SealedSecret.TAG_BYTES) {
            assertNull(SealedSecret.split(ByteArray(size)), "size $size")
        }
    }

    @Test
    fun aCompleteFileSplitsBackIntoItsNonceAndCiphertext() {
        val nonce = ByteArray(SealedSecret.NONCE_BYTES) { it.toByte() }
        val ciphertext = ByteArray(SealedSecret.TAG_BYTES + 5) { (100 + it).toByte() }

        val (readNonce, readCiphertext) = assertNotNull(SealedSecret.split(SealedSecret.join(nonce, ciphertext)))

        assertContentEquals(nonce, readNonce)
        assertContentEquals(ciphertext, readCiphertext)
    }
}
