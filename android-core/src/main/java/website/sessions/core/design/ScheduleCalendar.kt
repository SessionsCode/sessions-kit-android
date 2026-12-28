package website.sessions.core.design

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import java.time.YearMonth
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
 * List, Week or Month for a schedule's top bar: an action whose glyph is the layout on screen,
 * opening a menu of the three — the web's view switch beside its Filter button, and iPhone's
 * `ScheduleViewModeMenu`.
 */
@Composable
fun ScheduleViewModeMenu(mode: ScheduleViewMode, onModeChange: (ScheduleViewMode) -> Unit) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.design_schedule_mode_label)
    val current = stringResource(mode.label)
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = current
                role = Role.DropdownList
            },
        ) {
            Icon(mode.icon, contentDescription = null)
        }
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
}

/**
 * Where a [scheduleCalendar] is: the picked day (null picks one, see [defaultScheduleDay]), a day
 * in the week or month the arrows moved to, and which way the last step went, so the strip
 * slides that way. Kept through a rotation.
 */
@Stable
class ScheduleCalendarState internal constructor(picked: LocalDate?, anchor: LocalDate?, direction: Int) {
    var picked by mutableStateOf(picked)
        internal set
    var anchor by mutableStateOf(anchor)
        internal set
    var direction by mutableIntStateOf(direction)
        internal set

    internal fun currentAnchor(today: LocalDate): LocalDate = anchor ?: picked ?: today

    internal fun days(mode: ScheduleViewMode, today: LocalDate, firstDay: DayOfWeek): List<LocalDate> =
        if (mode == ScheduleViewMode.Month) monthOf(currentAnchor(today)) else weekOf(currentAnchor(today), firstDay)

    internal fun selectedDay(mode: ScheduleViewMode, today: LocalDate, firstDay: DayOfWeek, booked: Set<LocalDate>): LocalDate =
        picked ?: defaultScheduleDay(days(mode, today, firstDay), today, booked)

    /** A week (or a month) on, keeping the weekday picked. */
    internal fun move(by: Int, mode: ScheduleViewMode, selected: LocalDate) {
        direction = by
        val next = if (mode == ScheduleViewMode.Month) selected.plusMonths(by.toLong()) else selected.plusWeeks(by.toLong())
        anchor = next
        picked = if (mode == ScheduleViewMode.Month) null else next
    }

    internal fun pick(day: LocalDate) {
        picked = day
    }

    /** The week list's step: a whole week on, the list starting over on its own first day. */
    internal fun moveWeek(by: Int, today: LocalDate) {
        direction = by
        anchor = currentAnchor(today).plusWeeks(by.toLong())
        picked = null
    }

    /** The week list's Today: this week, from its own first day. */
    internal fun showThisWeek(today: LocalDate) {
        direction = if ((anchor ?: today) > today) -1 else 1
        anchor = null
        picked = null
    }

    internal fun showToday(today: LocalDate) {
        direction = if ((anchor ?: today) > today) -1 else 1
        anchor = null
        picked = today
    }

    companion object {
        internal val Saver = listSaver<ScheduleCalendarState, Any?>(
            save = { listOf(it.picked?.toString(), it.anchor?.toString(), it.direction) },
            restore = { ScheduleCalendarState((it[0] as String?)?.let(LocalDate::parse), (it[1] as String?)?.let(LocalDate::parse), it[2] as Int) },
        )
    }
}

@Composable
fun rememberScheduleCalendarState(): ScheduleCalendarState =
    rememberSaveable(saver = ScheduleCalendarState.Saver) { ScheduleCalendarState(null, null, 1) }

/**
 * A schedule on a week or a month, laid out as the web's Schedule card, as a list's items: a
 * header that names the picked day ("Fri, December 11", or "December 2026") with arrows either
 * side and Today when off it, over the week's strip of days (or the month's weekday symbols) with
 * how many sessions fall on each — pinned as a sticky header while the day's sessions scroll —
 * then, for a month, its grid of days; the picked day's sessions, which [day] draws as the host
 * lays a day out (the schedule's divided day card); and the weeks (or months) either side at the
 * foot. The twin of swift-core's `ScheduleCalendar`.
 *
 * @param zone The zone a session's day is read in (the business's, in a business's own app).
 * @param emptyDay What a picked day with nothing on it says.
 */
