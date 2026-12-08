package website.sessions.core.graphql

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * [GraphQlResponseCache] through [GraphQlClient]: only an opted-in, error-free
 * answer is kept, it is only ever read back for the viewer it belonged to, it
 * ages out, and sign-out forgets it.
 */
class GraphQlResponseCacheTest {
    @Serializable private data class Vars(val handle: String)
    @Serializable private data class Data(val name: String? = null)

    private lateinit var directory: File
    private var clock = 1_000_000L
    private var viewer: String? = "user-a"
    private var body = """{"data":{"name":"Pulse"}}"""
    private var calls = 0
    /** Runs while a request is on the wire. */
    private var duringRequest: () -> Unit = {}

    @Before fun setUp() {
        directory = Files.createTempDirectory("graphql-cache").toFile()
    }

    @After fun tearDown() {
        directory.deleteRecursively()
    }

    private fun cache() = GraphQlResponseCache(directory, now = { clock })

    /** A client whose every request is answered with [body], no network. */
    private fun client(cache: GraphQlResponseCache) = GraphQlClient(
        endpoint = "https://example.test/api/graphql",
        httpClient = OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            duringRequest()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build(),
        json = Json { ignoreUnknownKeys = true },
        tokenProvider = { "token" },
        responseCache = cache,
        cacheScope = { viewer },
    )

    private fun GraphQlClient.load(cache: Boolean = true, handle: String = "pulse"): Data = runBlocking {
        execute<Vars, Data>("Business", "query Business { name }", Vars(handle), cacheResponse = cache)
    }

    private fun GraphQlClient.kept(handle: String = "pulse", maxAge: Long = GraphQlResponseCache.DEFAULT_MAX_AGE_MILLIS): Data? =
        cached<Vars, Data>("Business", Vars(handle), maxAge)

    @Test fun keepsAnOptedInAnswerForTheSameVariables() {
        val client = client(cache())
        client.load()
        assertEquals("Pulse", client.kept()?.name)
        assertNull(client.kept(handle = "other"))
    }

    @Test fun keepsNothingUnlessAsked() {
        val client = client(cache())
        client.load(cache = false)
        assertNull(client.kept())
    }

    @Test fun keepsNothingFromAnAnswerWithErrors() {
        val client = client(cache())
        body = """{"data":{"name":"Pulse"},"errors":[{"message":"nested field failed"}]}"""
        runBlocking {
            client.execute<Vars, Data>("Business", "query", Vars("pulse"), allowPartialData = true, cacheResponse = true)
        }
        assertNull(client.kept())
    }

    @Test fun readsBackAcrossALaunch() {
        client(cache()).load()
        // A new cache over the same directory: the next launch.
        val relaunched = client(cache())
        assertEquals("Pulse", relaunched.kept()?.name)
        assertEquals(1, calls)
    }

    @Test fun agesOut() {
        val client = client(cache())
        client.load()
        clock += 10_000
        assertEquals("Pulse", client.kept(maxAge = 10_000)?.name)
        clock += 1
        assertNull(client.kept(maxAge = 10_000))
    }

    @Test fun anotherViewerNeverSeesTheFirstOnesAnswers() {
        val cache = cache()
        val client = client(cache)
        client.load()
        viewer = "user-b"
        body = """{"data":{"name":"B's view"}}"""
        client.load()
        assertEquals("B's view", client.kept()?.name)
        // A's answers went when B's scope arrived — on disk too.
        viewer = "user-a"
        assertEquals("user-b", cache.scope)
        assertEquals(1, directory.listFiles { file -> file.name.endsWith(".json") }!!.size)
    }

    @Test fun signOutForgetsEverything() {
        val cache = cache()
        val client = client(cache)
        client.load()
        client.clearResponseCache()
        assertNull(cache.scope)
        assertNull(client.kept())
        assertNull(client(cache()).kept())
    }

    @Test fun anAnswerStillInFlightAtSignOutIsNotWrittenBack() {
        val cache = cache()
        val client = client(cache)
        // The sign-out lands while the request is on the wire.
        duringRequest = { cache.clear() }
        client.load()
        duringRequest = {}
        assertNull(cache.scope)
        assertEquals(0, directory.listFiles { file -> file.name.endsWith(".json") }!!.size)
    }

    @Test fun readsNothingBeforeTheViewerIsKnown() {
        val client = client(cache())
        // Nothing ever noted: the cache can't say whose an entry would be.
        assertNull(client.kept())
    }

    @Test fun keyIgnoresVariableOrder() {
        val json = Json
        val a = json.parseToJsonElement("""{"a":1,"b":{"y":2,"x":3}}""")
        val b = json.parseToJsonElement("""{"b":{"x":3,"y":2},"a":1}""")
        val c = json.parseToJsonElement("""{"a":2,"b":{"x":3,"y":2}}""")
        val key = { v: kotlinx.serialization.json.JsonElement -> GraphQlResponseCache.key("e", "s", "Op", v) }
        assertEquals(key(a), key(b))
        assertNotEquals(key(a), key(c))
    }

    // region cachingResponses / fromResponseCache

    private suspend fun GraphQlClient.business(handle: String = "pulse"): Data =
        execute<Vars, Data>("Business", "query Business { name }", Vars(handle))

    @Test fun aReadInsideCachingResponsesDrawsBackFromTheCache() {
        val client = client(cache())
        assertNull(fromResponseCache { client.business() })
        runBlocking { cachingResponses { client.business() } }
        assertEquals("Pulse", fromResponseCache { client.business() }?.name)
        assertEquals(1, calls)
    }

    @Test fun aReadOutsideCachingResponsesIsNotKept() {
        val client = client(cache())
        runBlocking { client.business() }
        assertNull(fromResponseCache { client.business() })
    }

    @Test fun fromResponseCacheNeverTouchesTheNetwork() {
        val client = client(cache())
        runBlocking { cachingResponses { client.business() } }
        calls = 0
        // Kept under one handle, missed under another: neither is fetched.
        assertEquals("Pulse", fromResponseCache { client.business() }?.name)
        assertNull(fromResponseCache { client.business("other") })
        // A seed that wraps its own fetch in cachingResponses stays cache-only.
        assertNull(fromResponseCache { cachingResponses { client.business("other") } })
        assertEquals(0, calls)
    }

    @Test fun aMutationIsNeverKeptOrAnsweredFromTheCache() {
        val client = client(cache())
        runBlocking {
            cachingResponses { client.execute<Vars, Data>("Rename", "mutation Rename { name }", Vars("pulse")) }
        }
        assertNull(fromResponseCache { client.execute<Vars, Data>("Rename", "mutation Rename { name }", Vars("pulse")) })
    }

    @Test fun workWithNoCachedReadIsNotKept() {
        // A fake or in-memory service never reads the cache: nothing it builds counts as kept.
        assertNull(fromResponseCache { "built without a read" })
    }

    // endregion
}
