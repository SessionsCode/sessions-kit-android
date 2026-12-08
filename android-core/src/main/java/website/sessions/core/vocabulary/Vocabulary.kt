package website.sessions.core.vocabulary

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import website.sessions.core.R

/** What a single scheduled occurrence is called. */
enum class SessionTerm {
    Session, Class, Appointment, Game, Showtime;

    val term: VocabularyTerm get() = VocabularyTerm.valueOf(name)
}

/** Every term id `strings_vocabulary.xml` can word. */
enum class VocabularyTerm {
    Session, Class, Appointment, Game, Showtime,
    Staff, Instructor, Practitioner, Coach, Performer,
    Participant, Client, Player, TicketHolder,
    Activity, Production, Registration, Ticket, Spot, Seat, Person, Guest,
}

/**
 * The business's domain vocabulary — the nouns the buyer chrome uses where a
 * generic "Session" would read as foreign to the vertical: a yoga studio's
 * classes, a clinic's appointments, a league's games, a theatre's showtimes.
 *
 * A port of the web's `resolveBusinessVocabulary`
 * (the web's vocabulary): resolved once per business from its
 * declared `structures` and `activityTypes`, provided through
 * [LocalVocabulary], and worded from `strings_vocabulary.xml`, generated from
 * the web's translations so every client says the same word.
 */
data class Vocabulary(
    val session: SessionTerm,
    val staff: VocabularyTerm,
    val participant: VocabularyTerm,
    val activity: VocabularyTerm,
    val registration: VocabularyTerm,
    val spot: VocabularyTerm,
    val admission: VocabularyTerm,
) {
    /**
     * The term the buyer's account schedule speaks in — the web's `BusinessPublicAccountModel`
     * rule: a game is a session there, since its empty state opens the schedule, not a leagues list.
     */
    val accountTerm: SessionTerm get() = if (session == SessionTerm.Game) SessionTerm.Session else session

    /**
     * A performance business, whose buyers hold tickets, not booked sessions: its home card,
     * schedule filter and booked page say tickets where a studio's say sessions.
     */
    val saysTickets: Boolean get() = session == SessionTerm.Showtime

    companion object {
        /** Sessions / Staff / Participants — the unpersonalized fallback. */
        val General = Vocabulary(
            session = SessionTerm.Session,
            staff = VocabularyTerm.Staff,
            participant = VocabularyTerm.Participant,
            activity = VocabularyTerm.Activity,
            registration = VocabularyTerm.Registration,
            spot = VocabularyTerm.Spot,
            admission = VocabularyTerm.Person,
        )

        /**
         * A whole business's vocabulary from its `Business.structures` and
         * `Business.activityTypes`. A business mixing structures gets the
         * generic "Session"; an all-performance business gets showtimes.
         */
        fun resolve(structures: List<String>?, activityTypes: List<String>?): Vocabulary {
            val types = activityTypes.orEmpty()
            val sessionTerms = structures.orEmpty().map { SESSION_BY_STRUCTURE[it] ?: SessionTerm.Session }.toSet()
            val session = sessionTerms.singleOrNull() ?: SessionTerm.Session

            if (types.isNotEmpty() && types.all { it in PERFORMANCE }) {
                return Vocabulary(
                    session = SessionTerm.Showtime,
                    staff = VocabularyTerm.Performer,
                    participant = VocabularyTerm.TicketHolder,
                    activity = VocabularyTerm.Production,
                    registration = VocabularyTerm.Ticket,
                    spot = VocabularyTerm.Seat,
                    admission = VocabularyTerm.Ticket,
                )
            }

            val categories = types.map(::category).toSet()
            val allHealth = categories == setOf(Category.Health)
            val allCoached = categories.isNotEmpty() && categories.all { it in COACHED }

            var staff = when (session) {
                SessionTerm.Class -> VocabularyTerm.Instructor
                SessionTerm.Appointment -> VocabularyTerm.Practitioner
                SessionTerm.Game -> VocabularyTerm.Coach
                else -> VocabularyTerm.Staff
            }
            if (allHealth && staff != VocabularyTerm.Coach) {
                staff = VocabularyTerm.Practitioner
            } else if (allCoached && staff != VocabularyTerm.Staff) {
                staff = VocabularyTerm.Coach
            }
            val participant = when {
                session == SessionTerm.Game -> VocabularyTerm.Player
                staff == VocabularyTerm.Practitioner -> VocabularyTerm.Client
                else -> VocabularyTerm.Participant
            }
            return Vocabulary(
                session = session,
                staff = staff,
                participant = participant,
                activity = if (session == SessionTerm.Class) VocabularyTerm.Class else VocabularyTerm.Activity,
                registration = VocabularyTerm.Registration,
                spot = VocabularyTerm.Spot,
                // A game takes players. A class admits people, even a coached one
                // (a boxing class is a room of people working out); a coached sport
                // booked any other way (a court, a private lesson) keeps players.
                // A business that runs any classes admits people business-wide.
                // Mirrors the web's `resolveTerms`.
                admission = if (participant == VocabularyTerm.Player || (allCoached && SessionTerm.Class !in sessionTerms)) {
                    VocabularyTerm.Player
                } else {
                    VocabularyTerm.Person
                },
            )
        }

        private val SESSION_BY_STRUCTURE = mapOf(
            "class" to SessionTerm.Class,
            // Drop-in bookings and 1:1 appointments are both appointment-shaped.
            "booking" to SessionTerm.Appointment,
            "appointment" to SessionTerm.Appointment,
            "league" to SessionTerm.Game,
            "session" to SessionTerm.Session,
            "other" to SessionTerm.Session,
        )

        private enum class Category { Team, Racket, Combat, Health, Other }

        private val COACHED = setOf(Category.Team, Category.Racket, Category.Combat)

        // The few activity-type categories the resolver reads, from the web's
        // the web's ACTIVITY_DEFINITIONS.
        private val TEAM = setOf(
            "football.american", "football.australian", "baseball", "basketball", "volleyball.beach", "bowling",
            "cricket", "curling", "handball", "hockey", "lacrosse", "rugby", "soccer", "softball", "ultimate",
            "volleyball", "water_polo",
        )
        private val RACKET = setOf(
            "badminton", "tennis.paddle", "pickleball", "racquetball", "squash", "tennis.table", "tennis",
        )
        private val COMBAT = setOf(
            "boxing", "fencing", "judo", "karate", "kickboxing", "martial_arts", "martial_arts.mixed", "wrestling",
        )
        /**
         * Whether booking an activity of this type is *called* getting tickets
         * ("Get tickets"): only a performance sells tickets. An activity with no
         * type keeps the ticket words its price list earns. The web's
         * `activitySaysTickets`.
         */
        fun activitySaysTickets(type: String?): Boolean = type == null || type in PERFORMANCE

        /**
         * Whether an activity of this type is a performance — a production with a poster. Unlike
         * [activitySaysTickets], an activity with no type is not one. The web's
         * `isPerformanceActivityType`.
         */
        fun activityIsPerformance(type: String?): Boolean = type in PERFORMANCE

        private val HEALTH = setOf(
            "health.physical_therapy", "health.chiropractic", "health.massage", "health.aesthetics",
            "health.acupuncture", "health.nutrition",
        )
        private val PERFORMANCE = setOf(
            "performance.theater", "performance.musical", "performance.opera", "performance.dance",
            "performance.concert", "performance.comedy", "performance.improv", "film.screening", "other.performance",
        )

        private fun category(type: String): Category = when (type) {
            in TEAM -> Category.Team
            in RACKET -> Category.Racket
            in COMBAT -> Category.Combat
            in HEALTH -> Category.Health
            else -> Category.Other
        }
    }
}

