package website.sessions.buyer.ui.schedule

import website.sessions.buyer.ui.home.BusinessNavPage
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.core.orders.OrderSearchField
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.BusinessData
import website.sessions.buyer.data.PlaceMarker
import website.sessions.buyer.data.ScheduleSession
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ScheduleViewMode
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.Spacing
import website.sessions.core.design.icon
import website.sessions.core.util.DateFormatters
import website.sessions.core.vocabulary.vocabularyText
import website.sessions.core.R as CoreR

/** What the schedule's list leaves free at its foot so the search button never covers a row. */
internal val ScheduleSearchButtonClearance = 56.dp + Spacing.lg

/**
 * The schedule's search button: Material's floating action button at the bottom end of the
 * screen, just above the navigation bar, in the business's accent. It opens [ScheduleSearchView].
 * The top bar keeps clear of search, so nothing covers the page menu its title opens. While the
 * search it opens still holds a query or a filter, a dot on it says so.
 */
@Composable
internal fun ScheduleSearchButton(active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = brand.accent,
        contentColor = brand.accentOn,
    ) {
        BadgedBox(badge = { if (active) Badge(containerColor = brand.accentOn) }) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = stringResource(if (active) R.string.schedule_search_active else R.string.schedule_search),
            )
        }
    }
}

/**
 * List, Week or Month, from the top bar: the one thing the old filter sheet held that isn't a
 * filter. Search and every filter live behind [ScheduleSearchButton].
 */
@Composable
internal fun ScheduleLayoutAction(mode: ScheduleViewMode, onModeChange: (ScheduleViewMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = stringResource(mode.label)
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.semantics { stateDescription = current }) {
            Icon(mode.icon, contentDescription = stringResource(CoreR.string.design_schedule_mode_label))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ScheduleViewMode.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    modifier = Modifier.semantics { selected = option == mode },
                    leadingIcon = { Icon(option.icon, contentDescription = null) },
                    trailingIcon = if (option == mode) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        onModeChange(option)
                        open = false
                    },
                )
            }
        }
    }
}

/**
 * The schedule's search, over the schedule: the schedule's own header stays across the top (the
 * business's pill naming the page, Back, and the one filter action with a dot while a filter is
 * on), the search field pinned under it, then the sessions that match by day. Every filter lives
 * in [FilterSheet], which the filter action opens; the screen has no row of chips. The query and
 * filters stay in [viewModel] once it closes, so reopening finds them; the schedule underneath
 * always shows everything.
 */
@Composable
internal fun ScheduleSearchView(
    data: BusinessData,
    sessions: List<ScheduleSession>,
    viewModel: ScheduleViewModel,
    formatters: DateFormatters,
    markers: Map<String, PlaceMarker>,
    showsBooking: Boolean,
    filtersActive: Boolean,
    onOpen: (ScheduleSession) -> Unit,
    onClose: () -> Unit,
    /** The classes with more than one date, whose rows' peeks offer "More dates for …". */
    repeating: Set<String> = emptySet(),
    onMoreOf: ((String) -> Unit)? = null,
    onMoreFrom: ((String) -> Unit)? = null,
) {
    val search by viewModel.search.collectAsState()
    var showFilters by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    val focus = remember { FocusRequester() }
    // Opened empty: straight into typing. Opened on a filter (a class's link), the keyboard waits.
    LaunchedEffect(Unit) { if (!filtersActive && search.isEmpty()) focus.requestFocus() }
    val paneName = stringResource(R.string.schedule_search)
    ScreenScaffold(
        title = stringResource(R.string.tab_schedule),
        // A pane of its own over the schedule: TalkBack says the search opened.
        modifier = Modifier.semantics { paneTitle = paneName },
        onBack = onClose,
        navPage = BusinessNavPage.Schedule,
        // The field leads the page: the bar names it from the start, as the inline search does.
        namesPageInBar = true,
        actions = { ScheduleFilterAction(active = filtersActive, onClick = { showFilters = true }) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                // The keyboard covers the tab bar, which the app's root has already consumed:
                // count only what the keyboard adds past the bar and the top bar above.
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            OrderSearchField(
                value = search,
                onValueChange = viewModel::setSearch,
                placeholder = stringResource(R.string.schedule_search),
                modifier = Modifier
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                    .focusRequester(focus),
            )
            if (sessions.isEmpty()) {
                EmptyState(
                    title = vocabularyText().scheduleNoMatching,
                    icon = Icons.Outlined.FilterAlt,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
                ) {
                    if (filtersActive || search.isNotBlank()) {
                        SessionsButton(
                            // Only a query typed: it's the search that's cleared.
                            stringResource(if (filtersActive) R.string.schedule_clear_filters else CoreR.string.orders_search_clear),
                            // Does what it says: the filters, else the query.
                            onClick = {
                                if (filtersActive) viewModel.clearFilters() else viewModel.setSearch("")
                            },
                            variant = ButtonVariant.Secondary,
                            fullWidth = false,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = Spacing.sm,
                        bottom = padding.calculateBottomPadding() + Spacing.xl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    scheduleDays(sessions, formatters, markers, onOpen, repeating, onMoreOf, onMoreFrom)
                }
            }
        }
    }
    if (showFilters) {
        // Every facet in one sheet; no layout here, since search results are a list.
        FilterSheet(
            data = data,
            viewModel = viewModel,
            mode = null,
            onModeChange = {},
            showsBooking = showsBooking,
            onDismiss = { showFilters = false },
        )
    }
}

/**
 * `sessions` by day: a heading, then the day's rows in one card — the same list [ScheduleScreen]
 * draws. TODO: once the open schedule-row PR lands, have [ScheduleScreen] call this too; it was
 * left in place there so the two changes don't collide.
 */
internal fun LazyListScope.scheduleDays(
    sessions: List<ScheduleSession>,
    formatters: DateFormatters,
    markers: Map<String, PlaceMarker>,
    onOpen: (ScheduleSession) -> Unit,
    repeating: Set<String> = emptySet(),
    onMoreOf: ((String) -> Unit)? = null,
    onMoreFrom: ((String) -> Unit)? = null,
) {
    val groups = sessions.groupBy { formatters.dayKey(it.startAt) }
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
                            // Two booked rows in a row read as one band of the accent: no hairline between them.
                            if (index > 0 && !(daySessions[index - 1].isViewerBooked && sessionItem.isViewerBooked)) ScheduleDivider()
                            ScheduleRow(
                                session = sessionItem,
                                formatters = formatters,
                                place = sessionItem.locationId?.raw?.let(markers::get),
                                onClick = { onOpen(sessionItem) },
                                onMoreOf = sessionItem.activityName?.takeIf { it in repeating }?.let { name -> onMoreOf?.let { { it(name) } } },
                                onMoreFrom = onMoreFrom,
                            )
                        }
                    }
                }
            }
        }
    }
}
