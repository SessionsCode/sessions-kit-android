package website.sessions.core.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class ShortDateTimeTest {
    private val at = Instant.parse("2026-11-24T22:30:00Z")
    private val toronto = ZoneId.of("America/Toronto")

    /** The patterns Android's `getBestDateTimePattern` gives these skeletons, per locale. */
    private val patterns = mapOf(
        Locale.US to mapOf("EEEMMMd" to "EEE, MMM d", "jmm" to "h:mm a"),
        Locale.CANADA_FRENCH to mapOf("EEEMMMd" to "EEE d MMM", "jmm" to "HH 'h' mm"),
    )
    private val best: (Locale, String) -> String = { locale, skeleton -> patterns.getValue(locale).getValue(skeleton) }

    @Test
    fun writesTheClockAsTheHeaderDoes() {
        // The locale's own clock — "5:30 PM", as the session header — never a hand-rolled "5:30 pm".
        assertEquals("Tue, Nov 24 · 5:30 PM", formatShortDateTime(at, toronto, Locale.US, best))
    }

    @Test
    fun keepsEachLocalesOwnDayOrderAndClock() {
        assertEquals("mar. 24 nov. · 17 h 30", formatShortDateTime(at, toronto, Locale.CANADA_FRENCH, best))
    }

    @Test
    fun readsTheGivenZonesClock() {
        assertEquals("Tue, Nov 24 · 2:30 PM", formatShortDateTime(at, ZoneId.of("America/Los_Angeles"), Locale.US, best))
    }
}
