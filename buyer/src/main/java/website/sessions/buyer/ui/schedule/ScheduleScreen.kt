package website.sessions.buyer.ui.schedule

import website.sessions.core.design.StatusTone
import website.sessions.core.design.StatusBadge
import website.sessions.buyer.data.ViewerBooking
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.scheduleTimeColumnWidth
import website.sessions.core.design.ScheduleTimeColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.graphics.vector.ImageVector
import website.sessions.buyer.data.ScheduleRoom
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.Avatar
import website.sessions.core.design.ScheduleCalendar
import website.sessions.core.design.ScheduleFilterBar
import website.sessions.core.design.ScheduleFilterChip
import website.sessions.core.design.ScheduleViewMode
import website.sessions.core.design.rememberScheduleViewMode
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.ui.account.BusinessSignInPrompt
import website.sessions.buyer.ui.account.AccountViewModel
import website.sessions.buyer.ui.account.MyScheduleContent
import website.sessions.buyer.ui.account.PendingMySchedule
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.AccountCircle
import website.sessions.core.design.CoverThumbnail
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.util.DateFormatters
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.StaffRef
import website.sessions.core.design.SessionCoverImage
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.appointments.BookingList
import website.sessions.buyer.ui.appointments.BookingSectionViewModel
import website.sessions.buyer.ui.leagues.LeaguesList
import website.sessions.buyer.ui.leagues.LeaguesSectionViewModel
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.locations.PlaceSwitcher
import website.sessions.buyer.ui.locations.SwitcherLocation
import website.sessions.buyer.ui.locations.rememberLocationSwitcherData
import website.sessions.buyer.ui.locations.PlaceDot
import website.sessions.buyer.data.PlaceMarker
import website.sessions.buyer.data.scheduleRowMarkers
import website.sessions.buyer.data.scheduleScopedToOneLocation
import website.sessions.core.vocabulary.vocabularyText

