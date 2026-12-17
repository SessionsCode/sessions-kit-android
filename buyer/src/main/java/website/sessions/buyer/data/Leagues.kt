package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlPageConnection
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import website.sessions.buyer.data.LeagueDocuments as Doc

// region Domain

enum class LeagueRegistrationState { Open, Full, Closed }

/**
 * A division's sign-up state for each kind of entry, as the web's
 * `PublicLeagueSheetModel` reads it: teams when teams are allowed, registration
 * is open and it isn't full; free agents on the same terms against individual
 * capacity.
 */
data class DivisionAvailability(
    val acceptsTeams: Boolean,
    val acceptsIndividuals: Boolean,
    val isFull: Boolean,
) {
    val acceptsEntries: Boolean get() = acceptsTeams || acceptsIndividuals

    companion object {
        /** Taking nothing: past the league's sign-up deadline, whatever the division's own switch says. */
        val Closed = DivisionAvailability(acceptsTeams = false, acceptsIndividuals = false, isFull = false)

        fun of(status: String, teamsAllowed: Boolean, individualsAllowed: Boolean, isFull: Boolean, isFullIndividuals: Boolean): DivisionAvailability {
            val open = status == "open"
            return DivisionAvailability(
                acceptsTeams = open && teamsAllowed && !isFull,
                acceptsIndividuals = open && individualsAllowed && !isFullIndividuals,
                isFull = open && (!teamsAllowed || isFull) && (!individualsAllowed || isFullIndividuals),
            )
        }
    }
}

fun List<DivisionAvailability>.registrationState(): LeagueRegistrationState = when {
    any { it.acceptsEntries } -> LeagueRegistrationState.Open
    any { it.isFull } -> LeagueRegistrationState.Full
    else -> LeagueRegistrationState.Closed
}

data class LeagueSummary(
    val id: Id,
    val name: String,
    val sport: String?,
    val season: String?,
    val locationName: String?,
    val imageUrl: String?,
    val state: LeagueRegistrationState,
    val fromPriceSubunits: Int?,
    /** The season's first and last days, for a localized season line. */
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    /** When sign-ups open, resolved against the season's start; null when unset. */
    val registrationOpensAt: Instant? = null,
) {
    /** The opening while it is still ahead: the badge reads "Opens <date>", not Open. */
    val opensLater: Instant? get() = registrationOpensAt?.takeIf { it.isAfter(Instant.now()) }
}

/**
 * One team's row in a division's table — `StandingsEntry`. [rank] is shared on
 * a full tie ("6, 6, 8"); [form] is the last five counted results, oldest first.
 */
data class Standing(
    val teamId: Id,
    val teamName: String,
    val wins: Int,
    val losses: Int,
    val played: Int,
    val rank: Int = 0,
    val draws: Int = 0,
    val forfeitWins: Int = 0,
    val forfeitLosses: Int = 0,
    val points: Int = 0,
    val setsWon: Int = 0,
    val setsLost: Int = 0,
    val scoreFor: Int = 0,
    val scoreAgainst: Int = 0,
    val form: List<StandingsFormEntry> = emptyList(),
    /** The team's mark: its abbreviation on its colours, as the match rows draw it. */
    val badge: TeamBadgeSpec = TeamBadgeSpec(teamName.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase(), null, null, seed = teamName),
    /** The team's icon, drawn in the badge's place when it has one. */
    val iconUrl: String? = null,
) {
    val setDifference: Int get() = setsWon - setsLost
    val scoreDifference: Int get() = scoreFor - scoreAgainst
}

/**
 * One of a team's last five counted games — `StandingsFormEntry`: its result,
 * the sets and score from this team's side, who it was against and when, and
 * the game's session for its page (null for a tournament match without one).
 */
data class StandingsFormEntry(
    val result: StandingsResult,
    val sessionId: Id? = null,
    val opponentId: Id? = null,
    val opponentName: String? = null,
    val setsFor: Int = 0,
    val setsAgainst: Int = 0,
    val scoreFor: Int = 0,
    val scoreAgainst: Int = 0,
    val forfeit: Boolean = false,
    val playedAt: Instant? = null,
    /** Each set's points, this team's side first, in order; empty for a forfeit or a running-score sport. */
    val sets: List<StandingsFormSet> = emptyList(),
)

/** One set of a form game: this team's points and the opponent's. */
data class StandingsFormSet(val scored: Int, val conceded: Int)

/** A stat column the server asks for, in `LeagueStandingsTable.columns` order. */
enum class StandingsColumn {
    Played, Wins, Losses, Draws, ForfeitWins, ForfeitLosses, Points,
    SetsWon, SetsLost, SetDifference, ScoreFor, ScoreAgainst, ScoreDifference;

    companion object {
        fun fromWire(value: String): StandingsColumn? = entries.firstOrNull { it.wire == value }
    }
}

/** What `scoreFor` counts — the score columns' and tiebreakers' wording. */
enum class StandingsScoreUnit {
    Goals, Points, Runs;

    companion object {
        fun fromWire(value: String?): StandingsScoreUnit = entries.firstOrNull { it.wire == value } ?: Points
    }
}

enum class StandingsTiebreaker {
    HeadToHead, Wins, SetsWon, SetDifference, SetsLost, ScoreDifference, ScoreFor, ScoreAgainst;

    companion object {
        fun fromWire(value: String): StandingsTiebreaker? = entries.firstOrNull { it.wire == value }
    }
}

enum class StandingsResult {
    Win, Loss, Draw;

    companion object {
        fun fromWire(value: String): StandingsResult? = entries.firstOrNull { it.wire == value }
    }
}

/** `headToHead` for `HeadToHead`: the GraphQL enum value. */
private val Enum<*>.wire: String get() = name.replaceFirstChar { it.lowercase() }

/** What each result is worth — `LeagueStandingsPoints`. */
data class StandingsPoints(val win: Int, val draw: Int, val loss: Int, val forfeitWin: Int, val forfeitLoss: Int)

/**
 * How a league's table is drawn and ranked — `Activity.standingsTable`: the
 * columns after "#" and "Team", what each result is worth and the tiebreak
 * order. The table and its legend both read this, so they never disagree.
 */
data class StandingsTableSpec(
    val columns: List<StandingsColumn>,
    val scoreUnit: StandingsScoreUnit,
    val points: StandingsPoints,
    val tiebreakers: List<StandingsTiebreaker>,
    val custom: Boolean = false,
) {
    companion object {
        /** The columns drawn without a `standingsTable` (an older server, or the `leagues` feature off): GP W L, and no legend. */
        val FALLBACK_COLUMNS = listOf(StandingsColumn.Played, StandingsColumn.Wins, StandingsColumn.Losses)
    }
}

data class LeagueDivision(
    val id: Id,
    val name: String,
    val availability: DivisionAvailability,
    val teamIds: Set<Id>,
    val standings: List<Standing>,
)

data class LeagueTeamRef(val id: Id, val name: String, val playerCount: Int, val divisionIds: Set<Id>)

