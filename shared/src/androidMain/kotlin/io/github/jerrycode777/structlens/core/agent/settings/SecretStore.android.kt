package io.github.jerrycode777.structlens.core.agent.settings

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

actual fun createSecretStore(directory: String): SecretStore = KeystoreSecretStore(File(directory))

/**
 * Encrypts each secret with AES-GCM under a key that lives in the Android Keystore and cannot be
 * exported. The files hold only the nonce and the ciphertext.
 */
private class KeystoreSecretStore(
    private val directory: File,
) : SecretStore {
    /**
     * Anything that prevents reading means "no key stored": the app must still start, and the user
     * can enter the key again. The file is removed only when it is structurally incomplete, as
     * after an interrupted write. A failure that may pass (the Keystore being busy or locked) keeps
     * the file, so the key is still there on the next try.
     */
    override suspend fun read(name: String): String? =
        withContext(Dispatchers.IO) {
            val file = fileFor(name)
            if (!file.exists()) return@withContext null
            try {
                val (nonce, ciphertext) = SealedSecret.split(file.readBytes()) ?: return@withContext discard(file)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, nonce))
                cipher.doFinal(ciphertext).decodeToString()
            } catch (_: Exception) {
                null
            }
        }

    private fun discard(file: File): String? {
        file.delete()
        return null
    }

    override suspend fun write(
        name: String,
        value: String?,
    ) {
        withContext(Dispatchers.IO) {
            val file = fileFor(name)
            if (value == null) {
                file.delete()
                return@withContext
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            directory.mkdirs()
            // Write beside the target and rename: an interrupted write never leaves a partial secret.
            val temporary = File(directory, "${file.name}.tmp")
            temporary.writeBytes(SealedSecret.join(cipher.iv, cipher.doFinal(value.encodeToByteArray())))
            if (!temporary.renameTo(file)) {
                temporary.delete()
                throw IOException("Could not store the secret")
            }
        }
    }

    private fun fileFor(name: String): File {
        require(name.isNotEmpty() && name.all { it.isLetterOrDigit() || it == '-' }) { "Invalid secret name" }
        return File(directory, "$name.bin")
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(spec) }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "structlens-secrets"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
    }
}
