package website.sessions.buyer.ui.booking

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.data.RefundShare

/** Update booking's tray reads a refund as one line per place the money goes back to. */
class UpdateRefundLinesTest {
    private fun card(amount: Int, last4: String, brand: String = "visa") = RefundShare(amount, "card", brand, last4)

    @Test
    fun sharesToTheSameCardAddUp() {
        val merged = mergedRefunds(listOf(card(1100, "4242"), card(1400, "4242")))
        assertEquals(listOf(2500), merged.map { it.amount })
    }

    @Test
    fun eachDestinationKeepsItsLineInOrder() {
        val merged = mergedRefunds(
            listOf(
                card(1100, "4242"),
                RefundShare(500, "giftCard", null, null, giftCardCode = "ABCD-1234"),
                card(1400, "0005", brand = "amex"),
                card(300, "4242"),
            ),
        )
        assertEquals(listOf(1400, 500, 1400), merged.map { it.amount })
        assertEquals(listOf("4242", null, "0005"), merged.map { it.cardLast4 })
    }

    @Test
    fun aCardNobodyNamedKeepsItsOwnLine() {
        // Two unnamed cards are not one destination, as on the web.
        val merged = mergedRefunds(listOf(RefundShare(1100, "stripe", null, null), RefundShare(1400, "stripe", null, null)))
        assertEquals(listOf(1100, 1400), merged.map { it.amount })
    }

    @Test
    fun emptySharesAreLeftOut() {
        assertEquals(emptyList<RefundShare>(), mergedRefunds(listOf(card(0, "4242"))))
    }

    private fun ticket(number: Int, type: String?) = website.sessions.buyer.data.ManagedTicket(
        id = website.sessions.core.model.Id("gid://Sessions/Admission/$number"),
        number = number,
        participantId = null,
        participantName = null,
        avatarUrl = null,
        typeName = type,
        rowLabel = null,
        seatLabel = null,
        checkedIn = false,
        shareUrl = null,
        googleWalletUrl = null,
    )

    @Test
    fun placesGoingAreGroupedByTicketTypeInPartyOrder() {
        val groups = goingByType(listOf(ticket(3, "Student"), ticket(4, "Adult"), ticket(6, "Student"), ticket(7, null)), "Guest")
        assertEquals(listOf("Student", "Adult", "Guest"), groups.map { it.first })
        assertEquals(listOf(listOf(3, 6), listOf(4), listOf(7)), groups.map { g -> g.second.map { it.number } })
    }
}
