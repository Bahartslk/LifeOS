package com.lifeos.app.features.auth.data.local

import com.lifeos.app.core.storage.PlainSecretCipher
import com.lifeos.app.core.storage.PreferencesStorage
import com.lifeos.app.core.storage.SecretCipher
import com.lifeos.app.features.auth.domain.model.AuthSession
import com.lifeos.app.features.auth.domain.model.AuthUser
import com.lifeos.app.testing.InMemoryPreferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** How the session's tokens are stored, and what happens to tokens an older version stored readable. */
class AuthTokenLocalDataSourceTest {

    private val preferences = PreferencesStorage(InMemoryPreferencesDataStore())
    private val cipher = ReversingCipher()
    private val dataSource = AuthTokenLocalDataSource(preferences, cipher)
    private val session = AuthSession("access-1", "refresh-1", AuthUser("deniz@example.com", "Deniz"))

    @Test
    fun savedTokens_areNeverStoredReadable_andComeBack() = runTest {
        dataSource.saveSession(session)

        assertEquals("sealed:1-ssecca", stored("auth_access_token"))
        assertEquals("sealed:1-hserfer", stored("auth_refresh_token"))
        assertEquals(session, dataSource.getSession())

        dataSource.saveTokens("access-2", "refresh-2")

        assertEquals("sealed:2-ssecca", stored("auth_access_token"))
        assertEquals("sealed:2-hserfer", stored("auth_refresh_token"))
        assertEquals("access-2" to "refresh-2", dataSource.getSession()?.let { it.accessToken to it.refreshToken })
    }

    @Test
    fun aSessionFromAnOlderVersion_staysOpen_andIsProtectedOnce() = runTest {
        storeReadableSession()

        assertEquals(session, dataSource.getSession())
        assertEquals("sealed:1-ssecca", stored("auth_access_token"))
        assertEquals("sealed:1-hserfer", stored("auth_refresh_token"))

        assertEquals(session, dataSource.getSession())
        assertEquals(2, cipher.protectCount)
    }

    @Test
    fun protectingAnOldToken_neverOverwritesOneSavedMeanwhile() = runTest {
        storeReadableSession()
        cipher.onProtect = {
            cipher.onProtect = {}
            preferences.putString("auth_access_token", "sealed:wen")
        }

        dataSource.getSession()

        assertEquals("sealed:wen", stored("auth_access_token"))
    }

    @Test
    fun ifAnOldTokenCannotBeProtected_theUserStaysSignedIn_andItIsTriedAgain() = runTest {
        storeReadableSession()
        cipher.onProtect = { error("keystore") }

        assertEquals(session, dataSource.getSession())
        assertEquals("access-1", stored("auth_access_token"))

        cipher.onProtect = {}
        assertEquals(session, dataSource.getSession())
        assertEquals("sealed:1-ssecca", stored("auth_access_token"))
    }

    @Test
    fun aNewTokenThatCannotBeProtected_isNotStored() = runTest {
        dataSource.saveSession(session)
        cipher.onProtect = { error("keystore") }

        assertFailsWith<IllegalStateException> { dataSource.saveTokens("access-2", "refresh-2") }

        assertEquals(session, dataSource.getSession())
    }

    @Test
    fun tokensThatCannotBeRead_endTheSession() = runTest {
        dataSource.saveSession(session)
        cipher.canReveal = false

        assertNull(dataSource.getSession())

        listOf("auth_access_token", "auth_refresh_token", "auth_user_email", "auth_user_full_name").forEach {
            assertNull(stored(it), it)
        }
    }

    @Test
    fun withoutAnImplementation_tokensAreStoredAsBefore() = runTest {
        val plain = AuthTokenLocalDataSource(preferences, PlainSecretCipher())

        plain.saveSession(session)

        assertEquals("access-1", stored("auth_access_token"))
        assertEquals("refresh-1", stored("auth_refresh_token"))
        assertEquals(session, plain.getSession())
    }

    /** The four values exactly as versions without encryption wrote them. */
    private suspend fun storeReadableSession() {
        preferences.putString("auth_access_token", session.accessToken)
        preferences.putString("auth_refresh_token", session.refreshToken)
        preferences.putString("auth_user_email", session.user.email)
        preferences.putString("auth_user_full_name", session.user.fullName)
    }

    private suspend fun stored(key: String): String? = preferences.observeString(key).first()

    private class ReversingCipher : SecretCipher {
        var protectCount = 0
        var canReveal = true
        var onProtect: suspend () -> Unit = {}

        override fun isProtected(stored: String) = stored.startsWith("sealed:")

        override suspend fun protect(secret: String): String {
            onProtect()
            protectCount++
            return "sealed:" + secret.reversed()
        }

        override suspend fun reveal(stored: String): String? =
            stored.removePrefix("sealed:").reversed().takeIf { canReveal }
    }
}
