package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import website.sessions.buyer.ui.products.GiftSchedule

/** The wire shapes the commerce parity slice sends: a scheduled gift, a metadata diff, a profile diff. */
class CommerceEditsTest {
    /** The app's client settings: nulls and defaults stay off the wire. */
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    // region Gift send time
    @Test
    fun aGiftSentNowLeavesScheduledSendAtOut() {
        val encoded = json.encodeToString(ProductGiftInput.serializer(), GiftRecipient(" Sam ", "sam@example.com ", "").toInput())
        assertEquals("""{"recipientName":"Sam","recipientEmail":"sam@example.com"}""", encoded)
    }

    @Test
    fun aScheduledGiftSendsTheLocalPickAsAUtcInstant() {
        val pick = LocalDateTime.of(2026, 10, 21, 9, 0)
        val instant = GiftSchedule.instant(pick, ZoneId.of("America/Toronto"))
        val encoded = json.encodeToString(
            ProductGiftInput.serializer(),
            GiftRecipient("Sam", "sam@example.com", "Enjoy", instant).toInput(),
        )
        assertEquals(
            """{"recipientName":"Sam","recipientEmail":"sam@example.com","message":"Enjoy","scheduledSendAt":"2026-10-21T13:00:00Z"}""",
            encoded,
        )
    }

    @Test
    fun scheduleStartsTomorrowAtNine() {
        assertEquals(LocalDateTime.of(2026, 10, 20, 9, 0), GiftSchedule.defaultSendAt(LocalDate.of(2026, 10, 19)))
    }
    // endregion

    // region Metadata
    private val stored = listOf(
        MetadataEntry("sessions.social.instagram", listOf("studio", "studio.backup")),
        MetadataEntry("sessions.social.website", listOf("studio.example")),
        MetadataEntry("Favourite colour", listOf("teal")),
    )

    @Test
    fun rowsAreTheStoredKeysNormalized() {
        assertEquals(
            listOf("sessions.social.instagram", "sessions.social.website", "favourite.colour"),
            MetadataEdits.rows(stored).map { it.key },
        )
    }

    @Test
    fun accountLinksShowOnlyAPersonsPlatformsAndKeepTheRest() {
        val withHidden = stored + listOf(
            MetadataEntry("sessions.social.spotify", listOf("artist/1")),
            MetadataEntry("sessions.social.strava.club", listOf("clubs/42")),
            MetadataEntry("sessions.social.strava", listOf("athletes/7")),
        )
        val (shown, hidden) = MetadataEdits.personRows(withHidden)
        assertEquals(
            listOf("sessions.social.instagram", "sessions.social.website", "sessions.social.strava"),
            shown.map { it.key },
        )
        assertEquals(
            listOf("favourite.colour", "sessions.social.spotify", "sessions.social.strava.club"),
            hidden.map { it.key },
        )
        // Removing a shown link and saving with the hidden rows riding along
        // deletes only that link; custom and music keys stay untouched.
        val edited = shown.filterNot { it.key == "sessions.social.website" }
        assertEquals(
            listOf(MetadataValueInput("sessions.social.website", emptyList())),
            MetadataEdits.accountWrites(withHidden, edited),
        )
        assertEquals(
            listOf(
                "instagram", "tiktok", "x", "facebook", "youtube", "mastodon", "bluesky", "threads", "website",
                "strava", "komoot", "alltrails", "garmin",
            ),
            MetadataEdits.PERSON_SLUGS,
        )
    }

    @Test
    fun nothingChangedWritesNothing() {
        assertTrue(MetadataEdits.writes(stored, MetadataEdits.rows(stored)).isEmpty())
    }

    @Test
    fun onlyChangedKeysAreWrittenAndRemovedOnesDeleted() {
        val rows = MetadataEdits.rows(stored).toMutableList()
        // A pasted profile URL is stored as the handle; the website is emptied; the custom key is removed.
        rows[0] = rows[0].copy(value = "https://www.instagram.com/newstudio/")
        rows[1] = rows[1].copy(value = "  ")
        rows.removeAt(2)
        rows += MetadataEdits.Row(9, "sessions.social.strava.club", "strava.com/clubs/42/")
        rows += MetadataEdits.Row(10, "", "ignored")

        assertEquals(
            listOf(
                // Only the first value is edited; the stored rest is kept.
                MetadataValueInput("sessions.social.instagram", listOf("newstudio", "studio.backup")),
                MetadataValueInput("sessions.social.website", emptyList()),
                MetadataValueInput("sessions.social.strava.club", listOf("clubs/42")),
                MetadataValueInput("favourite.colour", emptyList()),
            ),
            MetadataEdits.writes(stored, rows),
        )
    }

