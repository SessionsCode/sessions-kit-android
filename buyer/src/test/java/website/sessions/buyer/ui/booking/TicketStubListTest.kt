package website.sessions.buyer.ui.booking

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket
import website.sessions.core.model.Id

/**
 * The booked timeline's ticket stubs: drawn for a show's tickets or a class's sold at ticket types,
 * listed row by row and seat by seat as the web's `TicketStubList` lists them.
 */
class TicketStubListTest {
    private fun ticket(number: Int, row: String? = null, seat: String? = null, type: String? = "Adult") = ManagedTicket(
        id = Id("gid://Sessions/Admission/$number"),
        number = number,
        participantId = null,
        participantName = null,
        avatarUrl = null,
        typeName = type,
        rowLabel = row,
        seatLabel = seat,
        checkedIn = false,
        shareUrl = null,
        googleWalletUrl = null,
    )

    private fun booking(tickets: List<ManagedTicket>, performance: Boolean = true) = ManagedBooking(
        id = Id("gid://Sessions/Booking/1"),
        status = "confirmed",
        admissions = tickets.size,
        checkedIn = false,
        attendanceResponse = null,
        reschedulableUntil = null,
        isSharedWithViewer = false,
        spotId = null,
        spotLabel = null,
        bookerParticipantId = null,
        googleWalletUrl = null,
        ticketsGoogleWalletUrl = null,
        tickets = tickets,
        sessionId = null,
        sessionName = "The Lighthouse Keeper",
        startAt = null,
        endAt = null,
        spotChangesUntil = null,
        asksToConfirm = false,
        isPerformance = performance,
        businessHandle = "lamplight",
        businessName = "Lamplight Theatre",
        currency = "cad",
        zone = ZoneId.of("America/Toronto"),
    )

    @Test
    fun aShowsTicketsAreStubs() {
        assertTrue(booking(listOf(ticket(1, "C", "4"), ticket(2, "C", "5"))).showsTicketStubs)
    }

    @Test
    fun aClassSoldAtTicketTypesHasStubs() {
        assertTrue(booking(listOf(ticket(1)), performance = false).showsTicketStubs)
    }

    @Test
    fun aPartyAtAPlainClassHasNoStubs() {
        assertFalse(booking(listOf(ticket(1, type = null), ticket(2, type = null)), performance = false).showsTicketStubs)
    }

    @Test
    fun aShowsUntypedSeatsAreStubs() {
        // No ticket type: the show alone makes them tickets.
        assertTrue(booking(listOf(ticket(1, "C", "4", type = null), ticket(2, "C", "5", type = null))).showsTicketStubs)
    }

    @Test
    fun aShowsLoneUntypedUnseatedPlaceHasNoStubs() {
        assertFalse(booking(listOf(ticket(1, type = null))).showsTicketStubs)
    }

    @Test
    fun mixedLabelsCompareTheirNumbersAsNumbers() {
        // As the web's `localeCompare(…, {numeric: true})` and iPhone's `localizedStandardCompare`: R9 before R10.
        val tickets = listOf(ticket(1, "R10", "1"), ticket(2, "R9", "10A"), ticket(3, "R9", "9A"))
        assertEquals(listOf(3, 2, 1), tickets.sortedWith(TicketSeatOrder).map { it.number })
    }

    @Test
    fun unseatedTicketsGroupByType() {
        // The web's `orderTickets`, which numbers a wallet pass by.
        val tickets = listOf(ticket(1, type = "Student"), ticket(2, type = "Adult"), ticket(3, type = "Student"), ticket(4, type = "Adult"))
        assertEquals(listOf(2, 4, 1, 3), tickets.sortedWith(TicketSeatOrder).map { it.number })
    }

    @Test
    fun seatsReadRowByRowAndSeatBySeat() {
        val tickets = listOf(ticket(1, "C", "10"), ticket(2, "C", "6"), ticket(3, "B", "12"), ticket(4, "C", "5"))
        assertEquals(listOf(3, 4, 2, 1), tickets.sortedWith(TicketSeatOrder).map { it.number })
    }

    @Test
    fun unseatedTicketsKeepTheirOrder() {
        val tickets = listOf(ticket(1), ticket(2), ticket(3))
        assertEquals(listOf(1, 2, 3), tickets.sortedWith(TicketSeatOrder).map { it.number })
    }

    @Test
    fun seatedTicketsLeadUnseatedOnes() {
        val tickets = listOf(ticket(1), ticket(2, "C", "6"), ticket(3), ticket(4, "C", "5"))
        assertEquals(listOf(4, 2, 1, 3), tickets.sortedWith(TicketSeatOrder).map { it.number })
    }
}
