package website.sessions.buyer.ui.checkout

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.ui.checkout.CheckoutCodeFormat.SlotGroup

class CheckoutCodeFormatTest {
    @Test
    fun `a gift card shows its last four only`() {
        assertEquals("•••• 32J4", CheckoutCodeFormat.maskedGiftCard("tl3f-73jh-r4n2-32j4"))
        assertEquals("32J4", CheckoutCodeFormat.lastFour(" TL3F 73JH R4N2 32J4 "))
    }

    @Test
    fun `the slot fills group by group and dots the rest`() {
        assertEquals(
            listOf(SlotGroup("TL3F", 0), SlotGroup("73J", 1), SlotGroup("", 4), SlotGroup("", 4)),
            CheckoutCodeFormat.slotGroups("tl3f-73j"),
        )
    }

    @Test
    fun `an empty field is four groups of dots`() {
        assertEquals(List(4) { SlotGroup("", 4) }, CheckoutCodeFormat.slotGroups(""))
    }

    @Test
    fun `a longer code grows the slot`() {
        val groups = CheckoutCodeFormat.slotGroups("AAAABBBBCCCCDDDDE")
        assertEquals(5, groups.size)
        assertEquals(SlotGroup("E", 3), groups.last())
    }
}
