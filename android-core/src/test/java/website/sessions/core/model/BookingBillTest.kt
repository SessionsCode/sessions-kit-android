package website.sessions.core.model

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as the web's `booking-bill.test.ts` and iOS's `BookingBillTests`. */
class BookingBillTest {
    private val labels = BookingBill.Labels(
        subtotal = "Subtotal",
        total = "Total",
        discount = "Discount",
        fee = "Fee",
        tax = "Tax",
        otherTax = "Other tax",
        tip = "Tip",
        donation = "Donation",
        quantity = { quantity, amount -> "$quantity × $amount" },
        ticketCount = { count -> "$count tickets" },
        taxWithRate = { name, rate -> "$name ($rate)" },
    )

    private fun money(cents: Int) = (if (cents < 0) "-" else "") + "$" + "%d.%02d".format(kotlin.math.abs(cents) / 100, kotlin.math.abs(cents) % 100)

    private fun bill(orders: List<BookingBill.Order>, session: String? = "s1") =
        BookingBill.of(orders, session, labels, ::money) { SeatAdditionBill.formatRate(it, Locale.CANADA) }

    /** Two $34 Adult tickets with a $2.50 booking fee each, at a Montréal venue. */
    @Test
    fun itemizesTheBookingFeeAndEachQuebecTaxToTheTotal() {
        val bill = bill(
            listOf(
                BookingBill.Order(
                    total = 8394,
                    taxTotal = 1094,
                    taxBreakdown = listOf(SeatAdditionBill.TaxLine("GST", 365, 50_000), SeatAdditionBill.TaxLine("QST", 729, 99_750)),
                    items = listOf(BookingBill.Order.Item("i1", "Adult", 2, 3650, feeAmount = 250, feeName = "Booking fee", sessionId = "s1")),
                ),
            ),
        )!!
        assertEquals(listOf("Adult"), bill.items.map { it.label })
        assertEquals(listOf(6800), bill.items.map { it.cents })
        assertEquals("2 × $34.00", bill.items.single().detail)
        assertTrue(bill.showsSubtotal)
        assertEquals(6800, bill.subtotal.cents)
        assertEquals(listOf("Booking fee", "GST (5%)", "QST (9.975%)"), bill.adjustments.map { it.label })
        assertEquals(listOf(500, 365, 729), bill.adjustments.map { it.cents })
        assertEquals("2 × $2.50", bill.adjustments.first().detail)
        assertEquals(8394, bill.total.cents)
    }

    @Test
    fun sumsEveryOrderAndSaysTheDiscountTipAndUnsplitTax() {
        val bill = bill(
            listOf(
                BookingBill.Order(total = 2260, discountTotal = 500, taxTotal = 260, tipTotal = 500, items = listOf(BookingBill.Order.Item("a", "Drop-in", 1, 2000))),
                BookingBill.Order(total = 1130, taxTotal = 130, items = listOf(BookingBill.Order.Item("b", "Table of 4", 4, 250, quantityStep = 4))),
            ),
        )!!
        assertEquals(listOf(null, "4 tickets"), bill.items.map { it.detail })
        assertEquals(listOf("Discount", "Tax", "Tip"), bill.adjustments.map { it.label })
        assertEquals(listOf(-500, 390, 500), bill.adjustments.map { it.cents })
        assertEquals(3390, bill.total.cents)
    }

    @Test
    fun drawsNoBillForAPassOtherDatesOrNoLines() {
        assertNull(bill(listOf(BookingBill.Order(0, items = listOf(BookingBill.Order.Item("a", "Class", 1, 2000, entitlementCreditAmount = 1))))))
        assertNull(
            bill(
                listOf(
                    BookingBill.Order(
                        4000,
                        items = listOf(
                            BookingBill.Order.Item("a", "Class", 1, 2000, sessionId = "s1"),
                            BookingBill.Order.Item("b", "Class", 1, 2000, sessionId = "s2"),
                        ),
                    ),
                ),
            ),
        )
        assertNull(bill(listOf(BookingBill.Order(0, items = emptyList()))))
        assertNull(bill(emptyList()))
    }

    @Test
    fun aSingleLineWithNothingOnItHasNoSubtotal() {
        val bill = bill(listOf(BookingBill.Order(2000, items = listOf(BookingBill.Order.Item("a", "Drop-in", 1, 2000)))))!!
        assertFalse(bill.showsSubtotal)
        assertEquals(2000, bill.total.cents)
    }

    /**
     * Fees grouped by name and unit (a blank name falls back to "Fee"; one ticket's fee has no
     * "1 ×"), the same tax across orders said once and a zero line skipped, a rate of nothing
     * named bare, what the split leaves over as "Other tax", and the donation.
     */
    @Test
    fun groupsFeesAndTaxesAndSaysTheLeftoverTaxAndDonation() {
        val bill = bill(
            listOf(
                BookingBill.Order(
                    total = 9000,
                    taxTotal = 900,
                    donationTotal = 300,
                    taxBreakdown = listOf(
                        SeatAdditionBill.TaxLine("GST", 250, 50_000),
                        SeatAdditionBill.TaxLine("Levy", 100, 0),
                        SeatAdditionBill.TaxLine("QST", 0, 99_750),
                    ),
                    items = listOf(
                        BookingBill.Order.Item("a", "Adult", 2, 3000, feeAmount = 250, feeName = "Booking fee"),
                        BookingBill.Order.Item("b", "Child", 1, 2000, feeAmount = 250, feeName = " Booking fee "),
                        BookingBill.Order.Item("c", "Patron", 1, 1500, feeAmount = 100, feeName = "  "),
                    ),
                ),
                BookingBill.Order(
                    total = 500,
                    taxTotal = 150,
                    taxBreakdown = listOf(SeatAdditionBill.TaxLine("GST", 150, 50_000)),
                    items = listOf(BookingBill.Order.Item("d", "Add-on", 1, 350)),
                ),
            ),
        )!!
        assertEquals(
            listOf("Booking fee", "Fee", "GST (5%)", "Levy", "Other tax", "Donation"),
            bill.adjustments.map { it.label },
        )
        assertEquals(listOf(750, 100, 400, 100, 550, 300), bill.adjustments.map { it.cents })
        assertEquals(listOf("3 × $2.50", null), bill.adjustments.take(2).map { it.detail })
    }
}
