package website.sessions.core.design

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import website.sessions.core.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

// A person's schedule as a list, a week or a month — the web account
// schedule's List / Week / Month switch, and the twin of `ScheduleCalendar`
// in swift-core's SessionsDesignSystem.

/** How a person's schedule lays out its bookings. */
enum class ScheduleViewMode(val storageValue: String, @StringRes val label: Int) {
    List("list", R.string.design_schedule_mode_list),
    Week("week", R.string.design_schedule_mode_week),
    Month("month", R.string.design_schedule_mode_month),
    ;

    companion object {
        fun fromStorage(value: String?): ScheduleViewMode = entries.firstOrNull { it.storageValue == value } ?: List
    }
}

private const val SCHEDULE_PREFERENCES = "sessions.schedule"

/**
 * The schedule's List / Week / Month choice, kept on this device under
 * [storageKey] (one per screen), as the web keeps it in the URL.
 */
@Composable
fun rememberScheduleViewMode(
    storageKey: String,
    /** The mode until the viewer picks one (Sessions Kit's `view`); List when null. */
    default: ScheduleViewMode? = null,
): MutableState<ScheduleViewMode> {
    val prefs = LocalContext.current.applicationContext.getSharedPreferences(SCHEDULE_PREFERENCES, Context.MODE_PRIVATE)
    return remember(storageKey, default) {
        val stored = prefs.getString(storageKey, null)
        val state = mutableStateOf(if (stored == null && default != null) default else ScheduleViewMode.fromStorage(stored))
        object : MutableState<ScheduleViewMode> {
            override var value: ScheduleViewMode
                get() = state.value
                set(mode) {
                    state.value = mode
                    prefs.edit().putString(storageKey, mode.storageValue).apply()
                }

            override fun component1() = value
            override fun component2(): (ScheduleViewMode) -> Unit = { value = it }
        }
    }
}

/** The mode's glyph, on its chip and in its menu. */
val ScheduleViewMode.icon: ImageVector
    get() = when (this) {
        ScheduleViewMode.List -> Icons.AutoMirrored.Outlined.ViewList
        ScheduleViewMode.Week -> Icons.Outlined.ViewWeek
        ScheduleViewMode.Month -> Icons.Outlined.CalendarMonth
    }

/**
 * A schedule's controls in one compact row of chips, scrolling sideways when
 * they outgrow it: first how it's laid out (a menu chip showing the current
 * view), then the screen's own [filters] ([ScheduleFilterChip]s). The twin of
 * swift-core's `ScheduleFilterBar`.
 */
@Composable
fun ScheduleFilterBar(
    mode: ScheduleViewMode,
    onModeChange: (ScheduleViewMode) -> Unit,
    modifier: Modifier = Modifier,
    filters: @Composable RowScope.() -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.design_schedule_mode_label)
    val current = stringResource(mode.label)
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ScheduleChip(
                title = current,
                icon = mode.icon,
                isOn = false,
                showsChevron = true,
                onClick = { open = true },
                // One stop for TalkBack: "View, List".
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = label
                    stateDescription = current
                },
                role = Role.DropdownList,
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfaceTertiaryBackground) {
                ScheduleViewMode.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label), style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
                        leadingIcon = { Icon(option.icon, contentDescription = null, tint = brand.surfacePrimaryText) },
                        trailingIcon = if (option == mode) ({ Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText) }) else null,
                        onClick = {
                            open = false
                            onModeChange(option)
                        },
                    )
                }
            }
        }
        filters()
    }
}

/**
 * One filter in a [ScheduleFilterBar]: a chip filled with the accent while
 * on, outlined otherwise. [showsChevron] marks one that opens a menu or sheet.
 */
@Composable
fun ScheduleFilterChip(
    title: String,
    isOn: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    showsChevron: Boolean = false,
) {
    ScheduleChip(
        title = title,
        icon = icon,
        isOn = isOn,
        showsChevron = showsChevron,
        onClick = onClick,
        modifier = Modifier.semantics { selected = isOn },
    )
}

