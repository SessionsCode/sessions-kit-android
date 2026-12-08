package website.sessions.buyer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.DayOfWeek
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import website.sessions.core.model.Id

/** Whether a goal counts per week or per calendar month. */
enum class GoalCadence { Week, Month }

/**
 * The buyer's own attendance goal at one business — "3 classes per week" —
 * kept on this device, as the web keeps it in the browser (`savedGoal.ts`).
 */
data class AttendanceGoal(val count: Int, val cadence: GoalCadence) {
    companion object {
        /** A goal tops out at one a day for a month: the web's `MAX_GOAL_COUNT`. */
        const val MAX_COUNT = 31

        /** Where the editor starts when they have no goal yet. */
        const val DEFAULT_COUNT = 3
    }
}

/** One of their places here, for counting a goal's period. */
data class GoalPlace(val id: Id, val status: String, val startAt: Instant)

/**
 * How many confirmed places fall in the goal's current period — this
 * Monday-start week, or this calendar month, in the business's [zone]. Each
 * booking counts once. The web's `countInGoalPeriod`.
 */
fun countInGoalPeriod(places: List<GoalPlace>, cadence: GoalCadence, zone: ZoneId, now: Instant = Instant.now()): Int {
    val today = now.atZone(zone).toLocalDate()
    val (start, end) = when (cadence) {
        GoalCadence.Week -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusDays(6) }
        GoalCadence.Month -> YearMonth.from(today).let { it.atDay(1) to it.atEndOfMonth() }
    }
    return places
        .filter { it.status == "confirmed" }
        .filter { place -> place.startAt.atZone(zone).toLocalDate().let { !it.isBefore(start) && !it.isAfter(end) } }
        .distinctBy { it.id }
        .size
}

/** Their goals, one per signed-in person and business, on this device. */
class AttendanceGoalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(userId: Id, businessId: Id): AttendanceGoal? = decode(prefs.getString(key(userId, businessId), null))

    fun write(userId: Id, businessId: Id, goal: AttendanceGoal?) {
        prefs.edit().apply {
            if (goal == null) remove(key(userId, businessId)) else putString(key(userId, businessId), encode(goal))
        }.apply()
        revision.value += 1
    }

    companion object {
        private const val PREFS = "sessions_attendance_goals"

        /**
         * Bumped on every save, so each card showing a goal (Home's, the
         * account page's) reads it again.
         */
        val revision = MutableStateFlow(0)

        private fun key(userId: Id, businessId: Id) = "$userId:$businessId"

        /** "3:week" / "8:month". */
        internal fun encode(goal: AttendanceGoal): String =
            "${goal.count}:${if (goal.cadence == GoalCadence.Month) "month" else "week"}"

        internal fun decode(raw: String?): AttendanceGoal? {
            val parts = raw?.split(":") ?: return null
            val count = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val cadence = if (parts.getOrNull(1) == "month") GoalCadence.Month else GoalCadence.Week
            return AttendanceGoal(minOf(count, AttendanceGoal.MAX_COUNT), cadence)
        }
    }
}
