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
 * [GraphQlClient.download] over real loopback HTTP: the session's Bearer only
 * goes to the API's own origin, and the file's name comes from
 * `Content-Disposition` with any path parts dropped.
 */
class GraphQlClientDownloadTest {
    /** One request a server saw, with the `Authorization` it carried. */
    private data class Received(val target: String, val authorization: String?)

    /** A plain socket server (the JDK's HttpServer isn't on an Android unit test's classpath). */
    private class FileServer(private val disposition: String) {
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
            val input = client.getInputStream().bufferedReader()
            val requestLine = input.readLine() ?: return
            val headers = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }
                .map { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }
                .toList()
            received += Received(requestLine.split(" ")[1], headers.firstOrNull { it.first == "authorization" }?.second)
            val bytes = CSV.toByteArray()
            val head = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: text/csv\r\n")
                append("Content-Disposition: $disposition\r\n")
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

    private lateinit var api: FileServer
    private lateinit var other: FileServer

    @Before fun startServers() {
        api = FileServer("""attachment; filename="bookings.csv"""")
        other = FileServer("""attachment; filename="bookings.csv"""")
    }

    @After fun stopServers() {
        api.close()
        other.close()
    }

    private fun client(endpoint: String) = GraphQlClient(
        endpoint = endpoint,
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true },
        tokenProvider = { "jwt-1" },
    )

    @Test fun aSameOriginDownloadCarriesTheBearerAndNamesTheFile() = runBlocking {
        val file = client("http://127.0.0.1:${api.port}/@studio/api/graphql").download("http://127.0.0.1:${api.port}/@studio/reports/r1.csv")

        assertEquals(CSV, String(file.bytes))
        assertEquals("bookings.csv", file.filename)
        assertEquals(listOf(Received("/@studio/reports/r1.csv", "Bearer jwt-1")), api.received.toList())
    }

    @Test fun aPreviewBuildsDebugRoutingRidesAlong() = runBlocking {
        client("http://127.0.0.1:${api.port}/api/graphql?debug=preview-token").download("http://127.0.0.1:${api.port}/reports/r1.csv")

        assertEquals("/reports/r1.csv?debug=preview-token", api.received.single().target)
    }

    @Test fun aCrossOriginDownloadIsRefusedBeforeAnythingIsSent() {
        val client = client("http://127.0.0.1:${api.port}/api/graphql")
        // Another port, another host and another scheme are all other origins.
        for (url in listOf(
            "http://127.0.0.1:${other.port}/reports/r1.csv",
            "http://localhost:${api.port}/reports/r1.csv",
            "https://127.0.0.1:${api.port}/reports/r1.csv",
        )) {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { client.download(url) } }
        }
        assertTrue(api.received.isEmpty())
        assertTrue(other.received.isEmpty())
    }

    @Test fun theFilenameIsReducedToItsLastPathComponent() = runBlocking {
        val server = FileServer("""attachment; filename="../../Library/bookings.csv"""")
        try {
            val file = client("http://127.0.0.1:${server.port}/api/graphql").download("http://127.0.0.1:${server.port}/reports/r1.csv")
            assertEquals("bookings.csv", file.filename)
        } finally {
            server.close()
        }

        assertEquals("passwd", GraphQlClient.contentDispositionFilename("""attachment; filename="/etc/passwd""""))
        assertEquals("report.csv", GraphQlClient.contentDispositionFilename("attachment; filename=report.csv"))
        assertEquals("report.csv", GraphQlClient.contentDispositionFilename("""attachment; filename="C:\Users\report.csv""""))
        assertNull(GraphQlClient.contentDispositionFilename("""attachment; filename="..""""))
        assertNull(GraphQlClient.contentDispositionFilename("inline"))
        assertNull(GraphQlClient.contentDispositionFilename(null))
    }

    private companion object {
        const val CSV = "Name,Bookings\nFlow,12\n"
    }
}
