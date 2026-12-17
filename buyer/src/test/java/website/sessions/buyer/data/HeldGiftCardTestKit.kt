package website.sessions.buyer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.modules.SerializersModule
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant
import java.util.Collections
import java.util.concurrent.Executors

/**
 * A GraphQL server for the held-gift-card checkout tests: [answer] gives each operation's `data`
 * JSON by name (null answers `{"data":null}`), and every request is kept to read back.
 */
class HeldGiftCardTestServer(private val answer: (name: String, variables: JsonObject) -> String?) : Interceptor {
    val calls: MutableList<Pair<String, JsonObject>> = Collections.synchronizedList(mutableListOf())

    fun calls(name: String): List<JsonObject> = synchronized(calls) { calls.filter { it.first == name }.map { it.second } }

    override fun intercept(chain: Interceptor.Chain): Response {
        val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
        val request = Json.parseToJsonElement(body).jsonObject
        val name = request["operationName"]?.jsonPrimitive?.content.orEmpty()
        val variables = request["variables"] as? JsonObject ?: JsonObject(emptyMap())
        calls += name to variables
        val payload = answer(name, variables)?.let { """{"data":$it}""" } ?: """{"data":null}"""
        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("")
            .body(payload.toResponseBody("application/json".toMediaType()))
            .build()
    }

    fun client(): GraphQlClient = GraphQlClient(
        endpoint = "https://example.test/api/graphql",
        httpClient = OkHttpClient.Builder().addInterceptor(this).build(),
        json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
            coerceInputValues = true
            serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
        },
        tokenProvider = { null },
    )

    companion object {
        /** `Me.entitlements` holding one live gift card at business `b`. */
        fun heldGiftCards(balance: Int, code: String = "TL3F-73JH-R4N2-32J4", business: String = "b") = """
            {"me":{"entitlements":[
              {"id":"gc1","kind":"giftCard","status":"active","balanceRemaining":$balance,"giftCardCode":"$code","createdAt":"2026-11-01T00:00:00Z","owner":{"business":{"id":"$business"}}}
            ]}}
        """.trimIndent()
    }
}

/** A main dispatcher of its own, so view models launch on a thread the test can wait on. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestMain {
    private val thread = Executors.newSingleThreadExecutor()
    private val main = thread.asCoroutineDispatcher()

    fun start() = Dispatchers.setMain(main)

    fun stop() {
        Dispatchers.resetMain()
        thread.shutdown()
    }

    fun <T> on(block: () -> T): T = runBlocking(main) { block() }

    fun <T> onSuspending(block: suspend () -> T): T = runBlocking(main) { block() }

    fun eventually(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!on(condition)) {
            check(System.currentTimeMillis() < deadline) { "never: $what" }
            Thread.sleep(10)
        }
    }
}
