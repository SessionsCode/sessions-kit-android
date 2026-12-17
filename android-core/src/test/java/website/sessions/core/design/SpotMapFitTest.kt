package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/** The seat picker fits a room to what its spots draw, not to their cells. */
class SpotMapFitTest {
    @Test
    fun aReformerFitsToItsDrawingNotItsCell() {
        // An 84 × 120 cell: the reformer is bound by its depth, so it draws 0.66 × 2 at 54 units
        // a unit — 35.6 wide, far under its 84 cell.
        val (x, y) = SpotMapFit.drawnHalfExtent("reformer", false, 84.0, 120.0, 0.0)
        assertEquals(0.66 * 54 / 2, x, 0.001)
        assertEquals(54.0, y, 0.001)
    }

    @Test
    fun aTurnedDrawingSwapsItsExtent() {
        val (x, y) = SpotMapFit.drawnHalfExtent("reformer", false, 84.0, 120.0, 90.0)
        assertEquals(54.0, x, 0.001)
        assertEquals(0.66 * 54 / 2, y, 0.001)
    }

    @Test
    fun aSpotWithNoDrawingIsADiscTheShortSideAcross() {
        val (x, y) = SpotMapFit.drawnHalfExtent(null, false, 1.0, 2.0, 0.0)
        assertEquals(SPOT_ICON_FILL / 2.0, x, 0.0001)
        assertEquals(SPOT_ICON_FILL / 2.0, y, 0.0001)
    }

    @Test
    fun aRowLetterSitsJustPastItsSpotsEdge() {
        val offset = SpotMapFit.rowLetterOffset(18.0, 10.0)
        assertEquals(27.6, offset, 0.0001)
        assertEquals(offset - 18 + 3.6, SpotMapFit.rowLetterRoom(10.0), 0.0001)
    }

    @Test
    fun theRowsSitInTheMiddleEvenWithAStageOffToOneSide() {
        assertEquals(-40.0 to 140.0, SpotMapFit.centred(-10.0, 140.0, 50.0))
        assertEquals(0.0 to 100.0, SpotMapFit.centred(0.0, 100.0, 50.0))
    }

    @Test
    fun aSeatNumberIsAShareOfItsDrawingClampedToReadable() {
        // iPhone's `SpotMapFit.seatNumberSize`: 0.42 of the room, at most 13, nothing under 8.
        assertEquals(0.42 * 25, SpotMapFit.seatNumberSize(25.0)!!, 0.0001)
        assertEquals(13.0, SpotMapFit.seatNumberSize(60.0)!!, 0.0001)
        assertEquals(null, SpotMapFit.seatNumberSize(18.0))
    }

    @Test
    fun aRowLetterFollowsItsSeatsBetweenNineAndFifteen() {
        assertEquals(9.5, SpotMapFit.rowLetterSize(10.0), 0.0001)
        assertEquals(15.0, SpotMapFit.rowLetterSize(40.0), 0.0001)
        assertEquals(9.0, SpotMapFit.rowLetterSize(4.0), 0.0001)
        // 9dp from the first seat's drawn edge to the letter at a fitted studio's 15dp letters.
        assertEquals(9.0, SpotMapFit.rowLetterOffset(0.0, 15.0) - 15.0 * SpotMapFit.LETTER_HALF_WIDTH_SHARE, 0.0001)
    }
}
