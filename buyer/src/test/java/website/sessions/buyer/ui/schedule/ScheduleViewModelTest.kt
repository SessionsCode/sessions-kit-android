package website.sessions.buyer.ui.schedule

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.data.BusinessData
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.SessionsRepository
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.Id
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.json.Json

/** The schedule opens on what is still to come, as on iPhone and the web. */
class ScheduleViewModelTest {
    private val now = Instant.parse("2026-11-23T15:00:00Z")

    private fun session(id: String, start: String, end: String?) = ScheduleSession(
        id = Id(id),
        title = id,
        activityName = "Sunrise Flow",
        description = null,
        startAt = Instant.parse(start),
        endAt = end?.let(Instant::parse),
        locationName = "Harbour Yoga Downtown",
        locationAddress = null,
        instructors = emptyList(),
        costSubunits = 4200,
    )

    private fun model() = ScheduleViewModel(
        SessionsRepository(
            GraphQlClient(
                endpoint = "https://example.test/api/graphql",
                httpClient = OkHttpClient(),
                json = Json,
                tokenProvider = { null },
            ),
        ),
        now = { now },
    )

    @Test fun dropsSessionsThatHaveEnded() {
        val data = BusinessData(
            sessions = listOf(
                session("upcoming", "2026-11-23T21:30:00Z", "2026-11-23T22:20:00Z"),
                session("ended", "2026-11-19T11:30:00Z", "2026-11-19T12:20:00Z"),
                session("under-way", "2026-11-23T14:30:00Z", "2026-11-23T15:20:00Z"),
                session("started-no-end", "2026-11-23T14:00:00Z", null),
            ),
            products = emptyList(),
            locations = emptyList(),
        )
        assertEquals(listOf("under-way", "upcoming"), model().filteredSessions(data).map { it.id.raw })
    }

    /** The search view narrows; the schedule under it always lists everything. */
    @Test fun onlyTheSearchNarrows() {
        val data = BusinessData(
            sessions = listOf(
                session("flow", "2026-11-23T21:30:00Z", "2026-11-23T22:20:00Z"),
                session("power", "2026-11-24T21:30:00Z", "2026-11-24T22:20:00Z").copy(activityName = "Power"),
            ),
            products = emptyList(),
            locations = emptyList(),
        )
        val model = model()
        model.setSearch("flow")
        model.toggleActivity("Sunrise Flow")
        assertEquals(listOf("flow"), model.filteredSessions(data).map { it.id.raw })
        assertEquals(listOf("flow", "power"), model.filteredSessions(data, narrowed = false).map { it.id.raw })
    }

    /** Every facet, not just search and activity, leaves the schedule under the search view whole. */
    @Test fun noFacetNarrowsTheScheduleUnderTheSearch() {
        val data = BusinessData(
            sessions = listOf(
                session("flow", "2026-11-23T21:30:00Z", "2026-11-23T22:20:00Z"),
                session("power", "2026-11-24T21:30:00Z", "2026-11-24T22:20:00Z"),
            ),
            products = emptyList(),
            locations = emptyList(),
        )
        val facets: List<Pair<String, (ScheduleViewModel) -> Unit>> = listOf(
            "location" to { it.toggleLocation("Elsewhere") },
            "staff" to { it.toggleInstructor("Nobody") },
            // 21:30 UTC is evening, so Morning matches nothing.
            "time" to { it.toggleTime(TimeOfDay.Morning) },
            // Nothing here is booked.
            "booking" to { it.setBooking(BookingFilter.Booked) },
        )
        for ((name, pick) in facets) {
            val model = model().also(pick)
            assertEquals("$name narrows the search", emptyList<String>(), model.filteredSessions(data, zone = ZoneOffset.UTC).map { it.id.raw })
            assertEquals("$name leaves the schedule whole", listOf("flow", "power"), model.filteredSessions(data, zone = ZoneOffset.UTC, narrowed = false).map { it.id.raw })
        }
    }
}
