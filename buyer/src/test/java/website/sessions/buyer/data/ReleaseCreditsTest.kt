package website.sessions.buyer.data

import org.junit.Test
import org.junit.Assert.assertEquals

/** What the marks give back beside places added in the same change — the web's bar and breakdown. */
class ReleaseCreditsTest {
    @Test fun aCreditThatPaysForTheNewPlaceIsNotBack() {
        assertEquals(ReleaseCredits(back = 0, covering = 1), ReleaseCredits.split(1, 1, combined = true))
    }

    @Test fun onlyWhatTheNewPlacesLeaveGoesBack() {
        assertEquals(ReleaseCredits(back = 1, covering = 1), ReleaseCredits.split(2, 1, combined = true))
    }

    @Test fun givingBackAloneReturnsEveryCredit() {
        assertEquals(ReleaseCredits(back = 2, covering = 0), ReleaseCredits.split(2, 2, combined = false))
    }
}
