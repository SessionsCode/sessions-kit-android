package website.sessions.buyer.ui.booking

import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.buyer.data.BookableSession
import website.sessions.buyer.data.ParticipantsMode

/** Who may bring someone more onto a booking — the web's `canAddPlaces`. */
class UpdateCanAddTest {
    private fun session(mode: ParticipantsMode) = BookableSession(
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
        ticketTypes = emptyList(),
        remainingCapacity = null,
        creditOptions = emptyList(),
        stage = null,
        sections = emptyList(),
        bookedAdmissions = 1,
        bookedSeat = null,
        blocks = emptyList(),
        viewerHeldSpotIds = emptyList(),
        participantsMode = mode,
    )

    @Test
    fun aSelfOnlyClassTakesNoGuests() {
        assertFalse(BookingManagementViewModel.UpdateState(session = session(ParticipantsMode.SelfOnly)).canAdd)
    }

    @Test
    fun aClassThatTakesGuestsCanGrow() {
        assertTrue(BookingManagementViewModel.UpdateState(session = session(ParticipantsMode.Both)).canAdd)
        assertTrue(BookingManagementViewModel.UpdateState(session = session(ParticipantsMode.GuestOnly)).canAdd)
    }

    @Test
    fun givingPlacesBackStillLetsThePartyGrow() {
        val state = BookingManagementViewModel.UpdateState(
            session = session(ParticipantsMode.Both),
            removing = setOf(Id("gid://Sessions/Admission/1")),
        )
        assertTrue(state.canAdd)
    }
}
