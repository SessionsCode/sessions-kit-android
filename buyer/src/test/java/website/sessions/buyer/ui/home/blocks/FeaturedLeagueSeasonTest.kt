package website.sessions.buyer.ui.home.blocks

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.HomeBlockLeague
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone

/**
 * The featured league card's season days. The server sends each bound as its
 * calendar day's UTC midnight, which west of Greenwich is the evening before:
 * the card used to say Dec 21 for a season that starts Dec 22.
 */
class FeaturedLeagueSeasonTest {
    private val zone = TimeZone.getDefault()

    @Before fun westOfGreenwich() = TimeZone.setDefault(TimeZone.getTimeZone("America/Toronto"))

    @After fun restore() = TimeZone.setDefault(zone)

    private fun league(start: String?, end: String?) = HomeBlockLeague(
        id = "gid://Sessions/Activity/1",
        name = "Winter Coed Volleyball",
        startDate = start?.let(Instant::parse),
        endDate = end?.let(Instant::parse),
    )

    @Test fun readsTheCalendarDaysTheSeasonNames() {
        assertEquals(
            LocalDate.of(2026, 12, 22) to LocalDate.of(2027, 2, 20),
            seasonDays(league("2026-12-22T00:00:00Z", "2027-02-20T00:00:00Z")),
        )
    }

    @Test fun keepsAMissingBoundMissing() {
        assertEquals(LocalDate.of(2026, 12, 22) to null, seasonDays(league("2026-12-22T00:00:00Z", null)))
        assertEquals(null to null, seasonDays(league(null, null)))
    }
}