/** The current business's vocabulary; [Vocabulary.General] until one loads. */
val LocalVocabulary = staticCompositionLocalOf { Vocabulary.General }

/**
 * The vocabulary's words, from `strings_vocabulary.xml`. Every function takes
 * [Resources] so view models can word things too; composables reach for
 * [vocabularyText].
 */
class VocabularyText(private val resources: Resources, val vocabulary: Vocabulary) {
    private val session get() = vocabulary.session

    /** "Class" / "Classes" — title-cased, for headings and labels. */
    fun name(term: VocabularyTerm, plural: Boolean): String = resources.getString(VocabularyResources.term(term, plural))

    /** "class" / "classes" — cased for the middle of a sentence. */
    fun inSentence(term: VocabularyTerm, plural: Boolean): String =
        name(term, plural).lowercase(resources.configuration.locales[0])

    /** "Classes" — this business's sessions, title-cased. */
    val sessionsName: String get() = name(session.term, plural = true)

    private val sessionsInSentence get() = inSentence(session.term, plural = true)

    // region Challenges
    /** "5 classes" — a challenge goal on a home-block card. */
    fun challengeCount(count: Int): String = plural(VocabularyResources.count(session), count, count)

    /** "2 classes to go", or "2 classes to go · rank 3". */
    fun challengeToGo(count: Int, rank: Int? = null): String =
        if (rank != null) plural(VocabularyResources.toGoRanked(session), count, count, rank)
        else plural(VocabularyResources.toGo(session), count, count)

