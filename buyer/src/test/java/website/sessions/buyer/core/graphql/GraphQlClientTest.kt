package website.sessions.core.graphql

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Renewing a lapsed session token on a 401, then sending the request again. */
class GraphQlClientTest {
    @Serializable private class NoVars
    @Serializable private data class Data(val ok: Boolean)

    /** Answers each request from [respond] and records the `Authorization` it carried. */
    private class FakeServer(private val respond: (authorization: String?) -> Int) : Interceptor {
        val authorizations = mutableListOf<String?>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val authorization = chain.request().header("Authorization")
            authorizations += authorization
            val code = respond(authorization)
            val body = if (code == 200) """{"data":{"ok":true}}""" else """{"errors":[]}"""
            return Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun client(
        server: FakeServer,
        token: String?,
        refresher: (suspend (String) -> String?)?,
    ) = GraphQlClient(
        endpoint = "https://go.sessions.website/api/graphql",
        httpClient = OkHttpClient.Builder().addInterceptor(server).build(),
        json = Json { ignoreUnknownKeys = true },
        tokenProvider = { token },
        tokenRefresher = refresher,
    )

    @Test fun renewsALapsedTokenAndSendsTheRequestAgain() = runBlocking {
        val server = FakeServer { if (it == "Bearer fresh") 200 else 401 }
        val refreshed = mutableListOf<String>()
        val client = client(server, "lapsed") { rejected ->
            refreshed += rejected
            "fresh"
        }

        val data: Data = client.execute("Op", "query Op { ok }", NoVars())

        assertEquals(Data(ok = true), data)
        assertEquals(listOf("lapsed"), refreshed)
        assertEquals(listOf("Bearer lapsed", "Bearer fresh"), server.authorizations)
    }

    @Test fun failsUnauthorizedWhenTheSessionCantBeRenewed() {
        val server = FakeServer { 401 }
        val client = client(server, "lapsed") { null }

        assertThrows(GraphQlException.Unauthorized::class.java) {
            runBlocking { client.execute<NoVars, Data>("Op", "query Op { ok }", NoVars()) }
        }
        assertEquals(listOf<String?>("Bearer lapsed"), server.authorizations)
    }

    @Test fun triesTheRenewedTokenOnlyOnce() {
        val server = FakeServer { 401 }
        var refreshes = 0
        val client = client(server, "lapsed") { refreshes++; "fresh" }

        assertThrows(GraphQlException.Unauthorized::class.java) {
            runBlocking { client.execute<NoVars, Data>("Op", "query Op { ok }", NoVars()) }
        }
        assertEquals(1, refreshes)
        assertEquals(listOf<String?>("Bearer lapsed", "Bearer fresh"), server.authorizations)
    }

    @Test fun aRenewalThatCantReachTheServerFailsAsANetworkErrorNotASignOut() {
        val server = FakeServer { 401 }
        val client = client(server, "lapsed") {
            throw GraphQlException.Transport(java.io.IOException("offline"))
        }

        assertThrows(GraphQlException.Transport::class.java) {
            runBlocking { client.execute<NoVars, Data>("Op", "query Op { ok }", NoVars()) }
        }
        assertEquals(listOf<String?>("Bearer lapsed"), server.authorizations)
    }

    @Test fun neverRenewsAnExplicitTokenOrAnAnonymousRequest() {
        val server = FakeServer { 401 }
        var refreshes = 0
        val client = client(server, "stored") { refreshes++; "fresh" }

        for (credential in listOf(GraphQlClient.Credential.Token("given"), GraphQlClient.Credential.None)) {
            assertThrows(GraphQlException.Unauthorized::class.java) {
                runBlocking {
                    client.execute<NoVars, Data>("Op", "query Op { ok }", NoVars(), credential = credential)
                }
            }
        }
        assertEquals(0, refreshes)
        assertEquals(listOf("Bearer given", null), server.authorizations)
    }

    @Test fun sendsNoAuthorizationWhenSignedOut() = runBlocking {
        val server = FakeServer { 200 }
        val client = client(server, null) { error("nothing to renew") }

        client.execute<NoVars, Data>("Op", "query Op { ok }", NoVars())

        assertNull(server.authorizations.single())
    }
}