@OptIn(ExperimentalFoundationApi::class)
fun <T> LazyListScope.scheduleCalendar(
    state: ScheduleCalendarState,
    mode: ScheduleViewMode,
    items: List<T>,
    date: (T) -> Instant?,
    zone: ZoneId = ZoneId.systemDefault(),
    emptyDay: String? = null,
    keyPrefix: String = "calendar",
    day: @Composable (List<T>) -> Unit,
) {
    stickyHeader(key = "$keyPrefix-header", contentType = "schedule-calendar-header") {
        val model = rememberCalendarModel(state, mode, items, date, zone)
        CalendarHeader(model)
    }
    item(key = "$keyPrefix-body", contentType = "schedule-calendar-body") {
        val model = rememberCalendarModel(state, mode, items, date, zone)
        Column(
            Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (mode == ScheduleViewMode.Month) MonthGrid(model)
            AnimatedContent(model.selected, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "schedule day") { selected ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    if (mode == ScheduleViewMode.Month) ScheduleWeekDayHeading(selected)
                    val dayItems = model.byDay[selected].orEmpty()
                    if (dayItems.isEmpty()) {
                        val brand = LocalBrandTheme.current
                        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                            Text(
                                emptyDay ?: stringResource(R.string.design_schedule_day_empty),
                                style = SessionsType.rowSubtitle,
                                color = brand.surfacePrimaryTextSubdued,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xl, horizontal = Spacing.lg),
                            )
                        }
                    } else {
                        day(dayItems)
                    }
                }
            }
            CalendarFooter(model)
        }
    }
}

/** What both halves of the calendar read: the days on screen, their items and the picked day. */
internal class CalendarModel<T>(
    val state: ScheduleCalendarState,
    val mode: ScheduleViewMode,
    val byDay: Map<LocalDate, List<T>>,
    val today: LocalDate,
    val firstDay: DayOfWeek,
    val locale: Locale,
    /**
     * The week list ([ScheduleWeekAgenda]): the day the list is showing, which the strip
     * highlights, and what a tap on a day does (scrolls to it). Null: the single picked day.
     */
    val agenda: Agenda? = null,
) {
    class Agenda(val showing: LocalDate, val onPick: (LocalDate) -> Unit, val onToday: () -> Unit)

    val days: List<LocalDate> = state.days(mode, today, firstDay)
    val selected: LocalDate = agenda?.showing ?: state.selectedDay(mode, today, firstDay, byDay.keys)
    val anchor: LocalDate get() = state.currentAnchor(today)
    val isMonth: Boolean get() = mode == ScheduleViewMode.Month

    val isShowingToday: Boolean
        get() {
            val samePeriod = if (isMonth) {
                YearMonth.from(anchor) == YearMonth.from(today)
            } else {
                weekOf(anchor, firstDay).first() == weekOf(today, firstDay).first()
            }
            // The week list shows the whole week: being on this week is being on today.
            return samePeriod && (isMonth || agenda != null || selected == today || byDay[today] == null)
        }

    fun move(by: Int) = if (agenda != null) state.moveWeek(by, today) else state.move(by, mode, selected)

    fun pick(day: LocalDate) = agenda?.onPick?.invoke(day) ?: state.pick(day)

    fun showToday() = agenda?.onToday?.invoke() ?: state.showToday(today)
}

@Composable
private fun <T> rememberCalendarModel(
    state: ScheduleCalendarState,
    mode: ScheduleViewMode,
    items: List<T>,
    date: (T) -> Instant?,
    zone: ZoneId,
): CalendarModel<T> {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val today = remember(zone) { LocalDate.now(zone) }
    val byDay = remember(items, zone) {
        items.mapNotNull { item -> date(item)?.let { it.atZone(zone).toLocalDate() to item } }
            .groupBy({ it.first }, { it.second })
    }
    val firstDay = remember(locale) { scheduleFirstDayOfWeek(locale) }
    // Read here so a pick or a step recomposes both halves.
    state.picked
    state.anchor
    return CalendarModel(state, mode, byDay, today, firstDay, locale)
}

