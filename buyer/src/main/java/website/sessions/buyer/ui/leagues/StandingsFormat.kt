package website.sessions.buyer.ui.leagues

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import website.sessions.buyer.R
import website.sessions.buyer.data.LeagueDivision
import website.sessions.buyer.data.Standing
import website.sessions.buyer.data.StandingsColumn
import website.sessions.buyer.data.StandingsFormEntry
import website.sessions.buyer.data.StandingsPoints
import website.sessions.buyer.data.StandingsResult
import website.sessions.buyer.data.StandingsScoreUnit
import website.sessions.buyer.data.StandingsTableSpec
import website.sessions.buyer.data.StandingsTiebreaker
import website.sessions.core.model.Id

/**
 * The standings table's wording and arithmetic, free of Compose so it is
 * unit-tested on the JVM: which label a column takes for the league's score
 * unit, signed differences with a real minus, the legend's points lines and
 * tiebreakers, and which rows the overview's teaser shows.
 */
object StandingsFormat {
    /** U+2212, the minus sign — never the hyphen a `toString()` gives. */
    const val MINUS = "−"

    /** How many rows the overview teaser leads with. */
    const val TEASER_TOP = 5

    /** A column's header abbreviation and its full name, both as string resources. */
    data class ColumnLabel(@StringRes val abbreviation: Int, @StringRes val name: Int)

    /** One "How points work" line: the plural that words it and the points it awards. */
    data class PointsLine(@PluralsRes val plural: Int, val points: Int)

    fun label(column: StandingsColumn, unit: StandingsScoreUnit): ColumnLabel = when (column) {
        StandingsColumn.Played -> ColumnLabel(R.string.leagues_standings_col_played, R.string.leagues_standings_col_played_name)
        StandingsColumn.Wins -> ColumnLabel(R.string.leagues_standings_col_wins, R.string.leagues_standings_col_wins_name)
        StandingsColumn.Losses -> ColumnLabel(R.string.leagues_standings_col_losses, R.string.leagues_standings_col_losses_name)
        StandingsColumn.Draws -> ColumnLabel(R.string.leagues_standings_col_draws, R.string.leagues_standings_col_draws_name)
        StandingsColumn.ForfeitWins -> ColumnLabel(R.string.leagues_standings_col_forfeit_wins, R.string.leagues_standings_col_forfeit_wins_name)
        StandingsColumn.ForfeitLosses -> ColumnLabel(R.string.leagues_standings_col_forfeit_losses, R.string.leagues_standings_col_forfeit_losses_name)
        StandingsColumn.Points -> ColumnLabel(R.string.leagues_standings_col_points, R.string.leagues_standings_col_points_name)
        StandingsColumn.SetsWon -> ColumnLabel(R.string.leagues_standings_col_sets_won, R.string.leagues_standings_col_sets_won_name)
        StandingsColumn.SetsLost -> ColumnLabel(R.string.leagues_standings_col_sets_lost, R.string.leagues_standings_col_sets_lost_name)
        StandingsColumn.SetDifference -> ColumnLabel(R.string.leagues_standings_col_set_difference, R.string.leagues_standings_col_set_difference_name)
        StandingsColumn.ScoreFor -> when (unit) {
            StandingsScoreUnit.Goals -> ColumnLabel(R.string.leagues_standings_col_goals_for, R.string.leagues_standings_col_goals_for_name)
            StandingsScoreUnit.Points -> ColumnLabel(R.string.leagues_standings_col_points_for, R.string.leagues_standings_col_points_for_name)
            StandingsScoreUnit.Runs -> ColumnLabel(R.string.leagues_standings_col_runs_for, R.string.leagues_standings_col_runs_for_name)
        }
        StandingsColumn.ScoreAgainst -> when (unit) {
            StandingsScoreUnit.Goals -> ColumnLabel(R.string.leagues_standings_col_goals_against, R.string.leagues_standings_col_goals_against_name)
            StandingsScoreUnit.Points -> ColumnLabel(R.string.leagues_standings_col_points_against, R.string.leagues_standings_col_points_against_name)
            StandingsScoreUnit.Runs -> ColumnLabel(R.string.leagues_standings_col_runs_against, R.string.leagues_standings_col_runs_against_name)
        }
        StandingsColumn.ScoreDifference -> when (unit) {
            StandingsScoreUnit.Goals -> ColumnLabel(R.string.leagues_standings_col_goal_difference, R.string.leagues_standings_col_goal_difference_name)
            StandingsScoreUnit.Points -> ColumnLabel(R.string.leagues_standings_col_point_difference, R.string.leagues_standings_col_point_difference_name)
            StandingsScoreUnit.Runs -> ColumnLabel(R.string.leagues_standings_col_run_difference, R.string.leagues_standings_col_run_difference_name)
        }
    }

