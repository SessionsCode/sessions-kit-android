package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant
import java.time.LocalDate

/** The same cases as the iOS `LeagueTests.swift` invite, lineup and availability suites. */
class TeamCommunityTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private val hosts = listOf("go.sessions.website")

    @Test fun readsTheInviteTokenFromEitherShapeOfTheLink() {
        assertEquals("abc123", TeamInviteLink.token("https://go.sessions.website/teams/invite/abc123", hosts))
        assertEquals("abc123", TeamInviteLink.token("https://go.sessions.website/@riverside/teams/invite/abc123", hosts))
        assertEquals("abc123", TeamInviteLink.token("https://GO.sessions.website/teams/invite/abc123?utm=x", hosts))
    }

    @Test fun ignoresAnyOtherLink() {
        listOf(
            "https://example.com/teams/invite/abc123",
            "https://go.sessions.website/teams/invite/",
            "https://go.sessions.website/teams/abc123",
            "https://go.sessions.website/@riverside/schedule/abc123",
            "https://go.sessions.website/teams/invite/abc123/extra",
            "mailto:captain@example.com",
            "not a url",
        ).forEach { assertNull(it, TeamInviteLink.token(it, hosts)) }
    }

    private fun member(id: Int, role: String, status: String = "active") =
        """{"id":"m$id","role":"$role","status":"$status","participant":{"id":"p$id","name":"Player $id","avatar":{"id":"img$id","url":"https://example.com/$id.png"}}}"""

    private fun invite(email: String?, viewerEmail: String?, members: String): TeamInvite {
        val me = viewerEmail?.let { """{"user":{"id":"u1","email":"$it"}}""" } ?: "null"
        val address = email?.let { "\"$it\"" } ?: "null"
        val body = """
            {"me": $me,
             "teamInvite": {"id":"i1","status":"pending","email": $address,
              "invitedBy": {"id":"u2","name":{"full":"Nadia Beaulieu"}},
              "team": {"id":"t1","name":"Spikers","playerCount":7,"viewerMember":null,
                "members": $members,
                "divisions":[{"id":"d1","name":"Div A","activity":{"id":"a1","name":"Tuesday Rec","business":{"id":"b1","name":"Riverside"}}}]}}}
        """
        return json.decodeFromString(TeamInviteData.serializer(), body).toInvite()!!
    }

    @Test fun anInviteLeadsWithTheCaptainAndFoldsTheRest() {
        val rows = listOf(member(1, "regular"), member(2, "regular", "alumnus"), member(3, "captain")) +
            (4..9).map { member(it, "regular") }
        val detail = invite(null, null, rows.joinToString(",", "[", "]"))
        assertEquals("Player 3", detail.roster.first().name)
        assertTrue(detail.roster.first().isCaptain)
        assertEquals("https://example.com/3.png", detail.roster.first().photoUrl)
        assertEquals(TeamInvite.ROSTER_LIMIT, detail.roster.size)
        // Eight active members, six shown; the alumnus is never counted.
        assertEquals(2, detail.rosterOverflow)
        assertEquals("Nadia Beaulieu", detail.inviterName)
        assertEquals(listOf("Tuesday Rec · Riverside"), detail.leagues)
    }

    @Test fun anEmailedInviteKnowsItsAddressee() {
        assertFalse(invite("Sam@Example.com", "sam@example.com ", "[]").signedInAsSomeoneElse)
        assertTrue(invite("sam@example.com", "alex@example.com", "[]").signedInAsSomeoneElse)
        assertFalse(invite(null, "alex@example.com", "[]").signedInAsSomeoneElse)
        assertFalse(invite("sam@example.com", null, "[]").signedInAsSomeoneElse)
    }

    private fun player(id: String, role: String = "regular", out: Boolean = false, response: String? = null, isViewer: Boolean = false): String {
        val availability = if (out) """{"status":"out","reason":"injured","expectedReturn":"2026-10-01"}""" else "null"
        val answer = response?.let { """{"id":"r$id","status":"$it","note":null,"recordedBy":{"id":"cap"}}""" } ?: "null"
        return """{"booking":{"id":"b$id"},"participant":{"id":"p$id","name":"Player $id","avatar":null},"role":"$role","availability":$availability,"isViewer":$isViewer,"viewerCanRespond":true,"response":$answer}"""
    }

    private fun lineup(players: String, member: Boolean = true, team: String = "t1") = json.decodeFromString(
        LineupDto.serializer(),
        """{"team":{"id":"$team","name":"Spikers"},"viewerIsMember":$member,"viewerCanEdit":true,
            "playingCount":1,"notPlayingCount":1,"unsureCount":0,"awaitingCount":2,"players":$players}""",
    ).toLineup()

    @Test fun aLineupOrdersWhoCanPlayThenSubstitutesThenWhoIsOut() {
        val side = lineup("[${player("1", out = true)},${player("2", role = "substitute")},${player("3", response = "playing", isViewer = true)}]")
        assertEquals(listOf("b3", "b2", "b1"), side.players.map { it.bookingId.raw })
        assertEquals(FixtureAnswer.Playing, side.viewerPlayer?.answer)
        assertTrue(side.viewerPlayer!!.relayed)
        assertEquals(1, side.substituteCount)
        val out = side.players.last()
        assertTrue(out.isOut)
        assertEquals(LocalDate.of(2026, 10, 1), out.expectedReturn)
        assertTrue(out.isSubdued)
        assertFalse(side.players[1].isSubdued)
    }

    @Test fun groupsPlayersByAnswerInOrderLeavingOutEmptyGroups() {
        val side = lineup("[${player("1", out = true)},${player("2")},${player("3", response = "notPlaying")},${player("4", response = "playing")},${player("5", response = "playing")}]")
        assertTrue(side.showsAnswers)
        val groups = side.answerGroups
        // No one is unsure, so that heading is left out; the injured player
        // with no answer reads as not playing.
        assertEquals(listOf(AnswerGroup.Playing, AnswerGroup.NotPlaying, AnswerGroup.NoAnswer), groups.map { it.first })
        assertEquals(listOf("b4", "b5"), groups[0].second.map { it.bookingId.raw })
        assertEquals(listOf("b3", "b1"), groups[1].second.map { it.bookingId.raw })
        assertEquals(listOf("b2"), groups[2].second.map { it.bookingId.raw })
    }

    @Test fun anOpponentsSideKeepsAPlainList() {
        val side = json.decodeFromString(
            LineupDto.serializer(),
            """{"team":{"id":"t2","name":"Blockers"},"viewerIsMember":false,"viewerCanEdit":false,"players":[${player("9")}]}""",
        ).toLineup()
        assertFalse(side.showsAnswers)
    }

    @Test fun theViewersSideLeads() {
        val theirs = lineup("[]", member = false, team = "t2")
        val ours = lineup("[]")
        assertEquals(listOf("t1", "t2"), FixtureLineup.ordered(listOf(theirs, ours)).map { it.teamId.raw })
    }

    @Test fun substituteRoomFollowsTheLeaguesRules() {
        assertEquals(SubstituteRoom.Open, SubstituteRoom.check(null, 9))
        val capped = SubstitutePolicy(allowed = true, maxPerGame = 2, maxGamesPerPerson = null, allowOtherRosters = true)
        assertEquals(SubstituteRoom.Open, SubstituteRoom.check(capped, 1))
        assertEquals(SubstituteRoom.PerGame(2), SubstituteRoom.check(capped, 2))
        val none = capped.copy(allowed = false)
        assertEquals(SubstituteRoom.NotAllowed, SubstituteRoom.check(none, 0))
    }

    @Test fun onlyAnOutStatusIsAnAbsence() {
        assertNull(json.decodeFromString(AvailabilityDto.serializer(), """{"status":"available"}""").toAbsence())
        val absence = json.decodeFromString(
            AvailabilityDto.serializer(),
            """{"status":"out","reason":"away","note":"  ","expectedReturn":"2026-11-02"}""",
        ).toAbsence()
        assertNotNull(absence)
        assertEquals("away", absence!!.reason)
        assertNull(absence.note)
        assertEquals(LocalDate.of(2026, 11, 2), absence.expectedReturn)
    }

    @Test fun availabilityLeavesOutWhatIsNotSent() {
        val encoded = json.encodeToString(
            SetAvailabilityVars.serializer(),
            SetAvailabilityVars(EntityRef(Id("t1")), EntityRef(Id("p1")), "available", null, null, null),
        )
        assertFalse("reason" in encoded)
        assertFalse("expectedReturn" in encoded)
        // An answer for yourself names nobody.
        val own = json.encodeToString(RecordResponseVars.serializer(), RecordResponseVars(EntityRef(Id("s1")), "playing", null))
        assertFalse("participant" in own)
    }
}
