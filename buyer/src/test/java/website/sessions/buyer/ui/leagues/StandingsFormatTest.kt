package website.sessions.buyer.ui.leagues

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.R
import website.sessions.buyer.data.DivisionAvailability
import website.sessions.buyer.data.LeagueDivision
import website.sessions.buyer.data.Standing
import website.sessions.buyer.data.StandingFormDto
import website.sessions.buyer.data.StandingsColumn
import website.sessions.buyer.data.StandingsFormEntry
import website.sessions.buyer.data.StandingsFormSet
import website.sessions.buyer.data.LeagueRegistrationState
import website.sessions.buyer.data.LeagueSignUpWindow
import website.sessions.buyer.data.registrationState
import java.time.Instant
import java.time.LocalDate
import website.sessions.buyer.data.StandingsPoints
import website.sessions.buyer.data.StandingsResult
import website.sessions.buyer.data.StandingsScoreUnit
import website.sessions.buyer.data.StandingsTableDto
import website.sessions.buyer.data.StandingsTableSpec
import website.sessions.buyer.data.StandingsTiebreaker
import website.sessions.core.model.Id

/** The same cases as the web's and iOS's standings helpers, so every client draws one table. */
class StandingsFormatTest {
    private fun standing(id: String, rank: Int = 1, setsWon: Int = 0, setsLost: Int = 0, scoreFor: Int = 0, scoreAgainst: Int = 0) =
        Standing(Id(id), id, wins = 0, losses = 0, played = 0, rank = rank, setsWon = setsWon, setsLost = setsLost, scoreFor = scoreFor, scoreAgainst = scoreAgainst)

    private fun table(vararg columns: StandingsColumn, points: StandingsPoints = StandingsPoints(3, 1, 0, 3, -1)) =
        StandingsTableSpec(columns.toList(), StandingsScoreUnit.Points, points, listOf(StandingsTiebreaker.Wins))

    @Test fun differencesAreSignedWithARealMinus() {
        assertEquals("+3", StandingsFormat.signed(3))
        assertEquals("0", StandingsFormat.signed(0))
        assertEquals("−2", StandingsFormat.signed(-2))
        assertEquals("3", StandingsFormat.number(3))
        assertEquals("−1", StandingsFormat.number(-1))
    }

    @Test fun valuesComputeTheDifferencesClientSide() {
        val row = standing("a", setsWon = 7, setsLost = 9, scoreFor = 120, scoreAgainst = 101)
        assertEquals("−2", StandingsFormat.value(row, StandingsColumn.SetDifference))
        assertEquals("+19", StandingsFormat.value(row, StandingsColumn.ScoreDifference))
        assertEquals("7", StandingsFormat.value(row, StandingsColumn.SetsWon))
    }

    @Test fun scoreColumnsAreWordedByTheScoreUnit() {
        assertEquals(R.string.leagues_standings_col_goals_for, StandingsFormat.label(StandingsColumn.ScoreFor, StandingsScoreUnit.Goals).abbreviation)
        assertEquals(R.string.leagues_standings_col_points_against, StandingsFormat.label(StandingsColumn.ScoreAgainst, StandingsScoreUnit.Points).abbreviation)
        assertEquals(R.string.leagues_standings_col_run_difference_name, StandingsFormat.label(StandingsColumn.ScoreDifference, StandingsScoreUnit.Runs).name)
        // Columns that don't count a score read the same in every unit.
        assertEquals(
            StandingsFormat.label(StandingsColumn.SetsWon, StandingsScoreUnit.Goals),
            StandingsFormat.label(StandingsColumn.SetsWon, StandingsScoreUnit.Runs),
        )
        assertEquals(R.string.leagues_standings_tiebreak_goal_difference, StandingsFormat.tiebreaker(StandingsTiebreaker.ScoreDifference, StandingsScoreUnit.Goals))
        assertEquals(R.string.leagues_standings_tiebreak_runs_against, StandingsFormat.tiebreaker(StandingsTiebreaker.ScoreAgainst, StandingsScoreUnit.Runs))
    }

