package website.sessions.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class ZoneLabelTest {
    private val start = Instant.parse("2026-11-13T16:00:00Z")
    private val toronto = ZoneId.of("America/Toronto")

    @Test
    fun namesAZoneWhoseClockDiffers() {
        assertEquals("PST", zoneLabelIfDifferent(start, ZoneId.of("America/Los_Angeles"), toronto, Locale.US))
    }

    @Test
    fun leavesTheViewersClockAndItsTwinsBare() {
        assertNull(zoneLabelIfDifferent(start, toronto, toronto, Locale.US))
        assertNull(zoneLabelIfDifferent(start, ZoneId.of("America/New_York"), toronto, Locale.US))
    }

    @Test
    fun holdsTheTimeAndZoneTogether() {
        assertEquals("November 16 · 6:30\u2060–\u20607:30am\u00A0PST", keepTimeTogether("November 16 · 6:30–7:30am PST"))
        assertEquals("no separator", keepTimeTogether("no separator"))
    }

    @Test
    fun comparesAtTheSessionsInstantAcrossADstEdge() {
        // Phoenix keeps MST all year; Los Angeles matches it only in summer.
        val phoenix = ZoneId.of("America/Phoenix")
        val losAngeles = ZoneId.of("America/Los_Angeles")
        assertNull(zoneLabelIfDifferent(Instant.parse("2026-07-01T16:00:00Z"), phoenix, losAngeles, Locale.US))
        assertEquals("MST", zoneLabelIfDifferent(start, phoenix, losAngeles, Locale.US))
    }
}