@Composable
internal fun <T> CalendarHeader(model: CalendarModel<T>) {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val title = scheduleHeadingCase(
        if (model.isMonth) {
            model.anchor.format(DateTimeFormatter.ofPattern(scheduleBestPattern(model.locale, "MMMMy"), model.locale))
        } else if (model.agenda != null) {
            // The week list names its week: "14–20 déc.".
            scheduleWeekRange(model.days.first(), model.locale)
        } else {
            model.selected.format(DateTimeFormatter.ofPattern(scheduleBestPattern(model.locale, "EEEMMMMd"), model.locale))
        },
        model.locale,
    )
    Box(
        Modifier
            .fillMaxWidth()
            .background(brand.surfaceSecondaryBackground)
            .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
    ) {
        // The card the web draws the calendar on, solid under the bar so the day's rows pass beneath it.
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(4.dp, brand.radii.cardShape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
                .clip(brand.radii.cardShape)
                .background(brand.surfacePrimaryBackground)
                .border(0.5.dp, brand.surfacePrimaryBorder, brand.radii.cardShape),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepButton(-1, model.isMonth) { model.move(-1) }
                Text(
                    title,
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    maxLines = 1,
                    modifier = Modifier.semantics { heading() },
                )
                StepButton(1, model.isMonth) { model.move(1) }
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(!model.isShowingToday, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.9f)) {
                    Text(
                        stringResource(R.string.design_schedule_today),
                        style = SessionsType.captionStrong,
                        color = brand.accentText,
                        modifier = Modifier
                            .padding(end = Spacing.sm)
                            // 48dp to touch, around the 32dp pill it draws.
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 32.dp)
                            .clip(CircleShape)
                            .background(brand.accent.copy(alpha = 0.12f))
                            .clickable(role = Role.Button) { model.showToday() }
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }
            if (model.isMonth) {
                WeekdaySymbols(model.firstDay, model.locale, Modifier.padding(horizontal = Spacing.md).padding(bottom = Spacing.sm))
            } else {
                AnimatedContent(
                    targetState = model.days,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn() togetherWith fadeOut()
                        } else {
                            val forward = model.state.direction > 0
                            (slideInHorizontally { if (forward) it else -it } + fadeIn()) togetherWith
                                (slideOutHorizontally { if (forward) -it else it } + fadeOut())
                        }
                    },
                    contentKey = { it.first() },
                    label = "schedule week strip",
                ) { days ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm).padding(bottom = Spacing.xs)) {
                        days.forEach { day ->
                            WeekCell(
                                day = day,
                                count = model.byDay[day]?.size ?: 0,
                                selected = day == model.selected,
                                today = day == model.today,
                                locale = model.locale,
                                onClick = { model.pick(day) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepButton(by: Int, month: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    // IconButton's own 48dp touch target: no size override below it.
    IconButton(onClick = onClick) {
        Icon(
            if (by < 0) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringResource(stepLabel(by, month)),
            tint = brand.surfacePrimaryText,
        )
    }
}

private fun stepLabel(by: Int, month: Boolean): Int = when {
    by < 0 && month -> R.string.design_schedule_previousMonth
    by < 0 -> R.string.design_schedule_previousWeek
    month -> R.string.design_schedule_nextMonth
    else -> R.string.design_schedule_nextWeek
}

/** A day's number in its 32dp circle: filled with the accent when picked, ringed when today. */
@Composable
private fun DayNumber(day: LocalDate, selected: Boolean, today: Boolean, regularWeight: FontWeight) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (selected) brand.accent else Color.Transparent)
            .then(if (today && !selected) Modifier.border(1.5.dp, brand.accent, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${day.dayOfMonth}",
            style = SessionsType.rowTitle.copy(
                fontWeight = if (selected || today) FontWeight.Bold else regularWeight,
                fontFeatureSettings = "tnum",
            ),
            color = when {
                selected -> brand.accentOn
                today -> brand.accentText
                else -> brand.surfacePrimaryText
            },
        )
    }
}

/**
 * How many sessions fall on a day: a small number in a capsule, its place held when there are
 * none so the strip never jumps.
 */
@Composable
private fun CountBadge(count: Int, selected: Boolean) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .alpha(if (count > 0) 1f else 0f)
            .heightIn(min = 14.dp)
            .widthIn(min = 16.dp)
            .clip(CircleShape)
            .background(if (selected) brand.accent.copy(alpha = 0.16f) else brand.surfacePrimaryText.copy(alpha = 0.08f))
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$count",
            style = SessionsType.micro.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = if (selected) brand.accentText else brand.surfacePrimaryTextSubdued,
        )
    }
}

@Composable
private fun daySemantics(day: LocalDate, count: Int, selected: Boolean, locale: Locale, onClick: () -> Unit): Modifier {
    val spoken = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val counted = if (count > 0) pluralStringResource(R.plurals.design_schedule_day_count, count, count) else null
    return Modifier
        .clickable(role = Role.Button, onClick = onClick)
        .clearAndSetSemantics {
            contentDescription = spoken
            counted?.let { stateDescription = it }
            role = Role.Button
            this.selected = selected
        }
}

