package website.sessions.buyer.ui.schedule

import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import website.sessions.buyer.data.StaffRef
import website.sessions.buyer.data.ViewerBooking

/**
 * Part of the day a session starts in, as the web's schedule filter buckets it
 * (`timeOfDayForLocalTime` in `@sessions-internal/internals`): morning from 5:00, afternoon from
 * 12:00, evening from 18:00 — and anything before 5:00 is the evening before's late class.
 */
enum class TimeOfDay {
    Morning, Afternoon, Evening;

    companion object {
        fun of(instant: Instant, zone: ZoneId): TimeOfDay {
            val hour = instant.atZone(zone).hour
            return when {
                hour in 5 until 12 -> Morning
                hour in 12 until 18 -> Afternoon
                else -> Evening
            }
        }
    }
}

/** The schedule's Booking filter: every session, only the viewer's, or only the ones they aren't in. */
enum class BookingFilter {
    Any, Booked, NotBooked;

    fun matches(booking: ViewerBooking?): Boolean = when (this) {
        Any -> true
        Booked -> booking.holdsPlace
        NotBooked -> !booking.holdsPlace
    }
}

/** The viewer holds or is queued for a place: booked, checked in, waitlisted or offered one. */
private val ViewerBooking?.holdsPlace: Boolean
    get() = this != null && !status.equals("cancelled", ignoreCase = true)

/**
 * The schedule's search, as the web's: the class's name (the session's own, then its activity's)
 * or any of its instructors', ignoring case and accents. A blank search matches everything.
 */
fun scheduleSearchMatches(search: String, title: String, activityName: String?, instructors: List<StaffRef>): Boolean {
    val needle = search.trim().folded()
    if (needle.isEmpty()) return true
    return listOfNotNull(title, activityName).plus(instructors.map { it.name })
        .any { it.folded().contains(needle) }
}

private fun String.folded(): String =
    java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/**
 * A search to open the business's Schedule on, set when the account schedule's Booked switch is
 * turned off (the same search, over every session) and consumed by [ScheduleScreen].
 */
object PendingScheduleSearch {
    val text = MutableStateFlow<String?>(null)
}
