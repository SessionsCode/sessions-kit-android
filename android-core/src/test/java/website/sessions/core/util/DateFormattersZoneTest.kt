package website.sessions.core.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/**
 * Rows, day headings and day grouping read in the device's zone (#4086); windows such as a
 * challenge's dates stay on the business's clock.
 */
class DateFormattersZoneTest {
    private lateinit var saved: TimeZone

    @Before fun deviceInTokyo() {
        saved = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
    }

    @After fun restore() = TimeZone.setDefault(saved)

    @Test fun rowsReadTheDeviceZoneAndWindowsTheBusinessZone() {
        // Android's `getBestDateTimePattern` isn't on the JVM: hand in the pattern it gives.
        val formatters = DateFormatters("America/Toronto", Locale.US) { _, _ -> "MMMM d" }
        assertEquals(ZoneId.of("Asia/Tokyo"), formatters.zone)
        assertEquals(ZoneId.of("America/Toronto"), formatters.businessZone)
        // 10 PM Friday in Toronto is noon Saturday in Tokyo: the row files it on Saturday.
        val start = Instant.parse("2026-11-28T03:00:00Z")
        assertEquals(LocalDate.of(2026, 11, 28), formatters.dayKey(start))
        // A challenge ending that night ends on the business's Friday.
        assertEquals(true, formatters.dateRange(null, start).contains("27"))
    }

    @Test fun anUnknownBusinessZoneFallsBackToTheDevice() {
        assertEquals(ZoneId.of("Asia/Tokyo"), DateFormatters("Not/AZone").businessZone)
    }
}
