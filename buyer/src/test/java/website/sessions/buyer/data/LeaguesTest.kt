package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as the iOS `LeagueTests.swift`, so both ports stay in step. */
class ScoreSheetTest {
    private fun rules(family: String?, winAt: Int? = null, setCap: Int? = null, periods: Int? = null) =
        ScoreSheetRules(family, winAt, setCap, periods, null)

    @Test fun shapesFollowTheWebsRules() {
        assertEquals(ScoreSheetShape.Sets, rules("setsOfPointGames", winAt = 2).shape)
        assertEquals(3, rules("setsOfPointGames", winAt = 2).rowCount)
        assertEquals(ScoreSheetShape.Single, rules("setsOfPointGames", setCap = 1).shape)
        assertEquals(ScoreSheetShape.Single, rules("raceToPoints").shape)
        assertEquals(ScoreSheetShape.Total, rules("goals", periods = 4).shape)
        assertEquals(4, rules("goals", periods = 4).rowCount)
        assertEquals(ScoreSheetShape.Single, rules(null).shape)
    }

    @Test fun aSeriesIsWonOnSetsAndDropsTiedSets() {
        val sheet = ScoreSheet(rules("setsOfPointGames", winAt = 2))
            .update(0, ScoreSide.Home, "25").update(0, ScoreSide.Away, "20")
            .update(1, ScoreSide.Home, "18").update(1, ScoreSide.Away, "25")
            .update(2, ScoreSide.Home, "15").update(2, ScoreSide.Away, "10")
        assertEquals(2 to 1, sheet.totals)
        assertNotNull(sheet.payload())
        val (winner, sets) = sheet.payload()!!
        assertEquals(ScoreSide.Home, winner)
        assertEquals(3, sets.size)
        assertEquals("them", sets[1].winner)
        assertEquals(18, sets[1].games.first().scoreUs)
    }

    @Test fun periodsAreTotalledOnPointsNotRowsWon() {
        val sheet = ScoreSheet(rules("goals", periods = 2))
            .update(0, ScoreSide.Home, "0").update(0, ScoreSide.Away, "1")
            .update(1, ScoreSide.Home, "3").update(1, ScoreSide.Away, "0")
        val (winner, sets) = sheet.payload()!!
        assertEquals(ScoreSide.Home, winner)
        assertEquals(2, sets.size)
    }

    @Test fun aLevelScoreCannotBeSaved() {
        val sheet = ScoreSheet(rules("raceToPoints"))
            .update(0, ScoreSide.Home, "7").update(0, ScoreSide.Away, "7")
        assertNull(sheet.payload())
        assertFalse(sheet.isReady)
    }

    @Test fun aPlayedOutMatchCanBeSavedLevelAsADraw() {
        val twoSets = ScoreSheetRules("setsOfPointGames", winAt = 2, setCap = 2, periodCount = null, periodKind = null, fixedSetCount = true)
        val sheet = ScoreSheet(twoSets)
            .update(0, ScoreSide.Home, "25").update(0, ScoreSide.Away, "20")
            .update(1, ScoreSide.Home, "18").update(1, ScoreSide.Away, "25")
        val (winner, sets) = sheet.payload()!!
        assertNull(winner)
        assertEquals(2, sets.size)
        // A best-of left level still has a set to decide it.
        val bestOf = ScoreSheet(rules("setsOfPointGames", winAt = 2))
            .update(0, ScoreSide.Home, "25").update(0, ScoreSide.Away, "20")
            .update(1, ScoreSide.Home, "18").update(1, ScoreSide.Away, "25")
        assertNull(bestOf.payload())
    }

    @Test fun scoresKeepOnlyDigits() {
        assertEquals("15", ScoreSheet(rules("raceToPoints")).update(0, ScoreSide.Home, "1a5").rows[0].home)
    }
}

class DivisionAvailabilityTest {
    @Test fun aFullTeamDivisionStillTakesFreeAgents() {
        val availability = DivisionAvailability.of("open", teamsAllowed = true, individualsAllowed = true, isFull = true, isFullIndividuals = false)
        assertFalse(availability.acceptsTeams)
        assertTrue(availability.acceptsIndividuals)
        assertEquals(LeagueRegistrationState.Open, listOf(availability).registrationState())
    }

