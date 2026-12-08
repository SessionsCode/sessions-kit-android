package website.sessions.core.graphql

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import kotlin.concurrent.thread

/**
 * [GraphQlClient.uploadImage] over real loopback HTTP: a multipart `POST` to
 * `upload` beside the GraphQL endpoint (a preview's `?debug=` kept), with the
 * session's Bearer renewed once on a 401, answering the server's host-relative
 * image URL as is.
 */
class GraphQlClientUploadTest {
    /** One request the server saw. */
    private data class Received(val target: String, val authorization: String?, val contentType: String?, val body: String)

    /** A plain socket server that accepts only [acceptedToken]. */
    private class UploadServer(private val acceptedToken: String) {
        val received: MutableList<Received> = Collections.synchronizedList(mutableListOf())
        private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        val port get() = socket.localPort

        init {
            thread(isDaemon = true) {
                while (!socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    thread(isDaemon = true) { client.use { serve(it) } }
                }
            }
        }

        fun close() = socket.close()

        private fun serve(client: Socket) {
            val input = client.getInputStream().bufferedReader(Charsets.ISO_8859_1)
            val requestLine = input.readLine() ?: return
            val headers = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }
                .map { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }
                .toMap()
            val length = headers["content-length"]?.toIntOrNull() ?: 0
            val body = CharArray(length).also { buffer ->
                var read = 0
                while (read < length) {
                    val n = input.read(buffer, read, length - read)
                    if (n < 0) break
                    read += n
                }
            }
            val authorization = headers["authorization"]
            received += Received(requestLine.split(" ")[1], authorization, headers["content-type"], String(body))
            val (status, json) = if (authorization == "Bearer $acceptedToken") {
                "200 OK" to """{"id":"img_1","url":"/assets/images/img_1.png","thumbhash":"abc","width":4}"""
            } else {
                "401 Unauthorized" to """{"error":"Unauthorized"}"""
            }
            val bytes = json.toByteArray()
            val head = buildString {
                append("HTTP/1.1 $status\r\n")
                append("Content-Type: application/json\r\n")
                append("Content-Length: ${bytes.size}\r\n")
                append("Connection: close\r\n\r\n")
            }
            client.getOutputStream().apply {
                write(head.toByteArray())
                write(bytes)
                flush()
            }
        }
    }

    private lateinit var server: UploadServer

    @Before fun startServer() {
        server = UploadServer(acceptedToken = "jwt-2")
    }

    @After fun stopServer() = server.close()

    private val refreshed = Collections.synchronizedList(mutableListOf<String>())

    private fun client(
        endpoint: String,
        token: String = "jwt-1",
        refresh: (suspend (String) -> String?)? = { rejected -> refreshed += rejected; "jwt-2" },
    ) = GraphQlClient(
        endpoint = endpoint,
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true },
        tokenProvider = { token },
        tokenRefresher = refresh,
    )

    @Test fun anUploadPostsMultipartBesideTheEndpointAndKeepsTheHostRelativeUrl() = runBlocking {
        val image = client("http://127.0.0.1:${server.port}/api/graphql", token = "jwt-2")
            .uploadImage(PNG_BYTES)

        assertEquals("img_1", image.id)
        assertEquals("/assets/images/img_1.png", image.url)
        assertEquals("abc", image.thumbhash)
        val request = server.received.single()
        assertEquals("/api/upload", request.target)
        assertEquals("Bearer jwt-2", request.authorization)
        assertTrue(request.contentType.orEmpty().startsWith("multipart/form-data"))
        assertTrue(request.body.contains("""name="file"; filename="image.png""""))
        assertTrue(request.body.contains("Content-Type: image/png"))
        assertTrue(refreshed.isEmpty())
    }

    @Test fun aPreviewBuildsDebugRoutingRidesAlong() = runBlocking {
        client("http://127.0.0.1:${server.port}/api/graphql?debug=preview-token", token = "jwt-2")
            .uploadImage("jpeg".toByteArray(), contentType = "image/jpeg")

        assertEquals("/api/upload?debug=preview-token", server.received.single().target)
        assertTrue(server.received.single().body.contains("""filename="image.jpg""""))
    }

    @Test fun aRejectedTokenIsRenewedOnceAndTheUploadSentAgain() = runBlocking {
        val image = client("http://127.0.0.1:${server.port}/api/graphql").uploadImage(PNG_BYTES)

        assertEquals("img_1", image.id)
        assertEquals(listOf("jwt-1"), refreshed.toList())
        assertEquals(listOf("Bearer jwt-1", "Bearer jwt-2"), server.received.map { it.authorization })
    }

    @Test fun anEndedSessionFailsUnauthorizedWithoutASecondSend() {
        val client = client("http://127.0.0.1:${server.port}/api/graphql", refresh = { null })

        assertThrows(GraphQlException.Unauthorized::class.java) { runBlocking { client.uploadImage(PNG_BYTES) } }
        assertEquals(1, server.received.size)
    }

    @Test fun theContentTypeIsReadFromTheBytes() {
        assertEquals("image/png", GraphQlClient.imageContentType(PNG_BYTES))
        assertEquals("image/jpeg", GraphQlClient.imageContentType(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
        assertNull(GraphQlClient.UploadedImage("img_2").url)
    }

    private companion object {
        val PNG_BYTES = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 1, 2, 3)
    }
}
