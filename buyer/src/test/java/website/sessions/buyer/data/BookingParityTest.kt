package website.sessions.buyer.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant
import java.util.Locale

/**
 * Adding seats to a booking (price lines per ticket type, with their seats),
 * the web's `describeAlert`, and when a league offers "Notify me when sign-ups
 * open" — against the web's own rules.
 */
class BookingParityTest {
    private val adult = TicketType(Id("adult"), "Adult", null, 2500, null, null)
    private val child = TicketType(Id("child"), "Child", null, 1500, null, null)
    private fun seat(id: String) = PickedSeat(Id("gid://Sessions/Spot/$id"), id, null)

    @Test fun seatsGroupByTicketTypeInTheBusinesssOrder() {
        val f1 = seat("F1")
        val f2 = seat("F2")
        val f3 = seat("F3")
        val counts = seatPriceCounts(listOf(adult, child), listOf(f1, f2, f3), mapOf(f1.id to child.id))
        assertEquals(
            listOf(
                PriceCount(adult.id, 2, listOf(f2.id, f3.id)),
                PriceCount(child.id, 1, listOf(f1.id)),
            ),
            counts,
        )
    }

    @Test fun anUnknownOrMissingTypeFallsBackToTheFirst() {
        val f1 = seat("F1")
        assertEquals(listOf(PriceCount(adult.id, 1, listOf(f1.id))), seatPriceCounts(listOf(adult, child), listOf(f1), mapOf(f1.id to Id("gone"))))
        assertEquals(emptyList<PriceCount>(), seatPriceCounts(emptyList(), listOf(f1), emptyMap()))
    }

    @Test fun aPriceWithoutSeatsLeavesSpotsOut() {
        val json = Json { explicitNulls = false; encodeDefaults = false }
        assertEquals("""{"price":"adult","quantity":2}""", json.encodeToString(PriceQuantity(Id("adult"), 2)))
        assertEquals("""{"price":"adult","quantity":1,"spots":["s1"]}""", json.encodeToString(PriceQuantity(Id("adult"), 1, listOf(Id("s1")))))
    }

    private val words = AlertWords(
        signUps = "When sign-ups open",
        sessions = "New sessions",
        sessionsOn = { "New sessions on $it" },
        morning = "Mornings",
        afternoon = "Afternoons",
        evening = "Evenings",
        between = { from, until -> "$from – $until" },
        after = { "After $it" },
        before = { "Before $it" },
        withStaff = { "with $it" },
        weekday = { weekdayHabit(it, Locale.ENGLISH) },
        list = { items -> if (items.size < 2) items.joinToString() else items.dropLast(1).joinToString(", ") + " and " + items.last() },
        clock = { "%d:%02d".format(it / 60, it % 60) },
    )

    private fun alert(
        kind: String = AlertKinds.SESSIONS,
        days: List<String> = emptyList(),
        from: Int? = null,
        until: Int? = null,
        activity: Id? = Id("yoga"),
        staff: AlertStaff? = null,
    ) = AvailabilityAlert(Id("a"), kind, "active", listOf("email"), null, days, from, until, activity, "Yoga", staff)

