package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.StaffRef
import website.sessions.buyer.data.ViewerBooking
import website.sessions.core.model.Id
import java.time.Instant

class SessionPreviewTest {
    private fun row(id: String, activity: String?, recurring: Boolean = false, booking: ViewerBooking? = null) = ScheduleSession(
        id = Id(id),
        title = "Spin",
        activityName = "Spin",
        description = null,
        startAt = Instant.parse("2026-11-20T17:00:00Z"),
        endAt = null,
        locationName = null,
        locationAddress = null,
        instructors = emptyList(),
        costSubunits = 0,
        activityId = activity?.let { Id(it) },
        isRecurring = recurring,
        viewerBooking = booking,
    )

    @Test
    fun allDatesIsReservedWhenTheScheduleListsAnotherDateOfTheActivity() {
        val spin = row("s1", "a1")
        assertTrue(SessionPreview.of(spin, listOf(spin, row("s2", "a1"))).hasOtherDates)
        assertFalse(SessionPreview.of(spin, listOf(spin, row("s3", "a2"))).hasOtherDates)
        assertFalse(SessionPreview.of(spin, listOf(spin)).hasOtherDates)
        // No activity known: nothing to match on.
        val loose = row("s4", null)
        assertFalse(SessionPreview.of(loose, listOf(loose, row("s5", null))).hasOtherDates)
    }

    @Test
    fun aBookingRowCarriesTheViewersPlaceButNotACancelledOne() {
        fun booking(status: String) = AccountBooking(
            id = Id("b1"),
            status = status,
            sessionId = Id("s1"),
            title = "Spin",
            startAt = Instant.parse("2026-11-20T17:00:00Z"),
            endAt = null,
            locationName = "Studio",
            handle = null,
        )
        assertEquals("confirmed", SessionPreview.of(booking("CONFIRMED")).booking?.status)
        assertNull(SessionPreview.of(booking("cancelled")).booking)
    }

    @Test
    fun aRepeatingActivityReservesAllDatesWithoutOtherDatesListed() {
        val spin = row("s1", "a1", recurring = true)
        assertTrue(SessionPreview.of(spin, listOf(spin)).hasOtherDates)
    }

    @Test
    fun aScheduleRowCarriesTheViewersPlace() {
        assertNull(SessionPreview.of(row("s1", "a1")).booking)
        assertEquals(
            SessionPreview.Booking("confirmed", null, offered = false),
            SessionPreview.of(row("s1", "a1", booking = ViewerBooking("confirmed", null))).booking,
        )
        // A spot on offer adds Accept spot, whatever the status says.
        assertEquals(
            true,
            SessionPreview.of(row("s1", "a1", booking = ViewerBooking("waitlisted", 2, offered = true))).booking?.offered,
        )
    }

    @Test
    fun aMyScheduleRowKnowsWhoTeachesAndWhatItsAbout() {
        val booking = AccountBooking(
            id = Id("b1"),
            status = "waitlisted",
            sessionId = Id("s1"),
            title = "Spin",
            startAt = Instant.parse("2026-11-20T17:00:00Z"),
            endAt = null,
            locationName = "Studio",
            handle = null,
            locationAddress = "1 Main St",
            waitlistPosition = 3,
            description = "Ride hard.",
            isRecurring = true,
            instructors = listOf(StaffRef(Id("p1"), "Sam Lee", "SL", null)),
        )
        val preview = SessionPreview.of(booking)
        assertTrue(preview.knowsDetails)
        assertEquals("Ride hard.", preview.description)
        assertEquals(1, preview.instructors.size)
        assertEquals("1 Main St", preview.locationAddress)
        assertEquals(SessionPreview.Booking("waitlisted", 3), preview.booking)
        assertTrue(preview.hasOtherDates)
    }
}
