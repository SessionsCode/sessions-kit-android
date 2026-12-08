package website.sessions.buyer.ui.booking

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket

/** The same cases as the web's `toggleSeat.test.ts`. */
class SetMatesTest {
    private val group = Id("gid://Sessions/Price/group")

    private fun ticket(number: Int) = ManagedTicket(
        id = Id("gid://Sessions/Admission/$number"),
        number = number,
        participantId = null,
        participantName = null,
        avatarUrl = null,
        typeName = null,
        rowLabel = null,
        seatLabel = null,
        checkedIn = false,
        shareUrl = null,
        googleWalletUrl = null,
        priceId = group,
        quantityStep = 4,
    )

    private fun booking(tickets: List<ManagedTicket>) = ManagedBooking(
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
        sessionName = "Rave",
        startAt = null,
        endAt = null,
        spotChangesUntil = null,
        asksToConfirm = false,
        businessHandle = null,
        businessName = null,
        currency = "cad",
        zone = ZoneId.of("America/Toronto"),
    )

    @Test
    fun marksAWholeSetFromOneTicket() {
        val tickets = (1..8).map(::ticket)
        val marked = setMates(tickets[0], booking(tickets), emptySet(), marking = true)
        assertEquals(4, marked.size)
        assertTrue(tickets[0].id in marked)
    }

    @Test
    fun marksWhatIsLeftOfABrokenSetFirstThenWholeSets() {
        // Two sets of four, one ticket handed to a friend: seven left.
        val tickets = (1..7).map(::ticket)
        val booking = booking(tickets)

        val three = setMates(tickets[0], booking, emptySet(), marking = true)
        assertEquals(3, three.size)

        val set = setMates(tickets[1], booking, three, marking = true)
        assertEquals(4, set.size)
        assertEquals(7, (three + set).size)

        // Undone the same way: the whole set first, then the three.
        val undone = setMates(tickets[1], booking, three + set, marking = false)
        assertEquals(4, undone.size)
        val back = (three + set) - undone
        assertEquals(3, setMates(back.first().let { id -> tickets.first { it.id == id } }, booking, back, marking = false).size)
    }
}