    @Test fun pointsLinesFollowTheShownColumns() {
        val plain = StandingsFormat.pointsLines(table(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Points))
        assertEquals(listOf(R.plurals.leagues_standings_points_win, R.plurals.leagues_standings_points_loss), plain.map { it.plural })

        val full = StandingsFormat.pointsLines(
            table(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Draws, StandingsColumn.ForfeitLosses, StandingsColumn.Points),
        )
        assertEquals(
            listOf(
                R.plurals.leagues_standings_points_win,
                R.plurals.leagues_standings_points_draw,
                R.plurals.leagues_standings_points_loss,
                R.plurals.leagues_standings_points_forfeit_win,
                R.plurals.leagues_standings_points_forfeit_loss,
            ),
            full.map { it.plural },
        )
        assertEquals(listOf(3, 1, 0, 3, -1), full.map { it.points })
    }

    @Test fun minusOneIsSingular() {
        assertEquals(1, StandingsFormat.pluralQuantity(-1))
        assertEquals(1, StandingsFormat.pluralQuantity(1))
        assertEquals(0, StandingsFormat.pluralQuantity(0))
        assertEquals(2, StandingsFormat.pluralQuantity(-2))
    }

    @Test fun teaserShowsTheTopFiveThenTheViewer() {
        val rows = (1..9).map { standing("t$it", rank = it) }
        assertEquals(listOf("t1", "t2", "t3", "t4", "t5", "t8"), StandingsFormat.teaserRows(rows, setOf(Id("t8"))).map { it.teamName })
        // Already in the top five: no repeat.
        assertEquals(listOf("t1", "t2", "t3", "t4", "t5"), StandingsFormat.teaserRows(rows, setOf(Id("t3"))).map { it.teamName })
        assertEquals(3, StandingsFormat.teaserRows(rows.take(3), setOf(Id("t9"))).size)
        // Several of the viewer's teams below the top five come in table order.
        assertEquals(
            listOf("t1", "t2", "t3", "t4", "t5", "t6", "t9"),
            StandingsFormat.teaserRows(rows, setOf(Id("t9"), Id("t6"))).map { it.teamName },
        )
        assertEquals(R.string.leagues_standings_col_rank_name, StandingsFormat.RANK_LABEL.name)
    }

    @Test fun teaserColumnsShowTiesOnlyWhereTheTableDoes() {
        assertEquals(
            listOf(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Points),
            StandingsFormat.teaserColumns(table(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Points)),
        )
        assertEquals(
            listOf(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Draws, StandingsColumn.Points),
            StandingsFormat.teaserColumns(table(StandingsColumn.Draws)),
        )
        assertEquals(listOf(StandingsColumn.Wins, StandingsColumn.Losses), StandingsFormat.teaserColumns(null))
    }

    @Test fun teaserPicksTheViewersDivisionElseTheFirst() {
        val availability = DivisionAvailability.of("closed", true, false, false, false)
        val divisions = listOf("a", "b").map { LeagueDivision(Id(it), it, availability, emptySet(), emptyList()) }
        assertEquals("b", StandingsFormat.teaserDivision(divisions, setOf(Id("b")))?.name)
        assertEquals("a", StandingsFormat.teaserDivision(divisions, emptySet())?.name)
        assertTrue(StandingsFormat.showsDivisionHeader(divisions))
        assertFalse(StandingsFormat.showsDivisionHeader(listOf(LeagueDivision(Id("x"), " ", availability, emptySet(), emptyList()))))
    }

    @Test fun columnsFallBackWithoutATable() {
        assertEquals(StandingsTableSpec.FALLBACK_COLUMNS, StandingsFormat.columns(null))
        assertTrue(StandingsFormat.homeShowsDraws(listOf(0, 1)))
        assertFalse(StandingsFormat.homeShowsDraws(listOf(0, 0)))
    }

    @Test fun theWireTableDropsValuesNewerThanThisBuild() {
        val dto = Json { ignoreUnknownKeys = true }.decodeFromString(
            StandingsTableDto.serializer(),
            """
            { "rules": { "points": { "win": 3, "draw": 1, "loss": 0, "forfeitWin": 3, "forfeitLoss": -1 },
                         "tiebreakers": ["headToHead", "setDifference", "coinToss"], "custom": true },
              "columns": ["wins", "losses", "setDifference", "bonusPoints"], "scoreUnit": "goals" }
            """,
        )
        val spec = dto.toSpec()
        assertEquals(listOf(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.SetDifference), spec.columns)
        assertEquals(listOf(StandingsTiebreaker.HeadToHead, StandingsTiebreaker.SetDifference), spec.tiebreakers)
        assertEquals(StandingsScoreUnit.Goals, spec.scoreUnit)
        assertEquals(-1, spec.points.forfeitLoss)
        assertEquals(StandingsResult.Draw, StandingsResult.fromWire("draw"))
    }

