package website.sessions.buyer.ui.home.blocks

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.data.ScheduleSession
import website.sessions.core.model.Id
import java.time.Instant

/** The home's "Up next": which sessions it previews, and the tile labels' hyphens. */
class HomeUpNextTest {
    private val now = Instant.parse("2026-11-26T12:00:00Z")

    private fun session(id: String, start: String, end: String? = null, location: String? = null) = ScheduleSession(
        id = Id(id),
        title = "Spin",
        activityName = "Spin",
        description = null,
        startAt = Instant.parse(start),
        endAt = end?.let(Instant::parse),
        locationName = null,
        locationAddress = null,
        instructors = emptyList(),
        costSubunits = 0,
        locationId = location?.let { Id(it) },
    )

    @Test
    fun `the next four that have not ended, soonest first`() {
        val sessions = listOf(
            session("later", "2026-11-28T17:00:00Z"),
            session("ended", "2026-11-26T09:00:00Z", end = "2026-11-26T10:00:00Z"),
            session("running", "2026-11-26T11:30:00Z", end = "2026-11-26T12:30:00Z"),
            session("soon", "2026-11-26T17:00:00Z"),
            session("tomorrow", "2026-11-27T17:00:00Z"),
            session("weekend", "2026-11-29T17:00:00Z"),
            session("next-week", "2026-12-03T17:00:00Z"),
        )
        assertEquals(
            listOf("running", "soon", "tomorrow", "later"),
            upNextSessions(sessions, locationId = null, now = now).map { it.id.raw },
        )
    }

    @Test
    fun `a location's page previews that location's sessions and those held nowhere in particular`() {
        val sessions = listOf(
            session("here", "2026-11-26T17:00:00Z", location = "l1"),
            session("there", "2026-11-26T18:00:00Z", location = "l2"),
            session("online", "2026-11-26T19:00:00Z"),
        )
        assertEquals(listOf("here", "online"), upNextSessions(sessions, locationId = "l1", now = now).map { it.id.raw })
        assertEquals(listOf("here", "there", "online"), upNextSessions(sessions, locationId = null, now = now).map { it.id.raw })
    }

    @Test
    fun `nothing coming up previews nothing`() {
        assertEquals(emptyList<ScheduleSession>(), upNextSessions(emptyList(), locationId = null, now = now))
    }

    @Test
    fun `a tile label's hyphens never break`() {
        assertEquals("Drop‑in · Wi‑Fi", nonBreakingHyphens("Drop-in · Wi-Fi"))
        assertEquals("Showers", nonBreakingHyphens("Showers"))
    }
}
