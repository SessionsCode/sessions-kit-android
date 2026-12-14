package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test

/** The check-in card's address: the street over the rest, as iPhone's `addressLines` and the web's `splitAddress`. */
class SplitAddressTest {
    @Test fun streetOverTheRest() {
        assertEquals("390 Bank St" to "Ottawa, ON K2P 1Y5", splitAddress("390 Bank St, Ottawa, ON K2P 1Y5"))
    }

    @Test fun noCommaIsOneLine() {
        assertEquals("Lansdowne Park" to null, splitAddress("Lansdowne Park"))
    }

    @Test fun civicNumberStaysWithItsStreet() {
        assertEquals("390, rue Bank" to "Ottawa (Ontario) K2P 1Y5", splitAddress("390, rue Bank, Ottawa (Ontario) K2P 1Y5"))
    }

    @Test fun linesJoinWithCommas() {
        assertEquals("390 Bank St" to "Ottawa, ON K2P 1Y5", splitAddress("390 Bank St\nOttawa\nON K2P 1Y5"))
    }

    @Test fun aBareCivicNumberIsOneLine() {
        assertEquals("390" to null, splitAddress("390"))
        assertEquals("12A, rue Kent" to "Ottawa", splitAddress("12A, rue Kent, Ottawa"))
    }

    @Test fun neverAnEmptyStreet() {
        assertEquals("Ottawa" to null, splitAddress(", Ottawa"))
    }
}
