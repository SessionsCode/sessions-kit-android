package website.sessions.buyer.ui.sessions

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * The booking sheet's and the payment sheet's one-line summary — the web's `bookingOneLine`
 * ("Full Body TREMBLE · sam. 19 déc. · 9:30") — and where the payment sheet says it is a test.
 */
class BookingOneLineTest {
    private val at = Instant.parse("2026-12-19T14:30:00Z")
    private val ottawa = ZoneId.of("America/Toronto")

    /** The patterns Android's `getBestDateTimePattern` gives these skeletons, per locale. */
    private val patterns = mapOf(
        Locale.US to mapOf("EEEMMMd" to "EEE, MMM d", "jmm" to "h:mm a"),
        Locale.CANADA_FRENCH to mapOf("EEEMMMd" to "EEE d MMM", "jmm" to "HH 'h' mm"),
    )
    private val best: (Locale, String) -> String = { locale, skeleton -> patterns.getValue(locale).getValue(skeleton) }

    // The time holds together on one line (non-breaking spaces), as the web's keepTimesTogether.
    @Test
    fun theClassThenTheShortDayThenTheStart() {
        assertEquals("Full Body TREMBLE · Sat, Dec 19 · 9:30\u00A0AM", bookingOneLine("Full Body TREMBLE", at, ottawa, Locale.US, best))
        assertEquals("Full Body TREMBLE · sam. 19 déc. · 9\u00A0h\u00A030", bookingOneLine("Full Body TREMBLE", at, ottawa, Locale.CANADA_FRENCH, best))
    }

    @Test
    fun onTheBusinesssClock() {
        assertEquals("Wheels · Sat, Dec 19 · 6:30\u00A0AM", bookingOneLine("Wheels", at, ZoneId.of("America/Los_Angeles"), Locale.US, best))
    }

    @Test
    fun leavesOutWhatIsMissing() {
        assertEquals("Sat, Dec 19 · 9:30\u00A0AM", bookingOneLine("  ", at, ottawa, Locale.US, best))
        assertEquals("Wheels", bookingOneLine("Wheels", null, ottawa, Locale.US, best))
    }

    @Test
    fun thePaymentSheetSaysTestOnceOnItsHeading() {
        // Its own sheet: on the heading, whatever pays — a pass in test mode is still a test.
        assertEquals(CheckoutTestTagPlace.SheetHeading, checkoutTestTagPlace(testMode = true, ownSheet = true, cardCharged = true))
        assertEquals(CheckoutTestTagPlace.SheetHeading, checkoutTestTagPlace(testMode = true, ownSheet = true, cardCharged = false))
        // Inline on "Your booking": the Payment section's heading, while the card is charged.
        assertEquals(CheckoutTestTagPlace.PaymentHeading, checkoutTestTagPlace(testMode = true, ownSheet = false, cardCharged = true))
        assertEquals(CheckoutTestTagPlace.None, checkoutTestTagPlace(testMode = true, ownSheet = false, cardCharged = false))
        // Live: nowhere.
        assertEquals(CheckoutTestTagPlace.None, checkoutTestTagPlace(testMode = false, ownSheet = true, cardCharged = true))
    }
}