data class LeagueDetail(
    val id: Id,
    val name: String,
    val sport: String?,
    val description: String?,
    val season: String?,
    val imageUrl: String?,
    val businessId: Id?,
    val businessName: String?,
    /** The business-mode key a paid entry is confirmed with. */
    val stripePublishableKey: String?,
    val locationNames: List<String>,
    val teamPriceSubunits: Int?,
    val individualPriceSubunits: Int?,
    val divisions: List<LeagueDivision>,
    val viewerTeams: List<LeagueTeamRef>,
    /**
     * How the standings are drawn and explained. Null from an older server or
     * for a league whose `leagues` feature is off: the tables fall back to
     * GP W L and no legend shows, as there are no rules to explain.
     */
    val standingsTable: StandingsTableSpec? = null,
    val blocks: List<FormBlock>,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    /** When sign-ups open, resolved against the season's start; null when unset. */
    val registrationOpensAt: Instant? = null,
    /** When sign-ups close, resolved the same way; null when the business set no close. */
    val registrationClosesAt: Instant? = null,
    /** The league's own `registration.status`. */
    val registrationStatus: String? = null,
    /** `schedule` (booked as a whole) or `session`. */
    val registrationScope: String? = null,
) {
    val state: LeagueRegistrationState get() = divisions.map { it.availability }.registrationState()

    /** "Notify me when sign-ups open" takes the Sign up button's place. */
    val offersSignUpsAlert: Boolean get() = SignUpsAlert.offered(registrationScope, registrationOpensAt, registrationStatus)

    /**
     * The opening while it is still ahead. Until then nothing reads Open and
     * there is no Sign up — the web's `registrationNotOpenYet`.
     */
    val opensLater: Instant? get() = registrationOpensAt?.takeIf { it.isAfter(Instant.now()) }

    /**
     * Sign up is offered: a division takes entries, the opening has come, and
     * the season hasn't started — unless the business set a close still ahead,
     * which is how it allows late registration.
     */
    val canSignUp: Boolean get() = state == LeagueRegistrationState.Open && opensLater == null && !lateEntriesClosed

    private val lateEntriesClosed: Boolean
        get() = LeagueSignUpWindow.closed(startDate, registrationClosesAt, LocalDate.now(), Instant.now())

    /** The viewer's teams that play in this league. */
    val memberTeams: List<LeagueTeamRef>
        get() {
            val ids = divisions.map { it.id }.toSet()
            return viewerTeams.filter { team -> team.divisionIds.any { it in ids } }
        }

    /** Members see the schedule and standings; a visitor sees the overview. */
    val isMember: Boolean get() = memberTeams.isNotEmpty()
}

/** When a league stops taking sign-ups by date. */
internal object LeagueSignUpWindow {
    /**
     * Closed when a set close has passed, or the season has started with no
     * close set (no late registration).
     */
    fun closed(seasonStart: LocalDate?, closesAt: Instant?, today: LocalDate, now: Instant): Boolean = when {
        closesAt != null -> !closesAt.isAfter(now)
        seasonStart != null -> !today.isBefore(seasonStart)
        else -> false
    }

    /**
     * A division's state with the league's deadline applied: closed once it
     * has passed, whatever the division's own switch says, because checkout
     * refuses the entry (the web's league sheet reads it the same way).
     */
    fun division(stored: DivisionAvailability, deadlinePassed: Boolean): DivisionAvailability =
        if (deadlinePassed) DivisionAvailability.Closed else stored
}

sealed interface FixtureOutcome {
    data object Scheduled : FixtureOutcome
    data object Postponed : FixtureOutcome
    data object Cancelled : FixtureOutcome
    /** [winnerSide] is the side that did not forfeit; null for a double forfeit. */
    data class Forfeit(val winner: String?, val winnerSide: ScoreSide? = null) : FixtureOutcome
    /**
     * Scores are null when the result was recorded without them: each side's
     * sets won for a series, its points otherwise. [sets] holds one entry per
     * set only when points were recorded (a synced result has set winners only).
     */
    data class Final(
        val home: Int?,
        val away: Int?,
        val winner: ScoreSide?,
        val pending: Boolean,
        val sets: List<FixtureSetScore> = emptyList(),
    ) : FixtureOutcome
}

/** One set's points, home first, and who took it. */
data class FixtureSetScore(val home: Int, val away: Int, val winner: ScoreSide?)

data class LeagueFixture(
    val id: Id,
    val title: String,
    val startAt: Instant?,
    val endAt: Instant?,
    val homeName: String?,
    val awayName: String?,
    val locationName: String?,
    val isViewerBooked: Boolean,
    val outcome: FixtureOutcome,
    /** The session's own name, for a fixture without two sides. */
    val name: String? = null,
    /** The sides' badges, home first; null for a fixture without two sides. */
    val homeBadge: TeamBadgeSpec? = null,
    val awayBadge: TeamBadgeSpec? = null,
    /** The session's own `status` (`scheduled`, `cancelled`, `completed`…). */
    val sessionStatus: String = "scheduled",
    /** The viewer's place in one of the lineups, or null when they hold none. */
    val viewerEntry: FixtureRowAnswer? = null,
    /**
     * Each side's competitor id — a team's id for a team fixture, so a side's
     * lineup is the one whose `teamId` matches.
     */
    val homeId: Id? = null,
    val awayId: Id? = null,
) {
    /** The competitor id of one side. */
    fun competitorId(side: ScoreSide): Id? = if (side == ScoreSide.Home) homeId else awayId

    /**
     * A forfeit's mark for one side, in the score's place — "W" for the side
     * that showed up, "FF" for one that forfeited (both, for a double
     * forfeit). Null for any other outcome, as the shared league match-row rules say.
     */
    fun forfeitMark(side: ScoreSide): ForfeitMark? {
        val forfeit = outcome as? FixtureOutcome.Forfeit ?: return null
        return if (forfeit.winnerSide == side) ForfeitMark.Won else ForfeitMark.Forfeited
    }
}

/** What a forfeit puts where a side's score sits. */
enum class ForfeitMark { Won, Forfeited }

/**
 * The side a fixture's lines and match card lead with: a played match's
 * winner, or the side that did not forfeit. Null before play, for a draw
 * and for a double forfeit.
 */
val LeagueFixture.winningSide: ScoreSide?
    get() = when (val outcome = outcome) {
        is FixtureOutcome.Final -> outcome.winner
        is FixtureOutcome.Forfeit -> outcome.winnerSide
        else -> null
    }

/**
 * What sits between the two sides of a fixture's match card — "A fixture's
 * own page" in the shared league match-row rules. Only the centre
 * changes between an upcoming and a played fixture.
 */
sealed interface FixtureCardCenter {
    /** A played match with numbers: "2 – 1", the winner's at full weight. */
    data class Score(val home: Int, val away: Int, val winner: ScoreSide?) : FixtureCardCenter
    /** A forfeit's marks in the score's place: "W – FF", or "FF – FF". */
    data class Forfeit(val home: ForfeitMark, val away: ForfeitMark) : FixtureCardCenter
    /** A winner recorded with no score: a quiet dash; the caption says who won. */
    data class Decided(val winner: ScoreSide?) : FixtureCardCenter
    data object Postponed : FixtureCardCenter
    data object Cancelled : FixtureCardCenter
    /** Still to come: the day and the time, small. */
    data class Upcoming(val startAt: Instant) : FixtureCardCenter
    /** Still to come with no start time: a quiet dash. */
    data object Unscheduled : FixtureCardCenter

    /** The card says when the fixture starts, so the page's where card leaves the date out. */
    val showsStart: Boolean get() = this is Upcoming

    companion object {
        fun of(fixture: LeagueFixture): FixtureCardCenter = when (val outcome = fixture.outcome) {
            is FixtureOutcome.Forfeit -> Forfeit(
                fixture.forfeitMark(ScoreSide.Home) ?: ForfeitMark.Forfeited,
                fixture.forfeitMark(ScoreSide.Away) ?: ForfeitMark.Forfeited,
            )
            FixtureOutcome.Postponed -> Postponed
            FixtureOutcome.Cancelled -> Cancelled
            is FixtureOutcome.Final ->
                if (outcome.home != null && outcome.away != null) Score(outcome.home, outcome.away, outcome.winner)
                else Decided(outcome.winner)
            FixtureOutcome.Scheduled -> fixture.startAt?.let { Upcoming(it) } ?: Unscheduled
        }
    }
}

/**
 * The viewer's "are you playing?" for one fixture: what they said (null for
 * no answer yet), whether they may answer, and whether a captain recorded it
 * for them. The web's `viewerAnswer(session)` result.
 */
data class FixtureRowAnswer(val answer: FixtureAnswer?, val canRespond: Boolean, val relayed: Boolean)

/**
 * The answer a list row shows — the web's `viewerAnswer(session)`: null for a
 * fixture that has started (or has no start), one that is cancelled or
 * completed, and one where the viewer is in neither lineup. A row draws the
 * control only when the result's [FixtureRowAnswer.canRespond] holds.
 * Rules: the shared league match-row rules.
 */
fun LeagueFixture.rowAnswer(now: Instant): FixtureRowAnswer? {
    val start = startAt ?: return null
    if (!start.isAfter(now)) return null
    if (sessionStatus == "cancelled" || sessionStatus == "completed") return null
    return viewerEntry
}

