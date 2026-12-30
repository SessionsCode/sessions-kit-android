package website.sessions.core.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** Every client writes the hour unpadded: "6 h 30", "9 h 30", "16 h 30", "6 h 30 – 7 h 20". */
class UnpaddedHourTest {
    private val toronto = "America/Toronto"
    private val spanish = Locale("es")

    /** The patterns Android's `getBestDateTimePattern` gives these skeletons, per locale. */
    private val patterns = mapOf(
        Locale.US to mapOf("jmm" to "h:mm a", "EEEMMMd" to "EEE, MMM d"),
        Locale.CANADA_FRENCH to mapOf("jmm" to "HH 'h' mm", "EEEMMMd" to "EEE d MMM"),
        spanish to mapOf("jmm" to "H:mm", "EEEMMMd" to "EEE, d MMM"),
    )
    private val best: (Locale, String) -> String = { locale, skeleton -> patterns.getValue(locale).getValue(skeleton) }

    // Sat Dec 19 2026, Toronto (UTC-5).
    private val morning = Instant.parse("2026-12-19T11:30:00Z") // 6:30
    private val morningEnd = Instant.parse("2026-12-19T12:20:00Z") // 7:20
    private val nine = Instant.parse("2026-12-19T14:30:00Z") // 9:30
    private val afternoon = Instant.parse("2026-12-19T21:30:00Z") // 16:30

    private fun formatters(locale: Locale) = DateFormatters(toronto, locale, best)

    // Times read on the device's clock (#4086): put the device in Toronto, so the runner's own zone
    // doesn't move the hours below.
    private lateinit var savedZone: TimeZone

    @Before fun deviceInToronto() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(toronto))
    }

    @After fun restoreZone() = TimeZone.setDefault(savedZone)

    @Test
    fun frenchMorningHoursAreNotPadded() {
        val fr = formatters(Locale.CANADA_FRENCH)
        assertEquals("6 h 30", fr.time(morning))
        assertEquals("9 h 30", fr.time(nine))
    }

    @Test
    fun frenchAfternoonHoursReadAsBefore() {
        assertEquals("16 h 30", formatters(Locale.CANADA_FRENCH).time(afternoon))
    }

    @Test
    fun frenchRangesKeepBothEndsUnpadded() {
        assertEquals("6 h 30 – 7 h 20", formatters(Locale.CANADA_FRENCH).timeRange(morning, morningEnd))
        assertEquals("sam. 19 déc. · 6 h 30 – 7 h 20", formatters(Locale.CANADA_FRENCH).shortDateTime(morning, morningEnd))
    }

    @Test
    fun everyFrenchWritesTheHourWithAnH() {
        // France's own best clock is "HH:mm"; any French reads the Canadian "h", as web and iPhone write it.
        val franceBest: (Locale, String) -> String = { locale, skeleton ->
            if (locale == Locale.FRANCE || locale == Locale.FRENCH) {
                mapOf("jmm" to "HH:mm", "EEEMMMd" to "EEE d MMM").getValue(skeleton)
            } else {
                best(locale, skeleton)
            }
        }
        for (locale in listOf(Locale.FRANCE, Locale.FRENCH)) {
            val fr = DateFormatters(toronto, locale, franceBest)
            assertEquals("6 h 30", fr.time(morning))
            assertEquals("16 h 30", fr.time(afternoon))
            assertEquals("sam. 19 déc. · 6 h 30 – 7 h 20", fr.shortDateTime(morning, morningEnd))
        }
    }

    @Test
    fun englishKeepsItsTwelveHourClock() {
        val en = formatters(Locale.US)
        assertEquals("6:30 AM", en.time(morning))
        assertEquals("4:30 PM", en.time(afternoon))
        assertEquals("6:30 AM – 7:20 AM", en.timeRange(morning, morningEnd))
    }

    @Test
    fun spanishKeepsItsUnpaddedTwentyFourHourClock() {
        val es = formatters(spanish)
        assertEquals("6:30", es.time(morning))
        assertEquals("16:30", es.time(afternoon))
        assertEquals("6:30 – 7:20", es.timeRange(morning, morningEnd))
    }

    @Test
    fun theOneLineFormatsAreUnpaddedToo() {
        val zone = ZoneId.of(toronto)
        assertEquals("sam. 19 déc. · 9 h 30", formatShortDateTime(nine, zone, Locale.CANADA_FRENCH, best))
    }

    @Test
    fun onlyUnquotedHourFieldsAreCut() {
        assertEquals("H 'h' mm", unpaddedHour("HH 'h' mm"))
        assertEquals("H:mm", unpaddedHour("HH:mm"))
        assertEquals("h:mm a", unpaddedHour("h:mm a"))
        assertEquals("h:mm a", unpaddedHour("hh:mm a"))
        assertEquals("EEE d MMM 'hh' H", unpaddedHour("EEE d MMM 'hh' HH"))
        assertEquals("EEEE d MMMM", unpaddedHour("EEEE d MMMM"))
    }
}
