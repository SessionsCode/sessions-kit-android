package website.sessions.buyer.ui.sessions

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The booking sheet lets go of a name or email field on a tap anywhere else — blank space, the
 * header, a row — never on a tap in a field's card, and never on a drag (a scroll).
 */
class TapClearsFocusTest {
    private val card = Rect(left = 100f, top = 800f, right = 1000f, bottom = 1000f)
    private val slop = 18f

    @Test fun aTapOnBlankSpaceLetsGo() {
        assertTrue(tapClearsFocus(Offset(500f, 1200f), Offset(502f, 1201f), slop, listOf(card)))
    }

    @Test fun aTapInTheCardKeepsTheField() {
        assertFalse(tapClearsFocus(Offset(500f, 900f), Offset(501f, 900f), slop, listOf(card)))
    }

    @Test fun aTapInAnotherGuestsCardIsThatCardsToo() {
        val other = Rect(100f, 1100f, 1000f, 1300f)
        assertFalse(tapClearsFocus(Offset(500f, 1200f), Offset(500f, 1200f), slop, listOf(card, other)))
    }

    @Test fun aScrollIsNotATap() {
        assertFalse(tapClearsFocus(Offset(500f, 1500f), Offset(500f, 1300f), slop, listOf(card)))
    }

    @Test fun withNoCardsOnScreenATapStillLetsGo() {
        assertTrue(tapClearsFocus(Offset(10f, 10f), Offset(10f, 10f), slop, emptyList()))
    }
}
