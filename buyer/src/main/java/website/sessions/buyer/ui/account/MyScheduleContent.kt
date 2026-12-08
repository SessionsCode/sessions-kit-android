package website.sessions.buyer.ui.account

import website.sessions.buyer.ui.widget.BookingSurfaces
import website.sessions.buyer.ui.widget.NextBooking
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import kotlinx.coroutines.flow.MutableStateFlow
import website.sessions.buyer.R
import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.data.AccountSummary
import website.sessions.buyer.data.ViewerBooking
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.leagues.FixtureMetaLines
import website.sessions.buyer.ui.leagues.FixtureTeamLines
import website.sessions.buyer.ui.leagues.fixtureWhen
import website.sessions.buyer.ui.schedule.RowStateTag
import website.sessions.buyer.ui.schedule.ScheduleDivider
import website.sessions.buyer.ui.schedule.ScheduleRowLayout
import website.sessions.buyer.ui.schedule.rowStateBadge
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.core.design.BookingSummaryPerson
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ScheduleCalendar
import website.sessions.core.design.ScheduleViewMode
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.LoadStatus
import website.sessions.core.vocabulary.vocabularyText

/**
 * A request for the Schedule tab to turn its My bookings filter on, set by
 * Settings' Upcoming tile and consumed by the schedule screen — iOS's
 * `TabRouter.pendingMySchedule`.
 */
object PendingMySchedule {
    val requested = MutableStateFlow(false)
}

/** The Schedule tab, showing only the viewer's own sessions: one page for the business's schedule and theirs. */
fun NavController.showMySchedule() {
    PendingMySchedule.requested.value = true
    navigate(Routes.SCHEDULE) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The viewer's own bookings with this business, drawn inside the Schedule tab
 * while its My bookings filter is on — iOS's `MyScheduleContent`. List shows
 * Upcoming or Previous under a heading that switches between them; Week and
 * Month lay out the upcoming ones on the calendar. Past bookings run most
 * recent first and keep their cancelled ones, as the server returns them.
 * Either way a booking is the schedule's own row ([ScheduleRowLayout]) under
 * the schedule's day headings: the start over the end, the title with its tag
 * (Booked, Checked in, #3 on waitlist, Spot offered, Cancelled), the
 * instructors and a chevron.
 *
 * [accountPage] is Sessions Go's account schedule (`/@handle/account/schedule`), a page of its
 * own: Upcoming and Past are a segmented control rather than the heading's menu.
 */
@Composable
fun MyScheduleContent(
    status: LoadStatus<AccountSummary>,
    mode: ScheduleViewMode,
    past: Boolean,
    onPastChange: (Boolean) -> Unit,
    zone: DateFormatters,
    navController: NavController,
    onRetry: () -> Unit,
    accountPage: Boolean = false,
    /**
     * Whether this list is every upcoming place the buyer has (Blueprint: one business), so it
     * replaces the next-booking widget's store; else (one business inside Go) it is merged in.
     */
    replacesWidget: Boolean = false,
) {
    val vocabulary = vocabularyText()
    val open: (AccountBooking) -> Unit = { booking ->
        SessionPreview.of(booking).handOff(booking.sessionId.raw)
        navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title))
    }
    // The next-booking widget follows the account's upcoming places.
    val widgetContext = LocalContext.current.applicationContext
    val upcoming = (status as? LoadStatus.Loaded)?.value?.upcoming
    val businessName = website.sessions.buyer.ui.LocalBusiness.current.chrome?.name.orEmpty()
    LaunchedEffect(upcoming) {
        upcoming ?: return@LaunchedEffect
        BookingSurfaces.upcoming(
            widgetContext,
            upcoming.filter { it.status.equals("confirmed", ignoreCase = true) }.map { booking ->
                NextBooking(
                    sessionId = booking.sessionId.raw,
                    title = booking.title,
                    // Blank when the chrome hasn't loaded: the widget keeps the name it had.
                    businessName = businessName,
                    placeName = booking.locationName,
                    startAt = booking.startAt.epochSecond,
                    endAt = booking.endAt?.epochSecond,
                )
            },
            replace = replacesWidget,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        // Upcoming or Previous is the list's heading, switched from a menu:
        // the bar above holds the page's one set of controls.
        if (mode == ScheduleViewMode.List) {
            if (accountPage) WindowSegments(past, onPastChange) else WindowHeading(past, onPastChange)
        }
        when (status) {
            is LoadStatus.Idle, is LoadStatus.Loading -> AccountSkeletonList(4)
            is LoadStatus.Failed -> AccountErrorCard(onRetry = onRetry)
            is LoadStatus.Loaded -> if (mode != ScheduleViewMode.List) {
                // A calendar looks ahead: it lays out the upcoming bookings.
                ScheduleCalendar(
                    mode = mode,
                    items = status.value.upcoming,
                    date = { it.startAt },
                    key = { it.id.raw },
                    zone = zone.zone,
                ) { booking ->
                    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                        BookingScheduleRow(booking, zone) { open(booking) }
                    }
                }
            } else {
                AnimatedContent(past, label = "schedule window") { showingPast ->
                    val rows = if (showingPast) status.value.previous else status.value.upcoming
                    if (rows.isEmpty()) {
                        // The business's vocabulary, the words every client's account
                        // schedule uses ("No upcoming tickets").
                        AccountEmptyCard(
                            Icons.Default.CalendarMonth,
                            if (showingPast) vocabulary.accountEmptyPastHeading else vocabulary.accountEmptyHeading,
                            if (showingPast) null else vocabulary.accountEmptySubheading,
                        )
                    } else {
                        BookingDayGroups(rows, zone, open)
                    }
                }
            }
        }
    }
}

