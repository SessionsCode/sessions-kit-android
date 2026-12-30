package website.sessions.buyer.ui.account

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** The receipt and balance sheets show cents, as iPhone's receipt and the web's do. */
class ReceiptMoneyTest {
    @Test
    fun aWholeAmountKeepsItsCents() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("$50.00", formatMoney(5000, "usd"))
            assertEquals("$12.50", formatMoney(1250, "CAD"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
