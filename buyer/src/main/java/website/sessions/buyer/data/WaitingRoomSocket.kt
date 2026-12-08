package website.sessions.buyer.data

import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

// The waiting room's socket, as the app speaks it. The web's session sheet talks to the room
// through `@quilted/threads`; the app speaks the same wire format by hand
// (`@sessions-internal/internals/waiting-room`): a call is `[1, callId, "method", [args]]` and its
// answer `[2, callId, value, error]`. The app calls the room's `join({ticket})`; the room calls the
// app's `update(status)` as the line moves, and the app answers each call.

/** A text WebSocket, as the waiting room needs one. OkHttp in the app; a fake in tests. */
interface WaitingRoomTransport {
    suspend fun send(text: String)

    /** The next message, or null once the socket has closed. */
    suspend fun receive(): String?

    fun close()
}

class OkHttpWaitingRoomTransport(client: OkHttpClient, url: String) : WaitingRoomTransport {
    private val incoming = Channel<String>(Channel.UNLIMITED)
    private val socket: WebSocket = client.newWebSocket(
        Request.Builder().url(url).build(),
        object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                incoming.trySend(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                incoming.close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                incoming.close()
            }
        },
    )

    override suspend fun send(text: String) {
        socket.send(text)
    }

    override suspend fun receive(): String? = incoming.receiveCatching().getOrNull()

    override fun close() {
        socket.close(1000, null)
        incoming.close()
    }
}

/** A status as the room sends it. */
data class WaitingRoomStatus(
    val state: String,
    val ticket: String?,
    val position: Int?,
    val estimatedWaitSeconds: Int?,
    val admissionToken: String?,
    val admissionExpiresAt: Instant?,
) {
    companion object {
        fun from(element: JsonElement?): WaitingRoomStatus? {
            val value = element as? JsonObject ?: return null
            fun string(key: String) = (value[key] as? JsonPrimitive)?.contentOrNull
            return WaitingRoomStatus(
                state = string("state") ?: return null,
                ticket = string("ticket"),
                position = (value["position"] as? JsonPrimitive)?.intOrNull,
                estimatedWaitSeconds = (value["estimatedWaitSeconds"] as? JsonPrimitive)?.intOrNull,
                admissionToken = string("admissionToken"),
                admissionExpiresAt = string("admissionExpiresAt")?.let { runCatching { Instant.parse(it) }.getOrNull() },
            )
        }
    }
}

enum class WaitingRoomSocketOutcome {
    Admitted,

    /** Joined, then lost the socket: reconnecting keeps the place. */
    Joined,
    Failed,
}

/**
 * One connection's worth of waiting: join, then take the room's updates until admitted or the
 * socket goes. [show] gets every status the room sends.
 */
suspend fun waitOnWaitingRoomSocket(
    transport: WaitingRoomTransport,
    ticket: String?,
    show: (WaitingRoomStatus) -> Unit,
): WaitingRoomSocketOutcome {
    val joinCall = UUID.randomUUID().toString()
    var joined = false
    try {
        transport.send(
            buildJsonArray {
                add(JsonPrimitive(1))
                add(JsonPrimitive(joinCall))
                add(JsonPrimitive("join"))
                add(buildJsonArray { add(buildJsonObject { if (ticket == null) put("ticket", JsonNull) else put("ticket", ticket) }) })
            }.toString(),
        )
        while (true) {
            val text = transport.receive() ?: break
            val message = runCatching { Json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: continue
            val kind = message.getOrNull(0)?.jsonPrimitive?.intOrNull
            val callId = (message.getOrNull(1) as? JsonPrimitive)?.contentOrNull ?: continue
            val status = when {
                // The answer to `join`.
                kind == 2 && callId == joinCall -> WaitingRoomStatus.from(message.getOrNull(2)) ?: return WaitingRoomSocketOutcome.Failed
                // The room calling `update`: answer it, then show it.
                kind == 1 && (message.getOrNull(2) as? JsonPrimitive)?.contentOrNull == "update" -> {
                    transport.send(buildJsonArray { add(JsonPrimitive(2)); add(JsonPrimitive(callId)) }.toString())
                    WaitingRoomStatus.from((message.getOrNull(3) as? JsonArray)?.firstOrNull())
                }
                else -> null
            } ?: continue
            if (status.state != "refused") joined = true
            show(status)
            if (status.state == "admitted") return WaitingRoomSocketOutcome.Admitted
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        // The socket went; the caller reconnects.
    } finally {
        transport.close()
    }
    return if (joined) WaitingRoomSocketOutcome.Joined else WaitingRoomSocketOutcome.Failed
}