@Composable
private fun WeekCell(
    day: LocalDate,
    count: Int,
    selected: Boolean,
    today: Boolean,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    Column(
        modifier
            .heightIn(min = 44.dp)
            .then(daySemantics(day, count, selected, locale, onClick))
            .padding(top = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            scheduleWeekdayCaps(day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), locale),
            style = SessionsType.captionStrong,
            color = if (selected) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued,
            maxLines = 1,
        )
        DayNumber(day, selected, today, FontWeight.Medium)
        CountBadge(count, selected)
        // The web's underline under the picked day.
        Box(
            Modifier
                .size(width = 28.dp, height = 3.dp)
                .alpha(if (selected) 1f else 0f)
                .clip(CircleShape)
                .background(brand.accent),
        )
    }
}

/** The weekday symbols, starting on the locale's first day; the cells name their own day for TalkBack. */
@Composable
private fun WeekdaySymbols(firstDay: DayOfWeek, locale: Locale, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Row(modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        (0 until 7).forEach { offset ->
            Text(
                scheduleWeekdayCaps(firstDay.plus(offset.toLong()).getDisplayName(TextStyle.SHORT_STANDALONE, locale), locale),
                style = SessionsType.captionStrong,
                color = brand.surfacePrimaryTextSubdued,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun <T> MonthGrid(model: CalendarModel<T>) {
    val days = model.days
    val lead = (days.first().dayOfWeek.value - model.firstDay.value + 7) % 7
    val cells: List<LocalDate?> = List(lead) { null } + days
    AnimatedContent(days.first(), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "schedule month") { _ ->
        SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.sm) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        (0 until 7).forEach { index ->
                            val day = week.getOrNull(index)
                            if (day == null) {
                                Spacer(Modifier.weight(1f).heightIn(min = 52.dp))
                            } else {
                                MonthCell(
                                    day = day,
                                    count = model.byDay[day]?.size ?: 0,
                                    selected = day == model.selected,
                                    today = day == model.today,
                                    past = day < model.today,
                                    locale = model.locale,
                                    onClick = { model.state.pick(day) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCell(
    day: LocalDate,
    count: Int,
    selected: Boolean,
    today: Boolean,
    past: Boolean,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .heightIn(min = 52.dp)
            .then(daySemantics(day, count, selected, locale, onClick))
            .alpha(if (past && !selected) 0.55f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        DayNumber(day, selected, today, FontWeight.Normal)
        CountBadge(count, selected)
    }
}

/** The weeks (or months) either side, as the web's card foot: a capsule each, naming where it goes. */
@Composable
internal fun <T> CalendarFooter(model: CalendarModel<T>) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FooterStep(model, -1)
        Spacer(Modifier.weight(1f).widthIn(min = Spacing.sm))
        FooterStep(model, 1)
    }
}

@Composable
private fun <T> FooterStep(model: CalendarModel<T>, by: Int) {
    val brand = LocalBrandTheme.current
    val title = if (model.isMonth) {
        model.anchor.plusMonths(by.toLong()).format(DateTimeFormatter.ofPattern(scheduleBestPattern(model.locale, "MMMy"), model.locale))
    } else {
        scheduleWeekRange(weekOf(model.anchor.plusWeeks(by.toLong()), model.firstDay).first(), model.locale)
    }
    val label = stringResource(stepLabel(by, model.isMonth))
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(brand.surfacePrimaryBackground)
            .border(0.5.dp, brand.surfacePrimaryBorder, CircleShape)
            .clickable(role = Role.Button) { model.move(by) }
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = title
                role = Role.Button
            }
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (by < 0) Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(16.dp))
        Text(title, style = SessionsType.captionStrong, color = brand.surfacePrimaryText, maxLines = 1)
        if (by > 0) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(16.dp))
    }
}

/** The seven days of [anchor]'s week, from the locale's [firstDay]. */
internal fun weekOf(anchor: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val start = anchor.with(TemporalAdjusters.previousOrSame(firstDay))
    return (0L until 7L).map { start.plusDays(it) }
}

/**
 * The day picked before the viewer picks one, in the week or month on screen: today when
 * something's on it; else the next day with something on from today (or from the period's first
 * day, in another period); else today, or the period's first day elsewhere.
 */
internal fun defaultScheduleDay(days: List<LocalDate>, today: LocalDate, booked: Set<LocalDate>): LocalDate {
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