/** The viewer's own entry in the first lineup that holds them — the side web reads first. */
internal fun viewerRowAnswer(lineups: List<LineupDto>): FixtureRowAnswer? =
    lineups.firstNotNullOfOrNull { side ->
        side.players.firstOrNull { it.isViewer }?.let { player ->
            FixtureRowAnswer(
                answer = FixtureAnswer.of(player.response?.status),
                canRespond = player.viewerCanRespond,
                relayed = player.response?.recordedBy != null,
            )
        }
    }

/**
 * A side's round badge: its abbreviation on its own colours, as `#rrggbb`.
 * [fill] and [ink] are null for a team that picked no colours, which draws
 * the neutral treatment rather than a colour nobody chose.
 */
data class TeamBadgeSpec(
    val label: String,
    val fill: String?,
    val ink: String?,
    /**
     * What a team that picked no colours is coloured from — its name, as the
     * web `Avatar` hashes it — so it is drawn in the same hashed colour as on
     * the web rather than a grey disc. Null falls back to [label].
     */
    val seed: String? = null,
) {
    /** No authored colours: drawn in the hashed backdrop, and no team colour to tint set bars with. */
    val isNeutral: Boolean get() = fill == null

    companion object {
        /** The badge for a match competitor: its abbreviation, else letters from its name. */
        internal fun of(competitor: CompetitorDto): TeamBadgeSpec {
            val fill = competitor.colors?.values?.firstOrNull { isHex(it) }
            val ink = (competitor.colors?.on ?: competitor.colors?.textColors?.firstOrNull())?.takeIf { fill != null && isHex(it) }
            val label = competitor.abbreviation?.trim()?.takeIf { it.isNotEmpty() }
                ?: competitor.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase()
            return TeamBadgeSpec(label, fill, ink, seed = competitor.name.takeIf { it.isNotBlank() })
        }

        private fun isHex(value: String) = value.removePrefix("#").let { it.length == 6 && it.all(Char::isLetterOrDigit) }
    }
}

data class FixtureDetail(
    val fixture: LeagueFixture,
    val leagueName: String?,
    val locationAddress: String?,
    val rules: ScoreSheetRules,
    val viewerCanReport: Boolean,
    val isPostponed: Boolean,
    val hasResult: Boolean,
    val disputeReason: String?,
    val rows: List<Pair<Int, Int>>,
    /** An open dispute is with the organizer: the result is under review. */
    val isDisputed: Boolean = false,
    /** A captain may contest a recorded result not already pending or under review. */
    val canDispute: Boolean = false,
    /** The sides the viewer may see, theirs first. */
    val lineups: List<FixtureLineup> = emptyList(),
    val substitutePolicy: SubstitutePolicy? = null,
) {
    fun substituteRoom(lineup: FixtureLineup): SubstituteRoom = SubstituteRoom.check(substitutePolicy, lineup.substituteCount)

    /** The lineup of one side, when the viewer may see it: the one whose team is that side's competitor. */
    fun lineupFor(side: ScoreSide): FixtureLineup? {
        val id = fixture.competitorId(side) ?: return null
        return lineups.firstOrNull { it.teamId == id }
    }
}

data class FixturePage(val fixtures: List<LeagueFixture>, val endCursor: String?, val hasNextPage: Boolean)

data class TeamSummary(
    val id: Id,
    val name: String,
    val playerCount: Int,
    val isCaptain: Boolean,
    val leagues: List<String>,
    /** The team's uploaded icon (`Team.icon`). */
    val imageUrl: String? = null,
)

data class TeamDetail(
    val id: Id,
    val name: String,
    val playerCount: Int,
    val isMember: Boolean,
    val isCaptain: Boolean,
    val members: List<Member>,
    val divisions: List<Division>,
    /** The team's uploaded icon (`Team.icon`). */
    val imageUrl: String? = null,
    /** The leagues the viewer captains this team in — what a hand-over offers. */
    val captainedLeagues: List<CaptainedLeague> = emptyList(),
    val branding: TeamBranding = TeamBranding(),
    /** The team's page on the web (`url.go`), where a captain updates the roster. */
    val pageUrl: String? = null,
) {
    /** [photoUrl] is the participant's `avatar`. */
    data class Member(
        val id: Id,
        val name: String,
        val role: String,
        val participantId: Id = Id(""),
        val photoUrl: String? = null,
        /** Set while the player is out. */
        val absence: TeamAbsence? = null,
        val isViewer: Boolean = false,
    )
    data class Division(
        val id: Id,
        val name: String,
        val leagueId: Id?,
        val leagueName: String?,
        val standings: List<Standing>,
        val standingsTable: StandingsTableSpec? = null,
        val seasonStart: LocalDate? = null,
        val seasonEnd: LocalDate? = null,
    )
    data class CaptainedLeague(val id: Id, val name: String)

    /** Their own availability, or anyone's for a captain — as on the web roster. */
    fun canSetAvailability(member: Member): Boolean = member.isViewer || isCaptain

    fun canHandOver(member: Member): Boolean = captainedLeagues.isNotEmpty() && !member.isViewer
}

enum class ForfeitSide(val wire: String) { Home("home"), Away("away"), Both("both") }

/** Outcome of a league entry. */
sealed interface LeagueEntryResult {
    data object Completed : LeagueEntryResult
    /**
     * Money is owed: present Stripe on [stripeAccountId] (a direct charge on
     * the business's account), then call [LeaguesRepository.completeEntry].
     */
    data class NeedsPayment(val clientSecret: String, val stripeAccountId: String?, val purchaseId: Id) : LeagueEntryResult
    data class Failed(val message: String) : LeagueEntryResult
}

internal object LeagueFormat {
    private val monthDay = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val monthDayYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    /** `2026-09-01`, or the full timestamp `startDate` actually returns, as that calendar day. */
    fun day(value: String?): LocalDate? = value?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** `Sep 1 – Nov 30, 2026`. */
    fun season(start: String?, end: String?): String? {
        val s = day(start) ?: return null
        val e = day(end) ?: return "Starts ${monthDayYear.format(s)}"
        return if (s.year == e.year) "${monthDay.format(s)} – ${monthDayYear.format(e)}"
        else "${monthDayYear.format(s)} – ${monthDayYear.format(e)}"
    }

    /** `sport.beachVolleyball` → `Beach Volleyball`. */
    fun sport(type: String?): String? {
        val raw = type?.substringAfterLast('.')?.takeIf { it.isNotEmpty() } ?: return null
        val words = raw.replace(Regex("([a-z])([A-Z])"), "$1 $2")
        return words.replaceFirstChar { it.uppercase() }
    }

    /** The first early tier that hasn't lapsed, or the base price. */
    fun currentPrice(base: Int?, tiers: List<PriceTierDto>, now: Instant = Instant.now()): Int? =
        tiers.filter { (it.until ?: Instant.MAX) > now }
            .minByOrNull { it.until ?: Instant.MAX }
            ?.priceCents ?: base
}

// endregion

// region Wire

