package com.lifeos.app.features.auth.data.local

import com.lifeos.app.core.storage.PreferencesStorage
import com.lifeos.app.core.storage.SecretCipher
import com.lifeos.app.features.auth.domain.model.AuthSession
import com.lifeos.app.features.auth.domain.model.AuthUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Persists the session locally so Splash can restore it without a network
 * call. Built on the shared [PreferencesStorage] (core infra), per
 * docs/12-project-architecture.md#repository-pattern-backend's mobile
 * equivalent — this class is the only place that knows the specific
 * preference keys for auth tokens.
 *
 * Both tokens go through [cipher], so on Android they are stored encrypted.
 * Tokens an older app version stored as they are get encrypted in place the
 * first time they are read, which also removes the readable copy. Tokens that
 * can't be decrypted end the session: it is cleared and the user signs in again.
 */
class AuthTokenLocalDataSource(
    private val preferencesStorage: PreferencesStorage,
    private val cipher: SecretCipher,
) {

    suspend fun saveSession(session: AuthSession) {
        saveTokens(accessToken = session.accessToken, refreshToken = session.refreshToken)
        preferencesStorage.putString(KEY_USER_EMAIL, session.user.email)
        preferencesStorage.putString(KEY_USER_FULL_NAME, session.user.fullName)
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String) {
        // Both are encrypted before either is written, so a failure leaves the old pair as it was.
        val protectedAccessToken = cipher.protect(accessToken)
        val protectedRefreshToken = cipher.protect(refreshToken)
        preferencesStorage.putString(KEY_ACCESS_TOKEN, protectedAccessToken)
        preferencesStorage.putString(KEY_REFRESH_TOKEN, protectedRefreshToken)
    }

    suspend fun updateFullName(fullName: String) {
        preferencesStorage.putString(KEY_USER_FULL_NAME, fullName)
    }

    suspend fun getSession(): AuthSession? {
        val storedAccessToken = preferencesStorage.observeString(KEY_ACCESS_TOKEN).first()
        val storedRefreshToken = preferencesStorage.observeString(KEY_REFRESH_TOKEN).first()
        val email = preferencesStorage.observeString(KEY_USER_EMAIL).first()
        val fullName = preferencesStorage.observeString(KEY_USER_FULL_NAME).first()

        if (storedAccessToken == null || storedRefreshToken == null || email == null) {
            return null
        }
        val accessToken = readToken(KEY_ACCESS_TOKEN, storedAccessToken)
        val refreshToken = readToken(KEY_REFRESH_TOKEN, storedRefreshToken)
        if (accessToken == null || refreshToken == null) {
            clearSession()
            return null
        }
        return AuthSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            user = AuthUser(email = email, fullName = fullName.orEmpty()),
        )
    }

    /** The token behind [stored]; one that isn't protected yet is protected on the way. */
    private suspend fun readToken(key: String, stored: String): String? {
        if (cipher.isProtected(stored)) return cipher.reveal(stored)
        try {
            preferencesStorage.replaceString(key, expected = stored, value = cipher.protect(stored))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The user stays signed in; the next read tries again.
        }
        return stored
    }

    suspend fun clearSession() {
        preferencesStorage.remove(KEY_ACCESS_TOKEN)
        preferencesStorage.remove(KEY_REFRESH_TOKEN)
        preferencesStorage.remove(KEY_USER_EMAIL)
        preferencesStorage.remove(KEY_USER_FULL_NAME)
    }

    private companion object {
        const val KEY_ACCESS_TOKEN = "auth_access_token"
        const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        const val KEY_USER_EMAIL = "auth_user_email"
        const val KEY_USER_FULL_NAME = "auth_user_full_name"
    }
}
