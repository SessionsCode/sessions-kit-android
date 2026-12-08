package website.sessions.core.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** A summary line's clock: the web's "12:00–12:50 pm", the period set apart by a space. */
class ClockRangeTest {
    @Test fun sharesOnePeriodWhenBothEndsAreIn() {
        assertEquals("12:00–12:50 pm", englishClockRange(12 to 0, 12 to 50))
        assertEquals("6:30–7:15 am", englishClockRange(6 to 30, 7 to 15))
    }

    @Test fun saysEachPeriodAcrossNoon() {
        assertEquals("11:30 am–1:00 pm", englishClockRange(11 to 30, 13 to 0))
    }

    @Test fun aStartAlone() {
        assertEquals("8:00 am", englishClockRange(8 to 0, null))
        assertEquals("12:05 am", englishClockRange(0 to 5, null))
    }

    @Test fun readsTheBusinessClock() {
        val toronto = ZoneId.of("America/Toronto")
        assertEquals(
            "12:00–12:50 pm",
            formatClockRange(Instant.parse("2026-11-25T17:00:00Z"), Instant.parse("2026-11-25T17:50:00Z"), toronto, Locale.US),
        )
    }
}