@Serializable internal data class PriceTierDto(val priceCents: Int, @Contextual val until: Instant? = null, val label: String? = null)
@Serializable internal data class AllowedDto(val allowed: Boolean = false)
@Serializable internal data class RestrictionsDto(val teams: AllowedDto = AllowedDto(), val individuals: AllowedDto = AllowedDto())
@Serializable internal data class RegPriceDto(val team: Int? = null, val individual: Int? = null)
@Serializable internal data class DivisionRegistrationDto(
    val status: String = "closed",
    val restrictions: RestrictionsDto = RestrictionsDto(),
    /** Whether a full session lets people join a waitlist; selected by the schedule's rows. */
    val waitlist: RegistrationWaitlistDto? = null,
)
@Serializable internal data class RegistrationWaitlistDto(val enabled: Boolean = false)
@Serializable internal data class ActivityRegistrationDto(
    val status: String = "closed",
    val price: RegPriceDto? = null,
    val restrictions: RestrictionsDto = RestrictionsDto(),
    /** When sign-ups open. */
    val opensAt: RegistrationTimingDto? = null,
    /** When sign-ups close; after the season starts, only a set close still ahead lets late entries in. */
    val closesAt: RegistrationTimingDto? = null,
    /** `schedule` or `session`; read on the league's own page only. */
    val scope: String? = null,
)
@Serializable internal data class NamedRefDto(val id: Id, val name: String = "")
@Serializable internal data class CoverDto(val url: String? = null, val thumbhash: String? = null, val id: Id? = null)
@Serializable internal data class StandingTeamColorsDto(val primary: CompetitorColorsDto = CompetitorColorsDto())
@Serializable internal data class StandingTeamDto(
    val id: Id,
    val name: String = "",
    val icon: CoverDto? = null,
    val abbreviation: AbbreviationDto? = null,
    val colors: StandingTeamColorsDto? = null,
)
@Serializable internal data class StandingFormDto(
    val result: String,
    val sessionId: Id? = null,
    val opponent: NamedRefDto? = null,
    val setsFor: Int = 0,
    val setsAgainst: Int = 0,
    val scoreFor: Int = 0,
    val scoreAgainst: Int = 0,
    val forfeit: Boolean = false,
    @Contextual val playedAt: Instant? = null,
    val sets: List<StandingFormSetDto> = emptyList(),
) {
    fun toEntry(): StandingsFormEntry? = StandingsResult.fromWire(result)?.let {
        StandingsFormEntry(
            it, sessionId, opponent?.id, opponent?.name, setsFor, setsAgainst, scoreFor, scoreAgainst, forfeit, playedAt,
            sets.map { set -> StandingsFormSet(set.scored, set.conceded) },
        )
    }
}
@Serializable internal data class StandingFormSetDto(
    @kotlinx.serialization.SerialName("for") val scored: Int = 0,
    @kotlinx.serialization.SerialName("against") val conceded: Int = 0,
)
@Serializable internal data class StandingDto(
    val team: StandingTeamDto,
    val wins: Int = 0,
    val losses: Int = 0,
    val played: Int = 0,
    val rank: Int = 0,
    val draws: Int = 0,
    val forfeitWins: Int = 0,
    val forfeitLosses: Int = 0,
    val points: Int = 0,
    val setsWon: Int = 0,
    val setsLost: Int = 0,
    val scoreFor: Int = 0,
    val scoreAgainst: Int = 0,
    val form: List<StandingFormDto> = emptyList(),
)
@Serializable internal data class StandingsPointsDto(
    val win: Int = 0,
    val draw: Int = 0,
    val loss: Int = 0,
    val forfeitWin: Int = 0,
    val forfeitLoss: Int = 0,
)
@Serializable internal data class StandingsRulesDto(
    val points: StandingsPointsDto = StandingsPointsDto(),
    val tiebreakers: List<String> = emptyList(),
    val custom: Boolean = false,
)
@Serializable internal data class StandingsTableDto(
    val rules: StandingsRulesDto = StandingsRulesDto(),
    val columns: List<String> = emptyList(),
    val scoreUnit: String? = null,
) {
    fun toSpec() = StandingsTableSpec(
        // An enum value newer than this build is left out rather than failing the page.
        columns = columns.mapNotNull(StandingsColumn::fromWire),
        scoreUnit = StandingsScoreUnit.fromWire(scoreUnit),
        points = rules.points.let { StandingsPoints(it.win, it.draw, it.loss, it.forfeitWin, it.forfeitLoss) },
        tiebreakers = rules.tiebreakers.mapNotNull(StandingsTiebreaker::fromWire),
        custom = rules.custom,
    )
}

@Serializable internal data class BusinessLeaguesData(val business: BusinessLeaguesDto? = null)
@Serializable internal data class BusinessLeaguesDto(val id: Id, val leagues: LeagueConnDto = LeagueConnDto())
@Serializable internal data class LeagueConnDto(val nodes: List<LeagueNodeDto> = emptyList())
@Serializable internal data class LeagueNodeDto(
    val id: Id,
    val name: String,
    val type: String? = null,
    val description: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val coverImage: CoverDto? = null,
    val registration: ActivityRegistrationDto = ActivityRegistrationDto(),
    val divisions: List<DivisionLiteDto> = emptyList(),
    val availableLocations: List<NamedRefDto> = emptyList(),
)
@Serializable internal data class DivisionLiteDto(
    val id: Id,
    val isFull: Boolean = false,
    val isFullIndividuals: Boolean = false,
    val registration: DivisionRegistrationDto = DivisionRegistrationDto(),
)

@Serializable internal data class LeagueDetailsData(val me: MeTeamsLiteDto? = null, val activity: LeagueActivityDto? = null)
@Serializable internal data class MeTeamsLiteDto(val teams: List<TeamLiteDto> = emptyList())
@Serializable internal data class TeamLiteDto(val id: Id, val name: String, val playerCount: Int = 0, val divisions: List<IdOnlyDto> = emptyList())
@Serializable internal data class IdOnlyDto(val id: Id)
@Serializable internal data class LeagueBusinessDto(val id: Id, val handle: String? = null, val name: String? = null)
@Serializable internal data class LeagueActivityDto(
    val id: Id,
    val name: String,
    val type: String? = null,
    val description: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val coverImage: CoverDto? = null,
    val stripePublishableKey: String? = null,
    val business: LeagueBusinessDto? = null,
    val registration: ActivityRegistrationDto = ActivityRegistrationDto(),
    val teamRegistrationPriceTiers: List<PriceTierDto> = emptyList(),
    val individualRegistrationPriceTiers: List<PriceTierDto> = emptyList(),
    val availableLocations: List<NamedRefDto> = emptyList(),
    val registrationBlocks: List<RegistrationBlockWireDto> = emptyList(),
    val divisions: List<DivisionFullDto> = emptyList(),
    val standingsTable: StandingsTableDto? = null,
)
@Serializable internal data class DivisionFullDto(
    val id: Id,
    val name: String,
    val isFull: Boolean = false,
    val isFullIndividuals: Boolean = false,
    val registration: DivisionRegistrationDto = DivisionRegistrationDto(),
    val teams: List<NamedRefDto> = emptyList(),
    val standings: List<StandingDto> = emptyList(),
)

@Serializable internal data class MatchGameDto(val id: Id, val scoreUs: Int = 0, val scoreThem: Int = 0)
@Serializable internal data class MatchSetDto(val id: Id, val winner: String? = null, val games: List<MatchGameDto> = emptyList())
@Serializable internal data class DisputeDto(val resolved: Boolean = false, val reason: String? = null)
@Serializable internal data class MatchDto(
    val id: Id,
    val winner: String? = null,
    /** Played out level: a result with no [winner]. */
    val drawn: Boolean = false,
    val forfeitedBy: String? = null,
    @Contextual val postponedAt: Instant? = null,
    val reviewStatus: String = "none",
    val viewerCanReport: Boolean? = null,
    val dispute: DisputeDto? = null,
    val sets: List<MatchSetDto> = emptyList(),
    val homeCompetitor: CompetitorDto? = null,
    val awayCompetitor: CompetitorDto? = null,
    /** The fixture page reads every player; the schedule only the viewer's own answer. */
    val lineups: List<LineupDto> = emptyList(),
)

/** `TeamColorSet`, as much of it as a badge reads: the colours, the authored text colours, the resolved ink. */
@Serializable internal data class CompetitorColorsDto(
    val values: List<String> = emptyList(),
    val textColors: List<String> = emptyList(),
    val on: String? = null,
)

/** A match side: the team's id and name, and — where a row draws its badge — its abbreviation and colours. */
@Serializable internal data class CompetitorDto(
    val id: Id,
    val name: String = "",
    val abbreviation: String? = null,
    val colors: CompetitorColorsDto? = null,
)

@Serializable internal data class LeagueScheduleData(val activity: LeagueScheduleActivityDto? = null)
@Serializable internal data class LeagueScheduleActivityDto(val id: Id, val sessions: GraphQlPageConnection<FixtureNodeDto>)
@Serializable internal data class FixtureNodeDto(
    val id: Id,
    val name: String? = null,
    @Contextual val startAt: Instant? = null,
    @Contextual val endAt: Instant? = null,
    val status: String = "scheduled",
    val location: NamedRefDto? = null,
    val myBooking: IdOnlyDto? = null,
    val rules: RulesDto? = null,
    val match: MatchDto? = null,
)

