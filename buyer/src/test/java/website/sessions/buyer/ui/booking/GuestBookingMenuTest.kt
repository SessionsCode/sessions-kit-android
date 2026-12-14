package website.sessions.buyer.ui.booking

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket
import website.sessions.core.model.Id

/**
 * What a guest row's long-press menu offers ([guestDoorSheet], [hasGuestMenu]): its door item only when
 * it applies, and no menu at all when nothing does. iPhone's `GuestActionsMenu.items`.
 */
class GuestBookingMenuTest {
    private fun ticket(number: Int, typeName: String? = null) = ManagedTicket(
        id = Id("gid://Sessions/Admission/$number"),
        number = number,
        participantId = null,
        participantName = "Goo Bar",
        avatarUrl = null,
        typeName = typeName,
        rowLabel = null,
        seatLabel = null,
        checkedIn = false,
        shareUrl = null,
        googleWalletUrl = null,
    )

    private fun booking(
        tickets: List<ManagedTicket> = listOf(ticket(1)),
        status: String = "confirmed",
        startsIn: Duration = Duration.ofDays(4),
        spotChangesFor: Duration? = null,
        reschedulableFor: Duration? = null,
    ): ManagedBooking {
        val start = Instant.now().plus(startsIn)
        return ManagedBooking(
            id = Id("gid://Sessions/Booking/guest"),
            status = status,
            admissions = tickets.size,
            checkedIn = false,
            attendanceResponse = null,
            reschedulableUntil = reschedulableFor?.let { Instant.now().plus(it) },
            isSharedWithViewer = false,
            spotId = Id("gid://Sessions/Spot/6"),
            spotLabel = "6",
            bookerParticipantId = null,
            googleWalletUrl = null,
            ticketsGoogleWalletUrl = null,
            tickets = tickets,
            sessionId = null,
            sessionName = "Full Body",
            startAt = start,
            endAt = start.plus(Duration.ofMinutes(45)),
            spotChangesUntil = spotChangesFor?.let { Instant.now().plus(it) },
            asksToConfirm = false,
            businessHandle = "tremble",
            businessName = "TREMBLE",
            currency = "cad",
            zone = ZoneId.of("America/Toronto"),
        )
    }

    @Test
    fun aClassGuestsCodeStaysInTheCheckInStepWhileOneStacksThem() {
        val guest = booking()
        assertNull(guest.guestDoorSheet(offersCode = false))
        // Still a menu: Update applies.
        assertTrue(guest.hasGuestMenu(offersCode = false))
    }

    @Test
    fun bookedOnlyForGuestsTheMenuLeadsWithTheirCode() {
        assertEquals(BookingSheet.CheckIn, booking().guestDoorSheet(offersCode = true))
    }

    @Test
    fun aTicketOrderLeadsWithItsTickets() {
        val guest = booking(tickets = listOf(ticket(1, typeName = "Adult"), ticket(2, typeName = "Adult")))
        assertEquals(BookingSheet.Tickets, guest.guestDoorSheet(offersCode = false))
        assertEquals(BookingSheet.Tickets, guest.guestDoorSheet(offersCode = true))
    }

    // An appointment can't be updated (it reschedules instead), and one whose rescheduling has closed
    // offers neither: each case below then has exactly one reason for its menu.
    private val pastRescheduling = Duration.ofDays(-1)

    @Test
    fun aSpotThatCanStillMoveCountsOnItsOwn() {
        val guest = booking(spotChangesFor = Duration.ofDays(1), reschedulableFor = pastRescheduling)
        assertFalse(guest.canUpdate)
        assertFalse(guest.canReschedule)
        assertTrue(guest.canChangeSpot)
        assertTrue(guest.hasGuestMenu(offersCode = false))
    }

    @Test
    fun anAppointmentThatCanStillMoveCountsOnItsOwn() {
        val guest = booking(reschedulableFor = Duration.ofDays(1))
        assertFalse(guest.canUpdate)
        assertTrue(guest.canReschedule)
        assertTrue(guest.hasGuestMenu(offersCode = false))
    }

    @Test
    fun theirCodeAloneIsAMenuOnlyWhenNoCheckInStepStacksIt() {
        val guest = booking(reschedulableFor = pastRescheduling)
        assertFalse(guest.canUpdate || guest.canReschedule || guest.canChangeSpot)
        assertTrue(guest.hasGuestMenu(offersCode = true))
        assertFalse(guest.hasGuestMenu(offersCode = false))
    }

    @Test
    fun nothingLeftToDoMeansNoMenu() {
        val over = booking(startsIn = Duration.ofDays(-1))
        assertFalse(over.hasGuestMenu(offersCode = true))
        val cancelled = booking(status = "cancelled")
        assertFalse(cancelled.hasGuestMenu(offersCode = true))
    }
}
