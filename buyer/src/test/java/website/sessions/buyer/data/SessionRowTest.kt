package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

class SessionRowTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /** A session with no name of its own used to fail the whole business query. */
    @Test fun aSessionWithNoNameGoesByItsActivity() {
        val row = json.decodeFromString(
            SessionRowDto.serializer(),
            """{"id":"s1","name":null,"startAt":"2026-10-19T10:15:00Z","activity":{"id":"a1","name":"Sunrise Flow"}}""",
        )
        assertEquals("Sunrise Flow", row.toSchedule().title)
    }

    /** The row's state rides on the business query: the room's summary, the waitlist and a check-in. */
    @Test fun aRowCarriesTheRoomAndTheViewersCheckIn() {
        val row = json.decodeFromString(
            SessionRowDto.serializer(),
            """{"id":"s1","name":"Ride","startAt":"2026-10-19T10:15:00Z","availability":"soldOut",""" +
                """"registration":{"status":"open","waitlist":{"enabled":true}},""" +
                """"myBooking":{"id":"b1","status":"CONFIRMED","checkedInAt":"2026-10-19T10:05:00Z"}}""",
        ).toSchedule()
        assertEquals(ScheduleRoom.WaitlistOpen, row.room)
        assertEquals(true, row.viewerBooking?.checkedIn)
    }

    @Test fun theRoomReadsTheServersSummary() {
        assertEquals(ScheduleRoom.Full, ScheduleRoom.of("soldOut", waitlistEnabled = false))
        assertEquals(ScheduleRoom.LastSpot, ScheduleRoom.of("lastSpot", waitlistEnabled = false))
        assertEquals(ScheduleRoom.FewLeft, ScheduleRoom.of("fewLeft", waitlistEnabled = true))
        assertEquals(null, ScheduleRoom.of("open", waitlistEnabled = false))
        assertEquals(null, ScheduleRoom.of(null, waitlistEnabled = false))
    }

    /** The Booked tag's holding: every spot of the party, guests' too, and how many people it admits. */
    @Test fun aRowCarriesWhatTheViewerHolds() {
        val row = json.decodeFromString(
            SessionRowDto.serializer(),
            """{"id":"s1","name":"Ride","startAt":"2026-10-19T10:15:00Z",""" +
                """"activity":{"id":"a1","name":"Ride","type":"performance.theater"},""" +
                """"myBooking":{"id":"b1","status":"CONFIRMED","admissions":2,"spot":{"label":"10"},""" +
                """"tickets":[{"spot":{"label":"10"}},{"spot":{"label":"4"}}]},""" +
                """"myGuestBookings":[{"id":"g1","spot":{"label":"6"}},{"id":"g2"}]}""",
        ).toSchedule()
        assertEquals(listOf("4", "6", "10"), row.holding.spotLabels)
        assertEquals(4, row.holding.partySize)
        assertEquals(true, row.holding.seats)
    }

    @Test fun aLongSpotListCountsTheRest() {
        assertEquals("4, 6, 9", ScheduleHolding.spotList(listOf("4", "6", "9")))
        assertEquals("F12 +2", ScheduleHolding.spotList(listOf("F12", "F13", "F14")))
        assertEquals("1, 2, 3 +2", ScheduleHolding.spotList(listOf("1", "2", "3", "4", "5")))
    }
}
