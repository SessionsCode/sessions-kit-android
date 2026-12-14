package website.sessions.buyer.ui.session

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The session page's photo band: 3:2 of a phone's width with the bars it runs under included. */
class SessionCoverBandTest {
    @Test
    fun phoneBandIsThreeByTwoOfTheWidthWithTheBarsIncluded() {
        assertEquals(240f, sessionCoverBandHeight(360.dp, topInset = 100.dp).value, 0.01f)
        assertEquals(274f, sessionCoverBandHeight(411.dp, topInset = 100.dp).value, 0.01f)
    }

    @Test
    fun wideWindowTakesSixteenByNine() {
        assertEquals(337.5f, sessionCoverBandHeight(600.dp, topInset = 80.dp).value, 0.01f)
        assertEquals(450f, sessionCoverBandHeight(800.dp, topInset = 80.dp).value, 0.01f)
    }

    @Test
    fun neverLeavesLessThanItsMinimumBelowTheBar() {
        assertEquals(220f, sessionCoverBandHeight(300.dp, topInset = 100.dp).value, 0.01f)
        assertEquals(120f, sessionCoverBandHeight(0.dp, topInset = 0.dp).value, 0.01f)
    }
}