@Composable
private fun ScheduleChip(
    title: String,
    icon: ImageVector?,
    isOn: Boolean,
    showsChevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Button,
) {
    val brand = LocalBrandTheme.current
    val ink = if (isOn) brand.accentOn else brand.surfacePrimaryText
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(if (isOn) brand.accent else brand.surfacePrimaryBackground)
            .then(if (isOn) Modifier else Modifier.border(0.5.dp, brand.surfacePrimaryBorder, CircleShape))
            .clickable(role = role, onClick = onClick)
            .then(modifier)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp)) }
        Text(title, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1)
        if (showsChevron) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * A person's bookings on a week or a month: a strip or grid of days marked
 * where something is booked, with the bookings themselves beneath — the
 * week's, grouped by day, or the picked day's (see [defaultMonthDay] for
 * the one shown before a pick). [row] draws one booking, so each app
 * keeps its own card. Not lazy: it sits as one item in a screen's list.
 *
 * @param zone The zone a booking's day is read in (the business's, in a
 *   business's own app).
 */
@Composable
fun <T> ScheduleCalendar(
    mode: ScheduleViewMode,
    items: List<T>,
    date: (T) -> Instant?,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    row: @Composable (T) -> Unit,
) {
    val locale = Locale.getDefault()
    val today = remember(zone) { LocalDate.now(zone) }
    // A day inside the week or month on screen.
    var anchor by rememberSaveable { mutableStateOf(today) }
    // The month's picked day; null shows the default day.
    var picked by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val byDay = remember(items, zone) {
        items.mapNotNull { item -> date(item)?.let { it.atZone(zone).toLocalDate() to item } }
            .groupBy({ it.first }, { it.second })
    }
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }

    Column(modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        val weekDays = weekOf(anchor, firstDay)
        val monthDays = monthOf(anchor)
        Header(
            title = if (mode == ScheduleViewMode.Month) monthTitle(anchor, locale) else weekTitle(weekDays, locale),
            month = mode == ScheduleViewMode.Month,
            onStep = { direction ->
                anchor = if (mode == ScheduleViewMode.Month) anchor.plusMonths(direction.toLong()) else anchor.plusWeeks(direction.toLong())
                picked = null
            },
        )
        if (mode == ScheduleViewMode.Month) {
            val selected = picked ?: defaultMonthDay(monthDays, today, byDay.keys)
            MonthGrid(monthDays, firstDay, today, selected, byDay.keys, locale, onPick = { picked = it })
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DayHeading(selected, locale)
                val dayItems = byDay[selected].orEmpty()
                if (dayItems.isEmpty()) {
                    EmptyLine(stringResource(R.string.design_schedule_day_empty))
                } else {
                    dayItems.forEach { item -> androidx.compose.runtime.key(key(item)) { row(item) } }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                weekDays.forEach { day ->
                    DayCell(
                        day = day,
                        today = day == today,
                        hasBookings = byDay[day] != null,
                        selected = false,
                        weekday = day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                        locale = locale,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            val booked = weekDays.filter { byDay[it] != null }
            if (booked.isEmpty()) {
                EmptyLine(stringResource(R.string.design_schedule_week_empty))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    booked.forEach { day ->
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            DayHeading(day, locale)
                            byDay[day].orEmpty().forEach { item -> androidx.compose.runtime.key(key(item)) { row(item) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, month: Boolean, onStep: (Int) -> Unit) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = SessionsType.sectionTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = { onStep(-1) }) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(if (month) R.string.design_schedule_previousMonth else R.string.design_schedule_previousWeek),
                tint = brand.accentText,
            )
        }
        IconButton(onClick = { onStep(1) }) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(if (month) R.string.design_schedule_nextMonth else R.string.design_schedule_nextWeek),
                tint = brand.accentText,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    days: List<LocalDate>,
    firstDay: DayOfWeek,
    today: LocalDate,
    selected: LocalDate,
    booked: Set<LocalDate>,
    locale: Locale,
    onPick: (LocalDate) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val lead = (days.first().dayOfWeek.value - firstDay.value + 7) % 7
    val cells: List<LocalDate?> = List(lead) { null } + days
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // The weekday initials, starting on the locale's first day; the
        // cells name their own day for TalkBack.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            (0 until 7).forEach { offset ->
                Text(
                    firstDay.plus(offset.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    style = SessionsType.captionStrong,
                    color = brand.surfacePrimaryTextSubdued,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                (0 until 7).forEach { index ->
                    val day = week.getOrNull(index)
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        DayCell(
                            day = day,
                            today = day == today,
                            hasBookings = day in booked,
                            selected = day == selected,
                            weekday = null,
                            locale = locale,
                            modifier = Modifier.weight(1f),
                            onClick = { onPick(day) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    today: Boolean,
    hasBookings: Boolean,
    selected: Boolean,
    weekday: String?,
    locale: Locale,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val spoken = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val bookedLabel = stringResource(R.string.design_schedule_day_booked)
    val shape = RoundedCornerShape(brand.radii.field)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) brand.accent else androidx.compose.ui.graphics.Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (hasBookings) stateDescription = bookedLabel
                if (onClick != null) {
                    role = Role.Button
                    this.selected = selected
                }
            }
            .heightIn(min = 44.dp)
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        weekday?.let {
            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
        }
        Text(
            "${day.dayOfMonth}",
            style = SessionsType.rowTitle.copy(fontWeight = if (today || selected) FontWeight.SemiBold else FontWeight.Normal),
            color = when {
                selected -> brand.accentOn
                today -> brand.accentText
                else -> brand.surfacePrimaryText
            },
        )
        Box(
            Modifier
                .size(5.dp)
                .alpha(if (hasBookings) 1f else 0f)
                .clip(CircleShape)
                .background(if (selected) brand.accentOn else brand.accent),
        )
    }
}

@Composable
private fun DayHeading(day: LocalDate, locale: Locale) {
    val brand = LocalBrandTheme.current
    Text(
        day.format(DateTimeFormatter.ofPattern(bestPattern(locale, "EEEEMMMMd"), locale)),
        style = SessionsType.rowTitleStrong,
        color = brand.surfacePrimaryText,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun EmptyLine(text: String) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth()) {
        Text(text, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
    }
}

/** The seven days of [anchor]'s week, from the locale's [firstDay]. */
internal fun weekOf(anchor: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val start = anchor.with(TemporalAdjusters.previousOrSame(firstDay))
    return (0L until 7L).map { start.plusDays(it) }
}

/**
 * The month's day shown before a pick: today when something's booked on it;
 * else the month's next booked day from today (or from its first day, in
 * another month); else today, or the 1st in another month.
 */
internal fun defaultMonthDay(days: List<LocalDate>, today: LocalDate, booked: Set<LocalDate>): LocalDate {
    val todayIndex = days.indexOf(today).takeIf { it >= 0 }
    days.drop(todayIndex ?: 0).firstOrNull { it in booked }?.let { return it }
    if (todayIndex != null) return today
    return days.firstOrNull { it in booked } ?: days.first()
}

/** Every day of [anchor]'s month. */
internal fun monthOf(anchor: LocalDate): List<LocalDate> {
    val start = anchor.withDayOfMonth(1)
    return (0L until anchor.lengthOfMonth().toLong()).map { start.plusDays(it) }
}

private fun bestPattern(locale: Locale, skeleton: String): String =
    android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)

private fun monthTitle(anchor: LocalDate, locale: Locale): String =
    anchor.format(DateTimeFormatter.ofPattern(bestPattern(locale, "MMMMy"), locale))

private fun weekTitle(days: List<LocalDate>, locale: Locale): String {
    val format = DateTimeFormatter.ofPattern(bestPattern(locale, "MMMd"), locale)
    return "${days.first().format(format)} – ${days.last().format(format)}"
}
