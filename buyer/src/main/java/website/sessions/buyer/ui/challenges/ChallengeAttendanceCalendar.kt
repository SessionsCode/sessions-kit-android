package website.sessions.buyer.ui.challenges

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.vocabulary.vocabularyText
import website.sessions.buyer.R
import website.sessions.buyer.data.ChallengeAttendance
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/*
 * The member's own attendance on a challenge, drawn over its window — a port of
 * the web's `challengeCalendarLayout`
 * and `ChallengeActivityCalendar`, the twin of iOS `ChallengeAttendanceCalendar`.
 * Days are `YYYY-MM-DD` in the business's zone, read as plain dates.
 */

/** How densely the calendar is drawn — by the window's length, never by how much was attended. */
enum class ChallengeCalendarDensity { Weeks, Months, Year }

data class ChallengeCalendarCell(
    val date: LocalDate,
    val sessionCount: Int,
    /** Inside the challenge's window; padding days are drawn as paper. */
    val inWindow: Boolean,
    /** After today — the room still to come. */
    val upcoming: Boolean,
    val isToday: Boolean,
    /** Share of the window's busiest day (floored at two), or null for an empty day. */
    val intensity: Double?,
) {
    val attended: Boolean get() = sessionCount > 0

    /** The six-step ramp the web paints in (q1…q5, full), or null for none. */
    val step: Int?
        get() {
            val value = intensity ?: return null
            if (!value.isFinite() || value <= 0) return null
            return when {
                value >= 1 -> 5
                value >= 0.8 -> 4
                value >= 0.6 -> 3
                value >= 0.4 -> 2
                value >= 0.2 -> 1
                else -> 0
            }
        }
}

data class ChallengeCalendarMonth(val month: YearMonth, val cells: List<ChallengeCalendarCell?>)