/**
 * The Schedule tab: the business's upcoming sessions as a day-headed list, a
 * week or a month, with pull to refresh — the iOS `ScheduleView`. One row of
 * chips leads it: the view, My bookings (the viewer's own bookings with this
 * business, on the same page) and Filters (the location /
 * activity / staff sheet, which the viewer's own bookings don't take).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    navController: NavController,
    /** Pushed rather than a tab (Sessions Go, from an instructor's "See all"): the back arrow. */
    onBack: (() -> Unit)? = null,
    /**
     * Only the viewer's own bookings here, with no switch back to the business's schedule: Sessions
     * Go's account at a business, whose Schedule is the buyer's bookings there — the web's account
     * schedule tab — where Blueprint turns its tab's My bookings on.
     */
    mineOnly: Boolean = false,
    /**
     * Opens with My bookings on, still switchable back to the whole schedule: Sessions Go's
     * account at a business, whose "your bookings" is the Schedule's My bookings view, as the
     * web's My bookings is a view of its Schedule.
     */
    startMine: Boolean = false,
    /**
     * The viewer's bookings here are all they have (Blueprint, one business): My sessions replaces
     * the next-booking widget's store rather than merging into it.
     */
    replacesWidget: Boolean = false,
    /** The view to open on until the viewer picks one (Sessions Kit's `view`). */
    defaultMode: ScheduleViewMode? = null,
    /** Where the viewer's List / Week / Month pick is kept; the apps' own keys when null. */
    modeKey: String? = null,
    /**
     * A location to open on, by its page slug (Sessions Kit's `location`, as the web embed's):
     * the switcher's pick at a business with per-location pages, the Filters sheet's location
     * otherwise.
     */
    initialLocation: String? = null,
) {
    val container = Deps.current
    val session = container.session
    val handle = LocalBusiness.current.requireHandle
    val chrome = LocalBusiness.current.chrome

    val viewModel = rememberViewModel { ScheduleViewModel(container.repository, container.locationSelections) }
    val state by viewModel.state.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()

    // Per-location pages: the switcher in the bar picks the location (by id),
    // and the filter sheet drops its location facet.
    val loaded = state.valueOrNull
    val byLocation = loaded?.hasLocationPages == true
    val switcherLocationId by viewModel.selectedLocation(handle).collectAsState()
    val switcherLocations = remember(loaded?.locations) {
        loaded?.locations.orEmpty().map { SwitcherLocation(it.id.raw, it.name, it.detail) }
    }
    val switcher = rememberLocationSwitcherData(byLocation, switcherLocations, switcherLocationId, chrome?.name)
    // Recompute the grouping when any selection changes.
    val selectedLocations by viewModel.selectedLocations.collectAsState()
    // More than one location, and not narrowed to one of them (its page, or
    // the Filters sheet's one location when there are no pages): each row
    // names its place with its dot.
    val markers = remember(byLocation, switcherLocationId, selectedLocations, loaded?.locations, chrome?.name) {
        val scoped = scheduleScopedToOneLocation(
            byLocation = byLocation,
            switcherLocationId = switcherLocationId,
            filteredLocations = selectedLocations,
            locationIds = loaded?.locations.orEmpty().map { it.id.raw },
        )
        scheduleRowMarkers(loaded?.locations.orEmpty().map { it.id.raw to it.name }, chrome?.name, scoped)
    }
    val selectedActivities by viewModel.selectedActivities.collectAsState()
    val selectedInstructors by viewModel.selectedInstructors.collectAsState()
    val filtersActive = (!byLocation && selectedLocations.isNotEmpty()) ||
        selectedActivities.isNotEmpty() ||
        selectedInstructors.isNotEmpty()

    val filterCount = (if (byLocation) 0 else selectedLocations.size) + selectedActivities.size + selectedInstructors.size

    var showFilters by remember { mutableStateOf(false) }
    // List, week or month, kept on this device: the white label's schedule
    // has one key, a schedule Go pushes another.
    var savedMode by rememberScheduleViewMode(modeKey ?: if (onBack == null) "blueprint" else "go_business_schedule", default = defaultMode)
    // The account's own schedule is a list: Upcoming and Past, no calendar to switch to.
    val mode = if (mineOnly) ScheduleViewMode.List else savedMode

    // My bookings: the viewer's own bookings here.
    val phase by session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    var mine by rememberSaveable { mutableStateOf(mineOnly || startMine) }
    var past by rememberSaveable { mutableStateOf(false) }
    val account = rememberViewModel { AccountViewModel(container.repository) }
    val accountStatus by account.state.collectAsState()
    val accountRefreshing by account.refreshing.collectAsState()
    // Turns My bookings on (signing the viewer in first) or off.
    val setMine: (Boolean) -> Unit = { on ->
        if (!on) {
            mine = false
        } else if (session.phase.value is AppPhase.SignedIn) {
            mine = true
            account.refresh(handle)
        } else {
            session.requestSignIn(SignInIntent.Account) {
                mine = true
                account.refresh(handle)
            }
        }
    }
    // Signed out underneath it: back to the business's schedule.
    // (The account's own schedule has nothing else to show: it stays on the bookings.)
    LaunchedEffect(signedIn) { if (!signedIn && !mineOnly) mine = false }
    LaunchedEffect(mine, handle) { if (mine) account.load(handle) }
    // Settings' Upcoming: this page, showing only the viewer's own.
    val pendingMine by PendingMySchedule.requested.collectAsState()
    LaunchedEffect(pendingMine) {
        if (pendingMine && onBack == null) {
            PendingMySchedule.requested.value = false
            setMine(true)
        }
    }
    // A session page's "More <class>": this page, filtered to that class.
    val pendingClass by PendingClassSchedule.activityName.collectAsState()
    LaunchedEffect(pendingClass) {
        pendingClass?.let { name ->
            PendingClassSchedule.activityName.value = null
            viewModel.clearFilters()
            viewModel.toggleActivity(name)
        }
    }
    // A location the opener named: picked once the schedule knows the business's locations.
    var appliedLocation by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialLocation, loaded) {
        val data = loaded ?: return@LaunchedEffect
        if (initialLocation == null || appliedLocation == initialLocation) return@LaunchedEffect
        appliedLocation = initialLocation
        val location = data.locations.firstOrNull { it.slug.equals(initialLocation, ignoreCase = true) } ?: run {
            android.util.Log.w("SessionsSchedule", "No location with the page slug \"$initialLocation\"")
            return@LaunchedEffect
        }
        if (data.hasLocationPages) {
            viewModel.selectLocation(handle, location.id.raw)
        } else if (location.name !in viewModel.selectedLocations.value) {
            viewModel.toggleLocation(location.name)
        }
    }
    // A calendar looks ahead: it lays out the upcoming bookings.
    LaunchedEffect(mode) { if (mode != ScheduleViewMode.List) past = false }

    val filterBar: @Composable () -> Unit = {
        ScheduleFilterBar(mode, onModeChange = { savedMode = it }) {
            // Blueprint's tab and the schedule Go pushes both offer it; signed
            // out, it raises the sign-in sheet first. The account's own
            // schedule is only the viewer's, so it has no switch.
            if (!mineOnly) {
                ScheduleFilterChip(
                    // A performance's buyer holds tickets: "My tickets".
                    title = stringResource(if (vocabularyText().vocabulary.saysTickets) R.string.schedule_filter_mine_tickets else R.string.schedule_filter_mine),
                    isOn = mine,
                    onClick = { setMine(!mine) },
                    icon = Icons.Outlined.AccountCircle,
                )
            }
            if (!mine) {
                ScheduleFilterChip(
                    title = if (filtersActive) {
                        stringResource(R.string.schedule_filter_count, filterCount)
                    } else {
                        stringResource(R.string.schedule_filter_title)
                    },
                    isOn = filtersActive,
                    onClick = { showFilters = true },
                    icon = Icons.Default.FilterList,
                    showsChevron = true,
                )
            }
        }
    }

    val brand = LocalBrandTheme.current
    val formatters = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }

    // The web lists a business's leagues in its schedule section, and a
    // league-only business has no class schedule beside them.
    val leaguesViewModel = rememberViewModel { LeaguesSectionViewModel(container.leagues) }
    val leagues by leaguesViewModel.leagues.collectAsState()
    // A booking business's schedule is its bookable times (the web's "Book a time").
    val bookingViewModel = rememberViewModel { BookingSectionViewModel(container.appointments) }
    val bookable by bookingViewModel.activities.collectAsState()

    // The account's own schedule never shows the business's: nothing of it to load.
    LaunchedEffect(handle) {
        if (mineOnly) return@LaunchedEffect
        viewModel.load(handle)
        leaguesViewModel.load(handle)
        bookingViewModel.load(handle)
    }

    ScreenScaffold(
        onBack = onBack,
        title = stringResource(R.string.tab_schedule),
        // The account's schedule names the business its bookings are at.
        subtitle = if (mineOnly) chrome?.name else null,
        actions = {
            if (!mineOnly) PlaceSwitcher(switcher, onSelect = { viewModel.selectLocation(handle, it) })
        },
    ) { padding ->
        val listPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = padding.calculateTopPadding() + Spacing.lg,
            bottom = padding.calculateBottomPadding() + Spacing.lg,
        )
        // The account's own schedule, signed out underneath it: the designed sign-in state.
        if (mineOnly && !signedIn) {
            Box(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                // The My bookings page's own shorter copy: no perks, and it is the schedule.
                BusinessSignInPrompt(
                    onSignIn = { session.requestSignIn(SignInIntent.Account) { account.refresh(handle) } },
                    title = stringResource(R.string.schedule_mine_signed_out_title),
                    message = null,
                    showsPerks = false,
                )
            }
            return@ScreenScaffold
        }
        if (mine) {
            PullToRefreshBox(
                isRefreshing = accountRefreshing,
                onRefresh = { account.refresh(handle) },
                modifier = Modifier.padding(
                    start = padding.calculateStartPadding(LayoutDirection.Ltr),
                    end = padding.calculateEndPadding(LayoutDirection.Ltr),
                ).fillMaxSize(),
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(listPadding),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    // The account's own schedule has no view or filter to choose.
                    if (!mineOnly) filterBar()
                    MyScheduleContent(
                        status = accountStatus,
                        mode = mode,
                        past = past,
                        onPastChange = { past = it },
                        zone = formatters,
                        navController = navController,
                        onRetry = { account.load(handle) },
                        accountPage = mineOnly,
                        replacesWidget = replacesWidget,
                    )
                }
            }
            return@ScreenScaffold
        }
        LoadStateContent(
            status = state,
            onRetry = { viewModel.load(handle) },
            skeleton = { ScheduleSkeleton(listPadding) },
            modifier = Modifier.padding(
                start = padding.calculateStartPadding(LayoutDirection.Ltr),
                end = padding.calculateEndPadding(LayoutDirection.Ltr),
            ),
        ) { data ->
            val sessions = viewModel.filteredSessions(data, switcherLocationId)
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    viewModel.refresh(handle)
                    leaguesViewModel.load(handle)
                    bookingViewModel.load(handle)
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (sessions.isEmpty() && leagues.isEmpty() && bookable.isEmpty()) {
                    // Scrollable so the empty state can still be pulled to refresh.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val height = maxHeight
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Box(Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = listPadding.calculateTopPadding())) {
                                filterBar()
                            }
                            ScheduleEmptyState(
                                filtersActive = filtersActive,
                                onClearFilters = { viewModel.clearFilters() },
                                modifier = Modifier.height(height),
                            )
                        }
                    }
                } else {
                    val groups = sessions.groupBy { formatters.dayKey(it.startAt) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    ) {
                        item(key = "filter-bar") { filterBar() }
                        if (mode != ScheduleViewMode.List) {
                            // The business's sessions on a week or a month.
                            item(key = "calendar") {
                                if (sessions.isEmpty()) {
                                    ScheduleEmptyState(
                                        filtersActive = filtersActive,
                                        onClearFilters = { viewModel.clearFilters() },
                                        modifier = Modifier.padding(top = Spacing.xl),
                                    )
                                } else {
                                    ScheduleCalendar(
                                        mode = mode,
                                        items = sessions,
                                        date = { it.startAt },
                                        key = { it.id.raw },
                                        zone = formatters.zone,
                                    ) { sessionItem ->
                                        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                                            ScheduleRow(
                                                session = sessionItem,
                                                formatters = formatters,
                                                place = sessionItem.locationId?.raw?.let(markers::get),
                                                onClick = {
                                                    SessionPreview.of(sessionItem, data.sessions).handOff(sessionItem.id.raw)
                                                    navController.navigate(Routes.session(sessionItem.id.raw, title = sessionItem.title))
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            return@LazyColumn
                        }
                        if (bookable.isNotEmpty()) {
                            item(key = "booking") { BookingList(bookable, navController) }
                        }
                        if (leagues.isNotEmpty()) {
                            item(key = "leagues") { LeaguesList(leagues, navController) }
                        }
                        if (sessions.isEmpty() && filtersActive) {
                            item(key = "filtered-empty") {
                                EmptyState(
                                    title = vocabularyText().scheduleNoMatching,
                                    icon = Icons.Outlined.FilterAlt,
                                    compact = true,
                                    modifier = Modifier.animateItem(),
                                ) {
                                    SessionsButton(
                                        stringResource(R.string.schedule_clear_filters),
                                        onClick = { viewModel.clearFilters() },
                                        variant = ButtonVariant.Secondary,
                                        fullWidth = false,
                                    )
                                }
                            }
                        }
                        groups.forEach { (_, daySessions) ->
                            val first = daySessions.first()
                            item(key = "header-${first.id.raw}") {
                                SectionHeader(formatters.dayHeader(first.startAt), Modifier.animateItem())
                            }
                            item(key = "card-${first.id.raw}") {
                                SessionsCard(modifier = Modifier.animateItem(), padding = 0.dp) {
                                    Column {
                                        daySessions.forEachIndexed { index, sessionItem ->
                                            key(sessionItem.id.raw) {
                                                if (index > 0) ScheduleDivider()
                                                ScheduleRow(
                                                    session = sessionItem,
                                                    formatters = formatters,
                                                    place = sessionItem.locationId?.raw?.let(markers::get),
                                                    onClick = {
                                                        SessionPreview.of(sessionItem, data.sessions).handOff(sessionItem.id.raw)
                                                        navController.navigate(Routes.session(sessionItem.id.raw, title = sessionItem.title))
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        val loaded = state.valueOrNull
        if (loaded != null) {
            FilterSheet(
                data = loaded,
                viewModel = viewModel,
                onDismiss = { showFilters = false },
            )
        }
    }
}

/** The designed empty schedule: nothing published, or nothing left after the filters. */
@Composable
private fun ScheduleEmptyState(
    filtersActive: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (filtersActive) {
        EmptyState(
            title = vocabularyText().scheduleNoMatching,
            icon = Icons.Outlined.FilterAlt,
            modifier = modifier,
        ) {
            SessionsButton(
                stringResource(R.string.schedule_clear_filters),
                onClick = onClearFilters,
                variant = ButtonVariant.Secondary,
                fullWidth = false,
            )
        }
    } else {
        EmptyState(
            title = vocabularyText().scheduleNoneUpcoming,
            icon = Icons.Outlined.EventBusy,
            message = vocabularyText().scheduleEmptyHint,
            modifier = modifier,
        )
    }
}

@Composable
fun ScheduleDivider() {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = Spacing.lg)
            .height(0.5.dp)
            .background(brand.surfacePrimaryBorder.copy(alpha = 0.5f)),
    )
}

/**
 * The schedule while it loads: two day groups — a section header over a card
 * of rows — in the loaded list's own padding, spacing, card and row layout.
 */
@Composable
private fun ScheduleSkeleton(contentPadding: PaddingValues) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        listOf(3, 2).forEachIndexed { group, rows ->
            key(group) {
                SkeletonText(18, SessionsType.sectionTitle)
                SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                    Column {
                        repeat(rows) { index ->
                            key(index) {
                                if (index > 0) ScheduleDivider()
                                ScheduleRowSkeleton()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A [ScheduleRow] with placeholders in its time, title and detail positions. */
/** A [ScheduleRow] while it loads, in its time column and title lines. */
@Composable
fun ScheduleRowSkeleton() {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(scheduleTimeColumnWidth())) {
            SkeletonText(5, SessionsType.rowSubtitle)
            SkeletonText(5, SessionsType.caption)
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            SkeletonText(16, SessionsType.rowTitleStrong)
            Spacer(Modifier.height(Spacing.xs))
            SkeletonText(14, SessionsType.caption)
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued.copy(alpha = 0.4f),
        )
    }
}

/**
 * One session on a schedule: its times, title, instructors with their photos,
 * the place's dot and name for a business with more than one location, and
 * one tag for the row's state in the web schedule's words and tones (Checked
 * in, Booked, #3 on waitlist, Spot offered; else Full, Waitlist, 1 left, Few
 * left). Go's business page lists its inline schedule with it too. No price on
 * the row — the same row on every buyer client (the price is on the session
 * page).
 */
@Composable
fun ScheduleRow(
    session: ScheduleSession,
    formatters: DateFormatters,
    onClick: () -> Unit,
    /**
     * Where it is, for a business with more than one location on a view not
     * scoped to one of them: "● Downtown". Null draws no place line.
     */
    place: PlaceMarker? = null,
) {
    ScheduleRowLayout(
        title = session.title,
        start = formatters.time(session.startAt),
        end = session.endAt?.let(formatters::time),
        tag = rowStateBadge(session.viewerBooking, session.room),
        instructors = session.instructors,
        cover = session.cover,
        onClick = onClick,
        place = place,
    )
}

/**
 * A schedule row's layout, for anything the schedule lists as a session — its own rows and the
 * viewer's bookings under My bookings: the accent start over the end, the title with its one tag
 * under it, the instructors with their photos, the place's dot, the cover and a chevron.
 */
@Composable
internal fun ScheduleRowLayout(
    title: String,
    start: String,
    end: String?,
    tag: RowStateTag?,
    instructors: List<StaffRef>,
    cover: SessionCoverImage?,
    onClick: () -> Unit,
    place: PlaceMarker? = null,
) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left time column: the shared metrics iOS and Go use, one line each.
        ScheduleTimeColumn(start = start, end = end)
        Spacer(Modifier.width(Spacing.md))

        // Center column: title, the viewer's place, instructors, location.
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = SessionsType.rowTitleStrong,
                color = brand.surfacePrimaryText,
            )
            // The viewer's own place under its name, as the web's schedule tags it: Booked,
            // #3 on waitlist, Spot offered.
            tag?.let {
                Spacer(Modifier.height(Spacing.xs))
                StatusBadge(it.label, it.tone, it.icon)
            }
            if (instructors.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val shown = instructors.take(3)
                    shown.forEachIndexed { index, staff ->
                        Box(modifier = Modifier.offset(x = (index * -6).dp)) {
                            Avatar(staff.imageUrl, staff.initials, diameter = 22.dp)
                        }
                    }
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        instructors.joinToString(", ") { it.name },
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
            }
            if (place != null) {
                Spacer(Modifier.height(Spacing.xs))
                // The dot leads, so a studio is recognisable down the column.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaceDot(place.color, diameter = 8.dp)
                    Text(
                        place.name,
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
            }
        }

        // The class's cover art, when it has one.
        cover?.let {
            Spacer(Modifier.width(Spacing.sm))
            CoverThumbnail(it, 48.dp)
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
        )
    }
}

/** A schedule row's one tag: its words, tone and glyph (null for the tone's dot). */
internal data class RowStateTag(
    val label: String,
    val tone: StatusTone,
    val icon: ImageVector? = null,
)

/**
 * The row's tag, as the web schedule words and tones it: the viewer's own
 * place first, in the accent, else how full the room is. Null for an open
 * session the viewer isn't in.
 */
@Composable
internal fun rowStateBadge(booking: ViewerBooking?, room: ScheduleRoom?): RowStateTag? = when {
    booking != null && (booking.offered || booking.status == "offered") ->
        RowStateTag(stringResource(R.string.schedule_row_offered), StatusTone.Neutral)
    booking?.status == "waitlisted" -> RowStateTag(
        booking.waitlistPosition?.let { stringResource(R.string.schedule_row_waitlisted_at, it) }
            ?: stringResource(R.string.schedule_row_waitlisted),
        StatusTone.Accent,
        Icons.Outlined.Schedule,
    )
    booking?.status == "confirmed" && booking.checkedIn ->
        RowStateTag(stringResource(R.string.schedule_row_checked_in), StatusTone.Accent, Icons.Outlined.CheckCircle)
    booking?.status == "confirmed" ->
        RowStateTag(stringResource(R.string.schedule_row_booked), StatusTone.Accent, Icons.Filled.Check)
    else -> when (room) {
        ScheduleRoom.WaitlistOpen ->
            RowStateTag(stringResource(R.string.schedule_row_waitlist), StatusTone.Neutral, Icons.Outlined.Schedule)
        ScheduleRoom.Full -> RowStateTag(stringResource(R.string.schedule_row_full), StatusTone.Neutral)
        ScheduleRoom.LastSpot -> RowStateTag(stringResource(R.string.schedule_row_last_spot), StatusTone.Warning)
        ScheduleRoom.FewLeft -> RowStateTag(stringResource(R.string.schedule_row_few_left), StatusTone.Warning)
        null -> null
    }
}

/**
 * One class's dates asked for from a session page's More group: set before navigating to the
 * schedule, consumed (as a filter on that class) by [ScheduleScreen] — iOS's
 * `TabRouter.pendingActivityFilter`.
 */
object PendingClassSchedule {
    val activityName = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}
