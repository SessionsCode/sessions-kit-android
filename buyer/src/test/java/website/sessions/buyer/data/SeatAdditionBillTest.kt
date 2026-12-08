package website.sessions.buyer.data

import java.util.Locale
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.SeatAdditionBill

/** The same cases as the web's `UpdateBookingSheet.test.tsx` → `additionBill`. */
class SeatAdditionBillTest {
    private val labels = SeatAdditionBill.Labels(
        subtotal = "Subtotal",
        dueNow = "Due now",
        discount = "Discount",
        fee = "Fee",
        tax = "Tax",
        otherTax = "Other tax",
        quantity = { quantity, amount -> "$quantity × $amount" },
        taxWithRate = { name, rate -> "$name ($rate)" },
    )

    private fun money(cents: Int) = "%s$%d.%02d".format(if (cents < 0) "-" else "", kotlin.math.abs(cents) / 100, kotlin.math.abs(cents) % 100)

    private fun bill(quote: SeatAdditionQuote) =
        SeatAdditionBill.of(quote, labels, ::money) { SeatAdditionBill.formatRate(it, Locale.CANADA) }

    private fun quote(lines: List<SeatAdditionQuote.Line>, tax: Int, amount: Int, taxBreakdown: List<SeatAdditionQuote.TaxLine> = emptyList()) =
        SeatAdditionQuote("CAD", charged = true, amount = amount, placesLeft = null, lines = lines, tax = tax, taxBreakdown = taxBreakdown)

    /** One $34 Adult ticket with a $2.50 booking fee at a Montréal venue. */
    @Test
    fun itemizesTheBookingFeeAndEachQuebecTax() {
        val bill = bill(
            quote(
                lines = listOf(SeatAdditionQuote.Line("Adult", 1, 3650, unitAmount = 3650, feeAmount = 250, feeName = "Booking fee")),
                tax = 547,
                amount = 4197,
                taxBreakdown = listOf(
                    SeatAdditionQuote.TaxLine("GST", 183, 50_000),
                    SeatAdditionQuote.TaxLine("QST", 364, 99_750),
                ),
            ),
        )!!
        assertEquals(listOf("Adult" to 3400), bill.items.map { it.label to it.cents })
        assertNull(bill.items.single().detail)
        assertEquals(3400, bill.subtotal.cents)
        assertEquals(
            listOf("Booking fee" to 250, "GST (5%)" to 183, "QST (9.975%)" to 364),
            bill.adjustments.map { it.label to it.cents },
        )
        assertEquals("Due now" to 4197, bill.due.label to bill.due.cents)
    }

    @Test
    fun groupsFeesAndSaysQuantities() {
        val bill = bill(
            quote(
                lines = listOf(
                    SeatAdditionQuote.Line("Adult", 2, 7300, unitAmount = 3650, feeAmount = 250, feeName = "Booking fee"),
                    SeatAdditionQuote.Line("Student", 1, 2650, unitAmount = 2650, feeAmount = 250, feeName = " Booking fee "),
                    SeatAdditionQuote.Line("Child", 1, 1000, unitAmount = 1000, feeAmount = 100),
                ),
                tax = 0,
                amount = 10950,
            ),
        )!!
        assertEquals(listOf("2 × $34.00", null, null), bill.items.map { it.detail })
        assertEquals(listOf("Booking fee", "Fee"), bill.adjustments.map { it.label })
        assertEquals(listOf("3 × $2.50", null), bill.adjustments.map { it.detail })
        assertEquals(listOf(750, 100), bill.adjustments.map { it.cents })
    }

    @Test
    fun showsADiscountAndWhatTheSplitLeavesOver() {
        val bill = bill(
            quote(
                lines = listOf(SeatAdditionQuote.Line("Adult", 2, 6000, unitAmount = 3400)),
                tax = 900,
                amount = 6900,
                taxBreakdown = listOf(SeatAdditionQuote.TaxLine("GST", 300, 50_000)),
            ),
        )!!
        assertEquals(
            listOf("Discount" to -800, "GST (5%)" to 300, "Other tax" to 600),
            bill.adjustments.map { it.label to it.cents },
        )
    }

    @Test
    fun saysPlainTaxWithNoSplit() {
        val bill = bill(quote(listOf(SeatAdditionQuote.Line("Adult", 1, 3400, unitAmount = 3400)), tax = 442, amount = 3842))!!
        assertEquals(listOf("Tax"), bill.adjustments.map { it.label })
    }

    @Test
    fun fallsBackWithoutPricesOrWhenTheLinesDoNotAddUp() {
        assertNull(bill(quote(listOf(SeatAdditionQuote.Line("Adult", 1, 3400)), tax = 0, amount = 3400)))
        assertNull(bill(quote(listOf(SeatAdditionQuote.Line("Adult", 1, 3400, unitAmount = 3400)), tax = 0, amount = 1000)))
        assertNull(bill(quote(emptyList(), tax = 0, amount = 0)))
    }

    @Test
    fun formatsRatesInTheLocale() {
        assertEquals("9.975%", SeatAdditionBill.formatRate(99_750, Locale.CANADA))
        assertEquals("5%", SeatAdditionBill.formatRate(50_000, Locale.CANADA))
        assertNull(SeatAdditionBill.formatRate(0, Locale.CANADA))
        assertTrue(SeatAdditionBill.formatRate(99_750, Locale.CANADA_FRENCH)!!.startsWith("9,975"))
    }

    @Test
    fun decodesAQuoteFromBeforeThePrices() {
        val json = Json { ignoreUnknownKeys = true }
        val preview = json.decodeFromString(
            BmAdditionPreviewData.Preview.serializer(),
            """{"charged":true,"amount":100,"currency":"CAD","lines":[{"name":"A","quantity":1,"amount":100}],"tax":0}""",
        )
        assertNull(preview.lines.single().unitAmount)
        assertEquals(emptyList<BmAdditionPreviewData.TaxLine>(), preview.taxBreakdown)
    }
}
