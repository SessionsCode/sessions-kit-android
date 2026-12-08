package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as the web's `showsRemainingCount` tests. */
class RemainingCountTest {
    @Test
    fun countsOnlyASmallNumberOutLoud() {
        assertEquals(10, RemainingCount.THRESHOLD)
        assertTrue(RemainingCount.isShown(1))
        assertTrue(RemainingCount.isShown(10))
        assertFalse(RemainingCount.isShown(11))
        // The Update booking sheet on a 120-place show.
        assertFalse(RemainingCount.isShown(118))
    }

    @Test
    fun leavesZeroAndUnknownToTheSoldOutCopy() {
        assertFalse(RemainingCount.isShown(0))
        assertFalse(RemainingCount.isShown(-2))
        assertFalse(RemainingCount.isShown(null))
    }

    @Test
    fun holdsAKnownRoomToItsOwnFewShare() {
        assertEquals(3, RemainingCount.fewSpotsThreshold(12))
        assertEquals(4, RemainingCount.fewSpotsThreshold(16))
        assertEquals(30, RemainingCount.fewSpotsThreshold(150))
        assertTrue(RemainingCount.isShown(3, capacity = 12))
        assertFalse(RemainingCount.isShown(8, capacity = 12))
        assertTrue(RemainingCount.isShown(10, capacity = 120))
        assertFalse(RemainingCount.isShown(20, capacity = 120))
        assertTrue(RemainingCount.isShown(6, capacity = null))
        assertTrue(RemainingCount.isShown(6, capacity = 0))
    }
}
