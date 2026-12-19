package com.lifeos.app.features.notifications.data.repository

import com.lifeos.app.core.network.AuthTokenProvider
import com.lifeos.app.core.network.HttpClientFactory
import com.lifeos.app.core.storage.PreferencesStorage
import com.lifeos.app.features.notifications.data.local.PushDeviceLocalDataSource
import com.lifeos.app.features.notifications.data.remote.NotificationsRemoteDataSource
import com.lifeos.app.features.notifications.domain.model.PushPlatform
import com.lifeos.app.features.notifications.domain.model.PushRegistrationResult
import com.lifeos.app.features.notifications.domain.repository.PushTokenSource
import com.lifeos.app.testing.InMemoryPreferencesDataStore
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PushDeviceRepositoryImplTest {

    private val requests = mutableListOf<HttpRequestData>()

    /** Lets a test hold a request open (an in-flight PUT) or fail it (offline). */
    private var beforeResponse: suspend (HttpRequestData) -> Unit = {}

    private val engine = MockEngine { request ->
        requests += request
        beforeResponse(request)
        respond(
            """{"data":{"success":true}}""",
            HttpStatusCode.OK,
            headersOf(HttpHeaders.ContentType, "application/json"),
        )
    }

    private val tokenProvider = object : AuthTokenProvider {
        override suspend fun currentAccessToken(): String = "access"
        override suspend fun refreshAccessToken(): String? = null
    }

    private val tokenSource = FakeTokenSource()
    private val local = PushDeviceLocalDataSource(PreferencesStorage(InMemoryPreferencesDataStore()))
    private var signedIn = true

    private val repository = PushDeviceRepositoryImpl(
        tokenSource = tokenSource,
        remoteDataSource = NotificationsRemoteDataSource(
            authenticatedClient = HttpClientFactory.create(engine, tokenProvider),
            unauthenticatedClient = HttpClientFactory.createUnauthenticated(engine),
        ),
        localDataSource = local,
        isSignedIn = { signedIn },
    )

    /** What sign-out does, in its order: clear the session, then mark for unregistering. */
    private suspend fun signOut() {
        signedIn = false
        repository.markForUnregister()
    }

    private fun methods() = requests.map { it.method }

    @Test
    fun register_signedIn_putsTheTokenAndPlatform_withTheAccessToken() = runTest {
        assertEquals(PushRegistrationResult.REGISTERED, repository.register())

        val request = requests.single()
        assertEquals(HttpMethod.Put, request.method)
        assertTrue(request.url.encodedPath.endsWith("api/v1/notifications/devices"))
        assertEquals("Bearer access", request.headers[HttpHeaders.Authorization])
        val body = request.jsonBody()
        assertEquals("fcm-token-1", body["token"])
        assertEquals("ANDROID", body["platform"])
        assertEquals("fcm-token-1", local.registeredToken())
    }

    @Test
    fun register_signedOut_orWithoutAToken_sendsNothing() = runTest {
        signedIn = false
        assertEquals(PushRegistrationResult.NOT_NEEDED, repository.register())
        signedIn = true
        tokenSource.token = null
        // Push works here, the token just can't be read yet: worth retrying.
        assertEquals(PushRegistrationResult.FAILED, repository.register())
        tokenSource.isAvailable = false
        assertEquals(PushRegistrationResult.NOT_NEEDED, repository.register())

        assertTrue(requests.isEmpty())
    }

    @Test
    fun signOut_deletesTheRegisteredToken_withoutAnAccessToken() = runTest {
        repository.register()
        signOut()
        repository.flushPendingUnregister()

        assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete), methods())
        val delete = requests.last()
        assertNull(delete.headers[HttpHeaders.Authorization])
        assertEquals("fcm-token-1", delete.jsonBody()["token"])
        assertNull(local.pendingUnregisterToken())
        assertNull(local.registeredToken())
    }

    @Test
    fun aFailedDelete_staysPending_andIsRetriedLater() = runTest {
        repository.register()
        signOut()
        beforeResponse = { if (it.method == HttpMethod.Delete) throw IllegalStateException("offline") }
        repository.flushPendingUnregister()
        assertEquals("fcm-token-1", local.pendingUnregisterToken())

        beforeResponse = {}
        repository.flushPendingUnregister()

        assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete, HttpMethod.Delete), methods())
        assertNull(local.pendingUnregisterToken())
    }

    /** Offline sign-out, then signing in again on the same phone: the old DELETE must not remove the new registration. */
    @Test
    fun signingInAgain_cancelsThePendingDelete_soARetryCantRemoveTheNewRegistration() = runTest {
        repository.register()
        signOut()
        beforeResponse = { if (it.method == HttpMethod.Delete) throw IllegalStateException("offline") }
        repository.flushPendingUnregister()
        beforeResponse = {}

        signedIn = true
        repository.register()
        repository.flushPendingUnregister() // e.g. the retry at the next app start

        assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete, HttpMethod.Put), methods())
        assertNull(local.pendingUnregisterToken())
        assertEquals("fcm-token-1", local.registeredToken())
    }

    /** A PUT still in flight at sign-out completes first; the DELETE queued behind it removes the device again. */
    @Test
    fun aRegistrationInFlightAtSignOut_isFollowedByTheDelete() = runTest {
        val putStarted = CompletableDeferred<Unit>()
        val releasePut = CompletableDeferred<Unit>()
        beforeResponse = {
            if (it.method == HttpMethod.Put) {
                putStarted.complete(Unit)
                releasePut.await()
            }
        }

        val registration = launch { repository.register() }
        putStarted.await()
        signOut()
        val unregistration = launch { repository.flushPendingUnregister() }
        releasePut.complete(Unit)
        registration.join()
        unregistration.join()

        assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete), methods())
        assertNull(local.pendingUnregisterToken())
    }

    /** The very first registration (nothing saved yet) still gets unregistered if sign-out lands while it runs. */
    @Test
    fun signOutWhileTheFirstRegistrationReadsItsToken_registersNothing() = runTest {
        val releaseToken = CompletableDeferred<Unit>()
        tokenSource.beforeToken = { releaseToken.await() }

        val registration = launch { repository.register() }
        testScheduler.runCurrent()
        signOut()
        releaseToken.complete(Unit)
        registration.join()
        repository.flushPendingUnregister()

        assertTrue(requests.isEmpty())
    }

    @Test
    fun aRegistrationQueuedBehindTheSignOut_sendsNothing() = runTest {
        repository.register()
        signOut()
        val deleteStarted = CompletableDeferred<Unit>()
        val releaseDelete = CompletableDeferred<Unit>()
        beforeResponse = {
            if (it.method == HttpMethod.Delete) {
                deleteStarted.complete(Unit)
                releaseDelete.await()
            }
        }

        val unregistration = launch { repository.flushPendingUnregister() }
        deleteStarted.await()
        val lateRegistration = launch { repository.register() } // e.g. a token refresh right after sign-out
        releaseDelete.complete(Unit)
        unregistration.join()
        lateRegistration.join()

        assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete), methods())
    }

    @Test
    fun aFailedRegistration_neverThrows() = runTest {
        beforeResponse = { throw IllegalStateException("offline") }

        assertEquals(PushRegistrationResult.FAILED, repository.register())

        assertEquals(listOf(HttpMethod.Put), methods())
    }

    private fun HttpRequestData.jsonBody(): Map<String, String> {
        val text = (body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
        return Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }
    }

    private class FakeTokenSource : PushTokenSource {
        var token: String? = "fcm-token-1"
        var beforeToken: suspend () -> Unit = {}
        override val platform = PushPlatform.ANDROID
        override var isAvailable = true
        override suspend fun currentToken(): String? {
            beforeToken()
            return token
        }
    }
}