    /** "5 classes to complete". */
    fun challengeJoinGoal(count: Int): String = plural(VocabularyResources.joinGoal(session), count, count)

    /** "7 classes" — a leaderboard row's tally. */
    fun challengeLeaderboardCount(count: Int): String = plural(VocabularyResources.leaderboardCount(session), count, count)

    /** "No classes attended — be the first on the board" */
    val challengeLeaderboardEmpty: String get() = resources.getString(VocabularyResources.leaderboardEmpty(session))

    /** "classes" — the caption under the goal stat. */
    val challengeStatCaption: String get() = resources.getString(VocabularyResources.statCaption(session))

    /** "Completed · 5 of 5 classes". */
    fun challengeSelfCardDetail(completed: Int, goal: Int): String =
        plural(VocabularyResources.selfCardDetail(session), goal, completed, goal)

    /** "3 of 10 classes". */
    fun challengeSelfCardProgress(completed: Int, goal: Int): String =
        plural(VocabularyResources.selfCardProgress(session), goal, minOf(completed, goal), goal)

    /** "You attended all 5 classes in October Streak." */
    fun challengeCelebrationDetail(challengeName: String, goal: Int): String =
        plural(VocabularyResources.celebrationDetail(session), goal, challengeName, goal)
    // endregion

    // region Schedule
    /** "No classes on this day". */
    val scheduleNoneOnDay: String get() = resources.getString(R.string.vocab_schedule_no_sessions_on_day, sessionsInSentence)

    /** "No classes match your filters on this day". */
    val scheduleNoMatchOnDay: String get() = resources.getString(R.string.vocab_schedule_no_matching_on_day, sessionsInSentence)

    /** "No classes match your filters this week". */
    val scheduleNoMatchThisWeek: String get() = resources.getString(R.string.vocab_schedule_no_matching_this_week, sessionsInSentence)

    /** "No classes match your filters this month". */
    val scheduleNoMatchThisMonth: String get() = resources.getString(R.string.vocab_schedule_no_matching_this_month, sessionsInSentence)

    /** "New classes will appear here". */
    val scheduleEmptyHint: String get() = resources.getString(R.string.vocab_schedule_empty_hint, sessionsInSentence)

    /** "No classes match your filters" — worded per term so French and Spanish agree. */
    val scheduleNoMatching: String get() = resources.getString(VocabularyResources.noMatching(session))

    /** "No upcoming classes". */
    val scheduleNoneUpcoming: String get() = resources.getString(VocabularyResources.noneUpcoming(session))
    // endregion

    // region Account
    private val accountTerm get() = vocabulary.accountTerm

    /** "No upcoming tickets" — the account schedule with nothing ahead. */
    val accountEmptyHeading: String get() = resources.getString(VocabularyResources.emptyHeading(accountTerm))

    /** "Tickets you buy will appear here". */
    val accountEmptySubheading: String get() = resources.getString(VocabularyResources.emptySubheading(accountTerm))

    /** "Get tickets" — the empty state's way to the schedule. */
    val accountEmptyAction: String get() = resources.getString(VocabularyResources.emptyAction(accountTerm))

    /** "No past tickets" — the account schedule's Past with nothing in it. */
    val accountEmptyPastHeading: String get() = resources.getString(VocabularyResources.emptyPastHeading(accountTerm))
    // endregion

    // region Products
    /** "10 classes" — a pass's allowance. */
    fun productSessionCount(count: Int): String = plural(VocabularyResources.productCount(session), count, count)

    /** "4 classes per month"; [period] is the already-worded cycle ("month", "2 weeks"). */
    fun productSessionsPerPeriod(count: Int, period: String): String =
        plural(VocabularyResources.productPerPeriod(session), count, count, period)

    /** "Unlimited classes". */
    val productUnlimitedSessions: String get() = resources.getString(VocabularyResources.productUnlimited(session))

    /** "$22/class". */
    fun productPerSessionPrice(price: String): String =
        resources.getString(R.string.vocab_products_per_session_price, price, inSentence(session.term, false))
    // endregion

    private fun plural(id: Int, count: Int, vararg args: Any): String = resources.getQuantityString(id, count, *args)
}

/** The current business's [VocabularyText]. */
@Composable
@ReadOnlyComposable
fun vocabularyText(): VocabularyText = VocabularyText(LocalContext.current.resources, LocalVocabulary.current)
