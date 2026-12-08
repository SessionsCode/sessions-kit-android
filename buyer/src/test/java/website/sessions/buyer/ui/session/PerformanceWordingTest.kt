package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.R
import website.sessions.core.vocabulary.Vocabulary

/**
 * A performance business's buyer holds tickets: the booked page, the home's featured night and the
 * schedule filter say so, while a studio keeps its sessions. iOS's `PerformanceWordingTests`.
 */
class PerformanceWordingTest {
    @Test fun moreTicketsSaysSeatsOnlyOnASeatMap() {
        assertEquals(R.string.session_more_tickets_subtitle, moreTicketsSubtitleRes(onSpotMap = true))
        assertEquals(R.string.session_more_tickets_subtitle_tickets, moreTicketsSubtitleRes(onSpotMap = false))
    }

    @Test fun bookMoreAtAPerformanceSaysShows() {
        assertEquals(R.string.session_book_more_at_subtitle, bookMoreSubtitleRes(saysTickets = false))
        assertEquals(R.string.session_book_more_at_subtitle_shows, bookMoreSubtitleRes(saysTickets = true))
    }

    @Test fun onlyAPerformanceSaysTickets() {
        assertTrue(Vocabulary.resolve(listOf("class"), listOf("performance.concert")).saysTickets)
        assertFalse(Vocabulary.resolve(listOf("class"), listOf("cycling.indoor")).saysTickets)
        assertFalse(Vocabulary.General.saysTickets)
    }
}