data class ChallengeCalendarLayout(
    val density: ChallengeCalendarDensity,
    /** Monday-first weeks, for [ChallengeCalendarDensity.Weeks] and [ChallengeCalendarDensity.Year]. */
    val weeks: List<List<ChallengeCalendarCell>>,
    /** One grid per month, for [ChallengeCalendarDensity.Months]. */
    val months: List<ChallengeCalendarMonth>,
    val activeDayCount: Int,
) {
    companion object {
        const val MAX_WEEKS_DAYS = 35
        const val MAX_MONTHS_DAYS = 186

        /** Attending once a day is what attending looks like; scaling against two keeps it mid-ramp. */
        const val INTENSITY_SCALE_FLOOR = 2

        /**
         * Lays [attendance] out over its window. The whole window is drawn, past
         * today included; an attended day outside it widens the grid.
         */
        fun of(attendance: ChallengeAttendance): ChallengeCalendarLayout? {
            val start = parse(attendance.start) ?: return null
            val end = (parse(attendance.end) ?: start).let { if (it < start) start else it }
            val today = parse(attendance.today) ?: start
            val byDate = attendance.days
                .filter { it.sessionCount > 0 }
                .mapNotNull { day -> parse(day.date)?.let { it to day.sessionCount } }
                .toMap()
            val first = (byDate.keys + start).min()
            val last = (byDate.keys + end).max()
            val scale = maxOf(byDate.values.maxOrNull() ?: 0, INTENSITY_SCALE_FLOOR).toDouble()

            fun cell(date: LocalDate): ChallengeCalendarCell {
                val attended = byDate[date] ?: 0
                return ChallengeCalendarCell(
                    date = date,
                    sessionCount = attended,
                    inWindow = date in start..end,
                    upcoming = date > today,
                    isToday = date == today,
                    intensity = if (attended == 0) null else minOf(attended / scale, 1.0),
                )
            }

            val days = ChronoUnit.DAYS.between(first, last) + 1
            return if (days in (MAX_WEEKS_DAYS + 1)..MAX_MONTHS_DAYS) {
                val months = generateSequence(YearMonth.from(first)) { it.plusMonths(1) }
                    .takeWhile { it <= YearMonth.from(last) }
                    .map { month ->
                        val leading = month.atDay(1).dayOfWeek.value - 1
                        ChallengeCalendarMonth(
                            month,
                            List<ChallengeCalendarCell?>(leading) { null } + (1..month.lengthOfMonth()).map { cell(month.atDay(it)) },
                        )
                    }
                    .toList()
                ChallengeCalendarLayout(ChallengeCalendarDensity.Months, emptyList(), months, byDate.size)
            } else {
                val monday = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sunday = last.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                val all = generateSequence(monday) { it.plusDays(1) }.takeWhile { it <= sunday }.map(::cell).toList()
                ChallengeCalendarLayout(
                    if (days <= MAX_WEEKS_DAYS) ChallengeCalendarDensity.Weeks else ChallengeCalendarDensity.Year,
                    all.chunked(7),
                    emptyList(),
                    byDate.size,
                )
            }
        }

        private fun parse(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()
    }
}

/**
 * "Your classes": the member's days over the challenge's window, in the
 * challenge's own colours. Draws nothing when nothing has been attended — an
 * empty grid says only what the page already says, and says it accusingly.
 */
@Composable
internal fun ChallengeAttendanceSection(attendance: ChallengeAttendance, appearance: ChallengeAppearance) {
    val brand = LocalBrandTheme.current
    val text = vocabularyText()
    val layout = remember(attendance) { ChallengeCalendarLayout.of(attendance) } ?: return
    if (layout.activeDayCount == 0) return
    val heading = stringResource(R.string.community_calendar_heading, text.inSentence(text.vocabulary.session.term, plural = true))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(heading, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
            Text(
                pluralStringResource(R.plurals.community_calendar_caption, layout.activeDayCount, layout.activeDayCount),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        SessionsCard(Modifier.fillMaxWidth()) {
            ChallengeAttendanceCalendar(layout, attendance, appearance)
        }
    }
}

@Composable
private fun ChallengeAttendanceCalendar(layout: ChallengeCalendarLayout, attendance: ChallengeAttendance, appearance: ChallengeAppearance) {
    val locale = LocalConfiguration.current.locales[0]
    val weekdays = remember(locale) { DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW, locale) } }
    when (layout.density) {
        ChallengeCalendarDensity.Weeks -> DayGrid(layout.weeks.flatten(), weekdays, appearance, compact = false)
        ChallengeCalendarDensity.Months -> {
            val spansYears = attendance.start.take(4) != attendance.end.take(4)
            val format = remember(locale, spansYears) {
                DateTimeFormatter.ofPattern(if (spansYears) "LLLL yyyy" else "LLLL", locale)
            }
            val brand = LocalBrandTheme.current
            // Two months a row: a phone is too narrow for more and still legible.
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                layout.months.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                        pair.forEach { month ->
                            // One traversal group per month, so TalkBack reads a month's days together.
                            Column(Modifier.weight(1f).semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(
                                    month.month.format(format).replaceFirstChar { it.titlecase(locale) },
                                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                                    color = brand.surfacePrimaryTextSubdued,
                                    modifier = Modifier.clearAndSetSemantics {},
                                )
                                DayGrid(month.cells, weekdays, appearance, compact = true)
                            }
                        }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
        }
        ChallengeCalendarDensity.Year -> YearBlock(layout.weeks, weekdays, appearance)
    }
}

@Composable
private fun DayGrid(cells: List<ChallengeCalendarCell?>, weekdays: List<String>, appearance: ChallengeAppearance, compact: Boolean) {
    val brand = LocalBrandTheme.current
    val gap = if (compact) 2.dp else 4.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.clearAndSetSemantics {}) {
            weekdays.forEach {
                Text(
                    it,
                    style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 10.sp else 12.sp),
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                week.forEach { cell ->
                    Box(Modifier.weight(1f)) {
                        if (cell != null) DayCell(cell, appearance, compact)
                    }
                }
                repeat(7 - week.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(cell: ChallengeCalendarCell, appearance: ChallengeAppearance, compact: Boolean) {
    val brand = LocalBrandTheme.current
    val fill = calendarFill(cell, appearance)
    val ink = calendarInk(cell, fill)
    // The brand's capped xs step (6 dp by default, 4 in the compact month), so a
    // square brand squares the grid — the web's `min(var(--qui-radius-sm), 0.375rem)`.
    val shape = RoundedCornerShape(if (compact) brand.radii.nested.xs * 2 / 3 else brand.radii.nested.xs)
    val label = dayLabel(cell)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .background(fill ?: Color.Transparent)
            .then(if (cell.isToday) Modifier.border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.3f), shape) else Modifier)
            .then(
                if (cell.attended) Modifier.clearAndSetSemantics { contentDescription = label; role = Role.Image }
                else Modifier.clearAndSetSemantics {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${cell.date.dayOfMonth}",
            style = SessionsType.caption.copy(
                fontSize = if (compact) 10.sp else 13.sp,
                fontWeight = if (cell.attended) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = ink,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(bottom = if (cell.sessionCount > 1) (if (compact) 4.dp else 6.dp) else 0.dp),
        )
        if (cell.sessionCount > 1) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = if (compact) 2.dp else 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                repeat(minOf(cell.sessionCount, 4)) {
                    Box(Modifier.size(if (compact) 2.5.dp else 3.5.dp).clip(CircleShape).background(ink))
                }
            }
        }
    }
}

