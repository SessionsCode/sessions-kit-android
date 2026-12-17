package website.sessions.buyer.ui.account

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A gift card link's pending code goes to its own business's account, once. */
class PendingGiftCardRedeemTest {
    @After
    fun clear() {
        PendingGiftCardRedeem.target.value = null
    }

    @Test
    fun theMatchingAccountTakesTheCodeOnce() {
        PendingGiftCardRedeem.target.value = PendingGiftCardRedeem.Target("tremble-ottawa", "TL3F-73JH")
        assertEquals("TL3F-73JH", PendingGiftCardRedeem.take("tremble-ottawa"))
        assertNull(PendingGiftCardRedeem.target.value)
        assertNull(PendingGiftCardRedeem.take("tremble-ottawa"))
    }

    @Test
    fun anotherBusinessLeavesItForItsOwnAccount() {
        val pending = PendingGiftCardRedeem.Target("tremble-ottawa", "TL3F-73JH")
        PendingGiftCardRedeem.target.value = pending
        assertNull(PendingGiftCardRedeem.take("other-studio"))
        assertEquals(pending, PendingGiftCardRedeem.target.value)
    }

    @Test
    fun theHandleMatchesWithoutCase() {
        PendingGiftCardRedeem.target.value = PendingGiftCardRedeem.Target("Tremble-Ottawa", "TL3F-73JH")
        assertEquals("TL3F-73JH", PendingGiftCardRedeem.take("tremble-OTTAWA"))
        assertNull(PendingGiftCardRedeem.target.value)
    }

    @Test
    fun aLinkWithoutACodeStillOpensTheSheetEmpty() {
        PendingGiftCardRedeem.target.value = PendingGiftCardRedeem.Target("tremble-ottawa", "")
        assertEquals("", PendingGiftCardRedeem.take("tremble-ottawa"))
    }
}
