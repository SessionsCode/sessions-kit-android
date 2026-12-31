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
import website.sessions.buyer.data.ScheduleHolding
import website.sessions.core.util.listedNames
import website.sessions.core.vocabulary.LocalVocabulary
import website.sessions.core.vocabulary.VocabularyTerm
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import website.sessions.core.orders.OrderSearchField
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.People
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import website.sessions.buyer.ui.account.BookingRowBusiness
import website.sessions.buyer.ui.leagues.FixtureTeamLines
import website.sessions.core.design.BookingSummaryPerson
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FilterAlt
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.Avatar
import website.sessions.core.design.ScheduleWeek
import website.sessions.core.design.rememberScheduleCalendarState
import website.sessions.core.design.scheduleCalendar
import website.sessions.core.design.ScheduleWeekAgenda
import website.sessions.core.design.scheduleWeekSections
import website.sessions.core.design.ScheduleViewMode
import website.sessions.core.design.rememberScheduleViewMode
import website.sessions.buyer.app.AppPhase
import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Peekable
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.rememberDateFormatters
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.StaffRef
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.session.SessionPages
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.buyer.ui.SessionZoom
import website.sessions.buyer.ui.sessionZoomSource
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
 * week or a month, with pull to refresh — the iOS `ScheduleView`. The top bar
 * holds only the layout (List, Week, Month), so nothing covers the page menu
 * its title opens; search is the floating button at the screen's bottom end,
 * opening [ScheduleSearchView] — the field (a class's or an instructor's name)
 * with Location, Activity, Staff, Time of day and Booking as filter chips under
 * it. The schedule itself always shows everything. Sessions Kit's element, inside a host's own
 * screen, keeps the search field leading the list and the top bar's filter action opening
 * [FilterSheet] instead (`searchButton = false`). The viewer's own bookings are Account › Schedule
 * ([website.sessions.buyer.ui.account.AccountScheduleScreen]); here the ones
 * they hold stand out in the business's accent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    navController: NavController,
    /** Pushed rather than a tab (Sessions Go, from an instructor's "See all"): the back arrow. */
    onBack: (() -> Unit)? = null,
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
    /**
     * Search behind a floating button at the bottom end, opening [ScheduleSearchView] (the apps).
     * False: the search field leads the list and the bar's filter action opens [FilterSheet], so
     * an element inside a host's screen (Sessions Kit) adds no floating button or full-screen view.
     */
    searchButton: Boolean = true,
) {
    val container = Deps.current
    val session = container.session
    val handle = LocalBusiness.current.requireHandle
    val chrome = LocalBusiness.current.chrome

    val viewModel = rememberViewModel { ScheduleViewModel(container.repository, container.locationSelections) }
    val state by viewModel.state.collectAsState()
    // An activity or instructor picked on the home page opens the Schedule on them.
    val request by container.scheduleRequests.flow(handle).collectAsState()
    LaunchedEffect(request) {
        val pending = request ?: return@LaunchedEffect
        viewModel.showOnly(pending.activity, pending.instructor)
        container.scheduleRequests.consume(handle, pending)
    }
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
    val selectedTimes by viewModel.selectedTimes.collectAsState()
    val bookingFilter by viewModel.booking.collectAsState()
    val search by viewModel.search.collectAsState()
    val filtersActive = (!byLocation && selectedLocations.isNotEmpty()) ||
        selectedActivities.isNotEmpty() ||
        selectedInstructors.isNotEmpty() ||
        selectedTimes.isNotEmpty() ||
        bookingFilter != BookingFilter.Any
    // A search or filter on: the search view left narrowing its results (the button says so), or
    // the inline field's list narrowed.
    val narrowedInSearch = filtersActive || search.isNotBlank()

    // The search view, over the schedule. Saved, so Back from a session it opened lands on it again.
    var searching by rememberSaveable { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    // List, week or month, kept on this device: the white label's schedule
    // has one key, a schedule Go pushes another.
    var mode by rememberScheduleViewMode(modeKey ?: if (onBack == null) "blueprint" else "go_business_schedule", default = defaultMode)

    val phase by session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    // Signed out underneath it: nothing of theirs to filter by.
    LaunchedEffect(signedIn) { if (!signedIn) viewModel.setBooking(BookingFilter.Any) }
    // Account › Schedule's Booked switch, turned off: this page, carrying its search.
    val pendingSearch by PendingScheduleSearch.text.collectAsState()
    LaunchedEffect(pendingSearch) {
        pendingSearch?.let { text ->
            PendingScheduleSearch.text.value = null
            viewModel.clearFilters()
            viewModel.setSearch(text)
            searching = searchButton
        }
    }
    // A session page's "More <class>": this page, filtered to that class.
    val pendingClass by PendingClassSchedule.activityName.collectAsState()
    LaunchedEffect(pendingClass) {
        pendingClass?.let { name ->
            PendingClassSchedule.activityName.value = null
            viewModel.clearFilters()
            viewModel.setSearch("")
            viewModel.toggleActivity(name)
            searching = searchButton
        }
    }
    // A session page's "More with <instructor>" or their sheet's See all: this page, filtered to them.
    val pendingInstructor by PendingClassSchedule.instructorName.collectAsState()
    LaunchedEffect(pendingInstructor) {
        pendingInstructor?.let { name ->
            PendingClassSchedule.instructorName.value = null
            viewModel.clearFilters()
            viewModel.toggleInstructor(name)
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

    val searchField: @Composable () -> Unit = {
        OrderSearchField(
            value = search,
            onValueChange = viewModel::setSearch,
            placeholder = stringResource(R.string.schedule_search),
        )
    }

    val formatters = rememberDateFormatters(chrome?.timezone)
    // A row's long press: this schedule filtered to the class's dates, or to one instructor — what
    // a session page's "More dates for …" and "More from …" open — in the search view where the
    // schedule narrows there.
    val showClass: (String) -> Unit = { name ->
        viewModel.showOnly(activity = name, instructor = null)
        searching = searchButton
    }
    val showInstructor: (String) -> Unit = { name ->
        viewModel.showOnly(activity = null, instructor = name)
        searching = searchButton
    }

    // The web lists a business's leagues in its schedule section, and a
    // league-only business has no class schedule beside them.
    val leaguesViewModel = rememberViewModel { LeaguesSectionViewModel(container.leagues) }
    val leagues by leaguesViewModel.leagues.collectAsState()
    // A booking business's schedule is its bookable times (the web's "Book a time").
    val bookingViewModel = rememberViewModel { BookingSectionViewModel(container.appointments) }
    val bookable by bookingViewModel.activities.collectAsState()

    LaunchedEffect(handle) {
        viewModel.load(handle)
        leaguesViewModel.load(handle)
        bookingViewModel.load(handle)
    }

    // Week and Month's picked day, kept while the layout or the filters change.
    val calendar = rememberScheduleCalendarState()
    val noneUpcoming = vocabularyText().scheduleNoneUpcoming

    if (searchButton && searching && loaded != null) {
        // Keyed on every selection, as the schedule's own list is.
        val results = remember(loaded, switcherLocationId, formatters, search, selectedLocations, selectedActivities, selectedInstructors, selectedTimes, bookingFilter) {
            viewModel.filteredSessions(loaded, switcherLocationId, formatters.zone)
        }
        ScheduleSearchView(
            data = loaded,
            sessions = results,
            viewModel = viewModel,
            formatters = formatters,
            markers = markers,
            showsBooking = signedIn,
            filtersActive = filtersActive,
            onOpen = { sessionItem ->
                SessionPages.open(navController, sessionItem.id.raw, results) { SessionPreview.of(it, loaded.sessions) }
            },
            repeating = remember(loaded) { repeatingActivities(loaded.sessions) },
            onMoreOf = showClass,
            onMoreFrom = showInstructor,
            onClose = { searching = false },
        )
        return
    }

    ScreenScaffold(
        onBack = onBack,
        title = stringResource(R.string.tab_schedule),
        navPage = website.sessions.buyer.ui.home.BusinessNavPage.Schedule,
        // A search field leading the page: the title names it from the start.
        namesPageInBar = !searchButton,
        actions = {
            PlaceSwitcher(switcher, onSelect = { viewModel.selectLocation(handle, it) })
            if (searchButton) {
                ScheduleLayoutAction(mode = mode, onModeChange = { mode = it })
            } else {
                ScheduleFilterAction(active = filtersActive, onClick = { showFilters = true })
            }
        },
    ) { padding ->
      Box(Modifier.fillMaxSize()) {
        val listPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = padding.calculateTopPadding() + Spacing.lg,
            // Room for the search button over the last row.
            bottom = padding.calculateBottomPadding() + Spacing.lg + if (searchButton) ScheduleSearchButtonClearance else 0.dp,
        )
        LoadStateContent(
            status = state,
            onRetry = { viewModel.load(handle) },
            skeleton = { ScheduleSkeleton(listPadding) },
            modifier = Modifier.padding(
                start = padding.calculateStartPadding(LayoutDirection.Ltr),
                end = padding.calculateEndPadding(LayoutDirection.Ltr),
            ),
        ) { data ->
            // With the search button, everything at the switcher's place: the search view
            // narrows, never this list. Keyed on every selection, so a change to any of them (the
            // search as it's typed) filters again.
            val sessions = remember(data, switcherLocationId, formatters, search, selectedLocations, selectedActivities, selectedInstructors, selectedTimes, bookingFilter) {
                viewModel.filteredSessions(data, switcherLocationId, formatters.zone, narrowed = !searchButton)
            }
            val narrowed = !searchButton && narrowedInSearch
            // Bookable times and leagues aren't sessions to search or filter: they step aside
            // while the list is narrowed.
            val shownLeagues = if (narrowed) emptyList() else leagues
            val shownBookable = if (narrowed) emptyList() else bookable
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    viewModel.refresh(handle)
                    leaguesViewModel.load(handle)
                    bookingViewModel.load(handle)
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (sessions.isEmpty() && shownLeagues.isEmpty() && shownBookable.isEmpty()) {
                    // Scrollable so the empty state can still be pulled to refresh.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val height = maxHeight
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            if (!searchButton) {
                                Box(Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = listPadding.calculateTopPadding())) {
                                    searchField()
                                }
                            }
                            ScheduleEmptyState(
                                filtersActive = narrowed,
                                onClearFilters = {
                                    viewModel.clearFilters()
                                    viewModel.setSearch("")
                                },
                                modifier = Modifier.height(height),
                            )
                        }
                    }
                } else {
                    val weeks = remember(sessions, formatters.zone) { ScheduleWeek.group(sessions, { it.startAt }, formatters.zone) }
                    val openSession: (ScheduleSession) -> Unit = { sessionItem ->
                        SessionPages.open(navController, sessionItem.id.raw, sessions) { SessionPreview.of(it, data.sessions) }
                    }
                    val repeating = remember(data) { repeatingActivities(data.sessions) }
                    val dayCard: @Composable (List<ScheduleSession>) -> Unit = { daySessions ->
                        ScheduleDayCard(
                            daySessions,
                            formatters,
                            markers,
                            onOpen = openSession,
                            repeating = repeating,
                            onMoreOf = showClass,
                            onMoreFrom = showInstructor,
                        )
                    }
                    if (mode == ScheduleViewMode.Week && sessions.isNotEmpty()) {
                        // The week as one list, its header and strip pinned under the bar as the
                        // list's index, each day's heading pinned under them.
                        val everything = remember(data, switcherLocationId, formatters, narrowed) {
                            if (narrowed) viewModel.filteredSessions(data, switcherLocationId, formatters.zone, narrowed = false) else emptyList()
                        }
                        val hidden = remember(everything, formatters.zone) {
                            everything.map { it.startAt.atZone(formatters.zone).toLocalDate() }.toSet()
                        }
                        ScheduleWeekAgenda(
                            state = calendar,
                            items = sessions,
                            date = { it.startAt },
                            zone = formatters.zone,
                            // A day the filters emptied says so, not that nothing is on.
                            filteredOut = { it in hidden },
                            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
                            // Room for the search button over the weeks either side, at the foot.
                            contentPadding = PaddingValues(
                                top = Spacing.xs,
                                bottom = padding.calculateBottomPadding() + Spacing.lg + if (searchButton) ScheduleSearchButtonClearance else 0.dp,
                            ),
                            leading = if (searchButton) null else ({
                                Box(Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.lg, bottom = Spacing.sm)) { searchField() }
                            }),
                            day = dayCard,
                        )
                        return@PullToRefreshBox
                    }
                    // The bar's height pads the list rather than its content, so a pinned week header
                    // (or the calendar's strip) stays under the bar, not behind it.
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
                        contentPadding = PaddingValues(top = Spacing.lg, bottom = padding.calculateBottomPadding() + Spacing.lg),
                    ) {
                        if (!searchButton) {
                            item(key = "search") {
                                Box(Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.lg)) { searchField() }
                            }
                        }
                        if (mode != ScheduleViewMode.List) {
                            // The business's sessions on a week or a month, its header pinned.
                            if (sessions.isEmpty()) {
                                item(key = "calendar-empty") {
                                    ScheduleEmptyState(
                                        filtersActive = narrowed,
                                        onClearFilters = {
                                            viewModel.clearFilters()
                                            viewModel.setSearch("")
                                        },
                                        modifier = Modifier.padding(top = Spacing.xl),
                                    )
                                }
                            } else {
                                scheduleCalendar(
                                    state = calendar,
                                    mode = mode,
                                    items = sessions,
                                    date = { it.startAt },
                                    zone = formatters.zone,
                                    emptyDay = noneUpcoming,
                                    day = dayCard,
                                )
                            }
                            return@LazyColumn
                        }
                        if (shownBookable.isNotEmpty()) {
                            item(key = "booking") {
                                Box(Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.lg)) { BookingList(shownBookable, navController) }
                            }
                        }
                        if (shownLeagues.isNotEmpty()) {
                            item(key = "leagues") {
                                Box(Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.lg)) { LeaguesList(shownLeagues, navController) }
                            }
                        }
                        if (sessions.isEmpty() && narrowed) {
                            item(key = "filtered-empty") {
                                EmptyState(
                                    title = vocabularyText().scheduleNoMatching,
                                    icon = Icons.Outlined.FilterAlt,
                                    compact = true,
                                    modifier = Modifier.animateItem().padding(horizontal = Spacing.lg),
                                ) {
                                    SessionsButton(
                                        stringResource(R.string.schedule_clear_filters),
                                        onClick = {
                                            viewModel.clearFilters()
                                            viewModel.setSearch("")
                                        },
                                        variant = ButtonVariant.Secondary,
                                        fullWidth = false,
                                    )
                                }
                            }
                        }
                        // By week, each under a header pinned while its days scroll ("This week",
                        // "Next week", "Dec 21 – 27"), then by day.
                        scheduleWeekSections(weeks, keyPrefix = "schedule") { day -> dayCard(day.items) }
                    }
                }
            }
        }
        // Search: Material's floating action button at the bottom end, above the navigation bar.
        if (searchButton) {
            ScheduleSearchButton(
                active = narrowedInSearch,
                onClick = { searching = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = Spacing.lg, bottom = padding.calculateBottomPadding() + Spacing.lg),
            )
        }
      }
    }

    if (showFilters) {
        val data = state.valueOrNull
        if (data != null) {
            FilterSheet(
                data = data,
                viewModel = viewModel,
                mode = mode,
                onModeChange = { mode = it },
                showsBooking = signedIn,
                onDismiss = { showFilters = false },
            )
        }
    }
}