@Serializable internal data class LeagueFixtureData(val session: FixtureSessionDto? = null)
@Serializable internal data class FixtureLocationDto(val id: Id, val name: String, val address: String? = null)
@Serializable internal data class PeriodRulesDto(val count: Int = 1, val kind: String? = null)
@Serializable internal data class RulesDto(
    val scoringFamily: String? = null,
    val winAt: Int? = null,
    val setCap: Int? = null,
    val fixedSetCount: Boolean? = null,
    val periodRules: PeriodRulesDto? = null,
)
@Serializable internal data class FixtureSessionDto(
    val id: Id,
    val name: String? = null,
    @Contextual val startAt: Instant? = null,
    @Contextual val endAt: Instant? = null,
    val status: String = "scheduled",
    val location: FixtureLocationDto? = null,
    val rules: RulesDto? = null,
    val activity: FixtureActivityDto? = null,
    val match: MatchDto? = null,
)

@Serializable internal data class MyTeamsData(val me: MyTeamsMeDto? = null)
@Serializable internal data class MyTeamsMeDto(val teams: List<MyTeamDto> = emptyList())
@Serializable internal data class RoleDto(val id: Id, val role: String = "regular")
@Serializable internal data class TeamActivityDto(
    val id: Id,
    val name: String,
    val business: LeagueBusinessDto? = null,
    /** Read by the team page's tables only. */
    val standingsTable: StandingsTableDto? = null,
    /** The season's first and last days, for the team page's season line. */
    val startDate: String? = null,
    val endDate: String? = null,
)
@Serializable internal data class TeamDivisionDto(val id: Id, val name: String, val activity: TeamActivityDto? = null)
@Serializable internal data class MyTeamDto(
    val id: Id,
    val name: String,
    val playerCount: Int = 0,
    val icon: CoverDto? = null,
    val viewerMember: RoleDto? = null,
    val divisions: List<TeamDivisionDto> = emptyList(),
)

@Serializable internal data class TeamDetailsData(val team: TeamDetailsDto? = null)
@Serializable internal data class MemberDto(
    val id: Id,
    val role: String = "regular",
    val status: String? = null,
    val participant: PersonDto,
    val availability: AvailabilityDto? = null,
)
@Serializable internal data class TeamStandingsDivisionDto(
    val id: Id,
    val name: String,
    val standings: List<StandingDto> = emptyList(),
    val activity: TeamActivityDto? = null,
)
@Serializable internal data class TeamDetailsDto(
    val id: Id,
    val name: String,
    val playerCount: Int = 0,
    val icon: CoverDto? = null,
    val abbreviation: AbbreviationDto? = null,
    val colors: TeamColorsDto? = null,
    val viewerMember: ViewerMemberDto? = null,
    val viewerCaptainOf: List<CaptainedDivisionDto> = emptyList(),
    val members: List<MemberDto> = emptyList(),
    val divisions: List<TeamStandingsDivisionDto> = emptyList(),
    val url: TeamUrlDto? = null,
)
@Serializable internal data class TeamUrlDto(val go: String? = null)

