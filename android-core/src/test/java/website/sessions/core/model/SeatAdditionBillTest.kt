package website.sessions.core.model

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The shared bill as the Business app's staff ledger draws it: straight from
 * `seatAdditionPreview`'s lines, with the total named "Added to the balance".
 * The buyer adapter's cases are in android-buyer's `SeatAdditionBillTest`.
 */
class SeatAdditionBillTest {
    private val labels = SeatAdditionBill.Labels(
        subtotal = "",
        dueNow = "Added to the balance · 2 places",
        discount = "Discount",
        fee = "Fee",
        tax = "Tax",
        otherTax = "Other tax",
        quantity = { quantity, amount -> "$quantity × $amount" },
        taxWithRate = { name, rate -> "$name ($rate)" },
    )

    private fun money(cents: Int) = (if (cents < 0) "-" else "") + "$" + "%d.%02d".format(kotlin.math.abs(cents) / 100, kotlin.math.abs(cents) % 100)

    /** Two $34 Adult places with a $2.50 booking fee, $5 off, GST and QST at a Montréal venue. */
    @Test
    fun itemizesWhatStaffChargeOntoTheBalance() {
        val bill = SeatAdditionBill.of(
            lines = listOf(SeatAdditionBill.Line("Adult", 2, amount = 6800, unitAmount = 3650, feeAmount = 250, feeName = "Booking fee")),
            tax = 1018,
            amount = 7818,
            taxBreakdown = listOf(
                SeatAdditionBill.TaxLine("GST", 340, 50_000),
                SeatAdditionBill.TaxLine("QST", 678, 99_750),
            ),
            labels = labels,
            money = ::money,
            rate = { SeatAdditionBill.formatRate(it, Locale.CANADA) },
        )!!
        assertEquals(listOf("Adult"), bill.items.map { it.label })
        assertEquals("2 × $34.00", bill.items.single().detail)
        assertEquals(listOf("Booking fee", "Discount", "GST (5%)", "QST (9.975%)"), bill.adjustments.map { it.label })
        assertEquals(listOf(500, -500, 340, 678), bill.adjustments.map { it.cents })
        // The rows add up to what lands on the balance — the toggle's "Charge $78.18".
        assertEquals(bill.due.cents, (bill.items + bill.adjustments).sumOf { it.cents })
        assertEquals("Added to the balance · 2 places", bill.due.label)
        assertEquals(7818, bill.due.cents)
    }

    /** Places a pass settles part of don't add up, so the ledger keeps a row per type. */
    @Test
    fun declinesLinesThatDoNotAddUp() {
        assertNull(
            SeatAdditionBill.of(
                lines = listOf(SeatAdditionBill.Line("Adult", 2, amount = 3400, unitAmount = 3400)),
                tax = 0,
                amount = 1700,
                taxBreakdown = emptyList(),
                labels = labels,
                money = ::money,
                rate = { null },
            ),
        )
    }
}
