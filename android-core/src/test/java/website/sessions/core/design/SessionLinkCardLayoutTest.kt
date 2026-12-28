package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * The share card is sized as `packages/core/link-preview-card.ts` sizes it:
 * every expected value here is what the TypeScript returns for the same input.
 */
class SessionLinkCardLayoutTest {
    private val l = SessionLinkCardLayout

    @Test
    fun titlesFitAsTheWebFitsThem() {
        assertEquals(90, l.fitHeadingSize("LATEX. // BLASPHEMY", 684, maxLines = 3, max = 92, min = 34, heightBudget = 200.0))
        assertEquals(92, l.fitHeadingSize("Morning Vinyasa", 1040, maxLines = 3, max = 92, min = 34, heightBudget = 222.0))
        assertEquals(
            66,
            l.fitHeadingSize(
                "Foundations of Olympic Weightlifting: Snatch, Clean & Jerk Technique Intensive",
                1040,
                maxLines = 3,
                max = 92,
                min = 34,
                heightBudget = 222.0,
            ),
        )
        assertEquals(92, l.fitHeadingSize("ヨガスタジオ朝のクラス", 1040, maxLines = 3, max = 92, min = 34, heightBudget = 222.0))
    }

    @Test
    fun singleLinesFitAsTheWebFitsThem() {
        assertEquals(28, l.fitHeadingSize("Friday, November 27 · 10:00 PM – 6:00 AM", 684, maxLines = 1, max = 34, min = 22))
        assertEquals(30, l.fitHeadingSize("with Ana Lopez, Devon Clarke and 2 more", 828, maxLines = 1, max = 30, min = 20))
        assertEquals(24, l.fitHeadingSize("go.sessions.website/@still-water-yoga-demo", 866, maxLines = 1, max = 24, min = 15))
        assertEquals(22, l.fitHeadingSize("Wednesday, December 16 · 10:00 PM – 11:30 PM", 584, maxLines = 1, max = 34, min = 22))
    }

    @Test
    fun anEmptyLineTakesTheLargestSize() {
        assertEquals(92, l.fitHeadingSize("", 1040, maxLines = 3, max = 92, min = 34))
    }

    @Test
    fun aPosterIsFittedWholeIntoItsBox() {
        assertEquals(CardSize(300, 450), l.fitPoster(1000, 1500))
        assertEquals(CardSize(300, 450), l.fitPoster(2000, 3000))
        assertEquals(CardSize(282, 470), l.fitPoster(600, 1000))
        assertNull(l.fitPoster(1600, 900))
        assertNull(l.fitPoster(0, 0))
    }

    @Test
    fun portraitKeyArtWinsThenALandscapeCoverThenNone() {
        val poster = SessionLinkCardImage("poster", 1000, 1500)
        val cover = SessionLinkCardImage("cover", 1600, 900)
        assertEquals(SessionLinkCardArt.Poster("poster", CardSize(300, 450)), l.art(poster, cover))
        assertEquals(SessionLinkCardArt.Cover("cover"), l.art(null, cover))
        // A landscape image in the poster slot isn't a poster; a portrait one in the cover slot can't bleed.
        assertEquals(SessionLinkCardArt.Cover("cover"), l.art(SessionLinkCardImage("wide", 1600, 900), cover))
        assertNull(l.art(null, SessionLinkCardImage("tall", 900, 1600)))
        assertNull(l.art(null, null))
    }

    @Test
    fun linesReadInTheBusinessLanguageOnItsClock() {
        val start = Instant.parse("2026-11-28T03:00:00Z")
        val end = Instant.parse("2026-11-28T11:00:00Z")
        assertEquals("Friday, November 27", l.dateLine(start, "America/Toronto", "en"))
        assertEquals("10:00 PM – 6:00 AM", l.timeRange(start, end, "America/Toronto", "en"))

        val morning = Instant.parse("2026-11-27T14:05:00Z")
        assertEquals("vendredi 27 novembre", l.dateLine(morning, "America/Toronto", "fr-CA"))
        assertEquals("9 h 05 – 10 h 00", l.timeRange(morning, Instant.parse("2026-11-27T15:00:00Z"), "America/Toronto", "fr"))
        assertEquals("viernes, 27 de noviembre", l.dateLine(morning, "America/Toronto", "es"))
        assertEquals("9:05", l.timeRange(morning, null, "America/Toronto", "es"))
        assertEquals("", l.dateLine(null, "America/Toronto", "en"))
    }

