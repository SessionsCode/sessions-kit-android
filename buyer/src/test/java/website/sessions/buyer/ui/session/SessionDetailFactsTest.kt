package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The instructor chip's role line is gendered from pronouns as the web's `grammaticalGenderFrom` does. */
class SessionDetailFactsTest {
    @Test fun bookedTimeLineSpansMidnight() {
        val zone = java.time.ZoneId.of("America/Toronto")
        val start = java.time.ZonedDateTime.of(2026, 12, 4, 22, 0, 0, 0, zone).toInstant()
        // Each end's own time, no dates (the length beside it is ICU's, which the JVM can't run).
        val range = timeRangeText(start, start.plusSeconds(8 * 3600), zone, java.util.Locale.US) { _, _ -> "h:mm a" }
        assertTrue(range, range.startsWith("10:00"))
        assertTrue(range, range.contains("6:00"))
        assertFalse(range, range.contains("Dec"))
        // A multi-day event says its dates in the heading.
        assertNull(bookedTimeLine(start, start.plusSeconds(26 * 3600), zone, java.util.Locale.US))
    }

    @Test fun aboutPeekWhenLineDropsAMissingTimeLine() {
        val zone = java.time.ZoneId.of("America/Toronto")
        val start = java.time.ZonedDateTime.of(2026, 12, 4, 22, 0, 0, 0, zone).toInstant()
        // A multi-day session has no time line: the peek says only its dates, never "· null".
        val multiDay = bookedTimeLine(start, start.plusSeconds(26 * 3600), zone, java.util.Locale.US)
        assertEquals("Dec 4 – 5", aboutPeekWhenLine("Dec 4 – 5", multiDay))
        assertEquals("Friday, December 4 · 10:00 PM", aboutPeekWhenLine("Friday, December 4", "10:00 PM"))
    }

    @Test fun roleIsFeminineOnlyForAFeminineSet() {
        assertTrue(isFeminine("she/her"))
        assertTrue(isFeminine("Elle"))
        assertFalse(isFeminine("he/him"))
        assertFalse(isFeminine("she/they/he"))
        assertFalse(isFeminine("they/them"))
        assertFalse(isFeminine(null))
    }
}