    @Test
    fun aSocialValueThatNormalizesToWhatIsStoredIsUnchanged() {
        val rows = MetadataEdits.rows(stored).map {
            if (it.key == "sessions.social.instagram") it.copy(value = "@studio") else it
        }
        assertTrue(MetadataEdits.writes(stored, rows).isEmpty())
    }

    @Test
    fun aDeleteSendsAnExplicitEmptyValuesList() {
        val variables = updateMeVariables(ProfileChanges(metadata = listOf(MetadataValueInput("favourite.colour", emptyList()))))
        assertEquals("""{"metadata":[{"name":"favourite.colour","values":[]}]}""", variables.toString())
        assertEquals(
            """[{"name":"favourite.colour","values":[]}]""",
            json.encodeToString(kotlinx.serialization.builtins.ListSerializer(MetadataValueInput.serializer()), listOf(MetadataValueInput("favourite.colour", emptyList()))),
        )
    }

    @Test
    fun socialPlaceholdersAreTheWebsSampleLinks() {
        assertEquals("instagram.com/username", MetadataEdits.valuePlaceholder("sessions.social.instagram"))
        assertEquals("mastodon.social/@username", MetadataEdits.valuePlaceholder("sessions.social.mastodon"))
        assertEquals("www.strava.com/athletes/12345", MetadataEdits.valuePlaceholder("sessions.social.strava.club"))
        assertEquals("example.com", MetadataEdits.valuePlaceholder("sessions.social.website"))
        assertNull(MetadataEdits.valuePlaceholder("favourite.colour"))
    }

    @Test
    fun aPastScheduledTimeClampsToTheNextFiveMinutes() {
        val now = LocalDateTime.of(2026, 10, 19, 14, 7, 30)
        assertEquals(LocalDateTime.of(2026, 10, 19, 14, 10), GiftSchedule.clamp(LocalDateTime.of(2026, 10, 19, 9, 0), now))
        assertEquals(LocalDateTime.of(2026, 10, 20, 9, 0), GiftSchedule.clamp(LocalDateTime.of(2026, 10, 20, 9, 0), now))
        assertEquals(LocalDateTime.of(2026, 10, 19, 14, 10), GiftSchedule.earliest(LocalDateTime.of(2026, 10, 19, 14, 10)))
    }

    @Test
    fun keysNormalizeLikeTheWeb() {
        assertEquals("sessions.size", MetadataEdits.normalizeKey("$.size"))
        assertEquals("my.field-name", MetadataEdits.normalizeKey("  My Field/Name "))
        assertEquals("strava.club", MetadataEdits.socialSlug("Sessions.Social.Strava.Club"))
        assertNull(MetadataEdits.socialSlug("sessions.social.myspace"))
    }
    // endregion

    // region Profile
    private val profile = AccountProfile(
        userId = Id("gid://Sessions/User/1"),
        name = "Ada Lovelace",
        firstOverride = "",
        lastOverride = "Byron",
        email = "ada@example.com",
        pronouns = "she/her",
        gender = "Woman",
        phone = "",
        locale = "en",
        avatarUrl = null,
        passkeys = emptyList(),
        calendarUrl = null,
        googleCalendarUrl = null,
        marketing = emptyList(),
    )

    private fun draft(
        name: String = "Ada Lovelace",
        firstName: String = "",
        lastName: String = "Byron",
        pronouns: String = "she/her",
        gender: String = "Woman",
        phone: String = "",
    ) = ProfileDraft(name, firstName, lastName, pronouns, gender, phone)

    @Test
    fun anUntouchedProfileChangesNothing() {
        assertTrue(ProfileEdits.changes(profile, draft(name = " Ada Lovelace ")).isEmpty)
    }

    @Test
    fun onlyChangedFieldsAreSentTrimmed() {
        val changes = ProfileEdits.changes(profile, draft(firstName = " Augusta ", lastName = "", gender = " Non-binary "))
        assertEquals(ProfileChanges(firstName = "Augusta", lastName = "", gender = "Non-binary"), changes)
        assertFalse(changes.isEmpty)
        // An empty last name is sent, clearing the override.
        assertEquals(
            """{"firstName":"Augusta","lastName":"","gender":"Non-binary"}""",
            updateMeVariables(changes).toString(),
        )
        assertTrue(updateMeVariables(changes).jsonObject.containsKey("lastName"))
    }

    @Test
    fun theDerivedNameIsTheFirstWordThenTheRest() {
        assertEquals("Ada" to "King Lovelace", ProfileEdits.derivedFirstLast(" Ada  King Lovelace "))
        assertEquals("Ada" to "", ProfileEdits.derivedFirstLast("Ada"))
    }
    // endregion
}
