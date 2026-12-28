package website.sessions.core.design

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import website.sessions.core.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

// A schedule's rows by week, then by day — the list layout's sections, each
// week under a header pinned while its days scroll. The twin of
// `ScheduleWeeks.swift` in swift-core's SessionsDesignSystem.

/** One week of a schedule list: its first day (the locale's first weekday) and its days with something on. */
data class ScheduleWeek<T>(val start: LocalDate, val days: List<Day<T>>) {
    data class Day<T>(val date: LocalDate, val items: List<T>)

    /** How many items the week holds, for its header's count. */
    val count: Int get() = days.sumOf { it.items.size }

    companion object {
        /**
         * [items] by week and day, in the order given: pass them soonest first for
         * what's coming, latest first for what's past. An item with no date is left out.
         */
        fun <T> group(
            items: List<T>,
            date: (T) -> Instant?,
            zone: ZoneId = ZoneId.systemDefault(),
            firstDay: DayOfWeek = scheduleFirstDayOfWeek(Locale.getDefault()),
        ): List<ScheduleWeek<T>> {
            val weeks = mutableListOf<ScheduleWeek<T>>()
            var weekStart: LocalDate? = null
            var days = mutableListOf<Day<T>>()
            var dayStart: LocalDate? = null
            var dayItems = mutableListOf<T>()

            fun closeDay() {
                val start = dayStart
                if (start != null && dayItems.isNotEmpty()) days.add(Day(start, dayItems))
                dayItems = mutableListOf()
            }
            fun closeWeek() {
                closeDay()
                val start = weekStart
                if (start != null && days.isNotEmpty()) weeks.add(ScheduleWeek(start, days))
                days = mutableListOf()
            }

            for (item in items) {
                val day = date(item)?.atZone(zone)?.toLocalDate() ?: continue
                val week = scheduleWeekStart(day, firstDay)
                if (week != weekStart) {
                    closeWeek()
                    weekStart = week
                    dayStart = day
                } else if (day != dayStart) {
                    closeDay()
                    dayStart = day
                }
                dayItems.add(item)
            }
            closeWeek()
            return weeks
        }
    }
}

/**
 * The first day of the week for the app's language, as web and iPhone pick it: from
 * the language's likely region ("fr" → France → Monday, "en" → US → Sunday), not the
 * device region, so one business's week reads the same on every client.
 */
fun scheduleFirstDayOfWeek(locale: Locale): DayOfWeek {
    val language = locale.language.ifEmpty { return WeekFields.of(locale).firstDayOfWeek }
    return try {
        val likely = android.icu.util.ULocale.addLikelySubtags(android.icu.util.ULocale(language))
        WeekFields.of(likely.toLocale()).firstDayOfWeek
    } catch (_: Throwable) {
        // Plain JVM unit tests have no android.icu.
        WeekFields.of(locale).firstDayOfWeek
    }
}

/** The first day of [day]'s week, on the locale's [firstDay]. */
fun scheduleWeekStart(day: LocalDate, firstDay: DayOfWeek = scheduleFirstDayOfWeek(Locale.getDefault())): LocalDate =
    day.with(TemporalAdjusters.previousOrSame(firstDay))

/** Which week [start] is to [today]'s: 0 this week, 1 next, −1 last. */
internal fun scheduleWeekOffset(start: LocalDate, today: LocalDate, firstDay: DayOfWeek): Long =
    ChronoUnit.WEEKS.between(scheduleWeekStart(today, firstDay), scheduleWeekStart(start, firstDay))

/** "Dec 7 – 13", or "Dec 28 – Jan 3" across a month — and across a year. */
fun scheduleWeekRange(start: LocalDate, locale: Locale = Locale.getDefault()): String {
    val end = start.plusDays(6)
    // Across a new year ICU names both years ("27 déc. 2026 – 2 janv. 2027"), which overruns the
    // week list's end pill and says nothing a week needs: each end in the locale's own month and
    // day instead, "27 déc. – 2 janv.", as the web's range reads.
    if (end.year != start.year) {
        val format = DateTimeFormatter.ofPattern(scheduleBestPattern(locale, "MMMd"), locale)
        return "${start.format(format)} – ${end.format(format)}"
    }
    // The locale's own interval form: "Dec 7 – 13", "7–13 déc.", "7–13 dic", and across a month
    // "Dec 28 – Jan 3" — order, separator and digits from ICU, never stitched by hand.
    val zone = java.time.ZoneId.systemDefault()
    val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
    val to = start.plusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
    return android.icu.text.DateIntervalFormat
        .getInstance("MMMd", android.icu.util.ULocale.forLocale(locale))
        .format(android.icu.util.DateInterval(from, to))
}

/** A short weekday for a narrow column, in capitals, without the trailing dot fr and es put on it ("LUN" not "LUN."). */
fun scheduleWeekdayCaps(name: String, locale: Locale): String = name.trimEnd('.').uppercase(locale)