    private fun game(
        result: StandingsResult,
        sets: Pair<Int, Int> = 0 to 0,
        score: Pair<Int, Int> = 0 to 0,
        forfeit: Boolean = false,
        session: String? = "s1",
        opponent: String? = "other",
    ) = StandingsFormEntry(
        result = result,
        sessionId = session?.let(::Id),
        opponentId = opponent?.let(::Id),
        opponentName = opponent,
        setsFor = sets.first,
        setsAgainst = sets.second,
        scoreFor = score.first,
        scoreAgainst = score.second,
        forfeit = forfeit,
    )

    @Test fun aFormDotSummarisesItsGameInSetsOrScore() {
        val won = game(StandingsResult.Win, sets = 2 to 1, score = 50 to 41)
        assertEquals(StandingsFormat.FormSummary(R.string.leagues_standings_form_win_label, "2\u20131"), StandingsFormat.formSummary(won, showsSets = true))
        assertEquals(StandingsFormat.FormSummary(R.string.leagues_standings_form_win_label, "50\u201341"), StandingsFormat.formSummary(won, showsSets = false))
        assertEquals(
            StandingsFormat.FormSummary(R.string.leagues_standings_form_draw_label, "1\u20131"),
            StandingsFormat.formSummary(game(StandingsResult.Draw, sets = 1 to 1), showsSets = true),
        )
        assertEquals("0\u20132", StandingsFormat.formSummary(game(StandingsResult.Loss, sets = 0 to 2), showsSets = true).score)
    }

    @Test fun aForfeitIsSaidWithoutAScore() {
        assertEquals(
            StandingsFormat.FormSummary(R.string.leagues_standings_form_win_forfeit, null),
            StandingsFormat.formSummary(game(StandingsResult.Win, forfeit = true), showsSets = true),
        )
        assertEquals(
            StandingsFormat.FormSummary(R.string.leagues_standings_form_loss_forfeit, null),
            StandingsFormat.formSummary(game(StandingsResult.Loss, forfeit = true), showsSets = false),
        )
    }

    @Test fun setsAreShownWhereTheTableHasASetColumn() {
        assertTrue(StandingsFormat.showsSets(listOf(StandingsColumn.Wins, StandingsColumn.SetDifference)))
        assertFalse(StandingsFormat.showsSets(listOf(StandingsColumn.Wins, StandingsColumn.ScoreFor)))
    }

    @Test fun onlyTheViewersGamesOpen() {
        val viewer = setOf(Id("mine"))
        // The row is the viewer's team.
        assertTrue(StandingsFormat.canOpenGame(game(StandingsResult.Win), Id("mine"), viewer))
        // Another team's row, against the viewer's team.
        assertTrue(StandingsFormat.canOpenGame(game(StandingsResult.Loss, opponent = "mine"), Id("theirs"), viewer))
        // Two other teams: summary only.
        assertFalse(StandingsFormat.canOpenGame(game(StandingsResult.Win), Id("theirs"), viewer))
        // No session to open, even for the viewer's own game.
        assertFalse(StandingsFormat.canOpenGame(game(StandingsResult.Win, session = null), Id("mine"), viewer))
        assertFalse(StandingsFormat.canOpenGame(game(StandingsResult.Win, opponent = null), Id("theirs"), viewer))
    }

    @Test fun aWireFormEntryDecodes() {
        val dto = Json { ignoreUnknownKeys = true }.decodeFromString(
            StandingFormDto.serializer(),
            """{ "result": "win", "sessionId": "S1", "opponent": { "id": "T2", "name": "Calm Yo Tips" },
                 "setsFor": 2, "setsAgainst": 1, "scoreFor": 0, "scoreAgainst": 0, "forfeit": false }""",
        )
        val entry = dto.toEntry()!!
        assertEquals(StandingsResult.Win, entry.result)
        assertEquals(Id("S1"), entry.sessionId)
        assertEquals("Calm Yo Tips", entry.opponentName)
        assertEquals(null, StandingFormDto(result = "bye").toEntry())
    }
    // region Round 5

