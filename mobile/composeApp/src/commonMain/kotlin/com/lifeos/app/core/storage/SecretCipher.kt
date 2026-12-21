package com.lifeos.app.core.storage

/**
 * Protects a secret before it is written to [PreferencesStorage]. Android
 * encrypts with a key that never leaves the Android Keystore; iOS has no
 * implementation yet and stores the value as it is ([PlainSecretCipher]).
 * Bound per platform in `core/di/PlatformModule.kt`.
 */
interface SecretCipher {
    /** Whether [stored] is already in this cipher's form; `false` for a value an older app version saved unprotected. */
    fun isProtected(stored: String): Boolean

    /** Throws when the platform can't protect the value; it must then not be stored. */
    suspend fun protect(secret: String): String

    /** The secret, or `null` when it can't be read back (the key is gone or the value is damaged). */
    suspend fun reveal(stored: String): String?
}

/** Stores secrets as they are, for a platform without an implementation. */
class PlainSecretCipher : SecretCipher {
    override fun isProtected(stored: String): Boolean = true
    override suspend fun protect(secret: String): String = secret
    override suspend fun reveal(stored: String): String = stored
}
