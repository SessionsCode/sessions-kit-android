package website.sessions.buyer.ui.products

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The product sheet's Payment section shows only once the server has priced something due. */
class ShowsCardPaymentTest {
    @Test fun showsOnceSomethingIsDue() {
        assertTrue(showsCardPayment(soldOut = false, previewedAmountDue = 16837))
    }

    @Test fun waitsForThePreview() {
        assertFalse(showsCardPayment(soldOut = false, previewedAmountDue = null))
    }

    @Test fun hidesWhenACodeCoversItAll() {
        assertFalse(showsCardPayment(soldOut = false, previewedAmountDue = 0))
    }

    @Test fun hidesWhenSoldOut() {
        assertFalse(showsCardPayment(soldOut = true, previewedAmountDue = 16837))
    }
}