    @Test fun leagueStateIsFullOnlyWhenEveryOpenWayInIsFull() {
        val full = DivisionAvailability.of("open", teamsAllowed = true, individualsAllowed = false, isFull = true, isFullIndividuals = false)
        val closed = DivisionAvailability.of("closed", teamsAllowed = true, individualsAllowed = true, isFull = false, isFullIndividuals = false)
        assertEquals(LeagueRegistrationState.Full, listOf(full, closed).registrationState())
        assertEquals(LeagueRegistrationState.Closed, listOf(closed).registrationState())
    }
}

class RegistrationFormStateTest {
    private fun block(index: Int, dto: RegistrationBlockWireDto) = dto.toFormBlock(index)!!

    @Test fun formDataMatchesTheWebKeys() {
        var form = RegistrationFormState(
            blocks = listOf(
                block(0, RegistrationBlockWireDto(typename = "TextRegistrationBlock", key = "jersey", label = "Jersey", inputType = "number", required = true)),
                block(1, RegistrationBlockWireDto(typename = "ContractRegistrationBlock", content = "Waiver", signatureRequired = true)),
                block(2, RegistrationBlockWireDto(typename = "AcknowledgementRegistrationBlock", key = "rules", prompt = "Rules", label = "I agree", required = true)),
                block(3, RegistrationBlockWireDto(
                    typename = "TextRegistrationBlock", key = "captainPhone", label = "Phone", inputType = "tel", required = true,
                    filters = listOf(RegistrationBlockWireDto.FilterDto("registrationType", listOf("team"))),
                )),
            ),
            registrationType = RegistrationType.Individual,
        )
        assertEquals(3, form.visibleBlocks.size)
        assertFalse(form.isComplete)

        form = form.withAnswer("jersey", "12")
            .withAcknowledged("rules", true)
            .withContractAccepted(1, "data:image/png;base64,AAAA")
        assertTrue(form.isComplete)

        val data = form.formData()!!
        assertTrue("jersey" to "12" in data)
        assertTrue("rules" to "true" in data)
        assertTrue(RegistrationFormState.CONTRACT_ACCEPTED_KEY to "true" in data)
        assertTrue(RegistrationFormState.CONTRACT_SIGNATURE_KEY to "data:image/png;base64,AAAA" in data)
    }

    @Test fun aHiddenBlocksAnswerIsNotSent() {
        val form = RegistrationFormState(
            blocks = listOf(
                block(0, RegistrationBlockWireDto(
                    typename = "TextRegistrationBlock", key = "captainPhone", label = "Phone", inputType = "tel", required = true,
                    filters = listOf(RegistrationBlockWireDto.FilterDto("registrationType", listOf("team"))),
                )),
            ),
            registrationType = RegistrationType.Team,
        ).withAnswer("captainPhone", "555").copy(registrationType = RegistrationType.Individual)
        assertNull(form.formData())
        assertTrue(form.isComplete)
    }
}

/** The team documents carry the photos the roster and team rows draw. */
class TeamPhotoDecodingTest {
    /** The app's own `Json` settings, from `AppContainer` (no instants in these payloads). */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Test fun teamDetailsDecodesTheTeamIconAndMemberAvatars() {
        val data = json.decodeFromString(
            TeamDetailsData.serializer(),
            """
            {"team":{"id":"t1","name":"Lions","playerCount":2,
              "icon":{"url":"https://cdn.example/lions.png","thumbhash":null},
              "viewerMember":{"id":"m1","role":"captain"},"viewerCaptainOf":[],
              "members":[
                {"id":"m1","role":"captain","status":"active","participant":{"id":"p1","name":"Nadia","avatar":{"url":"https://cdn.example/nadia.jpg","thumbhash":"abc"}}},
                {"id":"m2","role":"regular","status":"active","participant":{"id":"p2","name":"Sam","avatar":null}}
              ],
              "divisions":[]}}
            """.trimIndent(),
        )
        val team = data.team!!
        assertEquals("https://cdn.example/lions.png", team.icon?.url)
        assertEquals("https://cdn.example/nadia.jpg", team.members[0].participant.avatar?.url)
        assertNull(team.members[1].participant.avatar)
    }

