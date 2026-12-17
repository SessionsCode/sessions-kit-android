package website.sessions.buyer.ui.session

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.data.BookedPartyMap
import website.sessions.buyer.data.CurrentUser
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket
import website.sessions.buyer.data.MyBooking
import website.sessions.core.model.Id

/**
 * The booked map's faces: the booker's place shows the participant as the server names it to the
 * viewer — their account's name on their own record (the server's `Participant.name`), the
 * record's own on a child filed under their address — with the viewer's photo only on a place
 * that names them.
 */
class BookedPartyTest {
    private val viewer = CurrentUser(Id("gid://Sessions/User/1"), "Sandbox Owner", "owner@example.com")
    private val booker = Id("gid://Sessions/Participant/1")
    private val map = BookedPartyMap(spots = emptyList(), stage = null, markings = emptyList(), viewerSpotIds = setOf("3"))
    private val myBooking = MyBooking(id = Id("gid://Sessions/Booking/1"), status = "confirmed", waitlistPosition = null, offeredAt = null, spotLabel = "3")

    private fun managed(tickets: List<ManagedTicket> = emptyList(), shared: Boolean = false, bookerName: String = "Sandbox Owner") = ManagedBooking(
        id = Id("gid://Sessions/Booking/1"),
        status = "confirmed",
        admissions = maxOf(1, tickets.size),
        checkedIn = false,
        attendanceResponse = null,
        reschedulableUntil = null,
        isSharedWithViewer = shared,
        spotId = Id("gid://Sessions/Spot/3"),
        spotLabel = "3",
        bookerParticipantId = booker,
        bookerName = bookerName,
        googleWalletUrl = null,
        ticketsGoogleWalletUrl = null,
        tickets = tickets,
        sessionId = null,
        sessionName = "Sunrise Flow",
        startAt = null,
        endAt = null,
        spotChangesUntil = null,
        asksToConfirm = false,
        businessHandle = null,
        businessName = null,
        currency = "cad",
        zone = ZoneId.of("America/Toronto"),
    )

    private fun ticket(id: Int, participant: Id?, name: String?, spot: Int) = ManagedTicket(
        id = Id("gid://Sessions/Ticket/$id"),
        number = id,
        participantId = participant,
        participantName = name,
        avatarUrl = null,
        typeName = null,
        rowLabel = null,
        seatLabel = null,
        checkedIn = false,
        shareUrl = null,
        googleWalletUrl = null,
        spotId = Id("gid://Sessions/Spot/$spot"),
        spotLabel = "$spot",
    )

    private fun party(managed: ManagedBooking?, viewer: CurrentUser? = this.viewer) =
        BookedParty.of(myBooking, managed, viewer, map, "https://sessions.website", you = "You", saysSeats = false)

    @Test
    fun aPlaceOfOneShowsTheViewersAccount() {
        val party = party(managed())
        assertEquals("Sandbox Owner", party.occupants.getValue("3").name)
        assertEquals(listOf("Sandbox Owner"), party.people.map { it.name })
    }

    @Test
    fun theBookersTicketShowsTheViewerAndGuestsKeepTheirNames() {
        val party = party(managed(listOf(ticket(1, Id("gid://Sessions/Participant/2"), "Alex Guest", 4), ticket(2, booker, "Sandbox Owner", 3))))
        assertEquals("Sandbox Owner", party.occupants.getValue("3").name)
        assertEquals("Alex Guest", party.occupants.getValue("4").name)
        assertEquals(listOf("Sandbox Owner", "Alex Guest"), party.people.map { it.name })
    }

    @Test
    fun unnamedPlacesStillCountInThePlusN() {
        // The booker and two tickets naming nobody: three people on the capsule, as on iPhone.
        val party = party(managed(listOf(ticket(1, booker, "Sandbox Owner", 3), ticket(2, Id("gid://Sessions/Participant/2"), null, 4), ticket(3, Id("gid://Sessions/Participant/3"), null, 5))))
        assertEquals(3, party.people.size)
        assertEquals("Sandbox Owner", party.people.first().name)
    }

    @Test
    fun aFirstTicketNamingNobodyIsTheViewers() {
        val party = party(managed(listOf(ticket(1, null, null, 3))))
        assertEquals("Sandbox Owner", party.occupants.getValue("3").name)
    }

    @Test
    fun aChildFiledUnderTheViewersAddressKeepsTheirNameAndNoViewerPhoto() {
        val photographed = viewer.copy(avatarUrl = "https://sessions.website/me.jpg")
        val child = party(managed(bookerName = "Emma"), photographed).occupants.getValue("3")
        assertEquals("Emma", child.name)
        assertEquals(null, child.imageUrl)
    }

    @Test
    fun anAccountWithNoNameFallsBackToTheRecordThenYou() {
        assertEquals("Sandbox Owner", party(managed(), viewer.copy(name = " ")).occupants.getValue("3").name)
        assertEquals("You", party(null, viewer.copy(name = null)).occupants.getValue("3").name)
    }

    @Test
    fun aPlaceSharedWithTheViewerKeepsItsRecord() {
        assertEquals("Report Buyer", party(managed(shared = true, bookerName = "Report Buyer")).occupants.getValue("3").name)
    }

    @Test
    fun theViewersOwnPlaceShowsTheirPhotoAndASharedPlaceKeepsTheRecordsPhoto() {
        val photographed = viewer.copy(avatarUrl = "https://sessions.website/me.jpg")
        val own = managed().copy(bookerAvatarUrl = "https://sessions.website/record.jpg", bookerAvatarThumbhash = "hash")
        val mine = party(own, photographed).occupants.getValue("3")
        assertEquals("https://sessions.website/me.jpg", mine.imageUrl)
        assertEquals(null, mine.thumbHash)
        val shared = party(own.copy(isSharedWithViewer = true), photographed).occupants.getValue("3")
        assertEquals("https://sessions.website/record.jpg", shared.imageUrl)
        assertEquals("hash", shared.thumbHash)
    }

    @Test
    fun onlyTheFirstNamelessTicketIsTheViewersAndTheViewerIsListedOnce() {
        val party = party(managed(listOf(ticket(1, null, null, 3), ticket(2, booker, "Sandbox Owner", 4), ticket(3, null, null, 5))))
        assertEquals("Sandbox Owner", party.occupants.getValue("3").name)
        assertEquals(false, party.occupants.containsKey("5"))
        assertEquals(1, party.people.count { it.key == "viewer" })
    }

    @Test fun theCardHoldsItsPlaceOnlyWhileTheBookingIsRead() {
        // In flight, with a spot named: the skeleton holds the card's height.
        assertEquals(true, awaitsBookingForMap(bookingRead = false, bookingSettled = false, spotLabel = "E3"))
        // The read failed (offline, nothing cached): nothing is coming, so the card leaves.
        assertEquals(false, awaitsBookingForMap(bookingRead = false, bookingSettled = true, spotLabel = "E3"))
        // Read: the booking itself decides from here.
        assertEquals(false, awaitsBookingForMap(bookingRead = true, bookingSettled = true, spotLabel = "E3"))
        // No spot named: no map to wait for.
        assertEquals(false, awaitsBookingForMap(bookingRead = false, bookingSettled = false, spotLabel = null))
    }
}
