package website.sessions.core.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class DayAndTimeTest {
    private val at = Instant.parse("2026-12-11T00:00:00Z")
    private val toronto = ZoneId.of("America/Toronto")

    /** The patterns Android's `getBestDateTimePattern` gives these skeletons, per locale. */
    private val patterns = mapOf(
        Locale.US to mapOf("EEEEMMMMd" to "EEEE, MMMM d", "jmm" to "h:mm a"),
        Locale.CANADA_FRENCH to mapOf("EEEEMMMMd" to "EEEE d MMMM", "jmm" to "HH 'h' mm"),
    )
    private val best: (Locale, String) -> String = { locale, skeleton -> patterns.getValue(locale).getValue(skeleton) }

    @Test
    fun saysTheWholeDayAndTheStart() {
        assertEquals("Thursday, December 10 · 7:00 PM", formatDayAndTime(at, toronto, Locale.US, best))
    }

    @Test
    fun keepsEachLocalesOwnDayOrderAndClock() {
        assertEquals("jeudi 10 décembre · 19 h 00", formatDayAndTime(at, toronto, Locale.CANADA_FRENCH, best))
    }

    @Test
    fun readsTheBusinesssClock() {
        assertEquals("Thursday, December 10 · 4:00 PM", formatDayAndTime(at, ZoneId.of("America/Los_Angeles"), Locale.US, best))
    }
}
