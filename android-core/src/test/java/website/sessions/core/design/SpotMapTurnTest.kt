package website.sessions.core.design

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The turn rule, as the web's `spot-map/orientation.ts` runs it. */
class SpotMapTurnTest {
    @Test fun aTallThinRoomTurnsInAPhoneWideBox() {
        // Two long lines of reformers: 2.5 wide, 9 deep, into a 360 × 270 picker.
        assertTrue(SpotMapTurn.decideTurn(2.5f, 9f, 360f, 270f))
    }

    @Test fun aWideOrSquareRoomStaysUpright() {
        assertFalse(SpotMapTurn.decideTurn(12f, 6f, 360f, 270f))
        assertFalse(SpotMapTurn.decideTurn(6f, 6f, 360f, 270f))
    }

    @Test fun turnsOnlyPastTheAdvantage() {
        // Upright 270/10 = 27, turned min(360/10, 270/8.5) ≈ 31.8: 1.18× — turns.
        assertTrue(SpotMapTurn.decideTurn(8.5f, 10f, 360f, 270f))
        // Upright 270/10 = 27, turned min(36, 270/9.5) ≈ 28.4: 1.05× — stays.
        assertFalse(SpotMapTurn.decideTurn(9.5f, 10f, 360f, 270f))
    }

    @Test fun aTurnedMapHoldsUntilUprightIsMarkedlyBetter() {
        assertTrue(SpotMapTurn.decideTurn(9.5f, 10f, 360f, 270f, current = true))
        assertFalse(SpotMapTurn.decideTurn(12f, 6f, 360f, 270f, current = true))
    }

    @Test fun unmeasuredKeepsWhatIsOnScreen() {
        assertTrue(SpotMapTurn.decideTurn(0f, 9f, 360f, 270f, current = true))
        assertFalse(SpotMapTurn.decideTurn(2f, 9f, 0f, 0f))
    }

    @Test fun turnsAQuarterCounterClockwise() {
        assertEquals(3f to -2f, SpotMapTurn.turnPoint(2f, 3f))
        assertEquals(2f to 3f, SpotMapTurn.unturnPoint(3f, -2f))
        assertArrayEquals(floatArrayOf(2f, -5f, 4f, 4f), SpotMapTurn.turnRect(1f, 2f, 4f, 4f), 0f)
        assertEquals(-90f, SpotMapTurn.turnRotation(0f, true))
        assertEquals(30f, SpotMapTurn.turnRotation(30f, false))
    }

    @Test fun labelsOnEndReadBottomToTop() {
        assertEquals(-90f, SpotMapTurn.uprightOnScreen(-90f))
        assertEquals(-90f, SpotMapTurn.uprightOnScreen(90f))
        assertEquals(0f, SpotMapTurn.uprightOnScreen(180f))
    }

    @Test fun turnedShapesMoveAndKeepTheirWordsUpright() {
        val spot = SpotMapSpot("a", "A1", "1", 1f, 4f, 0f, "reformer", 1f, 2f, false, SpotMapSpot.State.Available).turned()
        assertEquals(4f, spot.x)
        assertEquals(-1f, spot.y)
        assertEquals(-90f, spot.rotation)
        val stage = SpotMapStageShape(0f, -1f, 6f, 1f, "Front").turned()
        assertEquals(-1f, stage.x)
        assertEquals(1f, stage.width)
        assertEquals(6f, stage.depth)
        val marking = SpotMapMarking("label", "Harbour Street", 0f, -2f, 6f, 0.4f).turned()
        assertTrue(marking.onTurnedMap)
        assertEquals(-90f, marking.rotation)
    }
}
