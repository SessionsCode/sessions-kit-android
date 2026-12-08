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
}
