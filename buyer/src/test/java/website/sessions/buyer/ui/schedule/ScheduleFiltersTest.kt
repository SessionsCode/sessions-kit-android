package website.sessions.buyer.ui.schedule

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.BusinessData
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.SessionsRepository
import website.sessions.buyer.data.StaffRef
import website.sessions.buyer.data.ViewerBooking
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.Id
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.Json

/** The schedule's search, Time of day and Booking filters, as the web's schedule filter reads them. */
class ScheduleFiltersTest {
    private val toronto = ZoneId.of("America/Toronto")

    @Test fun bucketsTimeOfDayInTheBusinessZone() {
        // 9:00, 13:30, 19:00 and 1:00 in Toronto (UTC-5 in December).
        assertEquals(TimeOfDay.Morning, TimeOfDay.of(Instant.parse("2026-12-08T14:00:00Z"), toronto))
        assertEquals(TimeOfDay.Afternoon, TimeOfDay.of(Instant.parse("2026-12-08T18:30:00Z"), toronto))
        assertEquals(TimeOfDay.Evening, TimeOfDay.of(Instant.parse("2026-12-09T00:00:00Z"), toronto))
        // A late class before 5:00 is the evening's.
        assertEquals(TimeOfDay.Evening, TimeOfDay.of(Instant.parse("2026-12-09T06:00:00Z"), toronto))
    }

    @Test fun searchMatchesTheClassOrAnInstructorIgnoringCaseAndAccents() {
        val staff = listOf(StaffRef(Id("s1"), "Gene Lévesque", "GL", null))
        assertTrue(scheduleSearchMatches("", "Yoga Blend", null, staff))
        assertTrue(scheduleSearchMatches("blend", "Yoga Blend", null, staff))
        assertTrue(scheduleSearchMatches("flow", "Tuesday special", "Go with the Flow", staff))
        assertTrue(scheduleSearchMatches("levesque", "Yoga Blend", null, staff))
        assertFalse(scheduleSearchMatches("pilates", "Yoga Blend", null, staff))
    }

    @Test fun bookingFilterKeepsTheViewersPlaces() {
        val booked = ViewerBooking("confirmed", null)
        val waitlisted = ViewerBooking("waitlisted", 2)
        assertTrue(BookingFilter.Booked.matches(booked))
        assertTrue(BookingFilter.Booked.matches(waitlisted))
        assertFalse(BookingFilter.Booked.matches(null))
        assertTrue(BookingFilter.NotBooked.matches(null))
        assertFalse(BookingFilter.NotBooked.matches(booked))
        assertTrue(BookingFilter.Any.matches(null))
    }

    @Test fun viewModelAppliesSearchTimeAndBookingThenResets() {
        val now = Instant.parse("2026-12-08T12:00:00Z")
        fun session(id: String, start: String, booking: ViewerBooking? = null) = ScheduleSession(
            id = Id(id),
            title = id,
            activityName = "Flow",
            description = null,
            startAt = Instant.parse(start),
            endAt = null,
            locationName = null,
            locationAddress = null,
            instructors = emptyList(),
            costSubunits = 0,
            viewerBooking = booking,
        )
        val data = BusinessData(
            sessions = listOf(
                session("morning", "2026-12-09T14:00:00Z", ViewerBooking("confirmed", null)),
                session("evening", "2026-12-09T23:30:00Z"),
            ),
            products = emptyList(),
            locations = emptyList(),
        )
        val model = ScheduleViewModel(
            SessionsRepository(GraphQlClient("https://example.test/api/graphql", OkHttpClient(), Json, tokenProvider = { null })),
            now = { now },
        )
        model.toggleTime(TimeOfDay.Evening)
        assertEquals(listOf("evening"), model.filteredSessions(data, zone = toronto).map { it.id.raw })
        model.clearFilters()
        model.setBooking(BookingFilter.Booked)
        assertEquals(listOf("morning"), model.filteredSessions(data, zone = toronto).map { it.id.raw })
        model.clearFilters()
        model.setSearch("EVEN")
        assertEquals(listOf("evening"), model.filteredSessions(data, zone = toronto).map { it.id.raw })
        // Reset leaves the search alone, as the web's does.
        model.clearFilters()
        assertEquals("EVEN", model.search.value)
    }
}
