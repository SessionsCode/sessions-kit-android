package website.sessions.buyer.ui.booking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.ReleaseCredits
import website.sessions.buyer.data.SeatAdditionQuote
import website.sessions.buyer.data.SeatReleaseQuote
import website.sessions.core.model.Id

/**
 * What Update booking says the marked places give back beside places added in the same change, and
 * what it keeps once the new places have joined: the web's `creditsCovering`/`creditsBack`.
 */
class UpdateBookingReleaseCreditsTest {
    private val marked = Id("gid://Sessions/Admission/2")
    private val release = SeatReleaseQuote(refundAmount = 0, balanceReleased = 0, collectedAmount = 0, restoredCredits = 1, refunds = emptyList())
    private val covered = SeatAdditionQuote(currency = "CAD", charged = false, amount = 0, placesLeft = null, lines = emptyList(), tax = 0, creditsFromReleasing = 1)
    private val combined = BookingManagementViewModel.UpdateState(removing = setOf(marked), plainAdd = 1, release = release, addition = covered)

    @Test fun aCreditTheNewPlaceSpendsIsNotBack() {
        assertEquals(ReleaseCredits(back = 0, covering = 1), combined.releaseCredits)
    }

    @Test fun givingBackAloneReturnsEveryCredit() {
        // A stale addition quote from before the new place was taken off spends nothing.
        val alone = combined.copy(plainAdd = 0)
        assertEquals(ReleaseCredits(back = 1, covering = 0), alone.releaseCredits)
    }

    @Test fun marksTheServerGaveBackClearWithTheNewPlaces() {
        val after = combined.afterPlacesAdded(released = 1)
        assertEquals(0, after.addedCount)
        assertTrue(after.removing.isEmpty())
        assertNull(after.release)
    }

    @Test fun marksStayForTheGiveBackThatFollows() {
        val after = combined.afterPlacesAdded(released = 0)
        assertEquals(0, after.addedCount)
        assertEquals(setOf(marked), after.removing)
        assertEquals(release, after.release)
    }
}
