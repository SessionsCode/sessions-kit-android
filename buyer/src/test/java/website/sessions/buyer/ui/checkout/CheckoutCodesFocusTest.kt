package website.sessions.buyer.ui.checkout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which code is still to take TalkBack's focus (#6927): one that applies while the checkout is
 * up, never one already on as it opens, and none once that code is removed again.
 */
class CheckoutCodesFocusTest {
    @Test
    fun `a code already applied as the checkout opens takes no focus`() {
        val focus = CheckoutCodesFocus(discount = "SPRING", giftCard = null)
        focus.observe(CheckoutCodeKind.Discount, "SPRING")
        focus.observe(CheckoutCodeKind.GiftCard, null)
        assertNull(focus.pending)
    }

    @Test
    fun `a code that applies while the checkout is up takes it`() {
        val focus = CheckoutCodesFocus(discount = null, giftCard = null)
        focus.observe(CheckoutCodeKind.GiftCard, "TL3F73JHR4N232J4")
        assertEquals(CheckoutCodeKind.GiftCard, focus.pending)
    }

    @Test
    fun `removing the code before it took focus clears it, and the next one takes it`() {
        val focus = CheckoutCodesFocus(discount = null, giftCard = null)
        focus.observe(CheckoutCodeKind.Discount, "SPRING")
        focus.observe(CheckoutCodeKind.Discount, null)
        assertNull(focus.pending)
        focus.observe(CheckoutCodeKind.Discount, "SUMMER")
        assertEquals(CheckoutCodeKind.Discount, focus.pending)
    }

    @Test
    fun `removing the other kind leaves the arrival waiting`() {
        val focus = CheckoutCodesFocus(discount = null, giftCard = "TL3F73JHR4N232J4")
        focus.observe(CheckoutCodeKind.Discount, "SPRING")
        focus.observe(CheckoutCodeKind.GiftCard, null)
        assertEquals(CheckoutCodeKind.Discount, focus.pending)
    }
}
