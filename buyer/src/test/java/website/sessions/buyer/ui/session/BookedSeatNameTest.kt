package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.core.design.SpotMapSpot
import website.sessions.core.design.SpotOccupant

/**
 * The booked card's close-up draws no access badges, so TalkBack hears each seat's kind in the
 * card's description, as iPhone and the web's booked card say it.
 */
class BookedSeatNameTest {
    private val words = BookedSeatWords(
        stepFree = "%1\$s, accessible",
        companion = "%1\$s, companion seat",
        accessibleCompanion = "%1\$s, accessible companion seat",
        wheelchair = "%1\$s, wheelchair space",
    )

    private fun spot(
        label: String,
        accessible: Boolean = false,
        companion: Boolean = false,
        wheelchair: Boolean = false,
    ) = SpotMapSpot(
        // As `Seat.toMapSpot` sets it: the raw global ID, which the occupants' bare keys must match.
        id = "gid://Sessions/Spot/$label",
        label = label,
        number = label.drop(1),
        x = 0f,
        y = 0f,
        rotation = 0f,
        icon = "seat",
        cellWidth = 1f,
        cellDepth = 1f,
        wheelchair = wheelchair,
        state = SpotMapSpot.State.Owned,
        accessible = accessible,
        companion = companion,
    )

    @Test
    fun aBookedSeatSaysItsKind() {
        assertEquals("E3, accessible", bookedSeatName(spot("E3", accessible = true), words))
        assertEquals("E2, companion seat", bookedSeatName(spot("E2", companion = true), words))
        assertEquals("E2, accessible companion seat", bookedSeatName(spot("E2", accessible = true, companion = true), words))
        assertEquals("E1, wheelchair space", bookedSeatName(spot("E1", accessible = true, wheelchair = true), words))
        assertEquals("F5", bookedSeatName(spot("F5"), words))
    }

    @Test
    fun theCardSaysWhoSitsWhereInMapOrder() {
        val spots = listOf(spot("E2"), spot("E3", accessible = true), spot("E4"))
        val occupants = mapOf(
            "E4" to SpotOccupant("guest", "Ari"),
            "E3" to SpotOccupant("viewer", "Sam"),
            // An unnamed place is lit but has nobody to name.
            "E2" to SpotOccupant("place-0", ""),
        )
        assertEquals("Sam, E3, accessible; Ari, E4", whoSitsWhere(spots, occupants, words))
    }
}