    @Test fun myTeamsDecodesTheTeamIconAndToleratesItsAbsence() {
        val data = json.decodeFromString(
            MyTeamsData.serializer(),
            """
            {"me":{"teams":[
              {"id":"t1","name":"Lions","playerCount":5,"icon":{"url":"https://cdn.example/lions.png"},"divisions":[]},
              {"id":"t2","name":"Tigers","playerCount":3,"divisions":[]}
            ]}}
            """.trimIndent(),
        )
        val teams = data.me!!.teams
        assertEquals("https://cdn.example/lions.png", teams[0].icon?.url)
        assertNull(teams[1].icon)
    }
}

/**
 * The fixture row's outcome: every row of the "Test vectors" table in
 * the shared league match-row rules, which web and iPhone run too.
 */
class FixtureOutcomeTest {
    private fun id(raw: String) = website.sessions.core.model.Id(raw)
    private fun game(us: Int, them: Int) = MatchGameDto(id("g"), us, them)
    private fun set(winner: String?, vararg games: MatchGameDto) = MatchSetDto(id("s"), winner, games.toList())

    private fun match(
        winner: String? = null,
        sets: List<MatchSetDto> = emptyList(),
        forfeitedBy: String? = null,
        postponedAt: java.time.Instant? = null,
    ) = MatchDto(
        id = id("m"),
        winner = winner,
        forfeitedBy = forfeitedBy,
        postponedAt = postponedAt,
        sets = sets,
        homeCompetitor = CompetitorDto(id("h"), "Lions"),
        awayCompetitor = CompetitorDto(id("a"), "Tigers"),
    )

    private fun final(match: MatchDto, shape: ScoreSheetShape) =
        fixtureOutcome(match, "scheduled", shape) as FixtureOutcome.Final

    @Test fun aSeriesWithPointsReadsSetsWonAndDrawsEachSet() {
        val outcome = final(
            match("them", listOf(set("us", game(25, 21)), set("them", game(19, 25)), set("them", game(12, 15)))),
            ScoreSheetShape.Sets,
        )
        assertEquals(1, outcome.home)
        assertEquals(2, outcome.away)
        assertEquals(ScoreSide.Away, outcome.winner)
        assertEquals(
            listOf(
                FixtureSetScore(25, 21, ScoreSide.Home),
                FixtureSetScore(19, 25, ScoreSide.Away),
                FixtureSetScore(12, 15, ScoreSide.Away),
            ),
            outcome.sets,
        )
    }

    @Test fun setWinnersWithoutGamesReadSetsWonWithNoChips() {
        val outcome = final(match("us", listOf(set("us"), set("us"))), ScoreSheetShape.Sets)
        assertEquals(2, outcome.home)
        assertEquals(0, outcome.away)
        assertEquals(ScoreSide.Home, outcome.winner)
        assertTrue(outcome.sets.isEmpty())
    }

    @Test fun aSetWithoutGamesDropsEveryChip() {
        val outcome = final(match("them", listOf(set("us", game(25, 20)), set("them"))), ScoreSheetShape.Sets)
        assertEquals(1, outcome.home)
        assertEquals(1, outcome.away)
        assertEquals(ScoreSide.Away, outcome.winner)
        assertTrue(outcome.sets.isEmpty())
    }

    @Test fun aOneSetMatchReadsPoints() {
        val outcome = final(match("us", listOf(set("us", game(25, 18)))), ScoreSheetShape.Sets)
        assertEquals(25, outcome.home)
        assertEquals(18, outcome.away)
        assertEquals(ScoreSide.Home, outcome.winner)
        assertTrue(outcome.sets.isEmpty())
    }

    @Test fun periodsTotalPointsWithNoChips() {
        val outcome = final(match("them", listOf(set(null, game(2, 1)), set(null, game(0, 3)))), ScoreSheetShape.Total)
        assertEquals(2, outcome.home)
        assertEquals(4, outcome.away)
        assertEquals(ScoreSide.Away, outcome.winner)
        assertTrue(outcome.sets.isEmpty())
    }

    @Test fun aWinnerWithNoSetsHasNoNumbers() {
        ScoreSheetShape.entries.forEach { shape ->
            val outcome = final(match("us"), shape)
            assertNull(outcome.home)
            assertNull(outcome.away)
            assertEquals(ScoreSide.Home, outcome.winner)
            assertTrue(outcome.sets.isEmpty())
        }
    }