    /** The pinned "#" column: the place, shared on a full tie. */
    val RANK_LABEL = ColumnLabel(R.string.leagues_standings_col_rank, R.string.leagues_standings_col_rank_name)

    /** The full table's last column, after the server's: the last five results. */
    val FORM_LABEL = ColumnLabel(R.string.leagues_standings_col_form, R.string.leagues_standings_col_form_name)

    /** "+3", "0", "−2": a difference always shows its sign, with a real minus. */
    fun signed(value: Int): String = when {
        value > 0 -> "+$value"
        value < 0 -> "$MINUS${-value}"
        else -> "0"
    }

    /** "3", "0", "−1": a count with a real minus and no plus. */
    fun number(value: Int): String = if (value < 0) "$MINUS${-value}" else "$value"

    /** A row's value under [column]: differences signed, everything else a plain count. */
    fun value(standing: Standing, column: StandingsColumn): String = when (column) {
        StandingsColumn.Played -> number(standing.played)
        StandingsColumn.Wins -> number(standing.wins)
        StandingsColumn.Losses -> number(standing.losses)
        StandingsColumn.Draws -> number(standing.draws)
        StandingsColumn.ForfeitWins -> number(standing.forfeitWins)
        StandingsColumn.ForfeitLosses -> number(standing.forfeitLosses)
        StandingsColumn.Points -> number(standing.points)
        StandingsColumn.SetsWon -> number(standing.setsWon)
        StandingsColumn.SetsLost -> number(standing.setsLost)
        StandingsColumn.SetDifference -> signed(standing.setDifference)
        StandingsColumn.ScoreFor -> number(standing.scoreFor)
        StandingsColumn.ScoreAgainst -> number(standing.scoreAgainst)
        StandingsColumn.ScoreDifference -> signed(standing.scoreDifference)
    }

    /**
     * "How points work": a win, a tie only where the table shows ties, a
     * loss, then the two forfeit lines only where a forfeit column shows.
     */
    fun pointsLines(table: StandingsTableSpec): List<PointsLine> {
        val p: StandingsPoints = table.points
        val forfeits = StandingsColumn.ForfeitWins in table.columns || StandingsColumn.ForfeitLosses in table.columns
        return buildList {
            add(PointsLine(R.plurals.leagues_standings_points_win, p.win))
            if (StandingsColumn.Draws in table.columns) add(PointsLine(R.plurals.leagues_standings_points_draw, p.draw))
            add(PointsLine(R.plurals.leagues_standings_points_loss, p.loss))
            if (forfeits) {
                add(PointsLine(R.plurals.leagues_standings_points_forfeit_win, p.forfeitWin))
                add(PointsLine(R.plurals.leagues_standings_points_forfeit_loss, p.forfeitLoss))
            }
        }
    }

    /** The plural quantity for [points]: "−1 point" is singular, as "1 point" is. */
    fun pluralQuantity(points: Int): Int = kotlin.math.abs(points)

    @StringRes
    fun tiebreaker(tiebreaker: StandingsTiebreaker, unit: StandingsScoreUnit): Int = when (tiebreaker) {
        StandingsTiebreaker.HeadToHead -> R.string.leagues_standings_tiebreak_head_to_head
        StandingsTiebreaker.Wins -> R.string.leagues_standings_tiebreak_wins
        StandingsTiebreaker.SetsWon -> R.string.leagues_standings_tiebreak_sets_won
        StandingsTiebreaker.SetDifference -> R.string.leagues_standings_tiebreak_set_difference
        StandingsTiebreaker.SetsLost -> R.string.leagues_standings_tiebreak_sets_lost
        StandingsTiebreaker.ScoreDifference -> when (unit) {
            StandingsScoreUnit.Goals -> R.string.leagues_standings_tiebreak_goal_difference
            StandingsScoreUnit.Points -> R.string.leagues_standings_tiebreak_point_difference
            StandingsScoreUnit.Runs -> R.string.leagues_standings_tiebreak_run_difference
        }
        StandingsTiebreaker.ScoreFor -> when (unit) {
            StandingsScoreUnit.Goals -> R.string.leagues_standings_tiebreak_goals_for
            StandingsScoreUnit.Points -> R.string.leagues_standings_tiebreak_points_for
            StandingsScoreUnit.Runs -> R.string.leagues_standings_tiebreak_runs_for
        }
        StandingsTiebreaker.ScoreAgainst -> when (unit) {
            StandingsScoreUnit.Goals -> R.string.leagues_standings_tiebreak_goals_against
            StandingsScoreUnit.Points -> R.string.leagues_standings_tiebreak_points_against
            StandingsScoreUnit.Runs -> R.string.leagues_standings_tiebreak_runs_against
        }
    }

