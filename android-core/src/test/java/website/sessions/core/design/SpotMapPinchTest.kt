package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/** A pinch keeps the map point under the fingers where it is, on both axes. */
class SpotMapPinchTest {
    /** Where the content point [at] sits in the box, scrolled as [axis] is. */
    private fun onScreen(at: Float, axis: SpotMapPinch.Axis) = at - axis.scroll

    @Test
    fun theMapPointUnderTheFingersStaysPutAnywhereInTheBox() {
        // Fitted: a 390-wide map in a 390 box. Every point across it, doubling.
        for (focus in listOf(0f, 40f, 195f, 350f, 390f)) {
            val after = SpotMapPinch.zoom(SpotMapPinch.Axis(0f, 390f), focus, focus, 2f, 0f, 0f, 390f)
            assertEquals("length", 780f, after.length, 0.001f)
            // The content point under the fingers was `focus`; drawn twice as large it is `2 focus`.
            assertEquals("focus $focus", focus, onScreen(focus * 2, after), 0.001f)
        }
    }

    @Test
    fun aPinchAtTheFarEdgeScrollsPastTheSmallerMapsRoom() {
        // The bug: the scroller still had the fitted map's room (none), so a pinch at the right
        // edge was cut to 0 and the map slid left from under the fingers.
        val after = SpotMapPinch.zoom(SpotMapPinch.Axis(0f, 390f), 380f, 380f, 1.5f, 0f, 0f, 390f)
        assertEquals(190f, after.scroll, 0.001f)
        assertEquals(380f, onScreen(380f * 1.5f, after), 0.001f)
    }

    @Test
    fun theStripUnderTheMapDoesNotGrow() {
        // 900 of map and 56 of strip; at 2× the map is 1800 and the strip still 56.
        val after = SpotMapPinch.zoom(SpotMapPinch.Axis(0f, 956f), 478f, 478f, 2f, 0f, 56f, 956f)
        assertEquals(1856f, after.length, 0.001f)
        assertEquals(478f, after.scroll, 0.001f)
    }

    @Test
    fun fingersThatDriftCarryTheMapWithThem() {
        // Zoomed, at 200, the fingers move 30 right without spreading: the map follows them.
        val after = SpotMapPinch.zoom(SpotMapPinch.Axis(200f, 780f), 150f, 180f, 1f, 0f, 0f, 390f)
        assertEquals(170f, after.scroll, 0.001f)
    }

    @Test
    fun theScrollStopsAtTheMapsEdges() {
        // Zooming out at the left edge can't scroll before the map's start…
        val out = SpotMapPinch.zoom(SpotMapPinch.Axis(10f, 780f), 300f, 300f, 0.5f, 0f, 0f, 390f)
        assertEquals(0f, out.scroll, 0.001f)
        // …and a drift past the end stops at the room the map has.
        val past = SpotMapPinch.zoom(SpotMapPinch.Axis(390f, 780f), 100f, 0f, 1f, 0f, 0f, 390f)
        assertEquals(390f, past.scroll, 0.001f)
    }

    @Test
    fun thePaddingAtTheMapsEndsDoesNotGrow() {
        // 16 of padding either side of a 358-wide map in a 390 box. A pinch on the map's far
        // edge, at 374, keeps it there; the padding stays 16 at 2×.
        val after = SpotMapPinch.zoom(SpotMapPinch.Axis(0f, 390f), 374f, 374f, 2f, 16f, 16f, 390f)
        assertEquals(358f * 2 + 32f, after.length, 0.001f)
        // The map's edge, 358 into the map, sits at 16 + 716 in the content.
        assertEquals(374f, onScreen(16f + 716f, after), 0.001f)
    }
}