    @Test fun aForfeitEmphasizesTheSideThatShowedUp() {
        val outcome = fixtureOutcome(match("us", forfeitedBy = "away"), "scheduled", ScoreSheetShape.Sets) as FixtureOutcome.Forfeit
        assertEquals(ScoreSide.Home, outcome.winnerSide)
        assertEquals("Lions", outcome.winner)
        val double = fixtureOutcome(match(forfeitedBy = "both"), "scheduled", ScoreSheetShape.Sets) as FixtureOutcome.Forfeit
        assertNull(double.winnerSide)
    }

    @Test fun aForfeitMarksEachSideWhereTheScoreSits() {
        fun row(outcome: FixtureOutcome) = LeagueFixture(
            id = website.sessions.core.model.Id("s1"),
            title = "Lions vs Tigers",
            startAt = null,
            endAt = null,
            homeName = "Lions",
            awayName = "Tigers",
            locationName = null,
            isViewerBooked = false,
            outcome = outcome,
        )
        val forfeit = row(fixtureOutcome(match("us", forfeitedBy = "away"), "scheduled", ScoreSheetShape.Sets))
        assertEquals(ForfeitMark.Won, forfeit.forfeitMark(ScoreSide.Home))
        assertEquals(ForfeitMark.Forfeited, forfeit.forfeitMark(ScoreSide.Away))
        val double = row(fixtureOutcome(match(forfeitedBy = "both"), "scheduled", ScoreSheetShape.Sets))
        assertEquals(ForfeitMark.Forfeited, double.forfeitMark(ScoreSide.Home))
        assertEquals(ForfeitMark.Forfeited, double.forfeitMark(ScoreSide.Away))
        val played = row(FixtureOutcome.Final(25, 18, ScoreSide.Home, pending = false))
        assertNull(played.forfeitMark(ScoreSide.Home))
        assertNull(played.forfeitMark(ScoreSide.Away))
    }

    @Test fun theMatchCardsCentreFollowsTheState() {
        fun row(outcome: FixtureOutcome, startAt: java.time.Instant? = null) = LeagueFixture(
            id = website.sessions.core.model.Id("s1"),
            title = "Lions vs Tigers",
            startAt = startAt,
            endAt = null,
            homeName = "Lions",
            awayName = "Tigers",
            locationName = null,
            isViewerBooked = false,
            outcome = outcome,
        )
        val played = FixtureCardCenter.of(row(FixtureOutcome.Final(1, 2, ScoreSide.Away, pending = false)))
        assertEquals(FixtureCardCenter.Score(1, 2, ScoreSide.Away), played)
        assertFalse(played.showsStart)
        assertEquals(
            FixtureCardCenter.Forfeit(ForfeitMark.Won, ForfeitMark.Forfeited),
            FixtureCardCenter.of(row(fixtureOutcome(match("us", forfeitedBy = "away"), "scheduled", ScoreSheetShape.Sets))),
        )
        assertEquals(
            FixtureCardCenter.Forfeit(ForfeitMark.Forfeited, ForfeitMark.Forfeited),
            FixtureCardCenter.of(row(fixtureOutcome(match(forfeitedBy = "both"), "scheduled", ScoreSheetShape.Sets))),
        )
        assertEquals(FixtureCardCenter.Decided(ScoreSide.Home), FixtureCardCenter.of(row(FixtureOutcome.Final(null, null, ScoreSide.Home, pending = false))))
        assertEquals(FixtureCardCenter.Postponed, FixtureCardCenter.of(row(FixtureOutcome.Postponed)))
        assertEquals(FixtureCardCenter.Cancelled, FixtureCardCenter.of(row(FixtureOutcome.Cancelled)))
        val start = java.time.Instant.parse("2026-10-30T23:30:00Z")
        val upcoming = FixtureCardCenter.of(row(FixtureOutcome.Scheduled, start))
        assertEquals(FixtureCardCenter.Upcoming(start), upcoming)
        assertTrue(upcoming.showsStart)
        // Not played, no start time: a quiet dash, never a time it lacks.
        assertEquals(FixtureCardCenter.Unscheduled, FixtureCardCenter.of(row(FixtureOutcome.Scheduled)))
    }

    @Test fun aForfeitOutranksPostponed() {
        val outcome = fixtureOutcome(
            match(forfeitedBy = "home", postponedAt = java.time.Instant.parse("2026-10-01T00:00:00Z")),
            "scheduled",
            ScoreSheetShape.Sets,
        ) as FixtureOutcome.Forfeit
        assertEquals(ScoreSide.Away, outcome.winnerSide)
    }

