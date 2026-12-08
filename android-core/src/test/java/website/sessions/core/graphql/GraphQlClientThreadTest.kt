package website.sessions.core.graphql

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections
import kotlin.concurrent.thread

/**
 * [GraphQlClient.execute] never reads a response body on the thread that
 * called it. Callers run on main (`viewModelScope`), where Android throws
 * `NetworkOnMainThreadException` for a body that streams in after the
 * headers; a plain JVM test can't throw that, so it records which thread
 * pulls the bytes instead.
 */
class GraphQlClientThreadTest {
    @Serializable private class NoVariables
    @Serializable private data class Data(val ping: String)

    private lateinit var server: ServerSocket
    private val readers: MutableList<String> = Collections.synchronizedList(mutableListOf())

    @Before fun start() {
        server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    client.use {
                        val input = it.getInputStream().bufferedReader()
                        var length = 0
                        while (true) {
                            val line = input.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.lowercase().startsWith("content-length:")) {
                                length = line.substringAfter(':').trim().toInt()
                            }
                        }
                        repeat(length) { input.read() }
                        val body = """{"data":{"ping":"pong"}}""".toByteArray()
                        it.getOutputStream().apply {
                            write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            write(body)
                            flush()
                        }
                    }
                }
            }
        }
    }

    @After fun stop() = server.close()

    /** Wraps every body so the thread that reads it is recorded. */
    private fun recordingClient() = OkHttpClient.Builder()
        .addNetworkInterceptor { chain ->
            val response: Response = chain.proceed(chain.request())
            val original: ResponseBody = response.body ?: return@addNetworkInterceptor response
            val source = object : ForwardingSource(original.source()) {
                override fun read(sink: Buffer, byteCount: Long): Long {
                    readers += Thread.currentThread().name
                    return super.read(sink, byteCount)
                }
            }.buffer()
            response.newBuilder()
                .body(source.asResponseBody(original.contentType(), original.contentLength()))
                .build()
        }
        .build()

    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
    @Test fun readsTheBodyOffTheCallingThread() = runBlocking {
        val client = GraphQlClient(
            endpoint = "http://127.0.0.1:${server.localPort}/api/graphql",
            httpClient = recordingClient(),
            json = Json { ignoreUnknownKeys = true },
            tokenProvider = { null },
        )
        val caller = newSingleThreadContext("caller-main")
        val data = withContext(caller) {
            client.execute(
                "Ping",
                "query Ping { ping }",
                NoVariables(),
                NoVariables.serializer(),
                Data.serializer(),
            )
        }
        caller.close()

        assertEquals("pong", data.ping)
        assertTrue("body was read at least once", readers.isNotEmpty())
        assertTrue("read on $readers", readers.none { it.startsWith("caller-main") })
    }
}
