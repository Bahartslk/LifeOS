package com.lifeos.app.core.storage

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where [AesGcmSecretCipher]'s key lives. */
interface SecretKeySource {
    /** The existing key, or `null` when there is none. */
    fun find(): SecretKey?

    /** Makes a new key, replacing an existing one. */
    fun create(): SecretKey
}

/**
 * AES-GCM. A protected value is [PREFIX] + Base64(IV + ciphertext with its
 * tag); the prefix tells it from a token an older app version stored as it
 * is, which never contains a colon. The provider picks a fresh IV each time.
 */
class AesGcmSecretCipher(private val keys: SecretKeySource) : SecretCipher {

    override fun isProtected(stored: String): Boolean = stored.startsWith(PREFIX)

    override suspend fun protect(secret: String): String = withContext(Dispatchers.IO) {
        val payload = try {
            encrypt(keys.find() ?: keys.create(), secret)
        } catch (e: Exception) {
            // The stored key can't be used any more (a broken Keystore also throws runtime
            // exceptions); whatever it protected is lost anyway.
            encrypt(keys.create(), secret)
        }
        PREFIX + Base64.getEncoder().encodeToString(payload)
    }

    /**
     * Every failure means the same thing to the caller, so all of them give
     * `null`: a missing key, a broken Keystore, damaged data.
     */
    override suspend fun reveal(stored: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val payload = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                requireNotNull(keys.find()) { "No key" },
                GCMParameterSpec(TAG_LENGTH_BITS, payload, 0, IV_LENGTH_BYTES),
            )
            cipher.doFinal(payload, IV_LENGTH_BYTES, payload.size - IV_LENGTH_BYTES).decodeToString()
        }.getOrNull()
    }

    private fun encrypt(key: SecretKey, secret: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv + cipher.doFinal(secret.encodeToByteArray())
    }

    private companion object {
        const val PREFIX = "aesgcm1:"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH_BYTES = 12
        const val TAG_LENGTH_BITS = 128
    }
}