    @Test fun aSetOfSeveralGamesChipsTheGamesWon() {
        val outcome = final(
            match("us", listOf(set("us", game(6, 4), game(6, 3)), set("them", game(4, 6), game(6, 4), game(3, 6)), set("us", game(6, 2)))),
            ScoreSheetShape.Sets,
        )
        assertEquals(2, outcome.home)
        assertEquals(1, outcome.away)
        assertEquals(FixtureSetScore(2, 0, ScoreSide.Home), outcome.sets[0])
        assertEquals(FixtureSetScore(1, 2, ScoreSide.Away), outcome.sets[1])
        assertEquals(FixtureSetScore(6, 2, ScoreSide.Home), outcome.sets[2])
    }
}

/** The row's team badges, the competitor mapping, and a decided match that never reads 0–0. */
class FixtureRowRulesTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = kotlinx.serialization.modules.SerializersModule {
            contextual(java.time.Instant::class, website.sessions.core.model.InstantIso8601Serializer)
        }
    }

    @Test fun aTeamWithColoursBadgesItsAbbreviationOnThem() {
        val badge = TeamBadgeSpec.of(
            CompetitorDto(
                website.sessions.core.model.Id("t1"),
                "The Digletts",
                abbreviation = "DIG",
                colors = CompetitorColorsDto(values = listOf("#7c3aed", "#facc15"), textColors = emptyList(), on = "#ffffff"),
            ),
        )
        assertEquals(TeamBadgeSpec("DIG", "#7c3aed", "#ffffff"), badge?.copy(seed = null))
        assertFalse(badge.isNeutral)
    }

    @Test fun aTeamWithNoColoursGetsTheNeutralBadge() {
        val bare = TeamBadgeSpec.of(CompetitorDto(website.sessions.core.model.Id("t2"), "One Hit Wonders"))
        assertTrue(bare.isNeutral)
        assertNull(bare.ink)
        assertEquals("OH", bare.label)
        // An empty colour set (what the server sends for "picked nothing") is neutral too,
        // and an ink without a fill is dropped rather than drawn on nothing.
        val empty = TeamBadgeSpec.of(
            CompetitorDto(website.sessions.core.model.Id("t3"), "Ninja Spike", "NS", CompetitorColorsDto(emptyList(), listOf("#111111"), null)),
        )
        assertTrue(empty.isNeutral)
        assertNull(empty.ink)
        assertEquals("NS", empty.label)
    }

    @Test fun theScheduleDecodesAndMapsHomeAndAwayCompetitors() {
        val match = json.decodeFromString(
            MatchDto.serializer(),
            """
            {"id":"m1","winner":"them","forfeitedBy":null,"postponedAt":null,"reviewStatus":"none",
             "sets":[{"id":"s1","winner":"them","games":[{"id":"g1","scoreUs":18,"scoreThem":25}]}],
             "homeCompetitor":{"id":"t1","name":"The Digletts","abbreviation":"DIG",
               "colors":{"values":["#7c3aed"],"textColors":[],"on":"#ffffff"}},
             "awayCompetitor":{"id":"t2","name":"Calm Yo Tips","abbreviation":"CYT",
               "colors":{"values":[],"textColors":[],"on":null}}}
            """.trimIndent(),
        )
        assertEquals("The Digletts", match.homeCompetitor?.name)
        assertEquals("Calm Yo Tips", match.awayCompetitor?.name)
        assertEquals(TeamBadgeSpec("DIG", "#7c3aed", "#ffffff"), match.homeCompetitor?.let(TeamBadgeSpec::of)?.copy(seed = null))
        assertTrue(match.awayCompetitor!!.let(TeamBadgeSpec::of).isNeutral)
        val outcome = fixtureOutcome(match, "scheduled", ScoreSheetShape.Single) as FixtureOutcome.Final
        assertEquals(ScoreSide.Away, outcome.winner)
        assertEquals(18, outcome.home)
        assertEquals(25, outcome.away)
    }

    @Test fun anAccountBookingForAFixtureCarriesBothSidesHomeFirst() {
        val booking = json.decodeFromString(
            AccountBookingDto.serializer(),
            """
            {"id":"b1","status":"confirmed",
             "session":{"id":"s1","name":"Week 6 · Court 1","startAt":"2026-10-29T19:00:00Z","endAt":"2026-10-29T20:00:00Z",
               "activity":{"id":"a1","name":"Fall 2026","business":{"id":"biz","handle":"club"}},
               "location":{"id":"l1","name":"Court 1"},
               "match":{"id":"m1",
                 "homeCompetitor":{"id":"t1","name":"One Hit Wonders","abbreviation":"OHW","colors":{"values":["#0ea5e9"],"textColors":["#000000"]}},
                 "awayCompetitor":{"id":"t2","name":"The Digletts","abbreviation":"DIG","colors":null}}}}
            """.trimIndent(),
        ).toAccountBooking()!!
        assertTrue(booking.isFixture)
        assertEquals("One Hit Wonders", booking.homeName)
        assertEquals("The Digletts", booking.awayName)
        assertEquals(TeamBadgeSpec("OHW", "#0ea5e9", "#000000", seed = "One Hit Wonders"), booking.homeBadge)
        assertTrue(booking.awayBadge!!.isNeutral)
        assertEquals("Week 6 · Court 1", booking.title)
    }

    @Test fun aBookingWithoutAMatchKeepsItsTitle() {
        val booking = json.decodeFromString(
            AccountBookingDto.serializer(),
            """{"id":"b2","status":"confirmed","session":{"id":"s2","name":"Open gym","startAt":"2026-10-29T19:00:00Z"}}""",
        ).toAccountBooking()!!
        assertFalse(booking.isFixture)
        assertNull(booking.homeBadge)
    }

    @Test fun aOneSetMatchWithNoGamesHasNoNumbers() {
        val match = MatchDto(
            id = website.sessions.core.model.Id("m"),
            winner = "us",
            sets = listOf(MatchSetDto(website.sessions.core.model.Id("s"), "us")),
        )
        val outcome = fixtureOutcome(match, "scheduled", ScoreSheetShape.Sets) as FixtureOutcome.Final
        assertNull(outcome.home)
        assertNull(outcome.away)
        assertEquals(ScoreSide.Home, outcome.winner)
        assertTrue(outcome.sets.isEmpty())
    }
}