    /** A form dot's letter and its spoken label. */
    fun result(result: StandingsResult): ColumnLabel = when (result) {
        StandingsResult.Win -> ColumnLabel(R.string.leagues_standings_form_win, R.string.leagues_standings_form_win_label)
        StandingsResult.Loss -> ColumnLabel(R.string.leagues_standings_form_loss, R.string.leagues_standings_form_loss_label)
        StandingsResult.Draw -> ColumnLabel(R.string.leagues_standings_form_draw, R.string.leagues_standings_form_draw_label)
    }

    /**
     * A form dot's first line: its result word and the score — "Won 2–1" —
     * or "Won by forfeit" / "Lost by forfeit" alone. [result] is a string
     * resource, [score] null when there is none to show.
     */
    data class FormSummary(@StringRes val result: Int, val score: String?)

    /** The en-dashed score from this team's side: "2–1". */
    fun score(scored: Int, conceded: Int): String = "${number(scored)}\u2013${number(conceded)}"

    /** Whether a table's games are told in sets (it shows a set column) rather than in goals, points or runs. */
    fun showsSets(columns: List<StandingsColumn>): Boolean =
        columns.any { it == StandingsColumn.SetsWon || it == StandingsColumn.SetsLost || it == StandingsColumn.SetDifference }

    fun formSummary(entry: StandingsFormEntry, showsSets: Boolean): FormSummary = when {
        entry.forfeit && entry.result == StandingsResult.Win -> FormSummary(R.string.leagues_standings_form_win_forfeit, null)
        entry.forfeit && entry.result == StandingsResult.Loss -> FormSummary(R.string.leagues_standings_form_loss_forfeit, null)
        showsSets -> FormSummary(result(entry.result).name, score(entry.setsFor, entry.setsAgainst))
        else -> FormSummary(result(entry.result).name, score(entry.scoreFor, entry.scoreAgainst))
    }

    /**
     * "Open game" is offered only for a game the viewer's team played — this
     * row's team or its opponent is one of theirs — and that has a session to open.
     */
    fun canOpenGame(entry: StandingsFormEntry, teamId: Id, viewerTeams: Set<Id>): Boolean =
        entry.sessionId != null && (teamId in viewerTeams || entry.opponentId?.let { it in viewerTeams } == true)

    /**
     * The columns a league draws: the server's, or GP W L when there is no
     * `standingsTable` — an older server, or a league whose `leagues` feature
     * is off. With no rules there is no legend either.
     */
    fun columns(table: StandingsTableSpec?): List<StandingsColumn> =
        table?.columns?.takeIf { it.isNotEmpty() } ?: StandingsTableSpec.FALLBACK_COLUMNS

    /** The overview teaser's columns: W, L, T (only where the table shows ties), PTS. */
    fun teaserColumns(table: StandingsTableSpec?): List<StandingsColumn> = buildList {
        add(StandingsColumn.Wins)
        add(StandingsColumn.Losses)
        if (table != null && StandingsColumn.Draws in table.columns) add(StandingsColumn.Draws)
        // An older server ranks on wins and sends no points; PTS would read 0.
        if (table != null) add(StandingsColumn.Points)
    }

    /** The division the teaser shows: the first the viewer plays in, else the first. */
    fun teaserDivision(divisions: List<LeagueDivision>, viewerDivisions: Set<Id>): LeagueDivision? =
        divisions.firstOrNull { it.id in viewerDivisions } ?: divisions.firstOrNull()

    /** The top [top] rows, then any of the viewer's rows ranked below them. */
    fun teaserRows(standings: List<Standing>, viewerTeams: Set<Id>, top: Int = TEASER_TOP): List<Standing> =
        standings.take(top) + standings.drop(top).filter { it.teamId in viewerTeams }

    /** The division header is left out for a single unnamed division. */
    fun showsDivisionHeader(divisions: List<LeagueDivision>): Boolean =
        divisions.size > 1 || divisions.any { it.name.isNotBlank() }

