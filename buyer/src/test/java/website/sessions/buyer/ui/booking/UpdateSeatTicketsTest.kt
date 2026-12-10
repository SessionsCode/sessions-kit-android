package website.sessions.buyer.ui.booking

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.buyer.data.BookableSession
import website.sessions.buyer.data.ParticipantsMode
import website.sessions.buyer.data.PickedSeat
import website.sessions.buyer.data.TicketType
import website.sessions.core.model.Id

/**
 * Update booking's ticket steppers at a seated show: a + or − is staged until its seat actually
 * arrives or leaves, and only the type pressed changes count.
 */
class UpdateSeatTicketsTest {
    private val adult = TicketType(Id("gid://Sessions/Price/adult"), "Adult", null, unitPrice = 3400, maxPerOrder = null, available = null)
    private val student = TicketType(Id("gid://Sessions/Price/student"), "Student & senior", null, unitPrice = 2500, maxPerOrder = null, available = null)
    private val e1 = PickedSeat(Id("gid://Sessions/Spot/e1"), "E1", null)
    private val e2 = PickedSeat(Id("gid://Sessions/Spot/e2"), "E2", null)
    private val e3 = PickedSeat(Id("gid://Sessions/Spot/e3"), "E3", null)

    private val state = BookingManagementViewModel.UpdateState(
        session = BookableSession(
            id = Id("gid://Sessions/ActivitySession/1"),
            title = "Rocky Horror",
            description = null,
            posterUrl = null,
            startAt = Instant.parse("2026-12-12T04:00:00Z"),
            endAt = null,
            locationName = null,
            businessId = Id("gid://Sessions/Business/1"),
            businessName = "The Gladstone",
            stripePublishableKey = null,
            price = 3400,
            availability = null,
            soldOut = false,
            registrationOpen = true,
            acceptsTips = false,
            ticketTypes = listOf(adult, student),
            remainingCapacity = null,
            creditOptions = emptyList(),
            stage = null,
            sections = emptyList(),
            bookedAdmissions = 2,
            bookedSeat = null,
            blocks = emptyList(),
            viewerHeldSpotIds = emptyList(),
            participantsMode = ParticipantsMode.Both,
        ),
    )

    private fun counts(s: BookingManagementViewModel.UpdateState) = s.seatCount(adult) to s.seatCount(student)

    @Test
    fun aPlusLandsOnItsTypeWhenTheSeatArrives() {
        val holding = state.copy(pendingSeatType = e1.id to student.id).withSeatPicks(emptyList(), settled = false)
        val landed = holding.withSeatPicks(listOf(e1), settled = true)
        assertEquals(0 to 1, counts(landed))
        assertNull(landed.pendingSeatType)
    }

    @Test
    fun aRefusedHoldLeavesNothingBehind() {
        val refused = state.copy(pendingSeatType = e1.id to student.id).withSeatPicks(emptyList(), settled = true)
        assertNull(refused.pendingSeatType)
        // Tapping that seat on the map later sells it at the first type, not the old +'s.
        assertEquals(1 to 0, counts(refused.withSeatPicks(listOf(e1), settled = true)))
    }

    @Test
    fun aMinusTakesOneOfItsOwnTypeWhateverSeatLeaves() {
        // Adult, Adult, Student — the Student at the party's edge.
        val picked = state.copy(seatPicks = listOf(e1, e2, e3), seatTypes = mapOf(e3.id to student.id))
        assertEquals(2 to 1, counts(picked))
        // − Adult lets E3 (the edge, a Student) go: one Adult becomes the Student.
        val releasing = picked.copy(pendingSeatRelease = e3.id to adult.id)
        val stillHeld = releasing.withSeatPicks(listOf(e1, e2, e3), settled = false)
        assertEquals(2 to 1, counts(stillHeld))
        assertEquals(1 to 1, counts(stillHeld.withSeatPicks(listOf(e1, e2), settled = true)))
    }

    @Test
    fun aFailedReleaseChangesNoType() {
        val picked = state.copy(seatPicks = listOf(e1, e2, e3), seatTypes = mapOf(e3.id to student.id))
        val failed = picked.copy(pendingSeatRelease = e3.id to adult.id).withSeatPicks(listOf(e1, e2, e3), settled = true)
        assertEquals(2 to 1, counts(failed))
        assertNull(failed.pendingSeatRelease)
    }
}