/**
 * When a schedule row offers "are you playing?", and with what — the web's
 * `viewerAnswer(session)` in `PublicLeagueDetailsPage.tsx`.
 */
class FixtureRowAnswerTest {
    private val now = java.time.Instant.parse("2026-10-26T12:00:00Z")
    private val upcoming = now.plusSeconds(3600)
    private val entry = FixtureRowAnswer(FixtureAnswer.Playing, canRespond = true, relayed = false)

    private fun fixture(
        startAt: java.time.Instant? = upcoming,
        status: String = "scheduled",
        viewer: FixtureRowAnswer? = entry,
    ) = LeagueFixture(
        id = website.sessions.core.model.Id("s1"),
        title = "Lions vs Tigers",
        startAt = startAt,
        endAt = null,
        homeName = "Lions",
        awayName = "Tigers",
        locationName = null,
        isViewerBooked = viewer != null,
        outcome = FixtureOutcome.Scheduled,
        sessionStatus = status,
        viewerEntry = viewer,
    )

    @Test fun anUpcomingFixtureTheViewerPlaysInOffersTheirAnswer() {
        assertEquals(entry, fixture().rowAnswer(now))
    }

    @Test fun aFixtureThatHasStartedOffersNothing() {
        assertNull(fixture(startAt = now).rowAnswer(now))
        assertNull(fixture(startAt = now.minusSeconds(60)).rowAnswer(now))
    }

    @Test fun aFixtureWithNoStartOffersNothing() {
        assertNull(fixture(startAt = null).rowAnswer(now))
    }

    @Test fun aCancelledOrCompletedFixtureOffersNothing() {
        assertNull(fixture(status = "cancelled").rowAnswer(now))
        assertNull(fixture(status = "completed").rowAnswer(now))
    }

    @Test fun aFixtureTheViewerIsNotInOffersNothing() {
        assertNull(fixture(viewer = null).rowAnswer(now))
    }

    @Test fun aViewerWhoMayNotAnswerIsStillReportedSoTheRowCanHideTheControl() {
        val locked = entry.copy(canRespond = false)
        assertEquals(locked, fixture(viewer = locked).rowAnswer(now))
    }

    private fun lineup(vararg players: LineupPlayerDto) =
        LineupDto(team = NamedRefDto(website.sessions.core.model.Id("t")), players = players.toList())