    @Test fun aRowIsSpokenAsOnePhraseOfItsShownColumns() {
        val row = Standing(Id("d"), "The Digletts", wins = 5, losses = 1, played = 6, rank = 4, points = 10, setsWon = 11, setsLost = 4)
        val stats = StandingsFormat.spokenStats(
            row,
            listOf(StandingsColumn.Wins, StandingsColumn.Losses, StandingsColumn.Points, StandingsColumn.SetDifference),
            StandingsScoreUnit.Points,
        )
        assertEquals(
            listOf(
                StandingsFormat.SpokenStat.Count(R.plurals.leagues_standings_spoken_wins, 5),
                StandingsFormat.SpokenStat.Count(R.plurals.leagues_standings_spoken_losses, 1),
                StandingsFormat.SpokenStat.Count(R.plurals.leagues_standings_spoken_points, 10),
                StandingsFormat.SpokenStat.Difference(R.string.leagues_standings_col_set_difference_name, 7),
            ),
            stats,
        )
        // The score columns say their unit.
        assertEquals(
            StandingsFormat.SpokenStat.Count(R.plurals.leagues_standings_spoken_goals_for, 0),
            StandingsFormat.spokenStats(row, listOf(StandingsColumn.ScoreFor), StandingsScoreUnit.Goals).single(),
        )
    }

    @Test fun aMatchCardShowsEachSidesSetsWithTheHigherBold() {
        val entry = game(StandingsResult.Win, sets = 2 to 1).copy(
            sets = listOf(StandingsFormSet(25, 21), StandingsFormSet(19, 25), StandingsFormSet(15, 11)),
        )
        val card = StandingsFormat.matchCard(entry, showsSets = true)
        assertTrue(card.team.winner)
        assertFalse(card.opponent.winner)
        assertEquals(2, card.team.total)
        assertEquals(1, card.opponent.total)
        assertEquals(listOf(25, 19, 15), card.team.chips.map { it.points })
        assertEquals(listOf(true, false, true), card.team.chips.map { it.higher })
        assertEquals(listOf(21, 25, 11), card.opponent.chips.map { it.points })
        assertEquals(listOf(false, true, false), card.opponent.chips.map { it.higher })
    }

    @Test fun aRunningScoreCardShowsTotalsOnly() {
        val card = StandingsFormat.matchCard(game(StandingsResult.Loss, score = 3 to 5), showsSets = false)
        assertEquals(3, card.team.total)
        assertEquals(5, card.opponent.total)
        assertTrue(card.opponent.winner)
        assertTrue(card.team.chips.isEmpty())
    }

    @Test fun aForfeitIsTaggedOnTheSideThatForfeited() {
        val won = StandingsFormat.matchCard(game(StandingsResult.Win, forfeit = true), showsSets = true)
        assertTrue(won.opponent.forfeited)
        assertFalse(won.team.forfeited)
        assertEquals(null, won.team.total)
        val lost = StandingsFormat.matchCard(game(StandingsResult.Loss, forfeit = true), showsSets = true)
        assertTrue(lost.team.forfeited)
        assertFalse(lost.opponent.forfeited)
        // A double forfeit is a tie: both sides forfeited, nobody won.
        val both = StandingsFormat.matchCard(game(StandingsResult.Draw, forfeit = true), showsSets = true)
        assertTrue(both.team.forfeited && both.opponent.forfeited)
        assertFalse(both.team.winner || both.opponent.winner)
    }

    @Test fun theTeaserGapsOnlyWhereRowsAreSkipped() {
        val rows = (1..12).map { standing("t$it", rank = it) }
        // Ranked 6th: it follows 5th, no gap.
        val sixth = StandingsFormat.teaserRows(rows, setOf(Id("t6")))
        assertEquals(emptySet<Id>(), StandingsFormat.teaserGaps(rows, sixth))
        // Ranked 9th: a gap before it.
        val ninth = StandingsFormat.teaserRows(rows, setOf(Id("t9")))
        assertEquals(listOf("t1", "t2", "t3", "t4", "t5", "t9"), ninth.map { it.teamName })
        assertEquals(setOf(Id("t9")), StandingsFormat.teaserGaps(rows, ninth))
    }

    @Test fun theTeaserFindsTheViewerInADivisionThatIsntFirst() {
        val availability = DivisionAvailability.of("closed", true, false, false, false)
        val advanced = LeagueDivision(Id("adv"), "Advanced", availability, emptySet(), (1..7).map { standing("a$it", rank = it) })
        val intermediate = LeagueDivision(Id("int"), "Intermediate", availability, emptySet(), (1..12).map { standing("i$it", rank = it) })
        val division = StandingsFormat.teaserDivision(listOf(advanced, intermediate), setOf(Id("int")))!!
        val rows = StandingsFormat.teaserRows(division.standings, setOf(Id("i10")))
        assertEquals("i10", rows.last().teamName)
        assertEquals(setOf(Id("i10")), StandingsFormat.teaserGaps(division.standings, rows))
    }

