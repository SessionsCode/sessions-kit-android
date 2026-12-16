package website.sessions.buyer.ui.products

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.R
import website.sessions.buyer.data.BookedPaymentChipLine
import website.sessions.core.util.Money
import website.sessions.core.util.UiText

/** What paid, on a bought product's payment card — the web's `purchasedPaymentLines`. */
class PurchasePaymentLinesTest {
    private fun lines(amount: Int, total: Int, brand: String? = null, last4: String? = null) =
        purchasePaymentLines(CompletedProductPurchase(amount = amount, total = total, cardBrand = brand, cardLast4 = last4), "CAD")

    private fun isPaid(line: BookedPaymentChipLine) =
        line.id == "paid" && line.method == null && (line.label as UiText.Res).id == R.string.session_booking_paid_label

    @Test fun aKnownCardSaysWhatItWasCharged() {
        // A gift card took $10 off first: the card line carries the $34.25 it paid, not the total.
        val only = lines(amount = 3425, total = 4425, brand = "visa", last4 = "4242").single()
        assertFalse(isPaid(only))
        assertEquals("visa", only.cardBrand)
        assertEquals(Money.format(3425, "CAD"), only.amount)
    }

    @Test fun anUnknownCardIsOnePaidLineWithTheTotal() {
        val only = lines(amount = 4425, total = 4425).single()
        assertTrue(isPaid(only))
        assertEquals(Money.format(4425, "CAD"), only.amount)
    }

    @Test fun aGiftCardThatCoveredItAllIsOnePaidLineWithTheTotal() {
        val only = lines(amount = 0, total = 4425, brand = "visa", last4 = "4242").single()
        assertTrue(isPaid(only))
        assertEquals(Money.format(4425, "CAD"), only.amount)
    }

    @Test fun aFreePurchaseHasNoLine() {
        assertTrue(lines(amount = 0, total = 0).isEmpty())
    }
}
