package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import website.sessions.core.model.Id
import java.time.format.TextStyle
import java.util.Locale

/** `AvailabilityAlertKind`. */
object AlertKinds {
    const val SESSIONS = "sessionsOpen"
    const val SIGN_UPS = "signUpsOpen"
}

/** One of the viewer's alerts on the Account → Alerts list. */
data class MyAlert(
    val alert: AvailabilityAlert,
    val businessId: Id?,
    val businessName: String?,
    /** The alert's activity is a league, which the app opens on its league screen. */
    val isLeague: Boolean,
) {
    val id get() = alert.id
    val isPaused get() = alert.status == "paused"
    val isSent get() = alert.status == "sent"

    /** Update needs something to update against: its activity, or the staff member it follows. */
    val canUpdate get() = !isSent && (alert.activityId != null || alert.staff != null)
}

/** The words [describeAlert] is put together from — the web's `components.availabilityAlert.describe`. */
class AlertWords(
    val signUps: String,
    val sessions: String,
    val sessionsOn: (days: String) -> String,
    val morning: String,
    val afternoon: String,
    val evening: String,
    val between: (from: String, until: String) -> String,
    val after: (from: String) -> String,
    val before: (until: String) -> String,
    val withStaff: (name: String) -> String,
    /** "Tuesdays", "les mardis", "los martes". */
    val weekday: (day: String) -> String,
    /** "Tuesdays and Thursdays". */
    val list: (List<String>) -> String,
    /** A minute of the day on the viewer's clock. */
    val clock: (minutes: Int) -> String,
)

/** The quick windows the alert sheet offers, as minutes after midnight (the web's `TIME_PRESETS`). */
private const val AFTERNOON_START = 12 * 60
private const val EVENING_START = 18 * 60
private val WEEKDAYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")

/**
 * What an alert waits for, as one line: "When sign-ups open", "New sessions on
 * Tuesdays · Evenings · with Ana Ruiz". A port of the web's `describeAlert`.
 */
fun describeAlert(alert: AvailabilityAlert, words: AlertWords): String {
    if (alert.kind == AlertKinds.SIGN_UPS) return words.signUps
    val days = WEEKDAYS.filter { it in alert.daysOfWeek }
    val parts = mutableListOf(
        if (days.isEmpty() || days.size == WEEKDAYS.size) words.sessions
        else words.sessionsOn(words.list(days.map(words.weekday))),
    )
    describeTimeOfDay(alert.from, alert.until, words)?.let { parts += it }
    if (alert.staff != null && alert.activityId != null) parts += words.withStaff(alert.staff.name)
    return parts.joinToString(" · ")
}

/** "Evenings" for a preset window, else "5:00 PM – 9:00 PM", "After 5:00 PM", "Before 12:00 PM"; null for any time. */
fun describeTimeOfDay(from: Int?, until: Int?, words: AlertWords): String? = when {
    from == null && until == null -> null
    from == null && until == AFTERNOON_START -> words.morning
    from == AFTERNOON_START && until == EVENING_START -> words.afternoon
    from == EVENING_START && until == null -> words.evening
    from != null && until != null -> words.between(words.clock(from), words.clock(until))
    from != null -> words.after(words.clock(from))
    else -> words.before(words.clock(until!!))
}

/** A weekday as a habit — the web's `weekdayHabit`: "Tuesdays", "les mardis", "los sábados". */
fun weekdayHabit(day: String, locale: Locale): String {
    val name = DayOfWeek.valueOf(day.uppercase(Locale.ROOT)).getDisplayName(TextStyle.FULL, locale)
    return when (locale.language) {
        "en" -> "${name}s"
        "fr" -> "les ${name}s"
        "es" -> if (name.endsWith("s")) "los $name" else "los ${name}s"
        else -> name
    }
}

/** `RegistrationTiming`: a fixed instant, or an offset before the season starts. */
@Serializable internal data class RegistrationTimingDto(
    @Contextual val fixed: Instant? = null,
    val beforeStart: RegistrationOffsetDto? = null,
)

@Serializable internal data class RegistrationOffsetDto(val minutes: Int? = null, val hours: Int? = null, val days: Int? = null)

/** "Notify me when sign-ups open" on a league — the web's `PublicLeagueSheetModel.signUpsAlertOffered`. */
object SignUpsAlert {
    /**
     * When sign-ups open: a fixed instant as it is, an offset taken off the
     * season's start. A bare date is that day's midnight in [zone] (the
     * viewer's), so a Toronto viewer's Nov 1 never reads as Oct 31. Null when
     * unset or there is no start to anchor to.
     */
    internal fun opensAt(timing: RegistrationTimingDto?, seasonStart: String?, zone: ZoneId = ZoneId.systemDefault()): Instant? {
        timing ?: return null
        timing.fixed?.let { return it }
        val offset = timing.beforeStart ?: return null
        val start = parseStart(seasonStart, zone) ?: return null
        val minutes = (offset.days ?: 0) * 1440L + (offset.hours ?: 0) * 60L + (offset.minutes ?: 0)
        return start.minusSeconds(minutes * 60)
    }

    /**
     * The server's `activitySignUpsOpenNow` rule, which refuses the alert
     * otherwise: only on an activity booked as a whole (`schedule` scope), and
     * only while its sign-ups aren't open now — closed, or marked open with
     * the opening still ahead.
     */
    fun offered(scope: String?, opensAt: Instant?, registrationStatus: String?, now: Instant = Instant.now()): Boolean =
        scope != "session" && (registrationStatus == "closed" || (opensAt != null && opensAt.isAfter(now)))

    private fun parseStart(value: String?, zone: ZoneId): Instant? {
        value ?: return null
        if (value.length == 10) return runCatching { LocalDate.parse(value).atStartOfDay(zone).toInstant() }.getOrNull()
        return runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: runCatching { Instant.parse(value) }.getOrNull()
    }
}