    private fun player(isViewer: Boolean, status: String? = null, relayed: Boolean = false, canRespond: Boolean = true) =
        LineupPlayerDto(
            booking = IdOnlyDto(website.sessions.core.model.Id("b")),
            participant = PersonDto(website.sessions.core.model.Id("p")),
            isViewer = isViewer,
            viewerCanRespond = canRespond,
            response = status?.let {
                ResponseDto(
                    website.sessions.core.model.Id("r"),
                    it,
                    recordedBy = if (relayed) IdOnlyDto(website.sessions.core.model.Id("captain")) else null,
                )
            },
        )

    @Test fun theViewersEntryComesFromWhicheverSideHoldsThem() {
        val answer = viewerRowAnswer(
            listOf(lineup(player(false, "playing")), lineup(player(false), player(true, "unsure"))),
        )
        assertEquals(FixtureRowAnswer(FixtureAnswer.Unsure, canRespond = true, relayed = false), answer)
    }

    @Test fun noAnswerYetIsNullAndACaptainsAnswerIsRelayed() {
        assertEquals(FixtureRowAnswer(null, true, false), viewerRowAnswer(listOf(lineup(player(true)))))
        assertEquals(
            FixtureRowAnswer(FixtureAnswer.NotPlaying, true, true),
            viewerRowAnswer(listOf(lineup(player(true, "notPlaying", relayed = true)))),
        )
    }

    @Test fun aViewerInNoLineupHasNoEntry() {
        assertNull(viewerRowAnswer(listOf(lineup(player(false, "playing")))))
        assertNull(viewerRowAnswer(emptyList()))
    }

    @Test fun theScheduleSelectionDecodes() {
        val json = Json {
            ignoreUnknownKeys = true
            serializersModule = kotlinx.serialization.modules.SerializersModule {
                contextual(java.time.Instant::class, website.sessions.core.model.InstantIso8601Serializer)
            }
        }
        val match = json.decodeFromString(
            MatchDto.serializer(),
            """
            {"id":"m1","winner":null,"forfeitedBy":null,"postponedAt":null,"reviewStatus":"none","sets":[],
             "homeCompetitor":{"id":"t1","name":"Lions"},"awayCompetitor":{"id":"t2","name":"Tigers"},
             "lineups":[
               {"team":{"id":"t1","name":"Lions"},"players":[
                 {"booking":{"id":"b1"},"participant":{"id":"p1"},"isViewer":false,"viewerCanRespond":false,"response":null}]},
               {"team":{"id":"t2","name":"Tigers"},"players":[
                 {"booking":{"id":"b2"},"participant":{"id":"p2"},"isViewer":true,"viewerCanRespond":true,
                  "response":{"id":"r2","status":"playing","recordedBy":{"id":"p9"}}}]}]}
            """.trimIndent(),
        )
        assertEquals(FixtureRowAnswer(FixtureAnswer.Playing, true, true), viewerRowAnswer(match.lineups))
    }
}

/** The same cases as the iOS `FixtureLineupTests`' attendance line. */
class LineupAttendanceTest {
    private fun counts(playing: Int, out: Int, unsure: Int, awaiting: Int) = FixtureLineup(
        teamId = website.sessions.core.model.Id("t1"),
        teamName = "Spikers",
        viewerIsMember = true,
        viewerCanEdit = false,
        playingCount = playing,
        notPlayingCount = out,
        unsureCount = unsure,
        awaitingCount = awaiting,
        players = emptyList(),
    )

    @Test fun theAttendanceLineSaysOnlyTheCountsThatArentZero() {
        assertEquals(
            listOf(AttendanceKind.Playing to 3, AttendanceKind.Out to 1, AttendanceKind.ToAnswer to 2),
            counts(playing = 3, out = 1, unsure = 0, awaiting = 2).attendance,
        )
    }

    @Test fun whenNobodyHasAnsweredTheLineSaysHowManyAreToAnswer() {
        assertEquals(listOf(AttendanceKind.ToAnswer to 5), counts(playing = 0, out = 0, unsure = 0, awaiting = 5).attendance)
    }

    @Test fun aSideWithNoOneToCountHasNoAttendanceLine() {
        assertTrue(counts(playing = 0, out = 0, unsure = 0, awaiting = 0).attendance.isEmpty())
    }
}
