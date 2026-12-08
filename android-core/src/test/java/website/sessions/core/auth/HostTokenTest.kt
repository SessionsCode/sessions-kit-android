package website.sessions.core.auth

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlResponseCache
import website.sessions.core.graphql.execute
import website.sessions.core.graphql.cached
import java.io.File
import java.nio.file.Files
import java.util.Base64

/**
 * A token the host hands in (Sessions Kit's `setAuthToken`) is the host's:
 * never renewed, forgotten locally — token and kept answers, no server call —
 * when it lapses, is refused, or is set to null, and a repeat is a no-op.
 */
class HostTokenTest {
    private class MemoryStore : SessionStore {
        var session: AuthSession? = null
        var owed = listOf<String>()
        override suspend fun current() = session
        override suspend fun save(session: AuthSession) { this.session = session }
        override suspend fun clear() { session = null }
        override suspend fun owedSignOuts() = owed
        override suspend fun setOwedSignOuts(tokens: List<String>) { owed = tokens }
    }

    @kotlinx.serialization.Serializable private data class Vars(val x: Int = 0)
    @kotlinx.serialization.Serializable private data class Data(val name: String? = null)

    private lateinit var directory: File
    private val store = MemoryStore()
    private val requests = mutableListOf<String>()
    private var clock = 1_000_000_000_000L
    private lateinit var client: GraphQlClient
    private lateinit var auth: AuthClient

    private fun jwt(sub: String, expSeconds: Long): String {
        val encode = { part: String -> Base64.getUrlEncoder().withoutPadding().encodeToString(part.toByteArray()) }
        return encode("""{"alg":"HS256"}""") + "." + encode("""{"sub":"$sub","exp":$expSeconds}""") + ".sig"
    }

    @Before fun setUp() {
        directory = Files.createTempDirectory("host-token").toFile()
        val cache = GraphQlResponseCache(directory, now = { clock })
        client = GraphQlClient(
            endpoint = "https://example.test/api/graphql",
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                requests += chain.request().body?.let { body ->
                    val buffer = okio.Buffer()
                    body.writeTo(buffer)
                    buffer.readUtf8()
                }.orEmpty()
                Response.Builder()
                    .request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body("""{"data":{"name":"Pulse"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build(),
            json = Json { ignoreUnknownKeys = true },
            tokenProvider = { auth.token() },
            tokenRefresher = { auth.refreshSession(it) },
            responseCache = cache,
            cacheScope = { store.session?.userId?.raw },
        )
        auth = AuthClient(client, store, now = { clock })
    }

    @After fun tearDown() {
        directory.deleteRecursively()
    }

    private fun keepAnAnswer() = runBlocking {
        client.execute<Vars, Data>("Business", "query Business { name }", Vars(), cacheResponse = true)
        requests.clear()
    }

    private fun kept(): Data? = client.cached<Vars, Data>("Business", Vars())

    @Test fun aHostTokenIsKeptAsItIsWithNoServerCall() = runBlocking {
        val token = jwt("user_1", clock / 1000 + 30)
        val session = auth.adoptToken(token)
        assertNotNull(session)
        assertTrue(store.session!!.hostOwned)
        assertEquals("user_1", store.session!!.userId.raw)
        // Within a minute of `exp`, an own token would renew; the host's is sent as it is.
        assertEquals(token, auth.token())
        assertTrue(requests.isEmpty())
    }

    @Test fun theSameTokenAgainChangesNothing() = runBlocking {
        val token = jwt("user_1", clock / 1000 + 900)
        auth.adoptToken(token)
        keepAnAnswer()
        assertNull(auth.adoptToken(token))
        assertNotNull(kept())
        assertTrue(requests.isEmpty())
    }

    @Test fun anExpiredHostTokenIsForgottenNotRenewed() = runBlocking {
        var forgotten = 0
        auth.onHostSessionForgotten = { forgotten++ }
        auth.adoptToken(jwt("user_1", clock / 1000 + 900))
        clock += 901_000
        assertNull(auth.token())
        assertNull(store.session)
        assertEquals(1, forgotten)
        assertTrue(requests.isEmpty())
    }

    @Test fun aRefusedHostTokenIsForgottenWithItsAnswers() = runBlocking {
        var forgotten = 0
        auth.onHostSessionForgotten = { forgotten++ }
        val token = jwt("user_1", clock / 1000 + 900)
        auth.adoptToken(token)
        keepAnAnswer()
        // What the client does on a 401.
        assertNull(auth.refreshSession(token))
        assertNull(store.session)
        assertNull(kept())
        assertEquals(1, forgotten)
        assertTrue("never renewed: $requests", requests.isEmpty())
    }

    @Test fun nullForgetsLocallyOnly() = runBlocking {
        auth.adoptToken(jwt("user_1", clock / 1000 + 900))
        keepAnAnswer()
        auth.forgetLocally()
        assertNull(store.session)
        assertNull(kept())
        assertTrue(requests.isEmpty())
        assertTrue(store.owed.isEmpty())
    }

    @Test fun signingOutAHostSessionNeverEndsItOnTheServer() = runBlocking {
        auth.adoptToken(jwt("user_1", clock / 1000 + 900))
        auth.signOut()
        assertNull(store.session)
        assertTrue(requests.isEmpty())
        assertTrue(store.owed.isEmpty())
    }

    @Test fun aDifferentTokenReplacesTheSessionAndItsAnswers() = runBlocking {
        auth.adoptToken(jwt("user_1", clock / 1000 + 900))
        keepAnAnswer()
        auth.adoptToken(jwt("user_2", clock / 1000 + 900))
        assertEquals("user_2", store.session!!.userId.raw)
        assertNull(kept())
    }

    @Test fun anOwnSessionStillRenews() = runBlocking {
        // Not host-owned: within a minute of `exp`, token() asks the server for a new one.
        store.session = AuthSession(jwt("user_1", clock / 1000 + 30), website.sessions.core.model.Id("user_1"))
        runCatching { auth.token() }
        assertFalse(requests.isEmpty())
    }

    @Test fun notAJwtIsRefused() {
        val refused = runCatching { runBlocking { auth.adoptToken("opaque") } }.exceptionOrNull()
        assertTrue(refused is AuthException)
        assertNull(store.session)
    }
}
