package website.sessions.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MembershipHoldTest {
    private val toronto = ZoneId.of("America/Toronto")

    @Test fun lastDayIsTheDayBeforeTheExclusiveUntil() {
        val until = MembershipHold.exclusiveUntil(LocalDate.of(2026, 3, 14), toronto)
        assertEquals(Instant.parse("2026-03-15T04:00:00Z"), until)
        val hold = MembershipHold(MembershipHold.start(LocalDate.of(2026, 3, 1), toronto), until)
        assertEquals(LocalDate.of(2026, 3, 14), hold.lastDay(toronto))
    }

    @Test fun exclusiveUntilFollowsTheZonesOwnMidnightAcrossDaylightSaving() {
        // Toronto springs forward on 2026-03-08: midnight before is -05:00, after is -04:00.
        assertEquals(Instant.parse("2026-03-08T05:00:00Z"), MembershipHold.exclusiveUntil(LocalDate.of(2026, 3, 7), toronto))
        assertEquals(Instant.parse("2026-03-09T04:00:00Z"), MembershipHold.exclusiveUntil(LocalDate.of(2026, 3, 8), toronto))
    }

    @Test fun daysCountBothEnds() {
        assertEquals(1, MembershipHold.days(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 1)))
        assertEquals(7, MembershipHold.days(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 7)))
        assertNull(MembershipHold.days(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 1)))
    }

    @Test fun buyerLineByState() {
        val now = Instant.parse("2026-03-05T12:00:00Z")
        val from = Instant.parse("2026-03-01T05:00:00Z")
        val until = Instant.parse("2026-03-15T04:00:00Z")
        assertEquals(MembershipHold.Line.OnHold, MembershipHold(from, null).buyerLine(now))
        assertEquals(MembershipHold.Line.OnHoldUntil(until.minusMillis(1)), MembershipHold(from, until).buyerLine(now))
        val later = Instant.parse("2026-04-01T04:00:00Z")
        assertEquals(
            MembershipHold.Line.Scheduled(later, until.plusSeconds(86_400 * 30).minusMillis(1)),
            MembershipHold(later, until.plusSeconds(86_400 * 30)).buyerLine(now),
        )
    }

    @Test fun scheduledOnlyBeforeItsFirstMoment() {
        val from = Instant.parse("2026-03-01T05:00:00Z")
        assertTrue(MembershipHold(from, null).isScheduled(from.minusSeconds(1)))
        assertFalse(MembershipHold(from, null).isScheduled(from))
    }
}
