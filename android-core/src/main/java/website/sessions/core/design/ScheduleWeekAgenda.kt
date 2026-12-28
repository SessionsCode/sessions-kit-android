package website.sessions.core.design

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import website.sessions.core.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * The day a week list starts on: the nearest day from [today] with anything on it. A week wholly
 * ahead (or wholly past) starts on its first day with something on. With nothing on, today (in
 * this week) or the week's first day, so the list has a day to stand on. The web's
 * `weekAgendaStartIso`.
 */
internal fun weekAgendaStart(days: List<LocalDate>, today: LocalDate, hasEntries: (LocalDate) -> Boolean): LocalDate? {
    val upcoming = days.filter { it >= today }
    val pool = upcoming.ifEmpty { days }
    return pool.firstOrNull(hasEntries) ?: pool.firstOrNull()
}

/**
 * The days a week list shows: every day of the week from [start] on, reaching back to
 * [extendFrom] when the viewer tapped an earlier day of the week. The web's `weekAgendaDays`.
 */
internal fun weekAgendaDays(days: List<LocalDate>, start: LocalDate?, extendFrom: LocalDate?): List<LocalDate> {
    if (start == null) return days
    val from = if (extendFrom != null && extendFrom < start && extendFrom in days) extendFrom else start
    return days.filter { it >= from }
}

/**
 * Where a tap on [day] in the strip lands in a week list starting on [start]: the day itself when
 * it is in the list or has something on (the list reaches back to it); otherwise the list's own
 * first day stands in.
 */
internal fun weekAgendaTapTarget(day: LocalDate, start: LocalDate?, hasEntries: Boolean): LocalDate? =
    if (start == null || day >= start || hasEntries) day else start

/**
 * A schedule's Week view as one list for the whole week — the web's `Calendar agenda`. The header
 * (the week's dates, arrows either side that page whole weeks, Today when off this week) and the
 * week's strip stay pinned above the list, and the list runs one section per day, its heading
 * ("Friday, December 18", with Today) pinned while its sessions scroll under it. It starts on the
 * nearest day with sessions ([weekAgendaStart]). The strip is the list's index: a tap on a day
 * scrolls to it, and the day the list is showing is the one the strip highlights. A day with
 * nothing on says so, or that the filters hide it ([filteredOut]). The weeks either side close
 * the list. [day] draws a day's sessions, as the host lays a day out; [leading] goes above the
 * header (a search field).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> ScheduleWeekAgenda(
    state: ScheduleCalendarState,
    items: List<T>,
    date: (T) -> Instant?,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    /** Whether a day with nothing to show has sessions the active filters hide. */
    filteredOut: (LocalDate) -> Boolean = { false },
    contentPadding: PaddingValues = PaddingValues(),
    leading: (@Composable () -> Unit)? = null,
    day: @Composable (List<T>) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val today = remember(zone) { LocalDate.now(zone) }
    val byDay = remember(items, zone) {
        items.mapNotNull { item -> date(item)?.let { it.atZone(zone).toLocalDate() to item } }
            .groupBy({ it.first }, { it.second })
    }
    val firstDay = remember(locale) { scheduleFirstDayOfWeek(locale) }
    val week = weekOf(state.currentAnchor(today), firstDay)
    val start = weekAgendaStart(week, today) { byDay[it].orEmpty().isNotEmpty() }
    val shown = weekAgendaDays(week, start, state.picked)
    // Each week its own list, from its top.
    key(week.first()) {
        val list = rememberLazyListState()
        // A tap's day, held while the list scrolls there so the strip doesn't flick through every
        // day it passes; and each tap's serial, so the same day twice scrolls twice.
        var target by remember { mutableStateOf<LocalDate?>(null) }
        var taps by remember { mutableIntStateOf(0) }
        val showing by remember(shown) {
            derivedStateOf {
                // A day is two items (its heading, then its sessions): the first one on screen.
                shown.getOrNull(list.firstVisibleItemIndex / 2) ?: shown.firstOrNull() ?: today
            }
        }
        LaunchedEffect(taps) {
            val day = target ?: return@LaunchedEffect
            val index = shown.indexOf(day).takeIf { it >= 0 } ?: 0
            list.animateScrollToItem(index * 2)
            // A late day can't always reach the top: the tapped day stays lit until the list
            // next moves, rather than the strip snapping back to the day at the top.
            val landed = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
            snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.first { it != landed }
            target = null
        }
        val model = CalendarModel(
            state = state,
            mode = ScheduleViewMode.Week,
            byDay = byDay,
            today = today,
            firstDay = firstDay,
            locale = locale,
            agenda = CalendarModel.Agenda(
                showing = target ?: showing,
                onPick = { picked ->
                    val has = byDay[picked].orEmpty().isNotEmpty()
                    // A tap before the list's first day reaches back to it when something is on.
                    if (start != null && picked < start && has) state.pick(picked)
                    target = weekAgendaTapTarget(picked, start, has)
                    taps++
                },
                onToday = {
                    if (week.first() == weekOf(today, firstDay).first()) {
                        target = shown.firstOrNull()
                        taps++
                    } else {
                        state.showThisWeek(today)
                    }
                },
            ),
        )
        Column(modifier) {
            leading?.invoke()
            // Pinned above the list: it is the list's index.
            CalendarHeader(model)
            LazyColumn(Modifier.weight(1f), state = list, contentPadding = contentPadding) {
                agendaDays(shown, byDay, today, filteredOut, day)
                item(key = "agenda-footer", contentType = "schedule-agenda-footer") {
                    Box(Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.lg)) { CalendarFooter(model) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun <T> LazyListScope.agendaDays(
    shown: List<LocalDate>,
    byDay: Map<LocalDate, List<T>>,
    today: LocalDate,
    filteredOut: (LocalDate) -> Boolean,
    day: @Composable (List<T>) -> Unit,
) {
    shown.forEach { date ->
        stickyHeader(key = "agenda-head-$date", contentType = "schedule-agenda-heading") {
            val brand = LocalBrandTheme.current
            // On the screen's own background, a touch translucent, so the rows read as passing under.
            ScheduleWeekDayHeading(
                date,
                Modifier
                    .fillMaxWidth()
                    .background(brand.surfaceSecondaryBackground.copy(alpha = 0.96f))
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                today = today,
            )
        }
        item(key = "agenda-day-$date", contentType = "schedule-agenda-day") {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(top = Spacing.xs, bottom = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                val items = byDay[date].orEmpty()
                if (items.isEmpty()) {
                    val brand = LocalBrandTheme.current
                    Text(
                        stringResource(if (filteredOut(date)) R.string.design_schedule_agenda_day_no_matches else R.string.design_schedule_agenda_day_empty),
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                } else {
                    day(items)
                }
            }
        }
    }
}
