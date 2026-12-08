package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.buyer.R
import website.sessions.buyer.ui.challenges.ChallengeCalendarDensity
import website.sessions.buyer.ui.challenges.ChallengeCalendarLayout
import website.sessions.buyer.ui.challenges.challengeNameNote
import java.time.LocalDate

class CommunityParityTest {
    private val rules = ScoreSheetRules("setsOfPointGames", winAt = 2, setCap = null, periodCount = null, periodKind = null)

    @Test fun seededSheetDiffsChangedCells() {
        var sheet = ScoreSheet.seeded(rules, listOf(25 to 20, 20 to 25, 15 to 10))
        assertFalse(sheet.isDirty)
        sheet = sheet.update(1, ScoreSide.Home, "26")
        assertTrue(sheet.isDirty)
        assertEquals("20", sheet.recorded(1, ScoreSide.Home))
        assertNull(sheet.recorded(1, ScoreSide.Away))
        sheet = sheet.addRow().update(3, ScoreSide.Home, "5")
        assertEquals("–", sheet.recorded(3, ScoreSide.Home))
    }

    @Test fun forfeitOpensBlank() {
        val sheet = ScoreSheet.seeded(rules, emptyList())
        assertEquals(3, sheet.rows.size)
        assertFalse(sheet.isDirty)
    }

    @Test fun iconIsOmittedClearedOrSet() {
        val json = Json { explicitNulls = false }
        fun encode(change: TeamIconChange) = json.parseToJsonElement(
            json.encodeToString(UpdateTeamVars.serializer(), UpdateTeamVars("t1", "", TeamColorsInput(emptyList(), emptyList(), emptyList()), change)),
        ).jsonObject
        assertFalse("icon" in encode(TeamIconChange.Unchanged))
        assertEquals(JsonNull, encode(TeamIconChange.Remove)["icon"])
        assertEquals("img_2", encode(TeamIconChange.Set(Id("img_2")))["icon"]!!.jsonObject["id"]!!.jsonPrimitive.content)
    }

    /** The web's join sheet: an alias board has no note — the field's "Anonymous" placeholder says it. */
    @Test fun anAliasBoardHasNoNameNote() {
        assertNull(challengeNameNote(showsLeaderboard = true, leaderboardNameDisplay = "ALIAS"))
        assertNull(challengeNameNote(showsLeaderboard = false, leaderboardNameDisplay = "FIRST_NAME"))
        assertEquals(R.string.community_challenge_name_note_first, challengeNameNote(true, "FIRST_NAME"))
        assertEquals(R.string.community_challenge_name_note_full, challengeNameNote(true, "FULL_NAME"))
    }

    @Test fun uploadUrlsResolveAgainstTheOrigin() {
        assertEquals(
            "https://go.sessions.website/assets/images/a.jpg",
            absoluteAssetUrl("https://go.sessions.website", "/assets/images/a.jpg"),
        )
    }

    private fun attendance(start: String, end: String, vararg days: Pair<String, Int>) =
        ChallengeAttendance(start, end, "2026-10-19", days.map { ChallengeAttendanceDay(it.first, it.second) })

    @Test fun calendarDensityFollowsTheWindow() {
        assertEquals(ChallengeCalendarDensity.Weeks, ChallengeCalendarLayout.of(attendance("2026-10-01", "2026-10-31"))!!.density)
        assertEquals(ChallengeCalendarDensity.Months, ChallengeCalendarLayout.of(attendance("2026-09-01", "2026-12-31"))!!.density)
        assertEquals(ChallengeCalendarDensity.Year, ChallengeCalendarLayout.of(attendance("2026-01-01", "2026-12-31"))!!.density)
    }

    @Test fun calendarRampAndPadding() {
        val layout = ChallengeCalendarLayout.of(attendance("2026-10-01", "2026-10-31", "2026-10-05" to 1, "2026-10-06" to 2))!!
        val cells = layout.weeks.flatten()
        assertEquals(LocalDate.parse("2026-09-28"), cells.first().date)
        assertFalse(cells.first().inWindow)
        assertEquals(2, cells.first { it.date == LocalDate.parse("2026-10-05") }.step)
        assertEquals(5, cells.first { it.date == LocalDate.parse("2026-10-06") }.step)
        assertEquals(2, layout.activeDayCount)
        assertTrue(layout.weeks.all { it.size == 7 })
    }

    @Test fun monthGridsLeadWithBlanks() {
        val layout = ChallengeCalendarLayout.of(attendance("2026-09-01", "2026-12-31", "2026-10-05" to 1))!!
        val october = layout.months.first { it.month.monthValue == 10 }
        assertTrue(october.cells.take(3).all { it == null })
        assertEquals(LocalDate.parse("2026-10-01"), october.cells[3]!!.date)
    }
}
