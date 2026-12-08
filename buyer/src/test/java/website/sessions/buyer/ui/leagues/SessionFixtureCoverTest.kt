package website.sessions.buyer.ui.leagues

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.buyer.R
import website.sessions.buyer.data.FixtureOutcome
import website.sessions.buyer.data.LeagueFixture
import website.sessions.buyer.data.ScoreSide
import website.sessions.core.model.Id

/**
 * The status a league fixture's session-page cover prints under its matchup —
 * the web cover's and iOS's "Final", "In progress", "Up next".
 */
class SessionFixtureCoverTest {
    private val now = Instant.parse("2027-01-15T19:00:00Z")

    private fun fixture(outcome: FixtureOutcome, startAt: Instant? = null, endAt: Instant? = null) = LeagueFixture(
        id = Id("s1"),
        title = "Spikers vs Diggers",
        startAt = startAt,
        endAt = endAt,
        homeName = "Spikers",
        awayName = "Diggers",
        locationName = null,
        isViewerBooked = false,
        outcome = outcome,
    )

    @Test fun aScoredFixtureIsFinal() {
        val row = fixture(FixtureOutcome.Final(2, 1, ScoreSide.Home, pending = false))
        assertEquals(R.string.leagues_fixture_final, fixtureCoverStatus(row, now))
    }

    @Test fun beforeTheStartItIsUpNext() {
        val row = fixture(FixtureOutcome.Scheduled, now.plusSeconds(3600), now.plusSeconds(7200))
        assertEquals(R.string.leagues_fixture_up_next, fixtureCoverStatus(row, now))
    }

    @Test fun insideItsSlotItIsInProgress() {
        val row = fixture(FixtureOutcome.Scheduled, now.minusSeconds(600), now.plusSeconds(600))
        assertEquals(R.string.leagues_fixture_in_progress, fixtureCoverStatus(row, now))
    }

    @Test fun overWithNoResultSaysNothing() {
        val row = fixture(FixtureOutcome.Scheduled, now.minusSeconds(7200), now.minusSeconds(3600))
        assertNull(fixtureCoverStatus(row, now))
    }

    @Test fun aForfeitLeavesItToTheCard() {
        assertNull(fixtureCoverStatus(fixture(FixtureOutcome.Forfeit("Spikers", ScoreSide.Home)), now))
    }
}