    @Test fun pointsTilesFollowTheShownColumns() {
        val tiles = StandingsFormat.pointsTiles(table(StandingsColumn.Wins, StandingsColumn.Draws, StandingsColumn.ForfeitLosses))
        assertEquals(
            listOf(
                StandingsFormat.PointsTileKind.Win, StandingsFormat.PointsTileKind.Draw, StandingsFormat.PointsTileKind.Loss,
                StandingsFormat.PointsTileKind.ForfeitWin, StandingsFormat.PointsTileKind.ForfeitLoss,
            ),
            tiles.map { it.kind },
        )
        assertEquals(listOf(3, 1, 0, 3, -1), tiles.map { it.points })
        assertEquals(2, StandingsFormat.pointsTiles(table(StandingsColumn.Wins)).size)
    }

    @Test fun tiebreakStepsHaveATitleAndAHelpLine() {
        assertEquals(R.string.leagues_standings_tb_title_head_to_head, StandingsFormat.tiebreakerTitle(StandingsTiebreaker.HeadToHead, StandingsScoreUnit.Points))
        assertEquals(R.string.leagues_standings_col_goal_difference_name, StandingsFormat.tiebreakerTitle(StandingsTiebreaker.ScoreDifference, StandingsScoreUnit.Goals))
        assertEquals(R.string.leagues_standings_tb_help_runs_against, StandingsFormat.tiebreakerHelp(StandingsTiebreaker.ScoreAgainst, StandingsScoreUnit.Runs))
        StandingsTiebreaker.entries.forEach { StandingsFormat.tiebreakerHelp(it, StandingsScoreUnit.Points) }
    }

    @Test fun theRecordLeavesOutTiesWhereTheLeagueHasNone() {
        val row = Standing(Id("d"), "D", wins = 5, losses = 4, played = 10, draws = 1)
        assertEquals(listOf("5", "4", "1"), StandingsFormat.record(row, showsTies = true))
        assertEquals(listOf("5", "4"), StandingsFormat.record(row, showsTies = false))
    }

    @Test fun signUpsCloseAtTheSeasonStartUnlessACloseIsStillAhead() {
        val start = LocalDate.of(2026, 9, 17)
        val now = Instant.parse("2026-10-01T12:00:00Z")
        val today = LocalDate.of(2026, 10, 1)
        // Started, no close set: no late registration.
        assertTrue(LeagueSignUpWindow.closed(start, null, today, now))
        // Started, a close still ahead: late registration allowed.
        assertFalse(LeagueSignUpWindow.closed(start, Instant.parse("2026-10-08T00:00:00Z"), today, now))
        // A close that has passed, even before the start.
        assertTrue(LeagueSignUpWindow.closed(LocalDate.of(2026, 12, 1), Instant.parse("2026-09-30T00:00:00Z"), today, now))
        // Not started, no close: open.
        assertFalse(LeagueSignUpWindow.closed(LocalDate.of(2026, 12, 1), null, today, now))
    }

    @Test fun pastTheDeadlineAnOpenDivisionReadsClosed() {
        val open = DivisionAvailability.of("open", teamsAllowed = true, individualsAllowed = true, isFull = false, isFullIndividuals = false)
        assertEquals(open, LeagueSignUpWindow.division(open, deadlinePassed = false))
        val closed = LeagueSignUpWindow.division(open, deadlinePassed = true)
        assertFalse(closed.acceptsEntries)
        assertFalse(closed.isFull)
        assertEquals(LeagueRegistrationState.Closed, listOf(closed).registrationState())
    }

    @Test fun aWireFormEntryCarriesItsSets() {
        val dto = Json { ignoreUnknownKeys = true }.decodeFromString(
            StandingFormDto.serializer(),
            """{ "result": "loss", "sets": [{ "for": 18, "against": 25 }, { "for": 22, "against": 25 }] }""",
        )
        assertEquals(listOf(StandingsFormSet(18, 25), StandingsFormSet(22, 25)), dto.toEntry()!!.sets)
    }

    // endregion
}
