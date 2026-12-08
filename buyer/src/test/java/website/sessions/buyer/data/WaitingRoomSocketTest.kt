package website.sessions.buyer.data

import java.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** The same exchange as the iOS `SessionBookingWaitingRoomTests.swift`. */
class WaitingRoomSocketTest {
    /** The room's end of the socket: answers `join` with a place, then calls `update` with an admission. */
    private class FakeRoom : WaitingRoomTransport {
        val sent = mutableListOf<String>()
        private val incoming = Channel<String>(Channel.UNLIMITED)

        override suspend fun send(text: String) {
            sent += text
            val call = Json.parseToJsonElement(text) as JsonArray
            if (call[0].jsonPrimitive.content == "1" && call[2].jsonPrimitive.content == "join") {
                val id = call[1].jsonPrimitive.content
                incoming.send("""[2,"$id",{"state":"waiting","ticket":"t1","position":12,"estimatedWaitSeconds":6}]""")
                incoming.send("""[1,"u1","update",[{"state":"admitted","ticket":"t1","admissionToken":"admission-jwt","admissionExpiresAt":"2099-01-01T00:00:00.000Z"}]]""")
            }
        }

        override suspend fun receive(): String? = incoming.receiveCatching().getOrNull()

        override fun close() {
            incoming.close()
        }
    }

    @Test fun joinsThenTakesTheAdmissionTheRoomSends() = runBlocking {
        val room = FakeRoom()
        val shown = mutableListOf<WaitingRoomStatus>()

        val outcome = waitOnWaitingRoomSocket(room, ticket = null) { shown += it }

        assertEquals(WaitingRoomSocketOutcome.Admitted, outcome)
        assertEquals(listOf("waiting", "admitted"), shown.map { it.state })
        assertEquals(12, shown[0].position)
        assertEquals("admission-jwt", shown[1].admissionToken)
        assertEquals(Instant.parse("2099-01-01T00:00:00Z"), shown[1].admissionExpiresAt)
        // It joined with no ticket yet, and answered the room's `update` call.
        val join = Json.parseToJsonElement(room.sent.first()) as JsonArray
        assertEquals("join", join[2].jsonPrimitive.content)
        assertEquals(JsonNull, ((join[3] as JsonArray)[0] as JsonObject)["ticket"])
        val answer = Json.parseToJsonElement(room.sent.last()) as JsonArray
        assertEquals(listOf("2", "u1"), answer.map { it.jsonPrimitive.content })
    }

    @Test fun keepsThePlaceWhenTheSocketGoesAfterJoining() = runBlocking {
        val room = object : WaitingRoomTransport {
            private val incoming = Channel<String>(Channel.UNLIMITED)

            override suspend fun send(text: String) {
                val id = (Json.parseToJsonElement(text) as JsonArray)[1].jsonPrimitive.content
                incoming.send("""[2,"$id",{"state":"waiting","ticket":"t1","position":3,"estimatedWaitSeconds":2}]""")
                incoming.close()
            }

            override suspend fun receive(): String? = incoming.receiveCatching().getOrNull()

            override fun close() {}
        }

        assertEquals(WaitingRoomSocketOutcome.Joined, waitOnWaitingRoomSocket(room, ticket = "t1") {})
    }
}