    /** Whether the home block's table needs a T column: only when a row has a tie. */
    fun homeShowsDraws(draws: List<Int>): Boolean = draws.any { it > 0 }
    // region Round 5: the row read as one phrase, the match card, the legend cards, the teaser's gap

    /** One part of a row's spoken summary: a counted stat ("5 wins") or a signed difference ("Set difference +3"). */
    sealed interface SpokenStat {
        data class Count(@PluralsRes val plural: Int, val value: Int) : SpokenStat
        data class Difference(@StringRes val name: Int, val value: Int) : SpokenStat
    }

    /** The shown columns, in order, as a screen reader says them after "Place 4, The Digletts". */
    fun spokenStats(standing: Standing, columns: List<StandingsColumn>, unit: StandingsScoreUnit): List<SpokenStat> = columns.map { column ->
        when (column) {
            StandingsColumn.Played -> SpokenStat.Count(R.plurals.leagues_standings_spoken_played, standing.played)
            StandingsColumn.Wins -> SpokenStat.Count(R.plurals.leagues_standings_spoken_wins, standing.wins)
            StandingsColumn.Losses -> SpokenStat.Count(R.plurals.leagues_standings_spoken_losses, standing.losses)
            StandingsColumn.Draws -> SpokenStat.Count(R.plurals.leagues_standings_spoken_draws, standing.draws)
            StandingsColumn.ForfeitWins -> SpokenStat.Count(R.plurals.leagues_standings_spoken_forfeit_wins, standing.forfeitWins)
            StandingsColumn.ForfeitLosses -> SpokenStat.Count(R.plurals.leagues_standings_spoken_forfeit_losses, standing.forfeitLosses)
            StandingsColumn.Points -> SpokenStat.Count(R.plurals.leagues_standings_spoken_points, standing.points)
            StandingsColumn.SetsWon -> SpokenStat.Count(R.plurals.leagues_standings_spoken_sets_won, standing.setsWon)
            StandingsColumn.SetsLost -> SpokenStat.Count(R.plurals.leagues_standings_spoken_sets_lost, standing.setsLost)
            StandingsColumn.SetDifference -> SpokenStat.Difference(label(column, unit).name, standing.setDifference)
            StandingsColumn.ScoreFor -> SpokenStat.Count(
                when (unit) {
                    StandingsScoreUnit.Goals -> R.plurals.leagues_standings_spoken_goals_for
                    StandingsScoreUnit.Points -> R.plurals.leagues_standings_spoken_points_for
                    StandingsScoreUnit.Runs -> R.plurals.leagues_standings_spoken_runs_for
                },
                standing.scoreFor,
            )
            StandingsColumn.ScoreAgainst -> SpokenStat.Count(
                when (unit) {
                    StandingsScoreUnit.Goals -> R.plurals.leagues_standings_spoken_goals_against
                    StandingsScoreUnit.Points -> R.plurals.leagues_standings_spoken_points_against
                    StandingsScoreUnit.Runs -> R.plurals.leagues_standings_spoken_runs_against
                },
                standing.scoreAgainst,
            )
            StandingsColumn.ScoreDifference -> SpokenStat.Difference(label(column, unit).name, standing.scoreDifference)
        }
    }

    /** One set's points on a match card: this side's, and whether it beat the other side's. */
    data class CardChip(val points: Int, val higher: Boolean)

    /** One side of a match card: whether it won, whether it forfeited, its total (sets or score) and its set chips. */
    data class CardSide(val winner: Boolean, val forfeited: Boolean, val total: Int?, val chips: List<CardChip>)

    /** A form dot's match card: the row's team first, then the opponent. */
    data class MatchCard(val team: CardSide, val opponent: CardSide)

    fun matchCard(entry: StandingsFormEntry, showsSets: Boolean): MatchCard {
        val teamWon = entry.result == StandingsResult.Win
        val opponentWon = entry.result == StandingsResult.Loss
        if (entry.forfeit) {
            // A double forfeit is a tie: both sides forfeited.
            val draw = entry.result == StandingsResult.Draw
            return MatchCard(
                CardSide(teamWon, forfeited = opponentWon || draw, total = null, chips = emptyList()),
                CardSide(opponentWon, forfeited = teamWon || draw, total = null, chips = emptyList()),
            )
        }
        if (!showsSets) {
            return MatchCard(
                CardSide(teamWon, false, entry.scoreFor, emptyList()),
                CardSide(opponentWon, false, entry.scoreAgainst, emptyList()),
            )
        }
        return MatchCard(
            CardSide(teamWon, false, entry.setsFor, entry.sets.map { CardChip(it.scored, it.scored > it.conceded) }),
            CardSide(opponentWon, false, entry.setsAgainst, entry.sets.map { CardChip(it.conceded, it.conceded > it.scored) }),
        )
    }