    @Test
    fun theVenueLineJoinsWhatItHas() {
        assertEquals("Studio · Ottawa, ON", l.locationLine("Studio", "Ottawa", "ON"))
        assertEquals("Studio · QC", l.locationLine("Studio", null, "QC"))
        assertEquals("Ottawa", l.locationLine(null, "Ottawa", ""))
        assertEquals("", l.locationLine(null, null, null))
    }

    @Test
    fun instructorsReadAsIntlListFormatJoinsThem() {
        assertEquals("with Ana", l.instructorNames(listOf("Ana"), "en"))
        assertEquals("with Ana and Bo", l.instructorNames(listOf("Ana", "Bo"), "en"))
        assertEquals("with Ana, Bo, and Cy", l.instructorNames(listOf("Ana", "Bo", "Cy"), "en"))
        assertEquals("with Ana, Bo, Cy, and 2 more", l.instructorNames(listOf("Ana", "Bo", "Cy", "Di", "Ed"), "en"))
        assertEquals("avec Ana, Bo et Cy", l.instructorNames(listOf("Ana", "Bo", "Cy"), "fr"))
        assertEquals("con Ana e Ignacio", l.instructorNames(listOf("Ana", "Ignacio"), "es"))
        assertEquals("con Ana y Hielo", l.instructorNames(listOf("Ana", "Hielo"), "es"))
        assertEquals("con Ana, Bo, Cy y 1 más", l.instructorNames(listOf("Ana", "Bo", "Cy", "Di"), "es"))
    }

    @Test
    fun theCardIsResolvedAsTheWorkerResolvesIt() {
        val card = SessionLinkCardData.of(
            businessName = " still water yoga",
            handle = "still-water-yoga-demo",
            iconUrl = "",
            title = "Morning Vinyasa",
            startAt = Instant.parse("2026-11-28T03:00:00Z"),
            endAt = Instant.parse("2026-11-28T11:00:00Z"),
            timeZone = "America/Toronto",
            locale = "en",
            locationName = "Studio",
            locationCity = "Ottawa",
            locationRegion = "ON",
            instructors = listOf(
                SessionLinkCardInstructor("Devon Clarke", "devon"),
                SessionLinkCardInstructor("Ana Lopez", null),
                SessionLinkCardInstructor("Zed", "zed"),
                SessionLinkCardInstructor("Bea", "bea"),
            ),
            poster = null,
            cover = SessionLinkCardImage("cover", 1600, 900),
        )
        assertEquals("S", card.initial)
        assertNull(card.iconUrl)
        assertEquals(listOf("Ana Lopez", "Bea", "Devon Clarke", "Zed"), card.instructors.map { it.name })
        // Only the three shown staff photos are fetched; Ana has none.
        assertEquals(listOf("cover", "bea", "devon"), card.images)

        val metrics = SessionLinkCardMetrics.of(card)
        assertEquals(SessionLinkCardLayout.CONTENT_WIDTH, metrics.contentWidth)
        assertEquals("Friday, November 27 · 10:00 PM – 6:00 AM", metrics.whenLine)
        assertEquals(3, metrics.shownInstructors)
        assertEquals(1, metrics.instructorOverflow)
        assertEquals("with Ana Lopez, Bea, Devon Clarke, and 1 more", metrics.instructorNames)
        assertEquals("go.sessions.website/@still-water-yoga-demo", metrics.footerUrl)
        // 418 − 72 − 24 − 24 − (44 + 40 + 8) − 28 − (64 + 36)
        assertEquals(78.0, metrics.titleHeightBudget, 0.0)
    }

    @Test
    fun aPosterNarrowsTheCopyColumn() {
        val card = SessionLinkCardData.of(
            businessName = "Cinema",
            handle = null,
            iconUrl = null,
            title = "LATEX. // BLASPHEMY",
            startAt = null,
            endAt = null,
            timeZone = null,
            locale = null,
            locationName = null,
            locationCity = null,
            locationRegion = null,
            instructors = emptyList(),
            poster = SessionLinkCardImage("poster", 1000, 1500),
            cover = null,
            brandTokens = listOf(BrandToken("--sessions-color-accent", "#ff0055")),
            brandDark = true,
        )
        // The business's brand rides with the card, whichever screen draws it.
        assertEquals(listOf(BrandToken("--sessions-color-accent", "#ff0055")), card.brandTokens)
        assertEquals(true, card.brandDark)
        val metrics = SessionLinkCardMetrics.of(card)
        assertEquals(1040 - 300 - 56, metrics.contentWidth)
        assertNull(metrics.footerUrl)
        assertEquals(listOf("poster"), card.images)
    }
}
