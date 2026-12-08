package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** The gift row's status line, in the order every client checks it. */
class GiftStatusTest {
    private val now = Instant.parse("2026-10-20T12:00:00Z")
    private val earlier = Instant.parse("2026-10-18T09:00:00Z")
    private val later = Instant.parse("2026-12-24T09:00:00Z")
    private val waiting = PurchaseGift(
        id = Id("gift_1"),
        recipientName = "Sam",
        recipientEmail = "sam@example.com",
        awaitingClaim = true,
    )

    @Test fun sentAndWaiting() {
        assertEquals(GiftStatus.Sent(earlier), waiting.copy(sentAt = earlier).status(now))
    }

    @Test fun futureDatedAndUnsent() {
        val gift = waiting.copy(scheduledSendAt = later)
        assertEquals(GiftStatus.Scheduled(later), gift.status(now))
        assertTrue(gift.isScheduled(now))
    }

    @Test fun pastScheduleNotYetSentIsNotSent() {
        val gift = waiting.copy(scheduledSendAt = earlier)
        assertEquals(GiftStatus.NotSent, gift.status(now))
        assertFalse(gift.isScheduled(now))
    }

    @Test fun keptByBuyer() {
        val gift = waiting.copy(awaitingClaim = false, sentAt = earlier, claimedAt = now, keptByBuyer = true)
        assertEquals(GiftStatus.Kept(now), gift.status(now))
    }

    @Test fun claimedByRecipient() {
        val gift = waiting.copy(awaitingClaim = false, sentAt = earlier, claimedAt = now)
        assertEquals(GiftStatus.Claimed(now), gift.status(now))
    }

    @Test fun reversedShowsNothing() {
        assertNull(waiting.copy(awaitingClaim = false, sentAt = earlier).status(now))
    }

    @Test fun emailNeedsAnAt() {
        assertTrue(isPlausibleGiftEmail(" sam@example.com "))
        assertFalse(isPlausibleGiftEmail("   "))
        assertFalse(isPlausibleGiftEmail("sam.example.com"))
    }

    @Test fun mediumDateInTheZone() {
        java.util.Locale.setDefault(java.util.Locale.US)
        assertEquals("Oct 20, 2026", giftDate(Instant.parse("2026-10-21T02:00:00Z"), java.time.ZoneId.of("America/Toronto")))
    }
}
