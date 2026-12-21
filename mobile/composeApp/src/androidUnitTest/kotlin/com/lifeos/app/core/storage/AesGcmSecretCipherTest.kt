package com.lifeos.app.core.storage

import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The real AES-GCM code with an ordinary JVM key in place of the Android Keystore's. */
class AesGcmSecretCipherTest {

    private val keys = InMemoryKeys()
    private val cipher = AesGcmSecretCipher(keys)
    private val token = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1In0.c2ln-_"

    @Test
    fun aProtectedToken_isUnreadable_andComesBack() = runTest {
        val stored = cipher.protect(token)

        assertTrue(cipher.isProtected(stored))
        assertFalse(token in stored)
        assertEquals(token, cipher.reveal(stored))
    }

    @Test
    fun aReadableToken_isRecognised() = assertFalse(cipher.isProtected(token))

    @Test
    fun theSameToken_isNeverStoredTheSameWay_andUsesOneKey() = runTest {
        assertNotEquals(cipher.protect(token), cipher.protect(token))
        assertEquals(1, keys.createCount)
    }

    @Test
    fun aChangedOrDamagedValue_isRejected() = runTest {
        val stored = cipher.protect(token)
        val last = stored.lastIndex - 3
        val changed = stored.replaceRange(last, last + 1, if (stored[last] == 'A') "B" else "A")

        assertNull(cipher.reveal(changed))
        assertNull(cipher.reveal(stored.take(20)))
        assertNull(cipher.reveal("aesgcm1:"))
        assertNull(cipher.reveal("aesgcm1:%%%"))
    }

    @Test
    fun withoutItsKey_theValueCannotBeRead_andNoKeyIsMade() = runTest {
        val stored = cipher.protect(token)

        keys.key = null
        assertNull(cipher.reveal(stored))
        assertNull(keys.key)

        keys.create()
        assertNull(cipher.reveal(stored))
    }

    @Test
    fun anUnusableKey_isReplacedWhenSaving() = runTest {
        keys.key = SecretKeySpec(ByteArray(5), "AES")

        assertEquals(token, cipher.reveal(cipher.protect(token)))
        assertEquals(1, keys.createCount)
    }

    private class InMemoryKeys : SecretKeySource {
        var key: SecretKey? = null
        var createCount = 0

        override fun find(): SecretKey? = key

        override fun create(): SecretKey {
            createCount++
            return KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { key = it }
        }
    }
}
