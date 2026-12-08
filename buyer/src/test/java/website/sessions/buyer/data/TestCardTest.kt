package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The native test cards are the web's (`stripeTestCards.ts`) and iPhone's: the same outcomes,
 * order, Stripe tokens and last fours, and only a test key turns the card form into them.
 */
class TestCardTest {
    @Test
    fun matchesTheWebsTestCards() {
        assertEquals(
            listOf(
                "pm_card_visa",
                "pm_card_chargeDeclined",
                "pm_card_chargeDeclinedInsufficientFunds",
                "pm_card_authenticationRequired",
            ),
            TestCard.entries.map { it.paymentMethod },
        )
        assertEquals(listOf("4242", "0002", "9995", "3155"), TestCard.entries.map { it.last4 })
        assertEquals("Visa •••• 0002", TestCard.Declined.cardLine)
    }

    @Test
    fun onlyATestKeyIsTestMode() {
        assertTrue(TestCard.isTestMode("pk_test_51abc"))
        assertFalse(TestCard.isTestMode("pk_live_51abc"))
        assertFalse(TestCard.isTestMode(null))
        assertFalse(TestCard.isTestMode(""))
    }
}
