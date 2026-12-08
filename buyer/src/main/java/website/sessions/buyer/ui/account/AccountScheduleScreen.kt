package website.sessions.buyer.ui.account

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.data.CalendarFeed
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.schedule.FilterGroupHeader
import website.sessions.buyer.ui.schedule.FilterRow
import website.sessions.buyer.ui.schedule.FilterSegments
import website.sessions.buyer.ui.schedule.FilterSwitchRow
import website.sessions.buyer.ui.schedule.PendingScheduleSearch
import website.sessions.buyer.ui.schedule.ScheduleFilterAction
import website.sessions.buyer.ui.schedule.ScheduleFilterSheetFrame
import website.sessions.buyer.ui.schedule.StaffFilter
import website.sessions.buyer.ui.schedule.TimeOfDay
import website.sessions.buyer.ui.schedule.TimeOfDayFilter
import website.sessions.buyer.ui.schedule.scheduleSearchMatches
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.buyer.ui.widget.BookingSurfaces
import website.sessions.buyer.ui.widget.NextBooking
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.Spacing
import website.sessions.core.orders.OrderSearchField
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.vocabulary.vocabularyText

/**
 * Account › Schedule (`Routes.MY_SCHEDULE`): the viewer's own bookings at this business — the
 * web's account Schedule page and iPhone's. Pushed over the account, so the top bar's back arrow
 * returns there; the bar names the business underneath, so it never reads as the business's own
 * Schedule. A search field leads (a class's or an instructor's name), and the bar holds Add to
 * calendar (the business's feed of the viewer's bookings) and the one filter action: Booked (on;
 * turning it off opens the business's Schedule with the same search), Status (Upcoming / Past),
 * Activity, Staff and Time of day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScheduleScreen(
    navController: NavController,
    onBack: () -> Unit = { navController.popBackStack() },
    /** The business's Schedule: a tab to switch to in Blueprint, a screen to push in Go. */
    onOpenSchedule: () -> Unit = { navController.navigate(Routes.SCHEDULE) { launchSingleTop = true } },
    /**
     * Whether this list is every upcoming place the buyer has (Blueprint: one business), so it
     * replaces the next-booking widget's store; else (one business inside Go) it is merged in.
     */
    replacesWidget: Boolean = false,
) {
    val container = Deps.current
    val session = container.session
    val handle = LocalBusiness.current.requireHandle
    val chrome = LocalBusiness.current.chrome
    val phase by session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val account = rememberViewModel { AccountViewModel(container.repository) }
    val status by account.state.collectAsState()
    val refreshing by account.refreshing.collectAsState()
    val zone = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }

    var search by rememberSaveable { mutableStateOf("") }
    var past by rememberSaveable { mutableStateOf(false) }
    // Kept through a rotation, as the search and the window are.
    var activities by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf(emptySet<String>()) }
    var staff by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf(emptySet<String>()) }
    var times by rememberSaveable(stateSaver = TimeSetSaver) { mutableStateOf(emptySet<TimeOfDay>()) }
    var showFilters by remember { mutableStateOf(false) }
    val filtersActive = past || activities.isNotEmpty() || staff.isNotEmpty() || times.isNotEmpty()
    val clearFilters = {
        past = false
        activities = emptySet()
        staff = emptySet()
        times = emptySet()
    }

    LaunchedEffect(handle, signedIn) { if (signedIn) account.load(handle) }

    // The business's feed of the viewer's bookings, asked of its own endpoint. Null (no action)
    // until it answers, signed out, or when the server offers no link.
    val feed by produceState<CalendarFeed?>(null, handle, signedIn) {
        value = if (signedIn) suspendRunCatching { container.account.businessCalendarFeed(handle) }.getOrNull() else null
    }

    // The next-booking widget follows the account's upcoming places.
    val widgetContext = LocalContext.current.applicationContext
    val upcoming = (status as? LoadStatus.Loaded)?.value?.upcoming
    val businessName = chrome?.name.orEmpty()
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

    ScreenScaffold(
        title = stringResource(R.string.tab_schedule),
        // Its parent, as the web's trail names it: the viewer's own, not the business's Schedule.
        subtitle = stringResource(R.string.account_title),
        onBack = onBack,
        actions = {
            if (signedIn) {
                feed?.let { AddToCalendarAction(it) }
                ScheduleFilterAction(active = filtersActive, onClick = { showFilters = true })
            }
        },
    ) { padding ->
        if (!signedIn) {
            Box(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                BusinessSignInPrompt(
                    onSignIn = { session.requestSignIn(SignInIntent.Account) { account.refresh(handle) } },
                    title = stringResource(R.string.schedule_mine_signed_out_title),
                    message = null,
                    showsPerks = false,
                )
            }
            return@ScreenScaffold
        }
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { account.refresh(handle) },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                OrderSearchField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = stringResource(R.string.schedule_search),
                )
                when (val current = status) {
                    is LoadStatus.Idle, is LoadStatus.Loading -> AccountSkeletonList(4)
                    is LoadStatus.Failed -> AccountErrorCard(onRetry = { account.load(handle) })
                    is LoadStatus.Loaded -> AnimatedContent(past, label = "schedule window") { showingPast ->
                        val all = if (showingPast) current.value.previous else current.value.upcoming
                        val rows = all.filter { booking ->
                            (activities.isEmpty() || booking.title in activities) &&
                                (staff.isEmpty() || booking.instructors.any { it.name in staff }) &&
                                (times.isEmpty() || TimeOfDay.of(booking.startAt, zone.zone) in times) &&
                                scheduleSearchMatches(search, booking.title, null, booking.instructors)
                        }
                        when {
                            rows.isNotEmpty() -> BookingDayGroups(rows, zone) { booking ->
                                SessionPreview.of(booking).handOff(booking.sessionId.raw)
                                navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title))
                            }
                            all.isNotEmpty() || search.isNotBlank() -> EmptyState(
                                title = stringResource(R.string.schedule_mine_no_match),
                                icon = Icons.Outlined.FilterAlt,
                                compact = true,
                            ) {
                                SessionsButton(
                                    stringResource(R.string.schedule_clear_filters),
                                    onClick = {
                                        clearFilters()
                                        search = ""
                                    },
                                    variant = ButtonVariant.Secondary,
                                    fullWidth = false,
                                )
                            }
                            else -> AccountScheduleEmpty(showingPast, onBrowse = onOpenSchedule)
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        val summary = (status as? LoadStatus.Loaded)?.value
        val listed = summary?.let { it.upcoming + it.previous }.orEmpty()
        AccountScheduleFilterSheet(
            bookings = listed,
            past = past,
            onPastChange = { past = it },
            activities = activities,
            onToggleActivity = { activities = activities.toggled(it) },
            staff = staff,
            onToggleStaff = { staff = staff.toggled(it) },
            times = times,
            onToggleTime = { times = times.toggled(it) },
            onReset = clearFilters,
            onBookedOff = {
                showFilters = false
                PendingScheduleSearch.text.value = search
                onOpenSchedule()
            },
            onDismiss = { showFilters = false },
        )
    }
}

