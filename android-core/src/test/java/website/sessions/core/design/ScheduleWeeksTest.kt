package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A schedule list's weeks and days: the same rules as iPhone's `ScheduleWeek.group`. */
class ScheduleWeeksTest {
    private val toronto = ZoneId.of("America/Toronto")

    private fun at(text: String) = Instant.parse(text)

    @Test fun groupsByWeekThenDayInOrder() {
        // Thu Dec 10, Thu Dec 10, Sat Dec 12, Mon Dec 14 (Toronto); weeks from Sunday.
        val items = listOf(
            at("2026-12-10T15:00:00Z"),
            at("2026-12-10T23:00:00Z"),
            at("2026-12-12T15:00:00Z"),
            at("2026-12-14T15:00:00Z"),
        )
        val weeks = ScheduleWeek.group(items, { it }, toronto, DayOfWeek.SUNDAY)
        assertEquals(listOf(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 13)), weeks.map { it.start })
        assertEquals(listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12)), weeks[0].days.map { it.date })
        assertEquals(3, weeks[0].count)
        assertEquals(1, weeks[1].count)
    }

    @Test fun pastRunsLatestFirst() {
        val items = listOf(at("2026-12-14T15:00:00Z"), at("2026-12-01T15:00:00Z"))
        val weeks = ScheduleWeek.group(items, { it }, toronto, DayOfWeek.MONDAY)
        assertEquals(listOf(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 11, 30)), weeks.map { it.start })
    }

    @Test fun skipsItemsWithNoDate() {
        val weeks = ScheduleWeek.group(listOf<Instant?>(null, at("2026-12-14T15:00:00Z")), { it }, toronto, DayOfWeek.MONDAY)
        assertEquals(1, weeks.single().count)
    }

    @Test fun namesTheWeeksAroundToday() {
        val today = LocalDate.of(2026, 12, 11)
        assertEquals(0L, scheduleWeekOffset(LocalDate.of(2026, 12, 6), today, DayOfWeek.SUNDAY))
        assertEquals(1L, scheduleWeekOffset(LocalDate.of(2026, 12, 13), today, DayOfWeek.SUNDAY))
        assertEquals(-1L, scheduleWeekOffset(LocalDate.of(2026, 11, 29), today, DayOfWeek.SUNDAY))
        assertEquals(2L, scheduleWeekOffset(LocalDate.of(2026, 12, 20), today, DayOfWeek.SUNDAY))
    }
}