@Serializable internal data class CreateTeamData(val createTeam: CreateTeamPayload)
@Serializable internal data class CreateTeamPayload(val team: NamedRefDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class EntryPurchaseDto(
    val id: Id? = null,
    val status: String? = null,
    /** Read by the session checkout (`RegisterForActivity`, `CompleteCheckout`) for the booked view's chip. */
    val confirmationCode: String? = null,
    /** The order's receipt, for the booked payment card's View receipt; the session checkout asks. */
    val receipt: ReceiptUrlDto? = null,
    /** The bookings the order made, in item order; the session checkout asks, for a guest's just-booked row. */
    val bookings: List<EntryBookingDto> = emptyList(),
    /** The cards that paid; the session checkout's completion asks, for the booked payment card. */
    val cards: List<PaidCardDto> = emptyList(),
) {
    /** The receipt to open, once the order is no longer pending. */
    val receiptUrl: String? get() = receipt?.url?.takeIf { status != "pending" }

    /** Those bookings as the booked view reads them. */
    val checkoutBookings: List<CheckoutBooking> get() = bookings.map { CheckoutBooking(it.id, it.spot?.id, it.spot?.label) }
}
@Serializable internal data class EntryBookingDto(val id: Id, val spot: EntryBookingSpotDto? = null)
@Serializable internal data class EntryBookingSpotDto(val id: Id? = null, val label: String? = null)
@Serializable internal data class EntryCheckoutData(val checkout: EntryCheckoutPayload)
@Serializable internal data class EntryCheckoutPayload(
    val purchase: EntryPurchaseDto? = null,
    val checkoutSession: CheckoutDto? = null,
    /** `notEnoughPlaces` when a session checkout's places went before any charge. */
    val refusal: String? = null,
    val placesLeft: Int? = null,
    val errors: List<OperationError> = emptyList(),
)
@Serializable internal data class CompleteEntryData(val completePurchase: CompleteEntryPayload)
@Serializable internal data class CompleteEntryPayload(val purchase: EntryPurchaseDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class InviteDto(val id: Id, val token: String)
@Serializable internal data class CreateInviteData(val createTeamInvite: CreateInvitePayload)
@Serializable internal data class CreateInvitePayload(val teamInvite: InviteDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class ErrorsOnlyPayload(val errors: List<OperationError> = emptyList())
@Serializable internal data class MarketingConsentData(val setMyEmailMarketingConsent: ErrorsOnlyPayload)
@Serializable internal data class ReportScoreData(val reportMatchScore: ErrorsOnlyPayload)
@Serializable internal data class ReportForfeitData(val reportMatchForfeit: ErrorsOnlyPayload)
@Serializable internal data class ReportPostponedData(val reportMatchPostponed: ErrorsOnlyPayload)

/** `MatchSetInput`: one row of the score sheet, all rows sharing one timestamp. */
@Serializable data class MatchSetInput(
    @Contextual val startedAt: Instant,
    val winner: String?,
    val games: List<MatchGameInput>,
)
@Serializable data class MatchGameInput(
    @Contextual val startedAt: Instant,
    val scoreUs: Int,
    val scoreThem: Int,
    val winner: String?,
)

@Serializable private data class LeagueIdVars(val id: String)
@Serializable private data class LeagueHandleVars(val handle: String)
@Serializable private data class ScheduleFilterInput(val competitor: List<EntityRef>)
@Serializable private data class ScheduleVars(val id: String, val after: String?, val filter: ScheduleFilterInput?)
/** `icon` null (no picture picked) is left out by `explicitNulls = false`. */
@Serializable private data class TeamNameVars(val name: String, val icon: EntityRef? = null)
@Serializable private data class TeamRefVars(val team: EntityRef)
@Serializable private data class BusinessRefVars(val business: EntityRef)
@Serializable private data class PurchaseVars(val purchase: String)
@Serializable private data class EntryVars(
    val items: List<EntryItem>,
    val formData: List<FormDataEntry>? = null,
    val attribution: AttributionInput? = null,
    /** The held gift card's code, while it pays; null is left out. */
    val giftCardCode: String? = null,
)
@Serializable private data class EntryItem(val entry: LeagueEntryInput)
@Serializable private data class LeagueEntryInput(val division: Id, val team: TeamEntryInput? = null, val individual: Boolean? = null)
@Serializable private data class TeamEntryInput(val id: Id)
@Serializable private data class FormDataEntry(val key: String, val value: String)
@Serializable private data class ReportScoreVars(
    val session: EntityRef,
    val winner: String?,
    val sets: List<MatchSetInput>,
    val drawn: Boolean = false,
)
@Serializable private data class ReportForfeitVars(val session: EntityRef, val forfeitedBy: String)
@Serializable private data class ReportPostponedVars(val session: EntityRef, val postponed: Boolean)

// endregion

/** The league half of the data façade, beside [SessionsRepository]. */
class LeaguesRepository(
    private val client: GraphQlClient,
    private val webOrigin: String,
    /** The buyer's kept marketing touches, sent with each entry checkout ([AttributionStore.input]). */
    private val attribution: () -> AttributionInput? = { null },
) {

    suspend fun businessLeagues(handle: String): List<LeagueSummary> {
        val data: BusinessLeaguesData = client.execute(Doc.BUSINESS_LEAGUES_NAME, Doc.BUSINESS_LEAGUES, LeagueHandleVars(handle))
        return data.business?.leagues?.nodes.orEmpty()
            .map { node ->
                val availability = node.divisions.map {
                    DivisionAvailability.of(
                        it.registration.status,
                        it.registration.restrictions.teams.allowed,
                        it.registration.restrictions.individuals.allowed,
                        it.isFull,
                        it.isFullIndividuals,
                    )
                }
                LeagueSummary(
                    id = node.id,
                    name = node.name,
                    sport = LeagueFormat.sport(node.type),
                    season = LeagueFormat.season(node.startDate, node.endDate),
                    locationName = node.availableLocations.firstOrNull()?.name,
                    imageUrl = node.coverImage?.url,
                    state = availability.registrationState(),
                    fromPriceSubunits = listOfNotNull(node.registration.price?.team, node.registration.price?.individual).minOrNull(),
                    startDate = LeagueFormat.day(node.startDate),
                    endDate = LeagueFormat.day(node.endDate),
                    registrationOpensAt = SignUpsAlert.opensAt(node.registration.opensAt, node.startDate),
                )
            }
            // Open leagues first, as the web's list leads with what can be joined.
            .sortedBy { if (it.state == LeagueRegistrationState.Open) 0 else 1 }
    }

    suspend fun league(id: Id): LeagueDetail {
        val data: LeagueDetailsData = client.execute(Doc.LEAGUE_DETAILS_NAME, Doc.LEAGUE_DETAILS, LeagueIdVars(id.raw))
        val a = data.activity ?: error("This league isn’t available")
        val registrationClosesAt = SignUpsAlert.opensAt(a.registration.closesAt, a.startDate)
        val deadlinePassed = LeagueSignUpWindow.closed(LeagueFormat.day(a.startDate), registrationClosesAt, LocalDate.now(), Instant.now())
        return LeagueDetail(
            id = a.id,
            name = a.name,
            sport = LeagueFormat.sport(a.type),
            description = a.description,
            season = LeagueFormat.season(a.startDate, a.endDate),
            imageUrl = a.coverImage?.url,
            businessId = a.business?.id,
            businessName = a.business?.name,
            stripePublishableKey = a.stripePublishableKey,
            locationNames = a.availableLocations.map { it.name },
            teamPriceSubunits = LeagueFormat.currentPrice(a.registration.price?.team, a.teamRegistrationPriceTiers),
            individualPriceSubunits = LeagueFormat.currentPrice(a.registration.price?.individual, a.individualRegistrationPriceTiers),
            divisions = a.divisions.map { d ->
                LeagueDivision(
                    id = d.id,
                    name = d.name,
                    availability = LeagueSignUpWindow.division(
                        DivisionAvailability.of(
                            d.registration.status,
                            d.registration.restrictions.teams.allowed,
                            d.registration.restrictions.individuals.allowed,
                            d.isFull,
                            d.isFullIndividuals,
                        ),
                        deadlinePassed,
                    ),
                    teamIds = d.teams.map { it.id }.toSet(),
                    standings = d.standings.toStandings(),
                )
            },
            standingsTable = a.standingsTable?.toSpec(),
            viewerTeams = data.me?.teams.orEmpty().map { t ->
                LeagueTeamRef(t.id, t.name, t.playerCount, t.divisions.map { it.id }.toSet())
            },
            blocks = a.registrationBlocks.mapIndexedNotNull { index, block -> block.toFormBlock(index) },
            startDate = LeagueFormat.day(a.startDate),
            endDate = LeagueFormat.day(a.endDate),
            registrationOpensAt = SignUpsAlert.opensAt(a.registration.opensAt, a.startDate),
            registrationClosesAt = registrationClosesAt,
            registrationStatus = a.registration.status,
            registrationScope = a.registration.scope,
        )
    }

    suspend fun schedule(leagueId: Id, after: String?, team: Id?): FixturePage {
        val data: LeagueScheduleData = client.execute(
            Doc.LEAGUE_SCHEDULE_NAME,
            Doc.LEAGUE_SCHEDULE,
            ScheduleVars(leagueId.raw, after, team?.let { ScheduleFilterInput(listOf(EntityRef(it))) }),
        )
        val connection = data.activity?.sessions ?: return FixturePage(emptyList(), null, false)
        return FixturePage(
            fixtures = connection.nodes.map { node ->
                node.match.toFixture(
                    id = node.id,
                    name = node.name,
                    startAt = node.startAt,
                    endAt = node.endAt,
                    status = node.status,
                    locationName = node.location?.name,
                    booked = node.myBooking != null,
                    // The row's score adds up the way the fixture's own rules
                    // do: set wins for a series, points for a timed game.
                    shape = node.rules.toRules().shape,
                )
            },
            endCursor = connection.pageInfo.endCursor,
            hasNextPage = connection.pageInfo.hasNextPage,
        )
    }

    suspend fun fixture(id: Id): FixtureDetail {
        val data: LeagueFixtureData = client.execute(Doc.LEAGUE_FIXTURE_NAME, Doc.LEAGUE_FIXTURE, LeagueIdVars(id.raw))
        val s = data.session ?: error("This game isn’t available")
        val rules = s.rules.toRules()
        val match = s.match
        return FixtureDetail(
            fixture = match.toFixture(s.id, s.name, s.startAt, s.endAt, s.status, s.location?.name, false, rules.shape),
            leagueName = s.activity?.name,
            locationAddress = s.location?.address,
            rules = rules,
            viewerCanReport = match?.viewerCanReport ?: false,
            isPostponed = match?.postponedAt != null,
            hasResult = match?.winner != null || match?.forfeitedBy != null,
            disputeReason = match?.dispute?.takeUnless { it.resolved }?.reason,
            rows = match?.sets.orEmpty().map { set -> set.games.sumOf { it.scoreUs } to set.games.sumOf { it.scoreThem } },
            isDisputed = match?.dispute?.resolved == false || match?.reviewStatus == "disputed",
            canDispute = match?.viewerCanReport == true && match?.winner != null && match?.reviewStatus == "none",
            lineups = FixtureLineup.ordered(match?.lineups.orEmpty().map { it.toLineup() }),
            substitutePolicy = s.activity?.substitutePolicy?.toPolicy(),
        )
    }

    suspend fun myTeams(businessHandle: String?): List<TeamSummary> {
        val data: MyTeamsData = client.execute(Doc.MY_TEAMS_NAME, Doc.MY_TEAMS, EmptyVariables)
        return data.me?.teams.orEmpty().mapNotNull { team ->
            val divisions = team.divisions.filter { businessHandle == null || it.activity?.business?.handle == businessHandle }
            if (businessHandle != null && divisions.isEmpty()) return@mapNotNull null
            TeamSummary(
                id = team.id,
                name = team.name,
                playerCount = team.playerCount,
                isCaptain = team.viewerMember?.role == "captain",
                leagues = divisions.map { listOfNotNull(it.activity?.name, it.name).joinToString(" · ") },
                imageUrl = team.icon?.url,
            )
        }
    }

    suspend fun team(id: Id): TeamDetail {
        val data: TeamDetailsData = client.execute(Doc.TEAM_DETAILS_NAME, Doc.TEAM_DETAILS, LeagueIdVars(id.raw))
        val t = data.team ?: error("This team isn’t available")
        val roleOrder = mapOf("captain" to 0, "regular" to 1, "substitute" to 2)
        return TeamDetail(
            id = t.id,
            name = t.name,
            playerCount = t.playerCount,
            isMember = t.viewerMember != null,
            isCaptain = t.viewerCaptainOf.isNotEmpty() || t.viewerMember?.role == "captain",
            // Active members, captains first — the web roster's order.
            members = t.members
                .filter { it.status != "alumnus" }
                .sortedWith(compareBy({ roleOrder[it.role] ?: 3 }, { it.participant.name }))
                .map {
                    TeamDetail.Member(
                        id = it.id,
                        name = it.participant.name,
                        role = it.role,
                        participantId = it.participant.id,
                        photoUrl = it.participant.avatar?.url,
                        absence = it.availability.toAbsence(),
                        isViewer = it.participant.id == t.viewerMember?.participant?.id,
                    )
                },
            divisions = t.divisions.map { d ->
                TeamDetail.Division(
                    d.id,
                    d.name,
                    d.activity?.id,
                    d.activity?.name,
                    d.standings.toStandings(),
                    d.activity?.standingsTable?.toSpec(),
                    LeagueFormat.day(d.activity?.startDate),
                    LeagueFormat.day(d.activity?.endDate),
                )
            },
            imageUrl = t.icon?.url,
            pageUrl = t.url?.go,
            captainedLeagues = t.viewerCaptainOf.map { TeamDetail.CaptainedLeague(it.id, it.activity?.name ?: it.name) },
            branding = TeamBranding(
                icon = t.icon?.let { icon -> icon.id?.let { TeamIcon(it, icon.url) } },
                abbreviation = t.abbreviation?.display.orEmpty(),
                authoredAbbreviation = t.abbreviation?.authored,
                primary = t.colors?.primary?.values.orEmpty(),
                homeJersey = t.colors?.homeJersey?.values.orEmpty(),
                awayJersey = t.colors?.awayJersey?.values.orEmpty(),
            ),
        )
    }

    /** Drafts a team for a team entry, with its uploaded icon; the entry names an existing team. */
    suspend fun createTeam(name: String, icon: Id? = null): LeagueTeamRef {
        val data: CreateTeamData = client.execute(Doc.CREATE_TEAM_NAME, Doc.CREATE_TEAM, TeamNameVars(name, icon?.let { EntityRef(it) }))
        data.createTeam.errors.firstOrNull()?.let { throw OperationException(data.createTeam.errors) }
        val team = data.createTeam.team ?: error("Couldn’t create the team")
        return LeagueTeamRef(team.id, team.name, 1, emptySet())
    }

    /** The gift cards the signed-in viewer holds at [business] that can pay; empty signed out. */
    suspend fun heldGiftCards(business: Id): List<HeldGiftCard> = client.heldGiftCards(business)

    /**
     * Enters a team (or, with no team, a free agent) into [division]. [giftCardCode] pays first, up
     * to its balance; the card takes the rest.
     */
    suspend fun enter(division: Id, team: Id?, formData: List<Pair<String, String>>?, giftCardCode: String? = null): LeagueEntryResult {
        val entry = if (team != null) LeagueEntryInput(division, team = TeamEntryInput(team))
        else LeagueEntryInput(division, individual = true)
        val data: EntryCheckoutData = client.execute(
            Doc.ENTRY_CHECKOUT_NAME,
            Doc.ENTRY_CHECKOUT,
            EntryVars(
                listOf(EntryItem(entry)),
                formData?.map { FormDataEntry(it.first, it.second) },
                attribution(),
                giftCardCode?.takeIf { it.isNotBlank() },
            ),
        )
        val payload = data.checkout
        payload.errors.firstOrNull()?.let { return LeagueEntryResult.Failed(it.message) }
        // No server message: the view model shows its localized fallback.
        val purchaseId = payload.purchase?.id ?: return LeagueEntryResult.Failed("")
        val session = payload.checkoutSession ?: return LeagueEntryResult.Completed
        return LeagueEntryResult.NeedsPayment(session.clientSecret, session.stripeAccountId, purchaseId)
    }

    /** Fulfils a paid entry once Stripe has confirmed the payment. */
    suspend fun completeEntry(purchaseId: Id) {
        val data: CompleteEntryData = client.execute(Doc.COMPLETE_ENTRY_NAME, Doc.COMPLETE_ENTRY, PurchaseVars(purchaseId.raw))
        if (data.completePurchase.errors.isNotEmpty()) throw OperationException(data.completePurchase.errors)
    }

    suspend fun grantMarketingConsent(business: Id) {
        client.execute<BusinessRefVars, MarketingConsentData>(
            Doc.MARKETING_CONSENT_NAME, Doc.MARKETING_CONSENT, BusinessRefVars(EntityRef(business)),
        )
    }

    /** A shareable invite link: the web's `/teams/invite/<token>` page. */
    suspend fun createInviteLink(team: Id): String {
        val data: CreateInviteData = client.execute(Doc.CREATE_INVITE_NAME, Doc.CREATE_INVITE, TeamRefVars(EntityRef(team)))
        if (data.createTeamInvite.errors.isNotEmpty()) throw OperationException(data.createTeamInvite.errors)
        val token = data.createTeamInvite.teamInvite?.token ?: error("Couldn’t create an invite")
        return "${webOrigin.trimEnd('/')}/teams/invite/$token"
    }

    suspend fun reportScore(fixture: Id, sheet: ScoreSheet) {
        val (winner, sets) = sheet.payload() ?: error("Enter a score that decides the match")
        val data: ReportScoreData = client.execute(
            Doc.REPORT_SCORE_NAME, Doc.REPORT_SCORE,
            // A null winner is a played-out draw.
            ReportScoreVars(EntityRef(fixture), winner?.wire, sets, drawn = winner == null),
        )
        if (data.reportMatchScore.errors.isNotEmpty()) throw OperationException(data.reportMatchScore.errors)
    }

    suspend fun reportForfeit(fixture: Id, side: ForfeitSide) {
        val data: ReportForfeitData = client.execute(
            Doc.REPORT_FORFEIT_NAME, Doc.REPORT_FORFEIT, ReportForfeitVars(EntityRef(fixture), side.wire),
        )
        if (data.reportMatchForfeit.errors.isNotEmpty()) throw OperationException(data.reportMatchForfeit.errors)
    }

    suspend fun setPostponed(fixture: Id, postponed: Boolean) {
        val data: ReportPostponedData = client.execute(
            Doc.REPORT_POSTPONED_NAME, Doc.REPORT_POSTPONED, ReportPostponedVars(EntityRef(fixture), postponed),
        )
        if (data.reportMatchPostponed.errors.isNotEmpty()) throw OperationException(data.reportMatchPostponed.errors)
    }

    // region Team community

    /** The invite a link names, or null when the token matches none. */
    suspend fun teamInvite(token: String): TeamInvite? {
        val data: TeamInviteData = client.execute(Doc.TEAM_INVITE_NAME, Doc.TEAM_INVITE, TeamInviteTokenVars(token))
        return data.toInvite()
    }

    /** Joins the invite's team; returns it. */
    suspend fun acceptInvite(token: String): Pair<Id, String>? {
        val data: AcceptInviteData = client.execute(Doc.ACCEPT_INVITE_NAME, Doc.ACCEPT_INVITE, TeamInviteTokenVars(token))
        if (data.acceptTeamInvite.errors.isNotEmpty()) throw OperationException(data.acceptTeamInvite.errors)
        return data.acceptTeamInvite.team?.let { it.id to it.name }
    }

    /** Answers a fixture — the viewer's own when [participant] is null. */
    suspend fun respond(fixture: Id, answer: FixtureAnswer, participant: Id?) {
        val data: RecordResponseData = client.execute(
            Doc.RECORD_RESPONSE_NAME,
            Doc.RECORD_RESPONSE,
            RecordResponseVars(EntityRef(fixture), answer.wire, participant?.let { EntityRef(it) }),
        )
        if (data.recordFixtureResponse.errors.isNotEmpty()) throw OperationException(data.recordFixtureResponse.errors)
    }

    suspend fun addSubstitute(fixture: Id, team: Id, name: String, email: String?) {
        val data: AddSubstituteData = client.execute(
            Doc.ADD_SUBSTITUTE_NAME,
            Doc.ADD_SUBSTITUTE,
            AddSubstituteVars(EntityRef(fixture), EntityRef(team), MatchSubstituteInput(name, email)),
        )
        if (data.addMatchSubstitute.errors.isNotEmpty()) throw OperationException(data.addMatchSubstitute.errors)
    }

    suspend fun removeSubstitute(booking: Id) {
        val data: RemoveSubstituteData = client.execute(
            Doc.REMOVE_SUBSTITUTE_NAME, Doc.REMOVE_SUBSTITUTE, BookingRefVars(EntityRef(booking)),
        )
        if (data.removeMatchSubstitute.errors.isNotEmpty()) throw OperationException(data.removeMatchSubstitute.errors)
    }

    /**
     * Contests the recorded result: `reason` is the captain's own words (may be
     * empty when `sets` carries a corrected scoreline), `sets` null for a
     * complaint a scoreline can't express.
     */
    suspend fun dispute(fixture: Id, reason: String, sets: List<MatchSetInput>? = null) {
        val data: DisputeMatchData = client.execute(
            Doc.DISPUTE_MATCH_NAME, Doc.DISPUTE_MATCH, DisputeVars(EntityRef(fixture), reason, sets),
        )
        if (data.disputeMatch.errors.isNotEmpty()) throw OperationException(data.disputeMatch.errors)
    }

    /** Marks [participant] out (with the details) or available (clearing them). */
    suspend fun setAvailability(team: Id, participant: Id, out: Boolean, reason: String?, note: String?, expectedReturn: LocalDate?) {
        val data: SetAvailabilityData = client.execute(
            Doc.SET_AVAILABILITY_NAME,
            Doc.SET_AVAILABILITY,
            SetAvailabilityVars(
                team = EntityRef(team),
                participant = EntityRef(participant),
                status = if (out) "out" else "available",
                reason = if (out) reason else null,
                note = if (out) note?.trim()?.takeIf { it.isNotEmpty() } else null,
                expectedReturn = if (out) expectedReturn?.toString() else null,
            ),
        )
        if (data.setTeamMemberAvailability.errors.isNotEmpty()) throw OperationException(data.setTeamMemberAvailability.errors)
    }

    suspend fun transferCaptaincy(team: Id, divisions: List<Id>, participant: Id) {
        val data: TransferCaptaincyData = client.execute(
            Doc.TRANSFER_CAPTAINCY_NAME,
            Doc.TRANSFER_CAPTAINCY,
            TransferCaptaincyVars(EntityRef(team), divisions.map { EntityRef(it) }, EntityRef(participant)),
        )
        if (data.transferTeamCaptaincy.errors.isNotEmpty()) throw OperationException(data.transferTeamCaptaincy.errors)
    }

    /**
     * A captain's branding, in one call — it is one design decision. [icon] is
     * sent only when it changed (the web's `iconInput()`): a new upload, or
     * [TeamIconChange.Remove], so a colours edit never rewrites the icon.
     */
    suspend fun updateBranding(
        team: Id,
        abbreviation: String,
        primary: List<String>,
        homeJersey: List<String>,
        awayJersey: List<String>,
        icon: TeamIconChange = TeamIconChange.Unchanged,
    ) {
        val data: UpdateTeamData = client.execute(
            Doc.UPDATE_TEAM_NAME,
            Doc.UPDATE_TEAM,
            UpdateTeamVars(team.raw, abbreviation.trim(), TeamColorsInput(primary, homeJersey, awayJersey), icon),
        )
        if (data.updateTeam.errors.isNotEmpty()) throw OperationException(data.updateTeam.errors)
        if (data.updateTeam.team == null) error("That branding could not be saved")
    }

    // endregion

    private fun RulesDto?.toRules() = ScoreSheetRules(
        scoringFamily = this?.scoringFamily,
        winAt = this?.winAt,
        setCap = this?.setCap,
        periodCount = this?.periodRules?.count,
        periodKind = this?.periodRules?.kind,
        fixedSetCount = this?.fixedSetCount,
    )

    /** An older server sends no rank: the row's place stands in. */
    private fun List<StandingDto>.toStandings() = mapIndexed { index, it ->
        Standing(
            teamId = it.team.id,
            teamName = it.team.name,
            wins = it.wins,
            losses = it.losses,
            played = it.played,
            rank = it.rank.takeIf { rank -> rank > 0 } ?: (index + 1),
            draws = it.draws,
            forfeitWins = it.forfeitWins,
            forfeitLosses = it.forfeitLosses,
            points = it.points,
            setsWon = it.setsWon,
            setsLost = it.setsLost,
            scoreFor = it.scoreFor,
            scoreAgainst = it.scoreAgainst,
            form = it.form.mapNotNull(StandingFormDto::toEntry),
            badge = TeamBadgeSpec.of(CompetitorDto(it.team.id, it.team.name, it.team.abbreviation?.display, it.team.colors?.primary)),
            iconUrl = it.team.icon?.url,
        )
    }

    private fun MatchDto?.toFixture(
        id: Id,
        name: String?,
        startAt: Instant?,
        endAt: Instant?,
        status: String,
        locationName: String?,
        booked: Boolean,
        shape: ScoreSheetShape,
    ): LeagueFixture {
        val home = this?.homeCompetitor?.name
        val away = this?.awayCompetitor?.name
        return LeagueFixture(
            id = id,
            title = if (home != null && away != null) "$home vs $away" else name ?: "Game",
            startAt = startAt,
            endAt = endAt,
            homeName = home,
            awayName = away,
            locationName = locationName,
            isViewerBooked = booked,
            outcome = outcome(status, shape),
            name = name,
            homeBadge = this?.homeCompetitor?.let(TeamBadgeSpec::of),
            awayBadge = this?.awayCompetitor?.let(TeamBadgeSpec::of),
            sessionStatus = status,
            viewerEntry = viewerRowAnswer(this?.lineups.orEmpty()),
            homeId = this?.homeCompetitor?.id,
            awayId = this?.awayCompetitor?.id,
        )
    }

    private fun MatchDto?.outcome(status: String, shape: ScoreSheetShape): FixtureOutcome =
        fixtureOutcome(this, status, shape)
}

private fun scoreSide(wire: String?): ScoreSide? = when (wire) {
    "us" -> ScoreSide.Home
    "them" -> ScoreSide.Away
    else -> null
}

/**
 * A fixture's state from its match, as the list row and the fixture page read
 * it. Rules and test vectors: the shared league match-row rules.
 *
 * State precedence: forfeit, postponed, cancelled, then played (a winner) or
 * not played. A series ([shape] `Sets` and more than one set) numbers each
 * side's sets won, a set's winner being its own `winner` or whoever scored more
 * in it; anything else numbers the points over every game. Set chips only for
 * a series whose every set has a game: one game's points, or several games won.
 */
internal fun fixtureOutcome(match: MatchDto?, status: String, shape: ScoreSheetShape): FixtureOutcome {
    match?.forfeitedBy?.let { forfeited ->
        return when (forfeited) {
            "home" -> FixtureOutcome.Forfeit(match.awayCompetitor?.name, ScoreSide.Away)
            "away" -> FixtureOutcome.Forfeit(match.homeCompetitor?.name, ScoreSide.Home)
            else -> FixtureOutcome.Forfeit(null, null)
        }
    }
    if (match?.postponedAt != null) return FixtureOutcome.Postponed
    if (status == "cancelled") return FixtureOutcome.Cancelled
    // A draw is a final result with no winner; no winner and no draw is unplayed.
    if (match == null || (match.winner == null && !match.drawn)) return FixtureOutcome.Scheduled
    val winner = scoreSide(match.winner)
    val sets = match.sets
    val series = shape == ScoreSheetShape.Sets && sets.size > 1
    val setWinners = sets.map { set ->
        val us = set.games.sumOf { it.scoreUs }
        val them = set.games.sumOf { it.scoreThem }
        scoreSide(set.winner) ?: when {
            us > them -> ScoreSide.Home
            them > us -> ScoreSide.Away
            else -> null
        }
    }
    val home: Int
    val away: Int
    if (series) {
        home = setWinners.count { it == ScoreSide.Home }
        away = setWinners.count { it == ScoreSide.Away }
    } else {
        home = sets.sumOf { set -> set.games.sumOf { it.scoreUs } }
        away = sets.sumOf { set -> set.games.sumOf { it.scoreThem } }
    }
    val chips = if (series && sets.all { it.games.isNotEmpty() }) {
        sets.mapIndexed { index, set ->
            val game = set.games.singleOrNull()
            if (game != null) {
                FixtureSetScore(game.scoreUs, game.scoreThem, setWinners[index])
            } else {
                FixtureSetScore(
                    set.games.count { it.scoreUs > it.scoreThem },
                    set.games.count { it.scoreThem > it.scoreUs },
                    setWinners[index],
                )
            }
        }
    } else {
        emptyList()
    }
    // A series reads its sets won even without games; points need a game, so
    // a decided match never reads 0–0.
    val scored = if (series) true else sets.any { it.games.isNotEmpty() }
    return FixtureOutcome.Final(
        home = home.takeIf { scored },
        away = away.takeIf { scored },
        winner = winner,
        pending = match.reviewStatus == "pending",
        sets = chips,
    )
}

@Serializable internal object EmptyVariables