    /** A "How points work" tile: which result it is, and what it's worth. */
    enum class PointsTileKind { Win, Draw, Loss, ForfeitWin, ForfeitLoss }
    data class PointsTile(val kind: PointsTileKind, val points: Int)

    /** The same results as [pointsLines]: a tie only where ties show, forfeits only where a forfeit column shows. */
    fun pointsTiles(table: StandingsTableSpec): List<PointsTile> {
        val p = table.points
        val forfeits = StandingsColumn.ForfeitWins in table.columns || StandingsColumn.ForfeitLosses in table.columns
        return buildList {
            add(PointsTile(PointsTileKind.Win, p.win))
            if (StandingsColumn.Draws in table.columns) add(PointsTile(PointsTileKind.Draw, p.draw))
            add(PointsTile(PointsTileKind.Loss, p.loss))
            if (forfeits) {
                add(PointsTile(PointsTileKind.ForfeitWin, p.forfeitWin))
                add(PointsTile(PointsTileKind.ForfeitLoss, p.forfeitLoss))
            }
        }
    }

    /** A tiebreak step's title. */
    @StringRes
    fun tiebreakerTitle(tiebreaker: StandingsTiebreaker, unit: StandingsScoreUnit): Int = when (tiebreaker) {
        StandingsTiebreaker.HeadToHead -> R.string.leagues_standings_tb_title_head_to_head
        StandingsTiebreaker.SetDifference -> R.string.leagues_standings_col_set_difference_name
        StandingsTiebreaker.ScoreDifference -> label(StandingsColumn.ScoreDifference, unit).name
        else -> tiebreaker(tiebreaker, unit)
    }

    /** A tiebreak step's one help line. */
    @StringRes
    fun tiebreakerHelp(tiebreaker: StandingsTiebreaker, unit: StandingsScoreUnit): Int = when (tiebreaker) {
        StandingsTiebreaker.HeadToHead -> R.string.leagues_standings_tb_help_head_to_head
        StandingsTiebreaker.Wins -> R.string.leagues_standings_tb_help_wins
        StandingsTiebreaker.SetsWon -> R.string.leagues_standings_tb_help_sets_won
        StandingsTiebreaker.SetDifference -> R.string.leagues_standings_tb_help_set_difference
        StandingsTiebreaker.SetsLost -> R.string.leagues_standings_tb_help_sets_lost
        StandingsTiebreaker.ScoreDifference -> when (unit) {
            StandingsScoreUnit.Goals -> R.string.leagues_standings_tb_help_goal_difference
            StandingsScoreUnit.Points -> R.string.leagues_standings_tb_help_point_difference
            StandingsScoreUnit.Runs -> R.string.leagues_standings_tb_help_run_difference
        }
        StandingsTiebreaker.ScoreFor -> when (unit) {
            StandingsScoreUnit.Goals -> R.string.leagues_standings_tb_help_goals_for
            StandingsScoreUnit.Points -> R.string.leagues_standings_tb_help_points_for
            StandingsScoreUnit.Runs -> R.string.leagues_standings_tb_help_runs_for
        }
        StandingsTiebreaker.ScoreAgainst -> when (unit) {
            StandingsScoreUnit.Goals -> R.string.leagues_standings_tb_help_goals_against
            StandingsScoreUnit.Points -> R.string.leagues_standings_tb_help_points_against
            StandingsScoreUnit.Runs -> R.string.leagues_standings_tb_help_runs_against
        }
    }

    /**
     * The teaser rows that follow a skipped stretch of the table — the "…"
     * gap row goes before each. The viewer ranked 6th follows 5th directly, so
     * no gap; ranked 9th, a gap.
     */
    fun teaserGaps(standings: List<Standing>, rows: List<Standing>): Set<Id> {
        val position = standings.withIndex().associate { (index, row) -> row.teamId to index }
        return rows.zipWithNext().mapNotNull { (above, below) ->
            val a = position[above.teamId] ?: return@mapNotNull null
            val b = position[below.teamId] ?: return@mapNotNull null
            below.teamId.takeIf { b > a + 1 }
        }.toSet()
    }

    /** The team page's record, "5–4–1", or "5–4" for a league without ties. */
    fun record(standing: Standing, showsTies: Boolean): List<String> =
        listOfNotNull(number(standing.wins), number(standing.losses), number(standing.draws).takeIf { showsTies })

    // endregion
}
