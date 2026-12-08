package website.sessions.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * A membership's hold ("freeze"), as `Entitlement.hold { from until }` reads
 * it — the public part both the buyer apps and the Business app see. The twin
 * of the web's hold lines (`AccountPurchaseDetailsPage`, `MembershipHoldSheet`)
 * and the iPhone apps' hold model.
 *
 * [until] is exclusive: a hold through March 14 ends at the start of March 15,
 * so the last day on hold is the day before. It is null for a hold mirrored
 * from the platform a studio is moving off, which lasts until that platform
 * lifts it.
 */
data class MembershipHold(val from: Instant, val until: Instant?) {
    /** Not started yet: still to come, so cancelling it is "Cancel hold", not "Resume". */
    fun isScheduled(now: Instant = Instant.now()): Boolean = from.isAfter(now)

    /** The last moment on hold, for a formatter that takes an instant; null when open-ended. */
    val lastMoment: Instant? get() = until?.minusMillis(1)

    /** The last whole day on hold in [zone]; null when open-ended. */
    fun lastDay(zone: ZoneId): LocalDate? = lastMoment?.atZone(zone)?.toLocalDate()

    /** The line a buyer sees in place of "Renews …". */
    fun buyerLine(now: Instant = Instant.now()): Line = when {
        until == null -> Line.OnHold
        isScheduled(now) -> Line.Scheduled(from, lastMoment!!)
        else -> Line.OnHoldUntil(lastMoment!!)
    }

    sealed interface Line {
        /** "On hold": open-ended. */
        data object OnHold : Line

        /** "On hold until <last day>". */
        data class OnHoldUntil(val lastDay: Instant) : Line

        /** "On hold from <first day> to <last day>". */
        data class Scheduled(val from: Instant, val lastDay: Instant) : Line
    }

    companion object {
        /** Midnight at the start of [day] in [zone]: a hold's `from`. */
        fun start(day: LocalDate, zone: ZoneId): Instant = day.atStartOfDay(zone).toInstant()

        /**
         * The exclusive `until` for a hold whose last day is [lastDay]: the
         * midnight that starts the following day in [zone].
         */
        fun exclusiveUntil(lastDay: LocalDate, zone: ZoneId): Instant = start(lastDay.plusDays(1), zone)

        /** Whole days from [first] to [last], both included; null when [last] is before [first]. */
        fun days(first: LocalDate, last: LocalDate): Int? =
            (ChronoUnit.DAYS.between(first, last) + 1).takeIf { it > 0 }?.toInt()
    }
}
