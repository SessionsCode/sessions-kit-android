package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The party picture's geometry and words: the web's `SpotMapPartyPicture`, `orientation.ts` and `bookedPlaces`. */
class SpotMapPartyPreviewTest {
    private fun spot(id: String, x: Float, y: Float) = SpotMapSpot(
        id = id, label = id, number = id, x = x, y = y, rotation = 0f, icon = null,
        cellWidth = 1f, cellDepth = 1f, wheelchair = false, state = SpotMapSpot.State.Available,
    )

    private val view = MapFrame(0f, 0f, 10f, 4f)

    @Test fun capsuleTakesTheCornerAwayFromTheParty() {
        // Party top-left: the capsule goes bottom-right.
        assertEquals(PartyCorner.BottomRight, SpotMapPartyLayout.capsuleCorner(listOf(1f to 1f), view))
        // Party top-right: bottom-left.
        assertEquals(PartyCorner.BottomLeft, SpotMapPartyLayout.capsuleCorner(listOf(9f to 0.5f), view))
        // Party bottom-left: top-right.
        assertEquals(PartyCorner.TopRight, SpotMapPartyLayout.capsuleCorner(listOf(2f to 3.5f), view))
        // Party bottom-right: top-left.
        assertEquals(PartyCorner.TopLeft, SpotMapPartyLayout.capsuleCorner(listOf(8f to 3f), view))
    }

    @Test fun aSpreadPartyIsPlacedByItsMiddle() {
        // Spots at both ends of the bottom row average to the middle of the bottom: the right
        // half by a hair, so the capsule goes top-left.
        assertEquals(PartyCorner.TopLeft, SpotMapPartyLayout.capsuleCorner(listOf(1f to 3f, 9.5f to 3f), view))
    }

    @Test fun noPartyKeepsTheWebsDefaultCorner() {
        assertEquals(PartyCorner.BottomRight, SpotMapPartyLayout.capsuleCorner(emptyList(), view))
    }

    @Test fun anOffsetFrameIsHalvedFromItsOwnOrigin() {
        // A turned frame starts at a negative y: the halves are measured from it.
        val turned = MapFrame(0f, -10f, 4f, 10f)
        assertEquals(PartyCorner.BottomLeft, SpotMapPartyLayout.capsuleCorner(listOf(3.5f to -9f), turned))
    }

    @Test fun framesTightlyRoundTheRoomWithAir() {
        val frame = SpotMapPartyLayout.frame(listOf(spot("1", 0f, 0f), spot("2", 4f, 2f)), null, emptyList())!!
        val half = SPOT_ICON_FILL / 2
        assertEquals(-half - 0.4f, frame.x, 0.001f)
        assertEquals(4f + half * 2 + 0.8f, frame.width, 0.001f)
        assertNull(SpotMapPartyLayout.frame(emptyList(), null, emptyList()))
    }

    @Test fun turnsOnlyWhenTurnedDrawsMarkedlyLarger() {
        // A tall, thin studio in a wide strip: turned it fills the strip.
        assertTrue(SpotMapPartyLayout.shouldTurn(MapFrame(0f, 0f, 3f, 12f), 320f, 128f))
        // A wide room is left the way the venue draws it.
        assertFalse(SpotMapPartyLayout.shouldTurn(MapFrame(0f, 0f, 12f, 4f), 320f, 128f))
        // Only a little larger turned: not worth turning.
        assertFalse(SpotMapPartyLayout.shouldTurn(MapFrame(0f, 0f, 10f, 10.5f), 100f, 100f))
    }

    @Test fun turningPutsTheFrontOnTheLeft() {
        val (x, y) = SpotMapPartyLayout.turnPoint(3f, 1f)
        assertEquals(1f, x)
        assertEquals(-3f, y)
        val turned = MapFrame(2f, 1f, 6f, 3f).turned()
        assertEquals(MapFrame(1f, -8f, 3f, 6f), turned)
    }

    private val words = PartyPlacesWords(
        one = { label, seat -> if (seat) "Seat $label" else "Spot $label" },
        two = { a, b, seat -> if (seat) "Seats $a and $b" else "Spots $a and $b" },
        count = { n, seat -> "$n ${if (seat) "seat" else "spot"}${if (n == 1) "" else "s"}" },
    )

    @Test fun placesWording() {
        assertNull(PartyPlaces.label(emptyList(), seat = false, words))
        assertEquals("Spot 5", PartyPlaces.label(listOf("5"), seat = false, words))
        assertEquals("Spots 3 and 4", PartyPlaces.label(listOf("4", "3"), seat = false, words))
        assertEquals("5 spots", PartyPlaces.label(listOf("1", "2", "3", "4", "5"), seat = false, words))
        assertEquals("Seats C5 and C7", PartyPlaces.label(listOf("C7", "C5"), seat = true, words))
        assertEquals("3 seats", PartyPlaces.label(listOf("A1", "A2", "A3"), seat = true, words))
    }

    @Test fun placesCompareNumbersAsNumbers() {
        assertEquals(listOf("A2", "A9", "A10", "B1"), PartyPlaces.sorted(listOf("A10", "B1", "A9", "A2")))
        assertEquals("Spots 9 and 10", PartyPlaces.label(listOf("10", "9"), seat = false, words))
    }

    @Test fun theSamePlaceTwiceIsOnePlace() {
        assertEquals("Spot 4", PartyPlaces.label(listOf("4", "4"), seat = false, words))
    }

    // The close-up, as the web's `partyCloseUp` tests it: a studio two rows of eight deep, in a
    // card three times wider than tall.
    private val room = MapFrame(0f, 0f, 16f, 6f)

    @Test fun aCloseUpFramesThePartyInTheBoxsShape() {
        val party = MapFrame(7.5f, 3.5f, 1f, 1f)
        val view = SpotMapPartyLayout.closeUp(room, party, 1f, 300f, 100f)
        assertEquals(3f, view.width / view.height, 0.001f)
        assertTrue(view.width < room.width)
        assertTrue(view.x < party.x - 1f && view.x + view.width > party.x + party.width + 1f)
        assertTrue(view.y < party.y && view.y + view.height > party.y + party.height)
    }

    @Test fun aCloseUpSlidesAlongAWall() {
        val view = SpotMapPartyLayout.closeUp(room, MapFrame(0f, 0f, 1f, 1f), 1f, 300f, 100f)
        // Half a pitch past the wall, so a party by it is never cut by the card's edge.
        assertEquals(-0.5f, view.x, 0.001f)
        assertEquals(-0.5f, view.y, 0.001f)
    }

    @Test fun aSmallRoomIsDrawnWhole() {
        val small = MapFrame(0f, 0f, 5f, 2f)
        assertEquals(small, SpotMapPartyLayout.closeUp(small, MapFrame(2f, 0.5f, 1f, 1f), 1f, 300f, 100f))
        assertEquals(room, SpotMapPartyLayout.closeUp(room, null, 1f, 300f, 100f))
    }

    @Test fun pitchIsTheNearestNeighbour() {
        val spots = listOf(spot("a", 0f, 0f), spot("b", 1f, 0f), spot("c", 5f, 0f))
        assertEquals(1f, SpotMapPartyLayout.pitch(spots, setOf("c", "a")), 0.001f)
    }
}