/** Weeks across, weekdays down, colour only — the contribution block. */
@Composable
private fun YearBlock(weeks: List<List<ChallengeCalendarCell>>, weekdays: List<String>, appearance: ChallengeAppearance) {
    val brand = LocalBrandTheme.current
    val scroll = rememberScrollState(Int.MAX_VALUE)
    Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.clearAndSetSemantics {}) {
            weekdays.forEachIndexed { index, weekday ->
                Box(Modifier.size(11.dp), contentAlignment = Alignment.Center) {
                    Text(if (index % 2 == 0) weekday else "", style = SessionsType.caption.copy(fontSize = 8.sp), color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
        weeks.forEach { week ->
            // Week by week, as the eye reads the block — not every Monday first.
            Column(Modifier.semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { cell ->
                    val shape = RoundedCornerShape(brand.radii.nested.xs / 3)
                    val label = dayLabel(cell)
                    Box(
                        Modifier
                            .size(11.dp)
                            .clip(shape)
                            .background(calendarFill(cell, appearance, year = true) ?: Color.Transparent)
                            .then(if (cell.isToday) Modifier.border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.3f), shape) else Modifier)
                            .then(
                                if (cell.attended) Modifier.clearAndSetSemantics { contentDescription = label; role = Role.Image }
                                else Modifier.clearAndSetSemantics {},
                            ),
                    )
                }
            }
        }
    }
}

private val STRENGTHS = listOf(0.28f, 0.42f, 0.58f, 0.74f, 0.88f, 1f)
private val LEANS = listOf(0f, 0.10f, 0.25f, 0.45f, 0.70f, 1f)

/**
 * The step's fill: the challenge's accent leaning towards its second colour as
 * it climbs, mixed into the card surface by the step's strength — the web's
 * `color-mix` ramp. Paper for an empty day in the window; none for padding.
 */
@Composable
private fun calendarFill(cell: ChallengeCalendarCell, appearance: ChallengeAppearance, year: Boolean = false): Color? {
    val brand = LocalBrandTheme.current
    val step = cell.step
    if (step == null) {
        if (!cell.inWindow) return null
        return brand.surfacePrimaryText.copy(alpha = if (year && cell.upcoming) 0.03f else 0.06f)
    }
    val accent = appearance.accent ?: brand.accent
    val tint = lerp(accent, appearance.secondary ?: accent, LEANS[step])
    return lerp(brand.surfacePrimaryBackground, tint, STRENGTHS[step])
}

/** Near-white on a deep fill, near-black on a light one; faint for days outside or still to come. */
@Composable
private fun calendarInk(cell: ChallengeCalendarCell, fill: Color?): Color {
    val brand = LocalBrandTheme.current
    if (!cell.attended || fill == null) {
        return when {
            !cell.inWindow -> brand.surfacePrimaryText.copy(alpha = 0.18f)
            cell.upcoming -> brand.surfacePrimaryText.copy(alpha = 0.3f)
            else -> brand.surfacePrimaryText.copy(alpha = 0.7f)
        }
    }
    val solid = fill.compositeOver(brand.surfacePrimaryBackground)
    // Black and white contrast equally at luminance ≈ 0.179; take whichever wins.
    return if (solid.luminance() < 0.179f) Color.White else Color.Black.copy(alpha = 0.88f)
}

/** "Tue, Sep 22 — 2 classes", an attended day's accessible name. */
@Composable
private fun dayLabel(cell: ChallengeCalendarCell): String {
    val locale = LocalConfiguration.current.locales[0]
    val date = cell.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    val label = stringResource(R.string.community_calendar_day, date, vocabularyText().challengeLeaderboardCount(cell.sessionCount))
    return if (cell.isToday) stringResource(R.string.community_calendar_today, label) else label
}
