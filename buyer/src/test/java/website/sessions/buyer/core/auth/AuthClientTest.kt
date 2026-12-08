package website.sessions.core.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlException
import website.sessions.core.model.Id
import java.io.IOException
import java.util.Base64

/** Renewing the session token, and ending it on the server at sign-out. */
class AuthClientTest {
    private class MemoryStore(@Volatile var session: AuthSession?) : SessionStore {
        override suspend fun current() = session
        override suspend fun save(session: AuthSession) { this.session = session }
        override suspend fun clear() { session = null }
        @Volatile var owed: List<String> = emptyList()
        override suspend fun owedSignOuts() = owed
        override suspend fun setOwedSignOuts(tokens: List<String>) { owed = tokens }
    }

    /** One request the fake server saw. */
    private data class Sent(val operation: String, val authorization: String?, val token: String?)

    /**
     * Answers `RefreshSession` and `SignOut` from [refresh] / [signOut], which
     * return the HTTP status and the `data` JSON (or throw to drop the call).
     */
    private class FakeServer(
        val refresh: (token: String) -> Pair<Int, String>,
        val signOut: (authorization: String?) -> Pair<Int, String> = { 200 to """{"signOut":{"errors":[]}}""" },
    ) : Interceptor {
        val sent = mutableListOf<Sent>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val body = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
            val json = Json.parseToJsonElement(body).jsonObject
            val operation = json["operationName"]!!.jsonPrimitive.content
            val authorization = request.header("Authorization")
            val token = (json["variables"] as? kotlinx.serialization.json.JsonObject)?.get("token")?.jsonPrimitive?.content
            sent += Sent(operation, authorization, token)

            val (code, data) = when (operation) {
                "RefreshSession" -> refresh(token!!)
                "SignOut" -> signOut(authorization)
                else -> error("unexpected $operation")
            }
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body("""{"data":$data}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun renewed(token: String) = 200 to """{"refreshSession":{"token":"$token","errors":[]}}"""
    private val refused = 200 to """{"refreshSession":{"token":null,"errors":[{"field":"$.token","message":"Your session has ended. Sign in again."}]}}"""

    private fun jwt(expiresAtSeconds: Long, id: String = "a"): String {
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"usr_1","exp":$expiresAtSeconds,"n":"$id"}""".toByteArray())
        return "header.$payload.signature"
    }

    private val user = Id("usr_1")

    private fun setUp(
        server: FakeServer,
        token: String,
        nowMillis: Long = 1_000_000_000L,
    ): Pair<AuthClient, MemoryStore> {
        val store = MemoryStore(AuthSession(token = token, userId = user))
        lateinit var auth: AuthClient
        val client = GraphQlClient(
            endpoint = "https://go.sessions.website/api/graphql",
            httpClient = OkHttpClient.Builder().addInterceptor(server).build(),
            json = Json { ignoreUnknownKeys = true },
            tokenProvider = { auth.token() },
            tokenRefresher = { auth.refreshSession(it) },
        )
        auth = AuthClient(client, store, now = { nowMillis })
        return auth to store
    }

    @Test fun renewsAndKeepsTheNewToken() = runBlocking {
        val server = FakeServer(refresh = { renewed("fresh") })
        val (auth, store) = setUp(server, "lapsed")

        assertEquals("fresh", auth.refreshSession("lapsed"))
        assertEquals("fresh", store.session?.token)
        assertEquals(listOf(Sent("RefreshSession", null, "lapsed")), server.sent)
    }

    @Test fun renewsOnceForRequestsThatLapsedTogether() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val server = FakeServer(refresh = { runBlocking { gate.await() }; renewed("fresh") })
        val (auth, _) = setUp(server, "lapsed")

        val first = async(kotlinx.coroutines.Dispatchers.IO) { auth.refreshSession("lapsed") }
        val second = async(kotlinx.coroutines.Dispatchers.IO) { auth.refreshSession("lapsed") }
        gate.complete(Unit)