/**
 * A formatted date as a heading: its first letter capitalised, as fr and es write a heading
 * ("Vendredi 11 décembre"), which `java.time` leaves lowercase ("vendredi 11 décembre").
 */
fun scheduleHeadingCase(text: String, locale: Locale): String =
    text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

/** The locale's own order for a date skeleton ("EEEEMMMMd" → "Tuesday, December 15"). */
internal fun scheduleBestPattern(locale: Locale, skeleton: String): String =
    android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)

/** The words for a week: "This week", "Next week", "Last week", else its dates. */
@Composable
fun scheduleWeekTitle(start: LocalDate, today: LocalDate = LocalDate.now()): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val firstDay = remember(locale) { scheduleFirstDayOfWeek(locale) }
    return when (scheduleWeekOffset(start, today, firstDay)) {
        0L -> stringResource(R.string.design_schedule_week_this)
        1L -> stringResource(R.string.design_schedule_week_next)
        -1L -> stringResource(R.string.design_schedule_week_last)
        else -> scheduleWeekRange(start, locale)
    }
}

/**
 * A week's header in a schedule list, pinned under the bar while its days scroll by: the week's
 * name, its dates beside a named week, and how many sessions it holds in an accent pill — on the
 * screen's own background, a touch translucent, so the rows read as passing under it.
 */
@Composable
fun ScheduleWeekHeader(start: LocalDate, count: Int?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val title = scheduleWeekTitle(start)
    val range = scheduleWeekRange(start, locale)
    val countLabel = count?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.design_schedule_week_count, it, it) }
    Row(
        modifier
            .fillMaxWidth()
            .background(brand.surfaceSecondaryBackground.copy(alpha = 0.94f))
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
            .clearAndSetSemantics {
                heading()
                contentDescription = listOfNotNull(title, range.takeIf { it != title }, countLabel).joinToString(", ")
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, maxLines = 1)
        if (range != title) {
            Spacer(Modifier.width(Spacing.sm))
            Text(range, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
        }
        Spacer(Modifier.weight(1f).width(Spacing.sm))
        if (count != null && count > 0) {
            Text(
                "$count",
                style = SessionsType.captionStrong.copy(fontFeatureSettings = "tnum"),
                color = brand.accentText,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(brand.accent.copy(alpha = 0.14f))
                    .padding(horizontal = Spacing.sm, vertical = 2.dp),
            )
        }
    }
}

/**
 * A day's heading inside a week: "Tuesday, December 15", with Today in a filled accent pill or
 * Tomorrow in the accent.
 */
@Composable
fun ScheduleWeekDayHeading(date: LocalDate, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val text = remember(date, locale) { scheduleHeadingCase(date.format(DateTimeFormatter.ofPattern(scheduleBestPattern(locale, "EEEEMMMMd"), locale)), locale) }
    Row(
        modifier.semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(text, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        when (date) {
            today -> Text(
                stringResource(R.string.design_schedule_today),
                style = SessionsType.captionStrong,
                color = brand.accentOn,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(brand.accent)
                    .padding(horizontal = Spacing.sm, vertical = 2.dp),
            )
            today.plusDays(1) -> Text(
                stringResource(R.string.design_schedule_tomorrow),
                style = SessionsType.captionStrong,
                color = brand.accentText,
            )
            else -> Unit
        }
    }
}

/**
 * [weeks] as a list's sections: each week's [ScheduleWeekHeader] pinned (a sticky header) while
 * its days scroll, each day a [ScheduleWeekDayHeading] over [day] — the host draws a day's items
 * (the schedule's divided day card). Keys start with [keyPrefix], so two runs of weeks (upcoming
 * and past) can share one list. [count] overrides a week's header count, for a list that draws
 * one of its items elsewhere (Go's Up next card) but still counts it in its week.
 */
@OptIn(ExperimentalFoundationApi::class)
fun <T> LazyListScope.scheduleWeekSections(
    weeks: List<ScheduleWeek<T>>,
    keyPrefix: String,
    count: (ScheduleWeek<T>) -> Int = { it.count },
    day: @Composable (ScheduleWeek.Day<T>) -> Unit,
) {
    weeks.forEach { week ->
        stickyHeader(key = "$keyPrefix-week-${week.start}", contentType = "schedule-week-header") {
            ScheduleWeekHeader(week.start, count(week))
        }
        week.days.forEachIndexed { index, weekDay ->
            item(key = "$keyPrefix-day-${weekDay.date}", contentType = "schedule-week-day") {
                androidx.compose.foundation.layout.Column(
                    Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .padding(horizontal = Spacing.lg)
                        .padding(top = if (index == 0) Spacing.sm else Spacing.xl, bottom = if (index == week.days.lastIndex) Spacing.xl else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    ScheduleWeekDayHeading(weekDay.date)
                    day(weekDay)
                }
            }
        }
    }
}
