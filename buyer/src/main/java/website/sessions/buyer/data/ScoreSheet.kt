package website.sessions.buyer.data

/**
 * How a fixture's score sheet adds up, and the `reportMatchScore` payload it
 * makes — a port of `leagueScoreSheetShape` / `leagueScoreRowCount`
 * and the web's `createMatchScoreEntry`, identical to iOS `ScoreSheet.swift`.
 */
enum class ScoreSheetShape { Sets, Total, Single }

data class ScoreSheetRules(
    val scoringFamily: String?,
    val winAt: Int?,
    val setCap: Int?,
    val periodCount: Int?,
    val periodKind: String?,
    /** Every one of [setCap] sets is played whatever the score (`LeagueRules.fixedSetCount`). */
    val fixedSetCount: Boolean? = null,
) {
    /** No rules at all is an open running score — `GENERIC_DEFAULT_RULES`. */
    private val family: String get() = scoringFamily ?: "goals"

    val shape: ScoreSheetShape
        get() = when (family) {
            "raceToPoints" -> ScoreSheetShape.Single
            "goals" -> if ((periodCount ?: 0) > 1) ScoreSheetShape.Total else ScoreSheetShape.Single
            else -> if (setCap == 1) ScoreSheetShape.Single else ScoreSheetShape.Sets
        }

    /** Played out, level on sets is a result — a draw. The web's `playsFixedSetCount`. */
    val allowsDraw: Boolean get() = fixedSetCount == true && (setCap ?: 0) > 1 && shape == ScoreSheetShape.Sets

    val rowCount: Int
        get() = when (family) {
            "goals" -> maxOf(periodCount ?: 1, 1)
            "raceToPoints" -> 1
            else -> setCap?.takeIf { it > 0 } ?: (winAt ?: 0).let { if (it > 0) it * 2 - 1 else 1 }
        }
}

/** `MatchTeam`: the home competitor is `us`, the away one `them`. */
enum class ScoreSide(val wire: String) { Home("us"), Away("them") }

data class ScoreSheet(
    val shape: ScoreSheetShape,
    val rows: List<Row>,
    /**
     * What the sheet was seeded with — the result already on the board, for a
     * captain correcting it in a dispute. Empty for a blank sheet.
     */
    val initial: List<Row> = emptyList(),
    /** A set apiece is a draw rather than a score still to decide ([ScoreSheetRules.allowsDraw]). */
    val allowsDraw: Boolean = false,
    /** The sets a draw needs entered — every one of the format's. */
    val drawSetCount: Int = 0,
) {
    data class Row(val home: String = "", val away: String = "")

    constructor(rules: ScoreSheetRules) : this(
        rules.shape,
        List(if (rules.shape == ScoreSheetShape.Single) 1 else rules.rowCount) { Row() },
        allowsDraw = rules.allowsDraw,
        drawSetCount = rules.rowCount,
    )

    companion object {
        /**
         * A sheet prefilled with a recorded result — the web's
         * `createMatchScoreEntry(…, initialSets)`. A result with no rows (a
         * forfeit) opens blank at the league's length, so "we did play it, and
         * here's the score" is still a way to contest a default.
         */
        fun seeded(rules: ScoreSheetRules, recorded: List<Pair<Int, Int>>): ScoreSheet {
            if (recorded.isEmpty()) return ScoreSheet(rules)
            val seed = recorded.map { (home, away) -> Row(home.toString(), away.toString()) }
            return ScoreSheet(rules.shape, seed, seed, rules.allowsDraw, rules.rowCount)
        }
    }

    /** Whether the rows differ from the seed — the web entry's `dirty`. */
    val isDirty: Boolean
        get() = if (initial.isEmpty()) rows.any { it.home.isNotEmpty() || it.away.isNotEmpty() } else rows != initial

    /**
     * The recorded value of a changed cell — shown struck through under the
     * new one — or null when unchanged or unseeded. A row past the seed is
     * new, so its recorded value is a dash.
     */
    fun recorded(index: Int, side: ScoreSide): String? {
        if (initial.isEmpty() || index !in rows.indices) return null
        val was = initial.getOrNull(index)?.let { if (side == ScoreSide.Home) it.home else it.away } ?: ""
        val now = rows[index].let { if (side == ScoreSide.Home) it.home else it.away }
        return if (was == now) null else was.ifEmpty { "–" }
    }

    val canChangeRowCount: Boolean get() = shape == ScoreSheetShape.Sets

    fun update(index: Int, side: ScoreSide, value: String): ScoreSheet {
        if (index !in rows.indices) return this
        val digits = value.filter { it.isDigit() }
        return copy(rows = rows.mapIndexed { i, row ->
            if (i != index) row else when (side) {
                ScoreSide.Home -> row.copy(home = digits)
                ScoreSide.Away -> row.copy(away = digits)
            }
        })
    }

    fun addRow(): ScoreSheet = if (canChangeRowCount) copy(rows = rows + Row()) else this

    fun removeRow(index: Int): ScoreSheet =
        if (canChangeRowCount && rows.size > 1 && index in rows.indices) copy(rows = rows.filterIndexed { i, _ -> i != index }) else this

    private data class Scored(val home: Int, val away: Int) {
        val winner: ScoreSide? get() = when {
            home > away -> ScoreSide.Home
            away > home -> ScoreSide.Away
            else -> null
        }
    }

    private val scored: List<Scored>
        get() = rows.mapNotNull { row ->
            val home = row.home.toIntOrNull() ?: return@mapNotNull null
            val away = row.away.toIntOrNull() ?: return@mapNotNull null
            Scored(home, away)
        }

    /** Sets won for a series, points for everything else. */
    val totals: Pair<Int, Int>
        get() = scored.fold(0 to 0) { (home, away), row ->
            if (shape == ScoreSheetShape.Sets) {
                (home + if (row.winner == ScoreSide.Home) 1 else 0) to (away + if (row.winner == ScoreSide.Away) 1 else 0)
            } else {
                (home + row.home) to (away + row.away)
            }
        }

    val winner: ScoreSide?
        get() = totals.let { (home, away) ->
            when {
                home > away -> ScoreSide.Home
                away > home -> ScoreSide.Away
                else -> null
            }
        }

    /**
     * The winner and sets to send, or null while the scores don't decide a
     * match. A tied set is dropped from a series; a level running score can't
     * be saved. Played out ([allowsDraw]), level on sets is a draw: a null
     * winner.
     */
    fun payload(startedAt: java.time.Instant = java.time.Instant.now()): Pair<ScoreSide?, List<MatchSetInput>>? {
        val winner = winner
        val playable = scored.filter { shape != ScoreSheetShape.Sets || it.winner != null }
        if (playable.isEmpty()) return null
        // A draw needs every set in: 1–1 of a four-set night is half a match.
        if (winner == null && !(allowsDraw && playable.size >= drawSetCount)) return null
        return winner to playable.map { row ->
            MatchSetInput(
                startedAt = startedAt,
                winner = row.winner?.wire,
                games = listOf(MatchGameInput(startedAt, row.home, row.away, row.winner?.wire)),
            )
        }
    }

    val isReady: Boolean get() = payload() != null
}