    @Test fun describesWhatAnAlertWaitsFor() {
        assertEquals("When sign-ups open", describeAlert(alert(kind = AlertKinds.SIGN_UPS, days = listOf("monday")), words))
        assertEquals("New sessions", describeAlert(alert(), words))
        assertEquals(
            "New sessions",
            describeAlert(alert(days = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")), words),
        )
        assertEquals("New sessions on Tuesdays and Thursdays · Evenings", describeAlert(alert(days = listOf("thursday", "tuesday"), from = 18 * 60), words))
        assertEquals(
            "New sessions · 17:00 – 21:00 · with Ana Ruiz",
            describeAlert(alert(from = 17 * 60, until = 21 * 60, staff = AlertStaff(Id("ana"), "Ana Ruiz", null)), words),
        )
        // A staff-wide alert's title already names them.
        assertEquals("New sessions · Mornings", describeAlert(alert(until = 12 * 60, activity = null, staff = AlertStaff(Id("ana"), "Ana Ruiz", null)), words))
        assertEquals("New sessions · After 9:30", describeAlert(alert(from = 9 * 60 + 30), words))
        assertEquals("New sessions · Before 10:00", describeAlert(alert(until = 10 * 60), words))
    }

    @Test fun weekdaysReadAsHabits() {
        assertEquals("Tuesdays", weekdayHabit("tuesday", Locale.ENGLISH))
        assertEquals("les mardis", weekdayHabit("tuesday", Locale.FRENCH))
        assertEquals("los martes", weekdayHabit("tuesday", Locale("es")))
        assertEquals("los sábados", weekdayHabit("saturday", Locale("es")))
    }

    @Test fun signUpsOpenAtAFixedTimeOrBeforeTheSeason() {
        val fixed = Instant.parse("2026-11-01T14:00:00Z")
        assertEquals(fixed, SignUpsAlert.opensAt(RegistrationTimingDto(fixed = fixed), "2026-12-01"))
        assertEquals(
            Instant.parse("2026-11-28T22:00:00Z"),
            SignUpsAlert.opensAt(RegistrationTimingDto(beforeStart = RegistrationOffsetDto(days = 2, hours = 2)), "2026-12-01", java.time.ZoneOffset.UTC),
        )
        assertEquals(
            Instant.parse("2026-12-01T17:30:00Z"),
            SignUpsAlert.opensAt(RegistrationTimingDto(beforeStart = RegistrationOffsetDto(minutes = 30)), "2026-12-01T18:00:00Z"),
        )
        // A bare date is the viewer's own midnight: Toronto's Nov 1, not UTC's.
        assertEquals(
            Instant.parse("2026-11-01T04:00:00Z"),
            SignUpsAlert.opensAt(RegistrationTimingDto(beforeStart = RegistrationOffsetDto(minutes = 0)), "2026-11-01", java.time.ZoneId.of("America/Toronto")),
        )
        assertNull(SignUpsAlert.opensAt(RegistrationTimingDto(beforeStart = RegistrationOffsetDto(days = 1)), null))
        assertNull(SignUpsAlert.opensAt(null, "2026-12-01"))
    }

    @Test fun theAlertIsOfferedWhileSignUpsOpenLaterOrAreClosed() {
        val now = Instant.parse("2026-10-19T12:00:00Z")
        // Marked open by hand, but scheduled to open later: not open yet.
        assertTrue(SignUpsAlert.offered("schedule", Instant.parse("2026-10-20T00:00:00Z"), "open", now))
        assertTrue(SignUpsAlert.offered("schedule", null, "closed", now))
        assertFalse(SignUpsAlert.offered("schedule", Instant.parse("2026-10-01T00:00:00Z"), "open", now))
        assertFalse(SignUpsAlert.offered("schedule", null, "open", now))
    }

    @Test fun theAlertIsNeverOfferedOnALeagueBookedSessionBySession() {
        val now = Instant.parse("2026-10-19T12:00:00Z")
        // The server refuses it: "This activity is booked session by session…"
        assertFalse(SignUpsAlert.offered("session", Instant.parse("2026-10-29T00:00:00Z"), "open", now))
        assertFalse(SignUpsAlert.offered("session", null, "closed", now))
    }

    private fun mapSeat(id: String) = Seat(
        Id("gid://Sessions/Spot/$id"), id, id.take(1), 0.0, 0.0,
        accessible = false, obstructedView = false, wheelchair = false, sectionName = null, state = Seat.State.Selected,
    )

    @Test fun leavingAnAdditionLetsGoOnlyTheSeatsItHeld() {
        // F1 was already held under the session's key (the booking screen's
        // hold), so it loads as picked; F2 and F3 were held in the sheet.
        val picked = listOf(mapSeat("F1"), mapSeat("F2"), mapSeat("F3"))
        assertEquals(
            listOf(Id("gid://Sessions/Spot/F2"), Id("gid://Sessions/Spot/F3")),
            picksToRelease(picked, setOf("F2", "F3")),
        )
        // Nothing held here: nothing to let go, not the whole key.
        assertEquals(emptyList<Id>(), picksToRelease(picked, emptySet()))
        // A seat held here and since let go (Undo) isn't picked any more.
        assertEquals(listOf(Id("gid://Sessions/Spot/F2")), picksToRelease(listOf(mapSeat("F1"), mapSeat("F2")), setOf("F2", "F3")))
    }
}
