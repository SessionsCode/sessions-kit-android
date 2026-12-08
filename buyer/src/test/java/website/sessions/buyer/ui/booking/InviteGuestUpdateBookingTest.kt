package website.sessions.buyer.ui.booking

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.BookableSession
import website.sessions.buyer.data.ParticipantsMode
import website.sessions.buyer.data.SeatSection
import website.sessions.buyer.data.TicketType
import website.sessions.core.model.Id

/**
 * Invite a guest and Bring a guest are one flow: from the booking card it opens Update booking with
 * one new place already added — the web's `addGuestSheet` with `addOnOpen`.
 */
class InviteGuestUpdateBookingTest {
    private fun session(
        mode: ParticipantsMode = ParticipantsMode.Both,
        ticketTypes: List<TicketType> = emptyList(),
        remaining: Int? = null,
        sections: List<SeatSection> = emptyList(),
    ) = BookableSession(
        id = Id("gid://Sessions/ActivitySession/1"),
        title = "Vinyasa",
        description = null,
        posterUrl = null,
        startAt = Instant.parse("2026-12-03T17:00:00Z"),
        endAt = null,
        locationName = null,
        businessId = Id("gid://Sessions/Business/1"),
        businessName = "Harbour Yoga",
        stripePublishableKey = null,
        price = 2000,
        availability = null,
        soldOut = false,
        registrationOpen = true,
        acceptsTips = false,
        ticketTypes = ticketTypes,
        remainingCapacity = remaining,
        creditOptions = emptyList(),
        stage = null,
        sections = sections,
        bookedAdmissions = 1,
        bookedSeat = null,
        blocks = emptyList(),
        viewerHeldSpotIds = emptyList(),
        participantsMode = mode,
    )

    private val adult = TicketType(Id("gid://Sessions/Price/adult"), "Adult", null, unitPrice = 2500, maxPerOrder = null, available = null)
    private val orchestra = SeatSection(Id("gid://Sessions/Section/1"), "Orchestra", assigned = true, priceCents = null, priceLabel = null, available = 10, total = 10)
    private val child = TicketType(Id("gid://Sessions/Price/child"), "Child", null, unitPrice = 1500, maxPerOrder = null, available = null)

    @Test
    fun opensWithOneGuestAdded() {
        val staged = BookingManagementViewModel.UpdateState(session = session()).withGuestStaged()
        assertEquals(1, staged.plainAdd)
        assertEquals(1, staged.addedCount)
    }

    @Test
    fun aTicketedSessionAddsAtTheFirstType() {
        val staged = BookingManagementViewModel.UpdateState(session = session(ticketTypes = listOf(adult, child))).withGuestStaged()
        assertEquals(mapOf(adult.id to 1), staged.adding)
    }

    @Test
    fun aDismissedSheetsGuestIsNotStackedOnReopen() {
        val once = BookingManagementViewModel.UpdateState(session = session()).withGuestStaged()
        assertEquals(once, once.withGuestStaged())
    }

    @Test
    fun nothingIsAddedOverGivingPlacesBackOrWithoutRoom() {
        val removing = BookingManagementViewModel.UpdateState(session = session(), removing = setOf(Id("gid://Sessions/Admission/1")))
        assertEquals(removing, removing.withGuestStaged())
        val full = BookingManagementViewModel.UpdateState(session = session(remaining = 0))
        assertEquals(full, full.withGuestStaged())
        val selfOnly = BookingManagementViewModel.UpdateState(session = session(mode = ParticipantsMode.SelfOnly))
        assertEquals(selfOnly, selfOnly.withGuestStaged())
    }

    @Test
    fun nothingIsAddedAtASeatedShowWhilePaidSeatsWaitOrWhenTheFirstTypeIsGone() {
        // A seated show opens to its map: a seat is picked before a place is added.
        val seated = BookingManagementViewModel.UpdateState(session = session(ticketTypes = listOf(adult), sections = listOf(orchestra)))
        assertTrue(seated.addsSeats)
        assertFalse(seated.stagesGuestOnOpen)
        assertEquals(seated, seated.withGuestStaged())
        // Seats already paid for wait to be added: nothing else changes meanwhile.
        val paid = BookingManagementViewModel.UpdateState(session = session(), paidPurchase = Id("gid://Sessions/Purchase/1"))
        assertFalse(paid.stagesGuestOnOpen)
        assertEquals(paid, paid.withGuestStaged())
        // The first type the business lists has none left: no place at a type it can't sell.
        val gone = BookingManagementViewModel.UpdateState(session = session(ticketTypes = listOf(adult.copy(available = 0), child)))
        assertTrue(gone.stagesGuestOnOpen)
        assertEquals(0, gone.ceiling(gone.ticketTypes.first()))
        assertEquals(gone, gone.withGuestStaged())
    }

    @Test
    fun aSessionTakesAGuestOnlyWhenItLetsTheBuyerBringOneAndHasRoom() {
        assertTrue(BookingManagementViewModel.UpdateState(session = session()).takesGuest)
        assertTrue(BookingManagementViewModel.UpdateState(session = session(remaining = 1)).takesGuest)
        assertTrue(BookingManagementViewModel.UpdateState(session = session(ticketTypes = listOf(adult), sections = listOf(orchestra))).takesGuest)
        // A class each buyer books only for themselves: Invite a guest books the guest on their own.
        assertFalse(BookingManagementViewModel.UpdateState(session = session(mode = ParticipantsMode.SelfOnly)).takesGuest)
        // No room left, a seated show with nothing to sell a seat at, or the session unread.
        assertFalse(BookingManagementViewModel.UpdateState(session = session(remaining = 0)).takesGuest)
        assertFalse(BookingManagementViewModel.UpdateState(session = session(sections = listOf(orchestra))).takesGuest)
        assertFalse(BookingManagementViewModel.UpdateState().takesGuest)
    }

    @Test
    fun aBookingThatCanChangeTakesTheGuestUnlessSoldOut() {
        assertTrue(invitesGuestIntoBooking(canUpdate = true, sessionAvailability = null))
        assertTrue(invitesGuestIntoBooking(canUpdate = true, sessionAvailability = "lastSpot"))
        assertFalse(invitesGuestIntoBooking(canUpdate = true, sessionAvailability = "soldOut"))
        // Past, cancelled, shared with the viewer or offered: a booking of the guest's own.
        assertFalse(invitesGuestIntoBooking(canUpdate = false, sessionAvailability = null))
    }

    @Test
    fun newPlacesAreNumberedOnFromTheBookingsOwn() {
        // Booked alone, one more place is the booking's second.
        assertEquals(2, newGuestNumber(0, 1))
        // A party of three adding two: "Guest 4" and "Guest 5", never a second "Guest 2".
        assertEquals(4, newGuestNumber(0, 3))
        assertEquals(5, newGuestNumber(1, 3))
    }
}
