package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** The schedule calendar's days: the same rules as iPhone's `ScheduleCalendar`. */
class ScheduleCalendarTest {
    private val today = LocalDate.of(2026, 11, 23)
    private val november = monthOf(today)

    @Test fun todayWhenSomethingIsBookedOnIt() {
        assertEquals(today, defaultScheduleDay(november, today, setOf(LocalDate.of(2026, 11, 2), today)))
    }

    @Test fun nextBookedDayFromToday() {
        val booked = setOf(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 27))
        assertEquals(LocalDate.of(2026, 11, 27), defaultScheduleDay(november, today, booked))
    }

    @Test fun todayWhenNothingLiesAhead() {
        assertEquals(today, defaultScheduleDay(november, today, setOf(LocalDate.of(2026, 11, 2))))
    }

    @Test fun anotherMonthStartsFromItsFirstDay() {
        val december = monthOf(LocalDate.of(2026, 12, 10))
        assertEquals(LocalDate.of(2026, 12, 4), defaultScheduleDay(december, today, setOf(LocalDate.of(2026, 12, 4))))
        assertEquals(LocalDate.of(2026, 12, 1), defaultScheduleDay(december, today, emptySet()))
    }

    @Test fun aWeekPicksTheSameWay() {
        val week = weekOf(today, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 11, 26), defaultScheduleDay(week, today, setOf(LocalDate.of(2026, 11, 26))))
        assertEquals(today, defaultScheduleDay(week, today, emptySet()))
        val next = weekOf(today.plusWeeks(1), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 11, 30), defaultScheduleDay(next, today, emptySet()))
    }

    // The week list (`ScheduleWeekAgenda`): the web's `weekAgenda.test.ts` cases.
    private val thisWeek = weekOf(today, DayOfWeek.MONDAY) // Mon Nov 23 – Sun Nov 29

    @Test fun weekListStartsOnTheNearestDayWithSessionsFromToday() {
        val on = setOf(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 27))
        val wednesday = LocalDate.of(2026, 11, 25)
        assertEquals(LocalDate.of(2026, 11, 27), weekAgendaStart(thisWeek, wednesday) { it in on })
        assertEquals(LocalDate.of(2026, 11, 24), weekAgendaStart(thisWeek, today) { it in on })
    }

    @Test fun weekListWithNothingOnStartsOnToday() {
        assertEquals(LocalDate.of(2026, 11, 25), weekAgendaStart(thisWeek, LocalDate.of(2026, 11, 25)) { false })
    }

    @Test fun anotherWeekListStartsOnItsFirstDayWithSessions() {
        val next = weekOf(today.plusWeeks(1), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 12, 2), weekAgendaStart(next, today) { it == LocalDate.of(2026, 12, 2) })
        assertEquals(LocalDate.of(2026, 11, 30), weekAgendaStart(next, today) { false })
        // A week gone by starts on its first day with something on too.
        val last = weekOf(today.minusWeeks(1), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 11, 18), weekAgendaStart(last, today) { it == LocalDate.of(2026, 11, 18) })
    }

    @Test fun weekListRunsFromItsStartAndReachesBackToATappedDay() {
        val start = LocalDate.of(2026, 11, 26)
        assertEquals((26..29).map { LocalDate.of(2026, 11, it) }, weekAgendaDays(thisWeek, start, null))
        assertEquals((24..29).map { LocalDate.of(2026, 11, it) }, weekAgendaDays(thisWeek, start, LocalDate.of(2026, 11, 24)))
        // A later day, or one outside the week, leaves the start where it is.
        assertEquals(4, weekAgendaDays(thisWeek, start, LocalDate.of(2026, 11, 28)).size)
        assertEquals(4, weekAgendaDays(thisWeek, start, LocalDate.of(2026, 11, 10)).size)
        assertEquals(thisWeek, weekAgendaDays(thisWeek, null, null))
    }

    @Test fun aTapBeforeTheListLandsOnItsFirstDayUnlessSomethingIsOn() {
        val start = LocalDate.of(2026, 11, 26)
        assertEquals(start, weekAgendaTapTarget(LocalDate.of(2026, 11, 24), start, hasEntries = false))
        assertEquals(LocalDate.of(2026, 11, 24), weekAgendaTapTarget(LocalDate.of(2026, 11, 24), start, hasEntries = true))
        assertEquals(LocalDate.of(2026, 11, 28), weekAgendaTapTarget(LocalDate.of(2026, 11, 28), start, hasEntries = false))
    }

    @Test fun weekStartsOnTheLocalesFirstDay() {
        assertEquals(LocalDate.of(2026, 11, 22), weekOf(today, DayOfWeek.SUNDAY).first())
        assertEquals(LocalDate.of(2026, 11, 23), weekOf(today, DayOfWeek.MONDAY).first())
        assertEquals(7, weekOf(today, DayOfWeek.MONDAY).size)
    }
}

/** A ThumbHash's average colour, read from its header as thumbhash.js does. */
class ThumbHashTest {
    @Test fun midGreyHeaderIsGrey() {
        // l = 63/63, p = q = 0 (raw 31.5 rounds to 32: a hair off zero), no alpha.
        val header = 63 or (32 shl 6) or (32 shl 12)
        val bytes = byteArrayOf(header.toByte(), (header shr 8).toByte(), (header shr 16).toByte(), 0, 0, 0)
        val color = ThumbHash.averageColor(bytes)!!
        assertEquals(1f, color.alpha, 0.001f)
        assertEquals(color.red, color.green, 0.05f)
        assertEquals(color.green, color.blue, 0.05f)
    }

    @Test fun tooShortIsNull() {
        assertEquals(null, ThumbHash.averageColor(byteArrayOf(1, 2)))
    }

    @Test fun anAllZeroHashIsNoColour() {
        // An upload with no hash comes back "AAAAAAA=": not a blue picture.
        assertEquals(null, ThumbHash.averageColor(ByteArray(6)))
    }
}