/**
 * The top bar's one filter action ([Icons.Outlined.FilterList]), a dot on it while any filter
 * is on — the web's Filter button, in Material's place for it.
 */
@Composable
fun ScheduleFilterAction(active: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (active) Badge(containerColor = brand.accent) }) {
            Icon(
                Icons.Outlined.FilterList,
                contentDescription = stringResource(if (active) R.string.schedule_filter_active else R.string.schedule_filter),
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

/**
 * A day's sessions in one card, divided rows — the list's day and the calendar's picked day alike.
 * Two booked rows in a row read as one band of the accent: no hairline between them.
 */
@Composable
private fun ScheduleDayCard(
    daySessions: List<ScheduleSession>,
    formatters: DateFormatters,
    markers: Map<String, PlaceMarker>,
    onOpen: (ScheduleSession) -> Unit,
    /** The classes with more than one date here, whose rows offer "More dates for …". */
    repeating: Set<String> = emptySet(),
    onMoreOf: ((String) -> Unit)? = null,
    onMoreFrom: ((String) -> Unit)? = null,
) {
    val now = remember(daySessions) { java.time.Instant.now() }
    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
        Column {
            daySessions.forEachIndexed { index, sessionItem ->
                key(sessionItem.id.raw) {
                    if (index > 0 && !(daySessions[index - 1].isViewerBooked && sessionItem.isViewerBooked)) ScheduleDivider()
                    ScheduleRow(
                        session = sessionItem,
                        formatters = formatters,
                        place = sessionItem.locationId?.raw?.let(markers::get),
                        isPast = (sessionItem.endAt ?: sessionItem.startAt) < now,
                        onClick = { onOpen(sessionItem) },
                        onMoreOf = sessionItem.activityName?.takeIf { it in repeating }?.let { name -> onMoreOf?.let { { it(name) } } },
                        onMoreFrom = onMoreFrom,
                    )
                }
            }
        }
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
 * The schedule while it loads: a week's header, then two days — a day heading over a card of
 * rows — in the loaded list's own padding, spacing, card and row layout.
 */
@Composable
private fun ScheduleSkeleton(contentPadding: PaddingValues) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // The list's first week header, then its days.
        SkeletonText(10, SessionsType.sectionTitle, modifier = Modifier.padding(vertical = Spacing.sm))
        listOf(3, 2).forEachIndexed { group, rows ->
            key(group) {
                SkeletonText(18, SessionsType.rowTitleStrong)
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
        val timeAbove = LocalDensity.current.fontScale >= TimeAboveDetailsFontScale
        val time = @Composable {
            Column(Modifier.width(scheduleTimeColumnWidth())) {
                SkeletonText(5, SessionsType.rowSubtitle)
                SkeletonText(5, SessionsType.caption)
            }
        }
        if (!timeAbove) {
            time()
            Spacer(Modifier.width(Spacing.md))
        }
        Column(Modifier.weight(1f)) {
            if (timeAbove) {
                time()
                Spacer(Modifier.height(Spacing.xs))
            }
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
 * the place's dot and name (under the instructors) for a business with more
 * than one location, and one tag at the row's end for its state in the web
 * schedule's words and tones (Checked in, Booked, #3 on waitlist, Spot
 * offered; else Full, Waitlist, 1 left, Few left). No cover photo. A session the viewer is booked on stands
 * out: a faint wash of the accent, a short accent bar at its leading edge and
 * the tag filled with the accent. Go's business page lists its inline schedule
 * with it too. No price on the row — the same row on every buyer client (the
 * price is on the session page).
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
    /** It has ended: drawn quieter. */
    isPast: Boolean = false,
    /**
     * The schedule filtered to this class's dates, offered under the row's peek ("More dates for
     * …") when the class has more than one date here; null leaves it out.
     */
    onMoreOf: (() -> Unit)? = null,
    /** The schedule filtered to one of its instructors ("More from …"); null leaves it out. */
    onMoreFrom: ((String) -> Unit)? = null,
) {
    val booked = session.isViewerBooked
    // The row the session page grows out of, once tapped, and shrinks back into.
    val zoomRow = remember { Any() }
    val open = {
        SessionZoom.tap(zoomRow)
        onClick()
    }
    // A press and hold: the session larger, with the tap's own Open and the row's other ways on.
    Peekable(
        preview = { ScheduleSessionPeek(session, formatters) },
        actions = scheduleSessionPeekActions(session, onOpen = open, onMoreOf = onMoreOf, onMoreFrom = onMoreFrom),
    ) {
        ScheduleRowLayout(
            modifier = Modifier.sessionZoomSource(session.id.raw, zoomRow),
            title = session.title,
            start = formatters.time(session.startAt),
            end = session.endAt?.let(formatters::time),
            tag = rowStateBadge(session.viewerBooking, session.room, session.holding)
                ?.let { if (booked) it.copy(filled = true) else it },
            instructors = session.instructors,
            onClick = open,
            place = place,
            booked = booked,
            isPast = isPast,
        )
    }
}

/**
 * The activities with more than one date among [sessions], by name (the schedule's activity
 * filter): the ones whose rows offer "More dates for …" under their peek.
 */
internal fun repeatingActivities(sessions: List<ScheduleSession>): Set<String> =
    sessions.mapNotNull { it.activityName?.takeIf(String::isNotBlank) }
        .groupingBy { it }
        .eachCount()
        .filterValues { it > 1 }
        .keys

/**
 * A schedule row's layout, for anything the schedule lists as a session — its own rows and the
 * viewer's bookings on Account › Schedule: the accent start over the end, the title with the row's
 * one tag at the end of its line, the instructors with their photos, the place's dot under them,
 * and a chevron. Only the title shares its width with the tag, which is held to [TagMaxWidth] and
 * shortens past it; the lines under the title run the row's full width, under the tag. At a large
 * font scale the tag goes under the title instead, and at the largest the time goes above the
 * title. [booked] washes the row in the accent with a bar at its leading edge; the card clips both
 * to its corners.
 */
@Composable
internal fun ScheduleRowLayout(
    title: String,
    start: String,
    end: String?,
    tag: RowStateTag?,
    instructors: List<StaffRef>,
    onClick: () -> Unit,
    place: PlaceMarker? = null,
    booked: Boolean = false,
    modifier: Modifier = Modifier,
    /** Whose session it is, as a line with the business's mark — a schedule spanning businesses (Go's). */
    business: BookingRowBusiness? = null,
    /** Where, after the business's name on its line ("TREMBLE Ottawa · Bank Street"); left out when it repeats the name. */
    businessPlace: String? = null,
    /** A league fixture's sides (home, away), drawn as its team lines in place of the title, the business above them. */
    matchup: Pair<String, String>? = null,
    /** The places the viewer holds on it with guests: their faces and "3 places". Null for a place of one. */
    party: ScheduleParty? = null,
    /** It has ended: drawn quieter, as the web's schedule dims a session that's over. */
    isPast: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val tagUnderTitle = tag != null && LocalDensity.current.fontScale >= TagUnderTitleFontScale
    val badge: (@Composable () -> Unit)? = tag?.let {
        { if (it.filled) FilledRowTag(it) else StatusBadge(it.label, it.tone, it.icon, singleLine = true) }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            // Over, but still listed (today's earlier classes, the Past weeks): quieter.
            .alpha(if (isPast) PastRowAlpha else 1f)
            .then(if (booked) Modifier.background(brand.accent.copy(alpha = BookedWashAlpha)) else Modifier),
    ) {
        if (booked) {
            // The viewer's own: a short bar on the leading edge, rounded where it meets the row.
            Box(
                Modifier
                    .padding(vertical = Spacing.sm)
                    .width(BookedBarWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = brand.radii.xs, bottomEnd = brand.radii.xs))
                    .background(brand.accent),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left time column: the shared metrics iOS and Go use, one line each. At the largest
            // font scales it goes above the details instead, so the title keeps the row's width.
            val timeAbove = LocalDensity.current.fontScale >= TimeAboveDetailsFontScale
            if (!timeAbove) {
                ScheduleTimeColumn(start = start, end = end)
                Spacer(Modifier.width(Spacing.md))
            }

            // Center column: the title and the row's tag, instructors, location.
            Column(Modifier.weight(1f)) {
                if (timeAbove) {
                    ScheduleTimeColumn(start = start, end = end)
                    Spacer(Modifier.height(Spacing.xs))
                }
                // The tag only ever takes width from the title's first line: beside the title when
                // the whole title fits on that one line, else under it, with the title on the full
                // width and held to two lines. Every line below runs the full width either way.
                TitleAndTag(
                    tagUnderTitle = tagUnderTitle,
                    title = {
                        if (matchup != null) {
                            // The club leads a fixture on a list spanning businesses; the team
                            // lines are its title.
                            Column {
                                business?.let {
                                    BusinessLine(it, businessPlace)
                                    Spacer(Modifier.height(Spacing.xs))
                                }
                                Box(Modifier.clearAndSetSemantics { contentDescription = title }) {
                                    FixtureTeamLines(matchup.first, null, matchup.second, null)
                                }
                            }
                        } else {
                            Text(
                                title,
                                style = SessionsType.rowTitleStrong,
                                color = brand.surfacePrimaryText,
                                maxLines = if (badge != null) TaggedTitleMaxLines else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    // Booked (or what the viewer holds — "Spots 4, 6, 9"), #3 on waitlist, Spot
                    // offered, Full, Few left.
                    tag = badge?.let { { Box(Modifier.widthIn(max = TagMaxWidth)) { it() } } },
                )
                // Whose session it is, at the row's full width under the title.
                if (matchup == null) {
                    business?.let {
                        Spacer(Modifier.height(2.dp))
                        BusinessLine(it, businessPlace)
                    }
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
                            listedNames(instructors.map { it.name }, narrow = true),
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
                party?.let {
                    Spacer(Modifier.height(Spacing.sm))
                    SchedulePartyChip(it)
                }
            }

            Spacer(Modifier.width(Spacing.sm))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
            )
        }
    }
}

/**
 * A row's title and its tag. Beside each other, the tag at the line's end and level with the
 * title's top, while the title fits on one line in what the tag leaves; otherwise (or with
 * [tagUnderTitle]) the title takes the full width and the tag goes on its own line under it.
 */
@Composable
private fun TitleAndTag(
    tagUnderTitle: Boolean,
    title: @Composable () -> Unit,
    tag: (@Composable () -> Unit)?,
) {
    val gap = Spacing.sm
    val stackGap = Spacing.xs
    Layout(
        contents = listOf(title, tag ?: {}),
    ) { (titleMeasurables, tagMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val titleMeasurable = titleMeasurables.first()
        val tagMeasurable = tagMeasurables.firstOrNull()
        if (tagMeasurable == null) {
            val titlePlaceable = titleMeasurable.measure(loose)
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else titlePlaceable.width
            return@Layout layout(width, titlePlaceable.height) { titlePlaceable.place(0, 0) }
        }
        val gapPx = gap.roundToPx()
        val titleOneLine = titleMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        // The tag's own width, from its intrinsics rather than a measure: the row's
        // IntrinsicSize.Min pass hands a measured child the full width.
        val tagWidth = minOf(
            tagMeasurable.maxIntrinsicWidth(Constraints.Infinity),
            TagMaxWidth.roundToPx(),
            if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity,
        )
        val tagPlaceable = tagMeasurable.measure(loose.copy(minWidth = 0, maxWidth = tagWidth))
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else titleOneLine + gapPx + tagWidth
        val besideWidth = width - tagWidth - gapPx
        val fitsBeside = !tagUnderTitle && besideWidth > 0 && titleOneLine <= besideWidth
        if (fitsBeside) {
            val titlePlaceable = titleMeasurable.measure(loose.copy(maxWidth = besideWidth))
            layout(width, maxOf(titlePlaceable.height, tagPlaceable.height)) {
                titlePlaceable.place(0, 0)
                tagPlaceable.placeRelative(width - tagWidth, 0)
            }
        } else {
            val titlePlaceable = titleMeasurable.measure(loose)
            val tagTop = titlePlaceable.height + stackGap.roundToPx()
            layout(width, tagTop + tagPlaceable.height) {
                titlePlaceable.place(0, 0)
                tagPlaceable.placeRelative(0, tagTop)
            }
        }
    }
}

/** The most lines a title runs to when it has a tag: past one line the tag goes under it. */
private const val TaggedTitleMaxLines = 2

/** A session the viewer holds a confirmed place on: the schedule draws it in the accent. */
internal val ScheduleSession.isViewerBooked: Boolean get() = viewerBooking?.status == "confirmed"

/** An ended session's row, as the web's schedule dims one. */
private const val PastRowAlpha = 0.6f

/** The booked row's wash — the web's `--qui-color-accent` at 8% — and its leading bar's width. */
private const val BookedWashAlpha = 0.08f
private val BookedBarWidth = 3.dp

/**
 * The font scale from which a row's tag goes under its title rather than squeezing it at the end:
 * the system's 1.3 step, about iOS's `.xxxLarge`.
 */
private const val TagUnderTitleFontScale = 1.3f

/**
 * The font scale from which a row's time goes above its details rather than beside them: the
 * system's two largest steps (1.8 and 2.0), as iPhone's `ScheduleTimeLayout` does at the
 * accessibility sizes. Beside them there, the grown time column leaves the title a sliver.
 */
private const val TimeAboveDetailsFontScale = 1.8f

/**
 * The widest the tag grows beside the title — room for the longest label the spot rule makes
 * ("Places A4, A6 +1") — the same as iPhone's `tagMaxWidth`; a longer one shortens with an ellipsis.
 */
private val TagMaxWidth = 150.dp

/** The booked row's tag: the accent filled, its words and glyph in the accent's own ink. */
@Composable
private fun FilledRowTag(tag: RowStateTag) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .clip(brand.radii.roundShape)
            .background(brand.accent)
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        tag.icon?.let {
            val size = with(LocalDensity.current) { 12.sp.toDp() }
            Icon(it, contentDescription = null, tint = brand.accentOn, modifier = Modifier.size(size))
        }
        Text(
            tag.label,
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = brand.accentOn,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A schedule row's one tag: its words, tone and glyph (null for the tone's dot). */
internal data class RowStateTag(
    val label: String,
    val tone: StatusTone,
    val icon: ImageVector? = null,
    /** The viewer's booked place on the schedule: drawn filled with the accent. */
    val filled: Boolean = false,
)

/**
 * The row's tag, as the web schedule words and tones it: the viewer's own
 * place first, in the accent, else how full the room is. Null for an open
 * session the viewer isn't in.
 */
@Composable
internal fun rowStateBadge(
    booking: ViewerBooking?,
    room: ScheduleRoom?,
    holding: ScheduleHolding = ScheduleHolding.None,
): RowStateTag? = when {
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
        RowStateTag(bookedLabel(holding), StatusTone.Accent, Icons.Filled.Check)
    else -> when (room) {
        ScheduleRoom.WaitlistOpen ->
            RowStateTag(stringResource(R.string.schedule_row_waitlist), StatusTone.Neutral, Icons.Outlined.Schedule)
        ScheduleRoom.Full -> RowStateTag(stringResource(R.string.schedule_row_full), StatusTone.Neutral)
        ScheduleRoom.LastSpot -> RowStateTag(stringResource(R.string.schedule_row_last_spot), StatusTone.Warning)
        ScheduleRoom.FewLeft -> RowStateTag(stringResource(R.string.schedule_row_few_left), StatusTone.Warning)
        null -> null
    }
}

/** Whose session it is: the business's mark and name (and the place, when it isn't the name), quiet. */
@Composable
private fun BusinessLine(business: BookingRowBusiness, place: String?) {
    val brand = LocalBrandTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Avatar(
            business.iconUrl,
            website.sessions.core.design.initials(business.name),
            modifier = Modifier.clearAndSetSemantics {},
            diameter = 18.dp,
            rounded = true,
            brandFill = true,
        )
        Text(
            scheduleBusinessLine(business.name, place),
            style = SessionsType.caption.copy(fontWeight = FontWeight.Medium),
            color = brand.surfacePrimaryTextSubdued,
            maxLines = 2,
        )
    }
}

/** "Business · Place", or the business alone when the place only repeats its name. */
internal fun scheduleBusinessLine(business: String, place: String?): String {
    val trimmed = place?.trim().orEmpty()
    if (trimmed.isEmpty()) return business
    val same = java.text.Collator.getInstance().apply { strength = java.text.Collator.PRIMARY }.compare(trimmed, business.trim()) == 0
    return if (same) business else "$business · $trimmed"
}

/**
 * The places the viewer holds on one session — theirs and their guests' — as one row draws them
 * rather than a row each: [guests] (everyone besides the viewer; an unnamed place still counts in
 * [places]) and every place, the viewer's own included. iPhone's `ScheduleParty`.
 */
data class ScheduleParty(val guests: List<BookingSummaryPerson>, val places: Int)

/** A party on a schedule row: the guests' faces overlapping (or a two-people glyph), then "3 places", in a quiet capsule. */
@Composable
private fun SchedulePartyChip(party: ScheduleParty) {
    val brand = LocalBrandTheme.current
    val places = pluralStringResource(R.plurals.schedule_party_places, party.places, party.places)
    val names = party.guests.map { it.name }.filter { it.isNotBlank() }
    val listed = listedNames(names)
    val spoken = if (names.isEmpty()) places else "$places: $listed"
    val named = party.guests.filter { it.name.isNotBlank() || it.imageUrl != null }
    Row(
        Modifier
            .clip(CircleShape)
            .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
            .padding(start = 3.dp, end = Spacing.sm, top = 3.dp, bottom = 3.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (named.isNotEmpty()) {
            // Overlapping, each ringed in the surface so the next reads in front.
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                named.take(3).forEach { face ->
                    Box(Modifier.border(1.5.dp, brand.surfacePrimaryBackground, CircleShape)) {
                        Avatar(face.imageUrl, website.sessions.core.design.initials(face.name), diameter = 20.dp)
                    }
                }
            }
        } else {
            Icon(
                Icons.Filled.People,
                contentDescription = null,
                tint = brand.accentText,
                modifier = Modifier.padding(start = Spacing.xs).size(14.dp),
            )
        }
        Text(places, style = SessionsType.captionStrong, color = brand.surfacePrimaryText)
    }
}

/**
 * One of the viewer's own bookings on a schedule spanning businesses (Go's Schedule tab), as the
 * business's Schedule draws a session: the time in the business's accent (provide its theme
 * around this), the name or a fixture's team lines, the business's mark and name, who runs it,
 * and the party. A confirmed place is the normal case — every row is theirs — so only a
 * waitlist, an offer or a check-in says so.
 */
@Composable
fun ScheduleBookingRow(
    title: String,
    start: String,
    end: String?,
    status: String?,
    waitlistPosition: Int?,
    checkedIn: Boolean,
    instructors: List<StaffRef>,
    business: BookingRowBusiness,
    businessPlace: String?,
    matchup: Pair<String, String>?,
    party: ScheduleParty?,
    isPast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val raw = status?.lowercase()
    val tag = when (raw) {
        "confirmed" -> if (checkedIn) rowStateBadge(ViewerBooking(raw, waitlistPosition, checkedIn = true), null) else null
        "waitlisted", "offered" -> rowStateBadge(ViewerBooking(raw, waitlistPosition, offered = raw == "offered"), null)
        else -> null
    }
    ScheduleRowLayout(
        modifier = modifier,
        title = title,
        start = start,
        end = end,
        tag = tag,
        instructors = instructors,
        onClick = onClick,
        business = business,
        businessPlace = businessPlace,
        matchup = matchup,
        party = party,
        isPast = isPast,
    )
}

/**
 * A confirmed place's words: the spots the viewer holds ("Spots 4, 6, 9"), the party with no map
 * ("You + 2"), else "Booked" — [ScheduleHolding]'s rule, as every client's row says it.
 */
@Composable
internal fun bookedLabel(holding: ScheduleHolding): String {
    val labels = holding.spotLabels
    if (labels.isNotEmpty()) {
        val list = ScheduleHolding.spotList(labels)
        val seats = holding.seats ?: (LocalVocabulary.current.spot == VocabularyTerm.Seat)
        val one = labels.size == 1
        return stringResource(
            when {
                seats && one -> R.string.schedule_row_booked_seat
                seats -> R.string.schedule_row_booked_seats
                one -> R.string.schedule_row_booked_spot
                else -> R.string.schedule_row_booked_spots
            },
            list,
        )
    }
    if (holding.partySize > 1) return stringResource(R.string.schedule_row_booked_party, holding.partySize - 1)
    return stringResource(R.string.schedule_row_booked)
}

/**
 * One class's dates asked for from a session page's More group: set before navigating to the
 * schedule, consumed (as a filter on that class) by [ScheduleScreen] — iOS's
 * `TabRouter.pendingActivityFilter`.
 */
object PendingClassSchedule {
    val activityName = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    /** An instructor's sessions, the same way: iOS's `BuyerRouter.pendingStaffFilter`. */
    val instructorName = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}