/** Upcoming and Past side by side, as iPhone Go's account schedule picks them. */
@Composable
private fun WindowSegments(past: Boolean, onChange: (Boolean) -> Unit) {
    val options = listOf(false to stringResource(R.string.acct_schedule_upcoming), true to stringResource(R.string.acct_schedule_past_segment))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == past,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) {
                Text(label)
            }
        }
    }
}

/** The bookings under their days' headers, each day a card of schedule rows. */
@Composable
private fun BookingDayGroups(rows: List<AccountBooking>, zone: DateFormatters, onOpen: (AccountBooking) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        rows.groupBy { zone.dayKey(it.startAt) }.forEach { (day, bookings) ->
            key(day) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionHeader(zone.dayHeader(bookings.first().startAt))
                    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                        Column {
                            bookings.forEachIndexed { index, booking ->
                                key(booking.id.raw) {
                                    if (index > 0) ScheduleDivider()
                                    BookingScheduleRow(booking, zone) { onOpen(booking) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One booking as the business schedule draws a row ([ScheduleRowLayout]): its start and end, the
 * title with the viewer's tag under it in the schedule's words and tones, the instructors, the
 * cover and a chevron. A league fixture keeps its team and meta lines.
 */
@Composable
private fun BookingScheduleRow(booking: AccountBooking, zone: DateFormatters, onClick: () -> Unit) {
    if (!booking.isFixture) {
        ScheduleRowLayout(
            title = booking.title,
            start = zone.time(booking.startAt),
            end = booking.endAt?.let(zone::time),
            tag = bookingScheduleTag(booking),
            instructors = booking.instructors,
            cover = booking.cover,
            onClick = onClick,
        )
        return
    }
    val brand = LocalBrandTheme.current
    val badge = bookingBadge(booking)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FixtureBookingLines(booking, zone, Modifier.weight(1f))
        badge?.let { (label, tone) ->
            Spacer(Modifier.width(Spacing.sm))
            StatusBadge(label, tone)
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
    }
}

/**
 * A booking's tag as the schedule's own row words it — Booked, Checked in, #3 on waitlist, Spot
 * offered — and, the one state only a booking has, Cancelled.
 */
@Composable
private fun bookingScheduleTag(booking: AccountBooking): RowStateTag? {
    val status = booking.status.lowercase()
    if (status == "cancelled") return RowStateTag(stringResource(R.string.acct_schedule_cancelled), StatusTone.Neutral)
    return rowStateBadge(
        ViewerBooking(status, booking.waitlistPosition, offered = status == "offered", checkedIn = booking.checkedIn),
        room = null,
    )
}

/** A booking's tag past a plain confirmation: a waitlist place, an offer or a cancellation. */
@Composable
private fun bookingBadge(booking: AccountBooking): Pair<String, StatusTone>? = when (booking.status.lowercase()) {
    "waitlisted" -> (
        booking.waitlistPosition?.let { stringResource(R.string.acct_schedule_waitlisted_at, it) }
            ?: stringResource(R.string.acct_schedule_waitlisted)
        ) to StatusTone.Warning
    "offered" -> stringResource(R.string.acct_schedule_offered) to StatusTone.Accent
    "cancelled" -> stringResource(R.string.acct_schedule_cancelled) to StatusTone.Neutral
    else -> null
}

/** Upcoming or Previous as the list's heading, a small chevron menu switching it. */
@Composable
private fun WindowHeading(past: Boolean, onChange: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val upcoming = stringResource(R.string.acct_schedule_upcoming)
    val previous = stringResource(R.string.acct_schedule_past)
    val current = if (past) previous else upcoming
    Box {
        Row(
            Modifier
                .clip(brand.radii.nested.mdShape)
                .clickable(role = Role.DropdownList) { open = true }
                .semantics(mergeDescendants = true) { heading() }
                .padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(current, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            Icon(Icons.Default.UnfoldMore, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfaceTertiaryBackground) {
            listOf(false to upcoming, true to previous).forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
                    trailingIcon = if (value == past) ({ Icon(Icons.Default.Check, contentDescription = null, tint = brand.accentText) }) else null,
                    onClick = {
                        open = false
                        onChange(value)
                    },
                )
            }
        }
    }
}

/**
 * One booking: the shared [BookingRowCard] (who runs it, title, when, where),
 * or a league fixture's team and meta lines. A confirmed booking carries no
 * badge; a waitlist, an offer or a cancellation does.
 */
@Composable
internal fun MyBookingCard(booking: AccountBooking, zone: DateFormatters, onClick: () -> Unit) {
    val badge = bookingBadge(booking)
    if (booking.isFixture) {
        SessionsCard(Modifier.fillMaxWidth().clickable(onClick = onClick), padding = Spacing.md) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                FixtureBookingLines(booking, zone, Modifier.weight(1f))
                badge?.let { (label, tone) -> StatusBadge(label, tone) }
            }
        }
    } else {
        BookingRowCard(
            title = booking.title,
            startAt = booking.startAt,
            locationName = booking.locationName,
            onClick = onClick,
            status = badge,
            // The app is the business's own: its mark rides the staff's photos without its name
            // joining the place line.
            mark = booking.businessName?.let { BookingRowBusiness(it, booking.businessIconUrl) },
            staff = booking.instructors.map { BookingSummaryPerson(it.name, it.imageUrl) },
            zone = zone.zone,
        )
    }
}

/**
 * A league fixture's booking, as the league's lists draw it
 * (the shared league match-row rules, "The account schedule"):
 * the team lines, then the meta lines — the date and time, then the location,
 * each behind its glyph.
 */
@Composable
private fun FixtureBookingLines(booking: AccountBooking, zone: DateFormatters, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // TalkBack hears the matchup, not two badges and two names run together.
        val matchup = stringResource(R.string.leagues_fixture_versus, booking.homeName.orEmpty(), booking.awayName.orEmpty())
        Box(Modifier.clearAndSetSemantics { contentDescription = matchup }) {
            FixtureTeamLines(booking.homeName.orEmpty(), booking.homeBadge, booking.awayName.orEmpty(), booking.awayBadge)
        }
        FixtureMetaLines(
            whenText = fixtureWhen(booking.startAt, zone, underDayHeader = false),
            where = booking.locationName,
        )
    }
}