        assertEquals("fresh", first.await())
        assertEquals("fresh", second.await())
        assertEquals(1, server.sent.size)
    }

    @Test fun forgetsTheSessionWhenTheServerRefusesIt() = runBlocking {
        val server = FakeServer(refresh = { refused })
        val (auth, store) = setUp(server, "lapsed")

        assertNull(auth.refreshSession("lapsed"))
        assertNull(store.session)
    }

    @Test fun keepsTheSessionWhenTheNetworkFails() {
        val server = FakeServer(refresh = { throw IOException("offline") })
        val (auth, store) = setUp(server, "lapsed")

        assertThrows(GraphQlException.Transport::class.java) {
            runBlocking { auth.refreshSession("lapsed") }
        }
        assertEquals("lapsed", runBlocking { store.current() }?.token)
    }

    @Test fun retriesARenewalWhoseResponseWasLost() = runBlocking {
        // The first answer never arrives, though the server may have rotated:
        // asking again right away is inside its grace window.
        var calls = 0
        val server = FakeServer(refresh = { if (calls++ == 0) throw IOException("dropped") else renewed("fresh") })
        val (auth, store) = setUp(server, "lapsed")

        assertEquals("fresh", auth.refreshSession("lapsed"))
        assertEquals("fresh", store.session?.token)
        assertEquals(2, server.sent.size)
    }

    @Test fun renewsAheadOfExpiry() = runBlocking {
        val now = 1_000_000_000L
        val soon = jwt(expiresAtSeconds = now / 1000 + 30)
        val server = FakeServer(refresh = { renewed("fresh") })
        val (auth, _) = setUp(server, soon, nowMillis = now)

        assertEquals("fresh", auth.token())
    }

    @Test fun sendsAGoodTokenAsItIs() = runBlocking {
        val now = 1_000_000_000L
        val later = jwt(expiresAtSeconds = now / 1000 + 10 * 60)
        val server = FakeServer(refresh = { error("not due") })
        val (auth, _) = setUp(server, later, nowMillis = now)

        assertEquals(later, auth.token())
        assertEquals(emptyList<Sent>(), server.sent)
    }

    @Test fun sendsTheCurrentTokenWhenARenewalAheadOfExpiryCantConnect() = runBlocking {
        val now = 1_000_000_000L
        val soon = jwt(expiresAtSeconds = now / 1000 + 30)
        val server = FakeServer(refresh = { throw IOException("offline") })
        val (auth, _) = setUp(server, soon, nowMillis = now)

        assertEquals(soon, auth.token())
    }

    @Test fun sendsTheLapsedTokenOnceARenewalAheadOfExpiryIsRefused() = runBlocking {
        // Not nothing: a request sent with no credential would run as a guest.
        val now = 1_000_000_000L
        val soon = jwt(expiresAtSeconds = now / 1000 + 30)
        val server = FakeServer(refresh = { refused })
        val (auth, store) = setUp(server, soon, nowMillis = now)

        assertEquals(soon, auth.token())
        assertNull(store.session)
        assertNull(auth.refreshSession(soon))
        assertEquals(1, server.sent.size)
    }

    @Test fun aSignInDuringARenewalWins() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val server = FakeServer(refresh = {
            started.complete(Unit)
            runBlocking { gate.await() }
            renewed("old-account-renewed")
        })
        val (auth, store) = setUp(server, "lapsed")

        val renewing = async(kotlinx.coroutines.Dispatchers.IO) { auth.refreshSession("lapsed") }
        started.await()
        store.save(AuthSession(token = "other-account", userId = Id("usr_2")))
        gate.complete(Unit)

        assertEquals("other-account", renewing.await())
        assertEquals(Id("usr_2"), store.session?.userId)
    }

    @Test fun signOutEndsTheSessionOnTheServer() = runBlocking {
        val server = FakeServer(refresh = { error("not needed") })
        val (auth, store) = setUp(server, "current")

        auth.signOut()

        assertNull(store.session)
        assertEquals(listOf(Sent("SignOut", "Bearer current", null)), server.sent)
    }

    @Test fun signOutRenewsALapsedTokenToEndItsSession() = runBlocking {
        val server = FakeServer(
            refresh = { renewed("fresh") },
            signOut = { if (it == "Bearer fresh") 200 to """{"signOut":{"errors":[]}}""" else 401 to "null" },
        )
        val (auth, store) = setUp(server, "lapsed")

        auth.signOut()

        assertNull(store.session)
        assertEquals(
            listOf(
                Sent("SignOut", "Bearer lapsed", null),
                Sent("RefreshSession", null, "lapsed"),
                Sent("SignOut", "Bearer fresh", null),
            ),
            server.sent,
        )
    }

    @Test fun signOutStillForgetsTheSessionOffline() = runBlocking {
        val server = FakeServer(refresh = { throw IOException("offline") }, signOut = { throw IOException("offline") })
        val (auth, store) = setUp(server, "current")

        auth.signOut()

        assertNull(store.session)
        // …and owes the server its sign-out, apart from the session.
        assertEquals(listOf("current"), store.owed)
    }

    // Owed sign-outs

    private val signedOut = 200 to """{"signOut":{"errors":[]}}"""

    /** A signed-out client owing the server [owed]. */
    private fun owing(server: FakeServer, vararg owed: String): Pair<AuthClient, MemoryStore> {
        val (auth, store) = setUp(server, "unused")
        store.session = null
        store.owed = owed.toList()
        return auth to store
    }

    @Test fun aSignInAfterAnOfflineSignOutKeepsItOwed() = runBlocking {
        val server = FakeServer(refresh = { throw IOException("offline") }, signOut = { throw IOException("offline") })
        val (auth, store) = setUp(server, "current")

        auth.signOut()
        store.save(AuthSession(token = "next", userId = user))

        assertEquals(listOf("current"), store.owed)
    }

    @Test fun aSignOutIsOwedUntilTheServerAnswers() = runBlocking {
        // So one cut off part way — the app closed, the scope cancelled — is
        // still ended at the next launch.
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val server = FakeServer(refresh = { error("not needed") }, signOut = {
            started.complete(Unit)
            runBlocking { gate.await() }
            signedOut
        })
        val (auth, store) = setUp(server, "current")

        val signingOut = async(kotlinx.coroutines.Dispatchers.IO) { auth.signOut() }
        started.await()
        assertEquals(listOf("current"), store.owed)
        gate.complete(Unit)
        signingOut.await()

        assertEquals(emptyList<String>(), store.owed)
    }

    @Test fun settlingEndsAnOwedSignOut() = runBlocking {
        val server = FakeServer(refresh = { error("not needed") })
        val (auth, store) = owing(server, "owed")

        auth.settleOwedSignOuts()

        assertEquals(emptyList<String>(), store.owed)
        assertEquals(listOf(Sent("SignOut", "Bearer owed", null)), server.sent)
    }

    @Test fun settlingOfflineKeepsTheSignOutOwed() = runBlocking {
        val server = FakeServer(refresh = { throw IOException("offline") }, signOut = { throw IOException("offline") })
        val (auth, store) = owing(server, "first", "second")

        auth.settleOwedSignOuts()

        assertEquals(listOf("first", "second"), store.owed)
        // Offline once is offline for the rest: one try, not one per token.
        assertEquals(listOf("Bearer first"), server.sent.map { it.authorization })
    }

    @Test fun settlingEndsEveryOwedSignOutTheServerAnswers() = runBlocking {
        val server = FakeServer(refresh = { error("not needed") })
        val (auth, store) = owing(server, "first", "second")

        auth.settleOwedSignOuts()

        assertEquals(emptyList<String>(), store.owed)
        assertEquals(listOf("Bearer first", "Bearer second"), server.sent.map { it.authorization })
    }

    @Test fun settlingKeepsWhatWentOfflineAfterTheFirst() = runBlocking {
        val server = FakeServer(
            refresh = { error("not needed") },
            signOut = { if (it == "Bearer first") signedOut else throw IOException("offline") },
        )
        val (auth, store) = owing(server, "first", "second", "third")

        auth.settleOwedSignOuts()

        assertEquals(listOf("second", "third"), store.owed)
    }

    @Test fun onlyTheServersConfirmationEndsAnOwedSignOut() = runBlocking {
        // A server outage, an edge challenge, a captive portal's page, or a
        // sign-out the server answered with an error: none says it's over.
        val answers = listOf(
            503 to "null",
            429 to "null",
            403 to "null",
            400 to "null",
            200 to "null",
            200 to """{"signOut":{"errors":[{"message":"Couldn't sign out"}]}}""",
        )
        for (answer in answers) {
            val server = FakeServer(refresh = { error("not needed") }, signOut = { answer })
            val (auth, store) = owing(server, "owed")

            auth.settleOwedSignOuts()

            assertEquals("$answer", listOf("owed"), store.owed)
        }
    }

    @Test fun aSignOutTheServerWontConfirmDoesntHoldUpTheRest() = runBlocking {
        val server = FakeServer(
            refresh = { error("not needed") },
            signOut = { if (it == "Bearer stuck") 403 to "null" else signedOut },
        )
        val (auth, store) = owing(server, "stuck", "next")

        auth.settleOwedSignOuts()

        assertEquals(listOf("stuck"), store.owed)
        assertEquals(listOf("Bearer stuck", "Bearer next"), server.sent.map { it.authorization })
    }

    @Test fun twoSettlesAtOnceEndEachSignOutOnce() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val server = FakeServer(refresh = { error("not needed") }, signOut = {
            started.complete(Unit)
            runBlocking { gate.await() }
            signedOut
        })
        val (auth, store) = owing(server, "owed")

        val first = async(kotlinx.coroutines.Dispatchers.IO) { auth.settleOwedSignOuts() }
        started.await()
        val second = async(kotlinx.coroutines.Dispatchers.IO) { auth.settleOwedSignOuts() }
        second.await()
        gate.complete(Unit)
        first.await()

        assertEquals(emptyList<String>(), store.owed)
        assertEquals(1, server.sent.size)
    }

    @Test fun settlingForgetsASessionTheServerAlreadyEnded() = runBlocking {
        val server = FakeServer(refresh = { refused }, signOut = { 401 to "null" })
        val (auth, store) = owing(server, "owed")

        auth.settleOwedSignOuts()

        assertEquals(emptyList<String>(), store.owed)
        assertEquals(listOf("SignOut", "RefreshSession"), server.sent.map { it.operation })
    }

    @Test fun settlingKeepsALapsedSignOutWhoseRenewalFails() = runBlocking {
        // The server no longer reads "owed" (401), and the renewal that would
        // end it never got an answer: the session may still be renewable, so
        // it stays owed rather than counting as ended.
        for (refresh in listOf<() -> Pair<Int, String>>({ throw IOException("offline") }, { 503 to "null" })) {
            val server = FakeServer(refresh = { refresh() }, signOut = { 401 to "null" })
            val (auth, store) = owing(server, "owed")

            auth.settleOwedSignOuts()

            assertEquals(listOf("owed"), store.owed)
            assertEquals(listOf("SignOut", "RefreshSession"), server.sent.map { it.operation }.distinct())
        }
    }

    @Test fun settlingOwesTheRenewalWhenOnlyTheRenewalGotThrough() = runBlocking {
        // The renewal rotated the session, so "owed" is spent: it's the
        // renewed token that still needs ending.
        val server = FakeServer(
            refresh = { renewed("fresh") },
            signOut = { if (it == "Bearer fresh") throw IOException("offline") else 401 to "null" },
        )
        val (auth, store) = owing(server, "owed")

        auth.settleOwedSignOuts()

        assertEquals(listOf("fresh"), store.owed)
    }

    @Test fun aSignOutThatGetsThroughSettlesEarlierOnes() = runBlocking {
        val server = FakeServer(refresh = { error("not needed") })
        val (auth, store) = setUp(server, "current")
        store.owed = listOf("earlier")

        auth.signOut()

        assertEquals(emptyList<String>(), store.owed)
        assertEquals(listOf("Bearer current", "Bearer earlier"), server.sent.map { it.authorization })
    }

    @Test fun keepsOnlyTheNewestOwedSignOuts() = runBlocking {
        val server = FakeServer(refresh = { throw IOException("offline") }, signOut = { throw IOException("offline") })
        val (auth, store) = setUp(server, "newest")
        val older = (0 until 10).map { "older-$it" }
        store.owed = older

        auth.signOut()

        assertEquals(older.drop(1) + "newest", store.owed)
    }
}
