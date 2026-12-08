package website.sessions.buyer.core

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.core.social.SocialLink
import website.sessions.core.social.SocialLinks
import website.sessions.core.vocabulary.SessionTerm
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.core.vocabulary.VocabularyTerm

/**
 * The android-core ports of the web's `resolveBusinessVocabulary`
 * and `socialLinkHref` / `normalizeSocialValue`, against the
 * web's own cases.
 */
class VocabularyAndSocialTest {
    @Test fun aSingleStructurePicksItsNoun() {
        assertEquals(SessionTerm.Class, Vocabulary.resolve(listOf("class"), listOf("yoga")).session)
        assertEquals(VocabularyTerm.Instructor, Vocabulary.resolve(listOf("class"), listOf("yoga")).staff)
        assertEquals(SessionTerm.Appointment, Vocabulary.resolve(listOf("booking"), emptyList()).session)
        assertEquals(SessionTerm.Game, Vocabulary.resolve(listOf("league"), listOf("soccer")).session)
        assertEquals(VocabularyTerm.Player, Vocabulary.resolve(listOf("league"), listOf("soccer")).participant)
    }

    @Test fun theAccountScheduleSpeaksTheBusinesssVocabulary() {
        assertEquals(SessionTerm.Showtime, Vocabulary.resolve(listOf("session"), listOf("performance.theater")).accountTerm)
        assertEquals(SessionTerm.Class, Vocabulary.resolve(listOf("class"), listOf("yoga")).accountTerm)
        // A league's games read as sessions there: the empty state opens the schedule.
        assertEquals(SessionTerm.Session, Vocabulary.resolve(listOf("league"), listOf("soccer")).accountTerm)
    }

    @Test fun mixedStructuresFallBackToSessions() {
        assertEquals(SessionTerm.Session, Vocabulary.resolve(listOf("class", "league"), emptyList()).session)
        assertEquals(Vocabulary.General, Vocabulary.resolve(null, null))
    }

    @Test fun anAllPerformanceBusinessSellsShowtimes() {
        val theatre = Vocabulary.resolve(listOf("session"), listOf("performance.theater", "film.screening"))
        assertEquals(SessionTerm.Showtime, theatre.session)
        assertEquals(VocabularyTerm.Seat, theatre.spot)
        // A venue that also runs a class is not a theatre for labelling purposes.
        assertEquals(SessionTerm.Session, Vocabulary.resolve(listOf("session"), listOf("performance.theater", "yoga")).session)
    }

    @Test fun activityTypesSharpenTheStaffNoun() {
        val clinic = Vocabulary.resolve(listOf("class"), listOf("health.massage"))
        assertEquals(VocabularyTerm.Practitioner, clinic.staff)
        assertEquals(VocabularyTerm.Client, clinic.participant)
        val tennis = Vocabulary.resolve(listOf("class"), listOf("tennis"))
        assertEquals(VocabularyTerm.Coach, tennis.staff)
        // A class admits people, coached or not; a league game admits players.
        assertEquals(VocabularyTerm.Person, tennis.admission)
        assertEquals(VocabularyTerm.Player, Vocabulary.resolve(listOf("league"), listOf("tennis")).admission)
    }

    @Test fun storedValuesLinkTheWayTheWebLinksThem() {
        assertEquals("https://tiktok.com/@studio", SocialLinks.href("tiktok", "studio"))
        assertEquals("https://hachyderm.io/@sam", SocialLinks.href("mastodon", "sam@hachyderm.io"))
        assertEquals("https://mastodon.social/@sam", SocialLinks.href("mastodon", "sam"))
        assertEquals("https://www.strava.com/clubs/42", SocialLinks.href("strava", "clubs/42"))
    }

    /** An artist's music links, pinned to the web's outputs for the same pasted URLs. */
    @Test fun musicLinksMatchTheWeb() {
        assertEquals("artist/0aB1cD2eF3gH4iJ5kL6mN7", SocialLinks.normalize("spotify", "https://open.spotify.com/artist/0aB1cD2eF3gH4iJ5kL6mN7"))
        assertEquals("https://open.spotify.com/artist/0aB1cD2eF3gH4iJ5kL6mN7", SocialLinks.href("spotify", "artist/0aB1cD2eF3gH4iJ5kL6mN7"))
        assertEquals("ca/artist/lunavale/1234567890", SocialLinks.normalize("apple-music", "https://music.apple.com/ca/artist/lunavale/1234567890"))
        assertEquals("https://music.apple.com/ca/artist/lunavale/1234567890", SocialLinks.href("apple-music", "ca/artist/lunavale/1234567890"))
        assertEquals("lunavalemusic", SocialLinks.normalize("soundcloud", "https://soundcloud.com/lunavalemusic"))
        assertEquals("https://soundcloud.com/lunavalemusic", SocialLinks.href("soundcloud", "lunavalemusic"))
        assertEquals("lunavale", SocialLinks.normalize("bandcamp", "https://lunavale.bandcamp.com/music"))
        assertEquals("https://lunavale.bandcamp.com", SocialLinks.href("bandcamp", "lunavale"))
        assertEquals("artist/lunavale/1234", SocialLinks.normalize("beatport", "https://www.beatport.com/artist/lunavale/1234"))
        assertEquals("https://www.beatport.com/artist/lunavale/1234", SocialLinks.href("beatport", "artist/lunavale/1234"))
        assertEquals("dj/lunavale", SocialLinks.normalize("resident-advisor", "https://ra.co/dj/lunavale"))
        assertEquals("https://ra.co/dj/lunavale", SocialLinks.href("resident-advisor", "dj/lunavale"))
        assertEquals("Apple Music", SocialLinks.defaultLabel("sessions.social.apple-music"))
    }

    @Test fun pastedUrlsNormalizeToTheStoredForm() {
        assertEquals("studio", SocialLinks.normalize("instagram", "https://www.instagram.com/studio/"))
        assertEquals("studio", SocialLinks.normalize("tiktok", "@studio"))
        assertEquals("example.com", SocialLinks.normalize("website", "https://Example.com/about"))
        assertEquals("clubs/42", SocialLinks.normalize("strava", "strava.com/clubs/42/"))
        assertEquals("abc", SocialLinks.normalize("discord", "https://discord.com/invite/abc"))
        assertEquals("sam@hachyderm.io", SocialLinks.normalize("mastodon", "https://hachyderm.io/@sam"))
        assertEquals("profile.php?id=7", SocialLinks.normalize("facebook", "facebook.com/profile.php?id=7"))
    }

    @Test fun itemsFollowTheCatalogAndWordTheirText() {
        val links = SocialLinks.items(
            listOf(
                "sessions.social.website" to listOf("studio.example"),
                "sessions.social.instagram" to listOf("studio"),
                "sessions.social.strava.route" to listOf("routes/9"),
            ),
        )
        assertEquals(listOf("instagram", "website", "strava"), links.map { it.platform })
        assertEquals(listOf("@studio", "studio.example", "Strava Route"), links.map(SocialLink::displayText))
    }
}
