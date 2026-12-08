package website.sessions.buyer.ui.checkout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.buyer.data.TestCard

/** When a presentation skips Stripe's card form for a test card, and which card it confirms with. */
class TestCardToConfirmTest {
    @Test
    fun aLiveKeyAlwaysShowsTheCardForm() {
        assertNull(testCardToConfirm("pk_live_1", isSetupIntent = false, testCard = TestCard.Declined))
        assertNull(testCardToConfirm("pk_live_1", isSetupIntent = true, testCard = TestCard.Success))
    }

    @Test
    fun aTestKeyPaymentConfirmsWithTheChosenCard() {
        assertEquals(TestCard.InsufficientFunds, testCardToConfirm("pk_test_1", isSetupIntent = false, testCard = TestCard.InsufficientFunds))
        assertEquals(TestCard.Success, testCardToConfirm("pk_test_1", isSetupIntent = false, testCard = null))
    }

    @Test
    fun aTestKeySetupKeepsTheFormUnlessACardIsNamed() {
        // The add-card wallet: the platform key, a test key until the platform goes live.
        assertNull(testCardToConfirm("pk_test_1", isSetupIntent = true, testCard = null))
        assertEquals(TestCard.Success, testCardToConfirm("pk_test_1", isSetupIntent = true, testCard = TestCard.Success))
    }
}
