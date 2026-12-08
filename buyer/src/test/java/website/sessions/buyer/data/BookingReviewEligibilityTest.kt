package website.sessions.buyer.data

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id

/** "Write a review" in a booking's menu: someone to review, and the session over, as on the web. */
class BookingReviewEligibilityTest {
    private val studio = ReviewTarget(
        kind = ReviewTarget.Kind.Business,
        id = Id("gid://Sessions/Business/1"),
        name = "VELVET.",
        imageUrl = null,
        businessName = null,
        existingReview = null,
    )

    private fun booking(startAt: Instant?, endAt: Instant?, targets: List<ReviewTarget> = listOf(studio)) = ManagedBooking(
        id = Id("gid://Sessions/Booking/1"),
        status = "confirmed",
        admissions = 1,
        checkedIn = false,
        attendanceResponse = null,
        reschedulableUntil = null,
        isSharedWithViewer = false,
        spotId = null,
        spotLabel = null,
        bookerParticipantId = null,
        googleWalletUrl = null,
        ticketsGoogleWalletUrl = null,
        tickets = emptyList(),
        sessionId = null,
        sessionName = "Blasphemy",
        startAt = startAt,
        endAt = endAt,
        spotChangesUntil = null,
        asksToConfirm = false,
        businessHandle = null,
        businessName = null,
        currency = "cad",
        zone = ZoneId.of("America/Toronto"),
        reviewTargets = targets,
    )

    private val now = Instant.now()

    @Test
    fun aNightThreeDaysAwayOffersNoReview() {
        val start = now + Duration.ofDays(3)
        assertFalse(booking(start, start + Duration.ofHours(5)).canReview)
    }

    @Test
    fun aNightUnderWayOffersNoReviewUntilItEnds() {
        assertFalse(booking(now - Duration.ofHours(1), now + Duration.ofHours(4)).canReview)
    }

    @Test
    fun aNightThatHasEndedOffersAReview() {
        assertTrue(booking(now - Duration.ofHours(6), now - Duration.ofHours(1)).canReview)
        // Without an end, its start stands in.
        assertTrue(booking(now - Duration.ofHours(1), null).canReview)
        // Nobody to review: nothing to offer.
        assertFalse(booking(now - Duration.ofHours(6), now - Duration.ofHours(1), targets = emptyList()).canReview)
    }
}
