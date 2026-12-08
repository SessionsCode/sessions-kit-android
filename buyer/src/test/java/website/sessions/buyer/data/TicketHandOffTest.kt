package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.model.Id

/** #5368: a hand-off link's `?tickets=` quote, as the web's sheet applies it. The same cases as iOS's `TicketHandOffTests.swift`. */
class TicketHandOffTest {
    private val adult = TicketType(Id("gid://Sessions/Price/adult"), "Adult", null, unitPrice = 3400, maxPerOrder = null, available = null)
    private val student = TicketType(Id("gid://Sessions/Price/student"), "Student & senior", null, unitPrice = 2500, maxPerOrder = null, available = null)
    private val group = TicketType(Id("gid://Sessions/Price/group"), "Group of 4", null, unitPrice = 9000, maxPerOrder = null, available = null, quantityStep = 4)
    private val selection = TicketSelection(listOf(adult, student, group), remainingCapacity = null)

    @Test
    fun readsTheParamAsTheWebWritesIt() {
        val url = "https://go.sessions.website/@lamplight/schedule/s1?tickets=adult:2,gid%3A%2F%2FSessions%2FPrice%2Fstudent:1,bad,child:0,adult:1"
        assertEquals(listOf(TicketQuantity("adult", 3), TicketQuantity("student", 1)), TicketsParam.tickets(url))
        assertEquals(emptyList<TicketQuantity>(), TicketsParam.parse(null))
    }

    @Test
    fun handsTheQuoteToThatSessionOnce() {
        TicketHandOff.offer(listOf(TicketQuantity("adult", 2)), "gid://Sessions/Session/s1")
        assertNull(TicketHandOff.take("s2"))
        assertEquals(listOf(TicketQuantity("adult", 2)), TicketHandOff.take("s1"))
        assertNull(TicketHandOff.take("s1"))
    }

    @Test
    fun picksTheBandsWithoutSeats() {
        val picked = selection.applying(listOf(TicketQuantity("adult", 2), TicketQuantity("student", 1), TicketQuantity("senior", 4)))
        assertEquals(2, picked.quantity(adult))
        assertEquals(1, picked.quantity(student))
        assertEquals(3, picked.partySize)
    }

    /** The owner's call: the quoted bands are the types of the first seats picked, in order; seats past the quote are the default. */
    @Test
    fun givesTheFirstSeatsPickedTheQuotedBands() {
        val quote = selection.seatQuote(
            // A set is never one seat's ticket.
            listOf(TicketQuantity("adult", 2), TicketQuantity("student", 1), TicketQuantity("group", 1)),
            limit = 10,
        )
        assertEquals(listOf(adult.id, adult.id, student.id), quote)

        assertEquals(0, selection.quotedForSeats(0, quote).partySize)
        selection.quotedForSeats(2, quote).let {
            assertEquals(2, it.quantity(adult))
            assertEquals(0, it.quantity(student))
        }
        selection.quotedForSeats(3, quote).let {
            assertEquals(2, it.quantity(adult))
            assertEquals(1, it.quantity(student))
        }
        selection.quotedForSeats(4, quote).let {
            assertEquals(3, it.quantity(adult))
            assertEquals(1, it.quantity(student))
            assertEquals(0, it.quantity(group))
        }
    }
}
