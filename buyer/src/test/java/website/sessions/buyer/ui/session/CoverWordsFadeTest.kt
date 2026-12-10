package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test

/** The session page's words lifting off under the bar: iPhone's `coverWordsFadeProgress`. */
class CoverWordsFadeTest {
    private val bar = 200f
    private val span = 56f
    private val gap = 16f

    @Test fun clearOfTheBarTheyStayWhole() {
        assertEquals(0f, coverWordsFadeProgress(topPx = 400f, heightPx = 80f, barBottomPx = bar, spanPx = span, gapPx = gap), 0f)
        assertEquals(0f, coverWordsFadeProgress(topPx = bar + gap, heightPx = 80f, barBottomPx = bar, spanPx = span, gapPx = gap), 0f)
    }

    @Test fun theyFadeOverTheShortSpanNotTheirWholeHeight() {
        // Half the 56 span under the gap: half gone, when the bar takes the title over.
        assertEquals(0.5f, coverWordsFadeProgress(topPx = bar + gap - 28f, heightPx = 120f, barBottomPx = bar, spanPx = span, gapPx = gap), 0.001f)
        assertEquals(1f, coverWordsFadeProgress(topPx = bar + gap - 56f, heightPx = 120f, barBottomPx = bar, spanPx = span, gapPx = gap), 0f)
    }

    @Test fun aShortLineFadesOverItsOwnHeight() {
        assertEquals(1f, coverWordsFadeProgress(topPx = bar + gap - 20f, heightPx = 20f, barBottomPx = bar, spanPx = span, gapPx = gap), 0f)
    }

    @Test fun underAHostsBarTheyFadeAsTheyLeaveTheTop() {
        assertEquals(0.5f, coverWordsFadeProgress(topPx = gap - 28f, heightPx = 80f, barBottomPx = 0f, spanPx = span, gapPx = gap), 0.001f)
    }
}