/** Nothing booked: the business vocabulary's words every client's account schedule uses, and a way to book. */
@Composable
private fun AccountScheduleEmpty(past: Boolean, onBrowse: () -> Unit) {
    val vocabulary = vocabularyText()
    EmptyState(
        title = if (past) vocabulary.accountEmptyPastHeading else vocabulary.accountEmptyHeading,
        icon = Icons.Outlined.CalendarMonth,
        message = if (past) null else vocabulary.accountEmptySubheading,
        compact = true,
    ) {
        if (!past) {
            SessionsButton(
                stringResource(R.string.homeblocks_browse_schedule),
                onClick = onBrowse,
                variant = ButtonVariant.Secondary,
                fullWidth = false,
            )
        }
    }
}

/**
 * Add to calendar in the top bar ([Icons.Outlined.EditCalendar]): a menu of Google Calendar's
 * subscribe link and the `.ics` feed, which the system hands to the viewer's calendar app.
 */
@Composable
private fun AddToCalendarAction(feed: CalendarFeed) {
    val context = LocalContext.current
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    // The .ics feed as `webcal://`, so the calendar app subscribes rather than importing once.
    val subscribe = feed.url.replaceFirst(Regex("^https?://"), "webcal://")
    fun launch(link: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.EditCalendar, contentDescription = stringResource(R.string.session_calendar_add))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfaceTertiaryBackground) {
            if (feed.googleUrl.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.schedule_calendar_google)) },
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                    onClick = {
                        open = false
                        launch(feed.googleUrl)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.acct_calendar_download)) },
                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                onClick = {
                    open = false
                    // No app for webcal: hand over the https feed instead.
                    if (launch(subscribe).isFailure) launch(feed.url)
                },
            )
        }
    }
}

/**
 * Account › Schedule's filter sheet: Booked (on — off opens the business's Schedule), Status
 * (Upcoming / Past), then Activity, Staff and Time of day from the viewer's own bookings.
 */
@Composable
private fun AccountScheduleFilterSheet(
    bookings: List<AccountBooking>,
    past: Boolean,
    onPastChange: (Boolean) -> Unit,
    activities: Set<String>,
    onToggleActivity: (String) -> Unit,
    staff: Set<String>,
    onToggleStaff: (String) -> Unit,
    times: Set<TimeOfDay>,
    onToggleTime: (TimeOfDay) -> Unit,
    onReset: () -> Unit,
    onBookedOff: () -> Unit,
    onDismiss: () -> Unit,
) {
    val titles = bookings.filterNot { it.isFixture }.map { it.title }.filter { it.isNotBlank() }.distinct().sorted()
    val people = bookings.flatMap { it.instructors }.distinctBy { it.name }.sortedBy { it.name }
    ScheduleFilterSheetFrame(onDismiss = onDismiss, onReset = onReset) {
        FilterSwitchRow(
            label = stringResource(R.string.schedule_filter_booked),
            icon = Icons.Outlined.EventAvailable,
            checked = true,
            onChange = { on -> if (!on) onBookedOff() },
        )
        FilterGroupHeader(stringResource(R.string.schedule_filter_status))
        FilterSegments(
            options = listOf(
                false to stringResource(R.string.acct_schedule_upcoming),
                true to stringResource(R.string.acct_schedule_past_segment),
            ),
            selected = past,
            onSelect = onPastChange,
            icon = { if (it) Icons.Outlined.Schedule else Icons.Outlined.EventAvailable },
        )
        if (titles.size > 1) {
            FilterGroupHeader(stringResource(R.string.schedule_filter_activity))
            titles.forEach { title -> FilterRow(title, title in activities, onToggle = { onToggleActivity(title) }) }
        }
        StaffFilter(people, staff, onToggle = onToggleStaff)
        TimeOfDayFilter(times, onToggle = onToggleTime)
    }
}

private val StringSetSaver = Saver<Set<String>, ArrayList<String>>(save = { ArrayList(it) }, restore = { it.toSet() })
private val TimeSetSaver = Saver<Set<TimeOfDay>, ArrayList<String>>(
    save = { set -> ArrayList(set.map { it.name }) },
    restore = { names -> names.mapNotNull { name -> TimeOfDay.entries.firstOrNull { it.name == name } }.toSet() },
)

private fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value
