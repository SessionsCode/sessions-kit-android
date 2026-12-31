package website.sessions.buyer.ui.account

import androidx.compose.runtime.remember
import website.sessions.buyer.ui.SessionZoom
import website.sessions.buyer.ui.sessionZoomSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import website.sessions.buyer.R
import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.data.ViewerBooking
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.leagues.FixtureMetaLines
import website.sessions.buyer.ui.leagues.FixtureTeamLines
import website.sessions.buyer.ui.leagues.fixtureWhen
import website.sessions.buyer.ui.schedule.RowStateTag
import website.sessions.buyer.ui.schedule.ScheduleDivider
import website.sessions.buyer.ui.schedule.ScheduleRowLayout
import website.sessions.buyer.ui.schedule.rowStateBadge
import website.sessions.core.design.BookingSummaryPerson
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Peekable
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.util.DateFormatters

/**
 * Account › Schedule, the viewer's own bookings at this business ([AccountScheduleScreen]), pushed
 * over the account: Blueprint switches to its Account tab first, so Back lands on the account.
 * Every "my bookings" way in — Home's account card, Upcoming's See all, an `/account/schedule`
 * link — comes here, never to the business's Schedule.
 */
fun NavController.showMySchedule() {
    navigate(Routes.ACCOUNT) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    navigate(Routes.MY_SCHEDULE) { launchSingleTop = true }
}

/** The bookings under their days' headers, each day a card of schedule rows. */
@Composable
internal fun BookingDayGroups(rows: List<AccountBooking>, zone: DateFormatters, onOpen: (AccountBooking) -> Unit) {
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
 * title, the instructors, the viewer's tag at the row's end in the schedule's words and tones,
 * and a chevron. A league fixture keeps its team and meta lines.
 */
@Composable
private fun BookingScheduleRow(booking: AccountBooking, zone: DateFormatters, onClick: () -> Unit) {
    if (!booking.isFixture) {
        // The row the session page grows out of, once tapped.
        val zoomRow = remember { Any() }
        val tag = bookingScheduleTag(booking)
        val open = {
            SessionZoom.tap(zoomRow)
            onClick()
        }
        // A press and hold shows the session larger, View session (the tap) leading its choices.
        val peek = booking.peekContent(tag?.let { it.label to it.tone })
        Peekable(
            preview = { BookingRowPeek(peek, zone.zone) },
            actions = bookingPeekActions(peek, onOpen = open),
        ) {
            ScheduleRowLayout(
                modifier = Modifier.sessionZoomSource(booking.sessionId.raw, zoomRow),
                title = booking.title,
                start = zone.time(booking.startAt),
                end = booking.endAt?.let(zone::time),
                tag = tag,
                instructors = booking.instructors,
                onClick = open,
            )
        }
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
 * A booking's tag as the schedule's own row words it — Checked in, #3 on waitlist, Spot offered —
 * and, the one state only a booking has, Cancelled. A plain confirmed place carries none: every
 * row on the viewer's own schedule is booked, so a Booked pill on each would say nothing (the web
 * and iPhone account schedules leave it off too).
 */
@Composable
private fun bookingScheduleTag(booking: AccountBooking): RowStateTag? {
    val status = booking.status.lowercase()
    if (status == "cancelled") return RowStateTag(stringResource(R.string.acct_schedule_cancelled), StatusTone.Neutral)
    if (status == "confirmed" && !booking.checkedIn) return null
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
        val peek = booking.peekContent(badge)
        Peekable(
            preview = { BookingRowPeek(peek, zone.zone) },
            actions = bookingPeekActions(peek, onOpen = onClick),
        ) {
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
