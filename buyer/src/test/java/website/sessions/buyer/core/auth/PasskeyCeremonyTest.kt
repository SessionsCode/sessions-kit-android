package website.sessions.core.auth

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.core.graphql.GraphQlClient
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import java.util.Collections

/**
 * Passkey sign-in over real loopback HTTP, so OkHttp's cookie handling runs as
 * it does in the apps: `startPasskeySignIn` sets the `pkc` challenge cookie,
 * and `finishPasskeySignIn` only succeeds when it comes back — then also sets
 * an `auth` cookie, as the server does when it mints a session.
 */
class PasskeyCeremonyTest {
    private class MemoryStore(@Volatile var session: AuthSession? = null) : SessionStore {
        override suspend fun current() = session
        override suspend fun save(session: AuthSession) { this.session = session }
        override suspend fun clear() { session = null }
        @Volatile var owed: List<String> = emptyList()
        override suspend fun owedSignOuts() = owed
        override suspend fun setOwedSignOuts(tokens: List<String>) { owed = tokens }
    }

    /** One request the server saw. */
    private data class Received(val target: String, val operation: String, val cookie: String?)

    private val received: MutableList<Received> = Collections.synchronizedList(mutableListOf())
    private lateinit var server: ServerSocket
    private lateinit var endpoint: String

    @Before fun startServer() {
        // A plain socket server: the JDK's HttpServer isn't on an Android
        // unit test's compile classpath.
        server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { socket.use { serve(it) } }
            }
        }
        // A preview build routes every API call with `?debug=` on the URL.
        endpoint = "http://127.0.0.1:${server.localPort}/api/graphql?debug=preview-token"
    }

    @After fun stopServer() {
        server.close()
    }

    private fun serve(socket: Socket) {
        val input = socket.getInputStream().bufferedReader()
        val requestLine = input.readLine() ?: return
        val headers = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }
            .map { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }
            .toList()
        val length = headers.firstOrNull { it.first == "content-length" }?.second?.toInt() ?: 0
        val body = CharArray(length).also { var read = 0; while (read < length) read += input.read(it, read, length - read) }
        val operation = Json.parseToJsonElement(String(body)).jsonObject["operationName"]!!.jsonPrimitive.content
        val cookie = headers.firstOrNull { it.first == "cookie" }?.second
        received += Received(requestLine.split(" ")[1], operation, cookie)

        val setCookies = mutableListOf<String>()
        val data = when {
            operation == "StartPasskeySignIn" -> {
                setCookies += "pkc=challenge-1; Path=/; Max-Age=120; HttpOnly; SameSite=Strict"
                """{"startPasskeySignIn":{"options":"{\"challenge\":\"Y2hhbGxlbmdlLTE\",\"rpId\":\"localhost\"}","errors":[]}}"""
            }
            operation == "FinishPasskeySignIn" && cookie?.contains("pkc=challenge-1") == true -> {
                setCookies += "pkc=; Path=/; Max-Age=0"
                setCookies += "auth=cookie-session; Path=/; HttpOnly"
                """{"finishPasskeySignIn":{"token":"jwt-passkey","user":{"id":"usr_1"},"errors":[]}}"""
            }
            operation == "FinishPasskeySignIn" ->
                """{"finishPasskeySignIn":{"token":null,"user":null,"errors":[{"message":"Challenge missing or expired."}]}}"""
            else -> """{"signIn":{"errors":[]}}"""
        }
        val bytes = """{"data":$data}""".toByteArray()
        val head = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: application/json\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            setCookies.forEach { append("Set-Cookie: $it\r\n") }
            append("Connection: close\r\n\r\n")
        }
        socket.getOutputStream().apply {
            write(head.toByteArray())
            write(bytes)
            flush()
        }
    }

    private fun appClient() = GraphQlClient(
        endpoint = endpoint,
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true },
        tokenProvider = { null },
    )

    @Test fun passkeySignInCarriesTheChallengeCookieFromStartToFinish() = runBlocking {
        val tokens = MemoryStore()
        val auth = AuthClient(appClient(), tokens)

        auth.startPasskeySignIn(email = null)
        val session = auth.finishPasskeySignIn(credential = "{}")

        assertEquals("jwt-passkey", session.token)
        assertEquals("jwt-passkey", tokens.session?.token)
        assertEquals("pkc=challenge-1", received.single { it.operation == "FinishPasskeySignIn" }.cookie)
        // Preview routing survives the switch to the ceremony's client.
        assertTrue(received.all { it.target == "/api/graphql?debug=preview-token" })
    }

    @Test fun passkeyCeremonyCookiesNeverReachTheAppsClient() = runBlocking {
        val auth = AuthClient(appClient(), MemoryStore())

        auth.startPasskeySignIn(email = null)
        auth.finishPasskeySignIn(credential = "{}")
        // The next sign-in, and anything else the app sends, starts clean: no
        // `auth` cookie from the finish, no stale challenge.
        auth.requestMagicCode("casey@example.com")
        auth.startPasskeySignIn(email = null)

        val after = received.drop(2)
        assertEquals(2, after.size)
        assertTrue(after.all { it.cookie == null })
    }

    @Test fun passkeySignInWithoutItsStartFailsOnTheServer() {
        val auth = AuthClient(appClient(), MemoryStore())

        assertThrows(AuthException::class.java) {
            runBlocking { auth.finishPasskeySignIn(credential = "{}") }
        }
    }
}
