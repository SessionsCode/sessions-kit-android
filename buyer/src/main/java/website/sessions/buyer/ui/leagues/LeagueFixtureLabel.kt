package website.sessions.buyer.ui.leagues

/**
 * What a league fixture's own name says about it: the round it belongs to
 * ("Week 6") and the court it is played on ("Double Gym B").
 *
 * A league mirrored from another platform (the league sync) names each
 * fixture `round · court` — "Week 6 · Double Gym B" — because Sessions has no
 * round field and the mirror makes no facility per court. The league screens
 * read the name back so a schedule can group by week and a match row can say
 * which court, the way the league's own site does.
 *
 * The same rule as the web's `leagueFixtureLabel` and the
 * iPhone's `LeagueFixtureLabel.swift`:
 *
 * - `"<round> · <court>"`: the first segment is the round, the rest (joined
 *   back with the separator) the court.
 * - A name with no separator is a round only when it is a word and a number
 *   ("Week 6", "Semaine 4", "Round 12") — "Final" or "Gym A" alone is not
 *   enough to tell a round from a court, so it is neither.
 * - Anything else, an empty name included, says nothing.
 */
data class LeagueFixtureLabel(
    /** "Week 6": the round the fixture belongs to, or null. */
    val round: String?,
    /** "Double Gym B": the court within the venue, or null. */
    val court: String?,
) {
    companion object {
        /** The separator the league sync writes between a round and its court. */
        const val SEPARATOR = " · "

        private val NONE = LeagueFixtureLabel(null, null)

        private val NUMBERED_ROUND = Regex("""^\p{L}[\p{L}.]* +[0-9]+$""")

        fun of(name: String?): LeagueFixtureLabel {
            val trimmed = name?.trim().orEmpty()
            if (trimmed.isEmpty()) return NONE
            val separator = trimmed.indexOf(SEPARATOR)
            if (separator < 0) {
                return if (NUMBERED_ROUND.matches(trimmed)) LeagueFixtureLabel(trimmed, null) else NONE
            }
            val round = trimmed.substring(0, separator).trim()
            val court = trimmed.substring(separator + SEPARATOR.length).trim()
            return LeagueFixtureLabel(round.ifEmpty { null }, court.ifEmpty { null })
        }

        /**
         * Where a fixture is played, as one line: "Lycée Claudel · Double Gym B"
         * — its venue, and the court its name carries. Either part may be missing.
         */
        fun where(venue: String?, name: String?): String? =
            listOfNotNull(venue?.trim()?.ifEmpty { null }, of(name).court)
                .takeIf { it.isNotEmpty() }
                ?.joinToString("\u00A0· ") // no-break space: a wrapped line never ends on "·"

        /**
         * Where a date-ordered schedule starts a new round: each run of
         * consecutive fixtures whose names share one ("Week 6"), as the
         * indices of [names] it covers. A fixture whose name carries no round
         * starts no run — the web's `scheduleRoundGroups`.
         */
        fun roundRuns(names: List<String?>): List<RoundRun> = buildList {
            var index = 0
            while (index < names.size) {
                val round = of(names[index]).round
                var end = index + 1
                if (round != null) {
                    while (end < names.size && of(names[end]).round == round) end += 1
                    add(RoundRun(round, index until end))
                }
                index = end
            }
        }
    }

    /** A run of fixtures in one round: "Week 6" over [indices] of the list. */
    data class RoundRun(val round: String, val indices: IntRange)
}
