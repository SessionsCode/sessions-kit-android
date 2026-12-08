package website.sessions.buyer.ui.sessions

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.R
import website.sessions.buyer.data.TicketType
import website.sessions.core.model.Id

/** The same table as `SessionBookingTests.swift`'s `primaryActionLabel`. */
class BookingActionLabelTest {
    @Test
    fun saysContinueAsTheWebDoes() {
        assertEquals(R.string.common_continue, bookingActionLabel(inWaitingRoom = false, joinsWaitlist = false))
    }

    @Test
    fun theLineAndTheWaitlistOutrankIt() {
        assertEquals(R.string.waiting_room_action, bookingActionLabel(inWaitingRoom = true, joinsWaitlist = false))
        assertEquals(R.string.session_booking_join_waitlist, bookingActionLabel(inWaitingRoom = false, joinsWaitlist = true))
    }

    /** As `SessionBookingTicketTierTests.swift`: the fee inside the price on its own line, "Includes $2.50 booking fee". */
    @Test
    fun theFeeInsideThePriceHasItsOwnLine() {
        val money: (Int) -> String = { String.format(java.util.Locale.US, "$%.2f", it / 100.0) }
        val lastCall = TicketType(Id("l"), "Last Call", null, unitPrice = 4750, maxPerOrder = null, available = null)
        assertEquals(null, ticketFeeLine(lastCall, money, FORMAT, EACH, "Fee"))
        val withBookingFee = lastCall.copy(feeAmount = 250, feeName = "Booking fee")
        assertEquals("Includes $2.50 booking fee", ticketFeeLine(withBookingFee, money, FORMAT, EACH, "Fee"))
        assertEquals("Includes $2.50 fee", ticketFeeLine(withBookingFee.copy(feeName = null), money, FORMAT, EACH, "Fee"))
        // A group rate is priced per set, its fee per ticket.
        assertEquals("Includes $2.50 booking fee each", ticketFeeLine(withBookingFee.copy(quantityStep = 5), money, FORMAT, EACH, "Fee"))
    }

    @Test
    fun feeNamesReadInLowerCase() {
        assertEquals("booking fee", feeNameInSentence("Booking fee"))
        assertEquals("HST levy", feeNameInSentence("HST levy"))
        assertEquals("fee", feeNameInSentence("Fee"))
    }

    private companion object {
        const val FORMAT = "Includes %1\$s %2\$s"
        const val EACH = "Includes %1\$s %2\$s each"
    }
}
