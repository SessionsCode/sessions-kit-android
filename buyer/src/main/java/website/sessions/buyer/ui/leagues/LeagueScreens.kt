package website.sessions.buyer.ui.leagues

import website.sessions.buyer.data.rowAnswer
import website.sessions.buyer.data.FixtureAnswer
import androidx.compose.material.icons.outlined.SportsScore
import website.sessions.core.design.PeekAction
import website.sessions.core.design.Peekable
import website.sessions.core.util.listedNames
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.alerts.SignUpsAlertButton
import website.sessions.buyer.ui.alerts.monthDay
import website.sessions.buyer.ui.util.businessCurrency
import website.sessions.core.design.initials
import java.time.ZoneId
import website.sessions.core.util.localizedFormatter
import website.sessions.core.util.businessZone
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import website.sessions.buyer.data.StandingsTableSpec
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavController
import coil.compose.AsyncImage
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.EmptyState
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.ResourceHeader
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.model.Id
import website.sessions.core.util.Money
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.rememberDateFormatters
import website.sessions.core.util.stringsLocale
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.FixtureOutcome
import website.sessions.buyer.data.LeagueDetail
import website.sessions.buyer.data.LeagueFixture
import website.sessions.buyer.data.LeagueRegistrationState
import website.sessions.buyer.data.LeagueSummary
import website.sessions.buyer.data.ScoreSide
import website.sessions.buyer.data.Standing
import website.sessions.buyer.data.StandingsScoreUnit
import website.sessions.buyer.data.TeamDetail
import website.sessions.buyer.data.TeamSummary
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object LeagueRoutes {
    const val LEAGUE = "league/{id}"
    const val FIXTURE = "fixture/{id}"
    const val TEAM = "team/{id}"

    fun league(id: Id) = "league/${android.net.Uri.encode(id.raw)}"
    fun fixture(id: Id) = "fixture/${android.net.Uri.encode(id.raw)}"
    fun team(id: Id) = "team/${android.net.Uri.encode(id.raw)}"
}

/** A price, or the localized "Free" for zero. */
@Composable
internal fun money(subunits: Int): String = Money.formatOrFree(subunits, stringResource(R.string.common_free), businessCurrency())

// region Leagues section

/**
 * A business's leagues — the section the web's public page shows under
 * `#leagues`. Renders nothing for a business that runs none.
 */
@Composable
fun LeaguesSection(handle: String, navController: NavController, modifier: Modifier = Modifier) {
    val container = Deps.current
    val vm = rememberViewModel { LeaguesSectionViewModel(container.leagues) }
    val leagues by vm.leagues.collectAsState()
    LaunchedEffect(handle) { vm.load(handle) }
    LeaguesList(leagues, navController, modifier)
}

/** The list a host renders from its own [LeaguesSectionViewModel]. */
@Composable
fun LeaguesList(leagues: List<LeagueSummary>, navController: NavController, modifier: Modifier = Modifier) {
    if (leagues.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader(stringResource(R.string.leagues_title), subtitle = stringResource(R.string.leagues_subtitle))
        leagues.forEach { league ->
            key(league.id.raw) {
                LeagueCard(league) { navController.navigate(LeagueRoutes.league(league.id)) }
            }
        }
    }
}

@Composable
private fun LeagueCard(league: LeagueSummary, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth().clickable(onClick = onClick), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.Top) {
            LeagueArtwork(league.imageUrl, 64)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(league.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                    LeagueStateBadge(league.state, league.opensLater)
                }
                listOfNotNull(league.sport, seasonLabel(league.startDate, league.endDate))
                    .joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                        Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                    }
                val fromPrice = league.fromPriceSubunits?.takeIf { league.state == LeagueRegistrationState.Open }
                    ?.let { stringResource(R.string.leagues_from_price, money(it)) }
                val meta = listOfNotNull(league.locationName, fromPrice)
                if (meta.isNotEmpty()) {
                    Text(meta.joinToString(" · "), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
    }
}

/** `Sep 1 – Nov 30, 2026`, or "Starts Sep 1, 2026" with no end, in the person's locale. */
@Composable
internal fun seasonLabel(start: LocalDate?, end: LocalDate?): String? {
    val locale = stringsLocale()
    val monthDay = remember(locale) { localizedFormatter("MMMd", ZoneId.systemDefault(), locale) }
    val monthDayYear = remember(locale) { localizedFormatter("yMMMd", ZoneId.systemDefault(), locale) }
    val startsTemplate = stringResource(R.string.leagues_season_starts)
    val s = start ?: return null
    if (end == null) return String.format(startsTemplate, monthDayYear.format(s))
    return if (s.year == end.year) "${monthDay.format(s)} – ${monthDayYear.format(end)}"
    else "${monthDayYear.format(s)} – ${monthDayYear.format(end)}"
}

/**
 * Open / Full / Closed — or "Opens <date>" while a league that would take
 * entries opens later, as the web's sheet holds registration until then.
 */
@Composable
internal fun LeagueStateBadge(state: LeagueRegistrationState, opensLater: Instant? = null) = when {
    state == LeagueRegistrationState.Open && opensLater != null -> OpensLaterBadge(opensLater)
    else -> LeagueStateBadgeFor(state)
}

@Composable
private fun OpensLaterBadge(opensAt: Instant) {
    val locale = stringsLocale()
    StatusBadge(stringResource(R.string.leagues_state_opens, monthDay(opensAt, locale)), StatusTone.Neutral)
}

@Composable
private fun LeagueStateBadgeFor(state: LeagueRegistrationState) = when (state) {
    LeagueRegistrationState.Open -> StatusBadge(stringResource(R.string.leagues_state_open), StatusTone.Positive)
    LeagueRegistrationState.Full -> StatusBadge(stringResource(R.string.leagues_state_full), StatusTone.Warning)
    LeagueRegistrationState.Closed -> StatusBadge(stringResource(R.string.leagues_state_closed), StatusTone.Neutral)
}

@Composable
private fun LeagueArtwork(url: String?, size: Int) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier.size(size.dp).clip(brand.radii.nested.smShape).background(brand.accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp))
        } else {
            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = brand.accentText, modifier = Modifier.size((size * 0.4).dp))
        }
    }
}

// endregion

// region League page

private enum class LeagueTab(@StringRes val label: Int) {
    Overview(R.string.leagues_tab_overview),
    Schedule(R.string.leagues_tab_schedule),
    Standings(R.string.leagues_tab_standings),
}

/**
 * A league's page: overview and sign-up for everyone, schedule and standings
 * for members — the web's `PublicLeagueDetailsPage`, which shows a visitor the
 * overview and a sign-up button only.
 */
@Composable
fun LeagueScreen(leagueId: String, navController: NavController) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val phase by container.session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { LeagueViewModel(container.leagues) }
    val state by vm.state.collectAsState()
    val feedback by vm.feedback.collectAsState()
    var tab by rememberSaveable { mutableStateOf(LeagueTab.Overview) }
    var signingUp by remember { mutableStateOf(false) }
    var showingDetails by remember { mutableStateOf(false) }
    var showingLegend by remember { mutableStateOf(false) }
    val formatters = rememberDateFormatters(chrome?.timezone)

    LaunchedEffect(leagueId, phase) { vm.load(leagueId) }

    // The artwork, name and sport · season in the large header that folds
    // into the bar; the body keeps only the state and the details link.
    val loadedLeague = state.valueOrNull
    ScreenScaffold(
        title = loadedLeague?.name ?: stringResource(R.string.leagues_league_title),
        onBack = { navController.popBackStack() },
        resource = ResourceHeader(
            // A skeleton only while it loads; a failed load names the page
            // plainly so the header doesn't shimmer under the error.
            name = loadedLeague?.name
                ?: stringResource(R.string.leagues_league_title).takeIf { state is LoadStatus.Failed },
            identifyingLine = loadedLeague?.let { league ->
                listOfNotNull(league.sport, seasonLabel(league.startDate, league.endDate)).joinToString(" · ")
            },
            media = { LeagueArtwork(loadedLeague?.imageUrl, 56) },
        ),
    ) { padding ->
        LoadStateContent(
            state,
            onRetry = { vm.load(leagueId) },
            skeleton = { LeagueSkeleton(tab) },
            modifier = Modifier.padding(padding),
        ) { detail ->
            val viewerTeams = remember(detail) { detail.memberTeams.map { it.id }.toSet() }
            // The viewer's own team opens its page; any other team, the
            // schedule filtered to its games.
            val openTeam: (Standing) -> Unit = { standing ->
                if (standing.teamId in viewerTeams) {
                    navController.navigate(LeagueRoutes.team(standing.teamId))
                } else {
                    vm.setTeamFilter(standing.teamId)
                    tab = LeagueTab.Schedule
                }
            }
            Column {
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    item(key = "header") {
                        // Members' tabs leave the overview's details behind: "League
                        // details" brings them back as a sheet from any tab.
                        LeagueHeader(detail, onDetails = if (detail.isMember) ({ showingDetails = true }) else null)
                    }
                    if (detail.isMember) {
                        item(key = "tabs") { LeagueTabs(tab, onSelect = { tab = it }) }
                    }
                    when (if (detail.isMember) tab else LeagueTab.Overview) {
                        LeagueTab.Overview -> item(key = "overview") {
                            val roster by vm.roster.collectAsState()
                            LeagueOverview(
                                detail,
                                navController,
                                roster = roster,
                                onLoadRoster = vm::loadRoster,
                                onFullStandings = { tab = LeagueTab.Standings },
                                onTeamClick = openTeam,
                            )
                        }
                        LeagueTab.Standings -> {
                            val table = detail.standingsTable
                            val columns = StandingsFormat.columns(table)
                            val headers = StandingsFormat.showsDivisionHeader(detail.divisions)
                            detail.divisions.forEach { division ->
                                item(key = "standings-${division.id.raw}") {
                                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                        if (headers) SectionHeader(division.name)
                                        StandingsTable(
                                            standings = division.standings,
                                            columns = columns,
                                            scoreUnit = table?.scoreUnit ?: StandingsScoreUnit.Points,
                                            viewerTeams = viewerTeams,
                                            showForm = table != null,
                                            onTeamClick = openTeam,
                                            onOpenGame = { navController.navigate(LeagueRoutes.fixture(it)) },
                                            zone = businessZone(chrome?.timezone),
                                        )
                                    }
                                }
                            }
                            if (table != null && detail.divisions.isNotEmpty()) {
                                // The legend lives in a sheet, not under the tables.
                                item(key = "standings-legend") { StandingsLegendLink { showingLegend = true } }
                            }
                        }
                        LeagueTab.Schedule -> item(key = "schedule") {
                            LeagueSchedule(vm, detail, formatters) { navController.navigate(LeagueRoutes.fixture(it.id)) }
                        }
                    }
                }
                AnimatedVisibility(
                    // Never to someone already in the league: their team (or the team a
                    // free agent was placed on) is in [LeagueDetail.memberTeams].
                    visible = !detail.isMember && (detail.canSignUp || detail.offersSignUpsAlert),
                    enter = sessionsEnter(),
                    exit = sessionsExit(),
                ) {
                    // While sign-ups open later (or are closed), "Notify me
                    // when sign-ups open" takes Sign up's place.
                    // Signed out, Sign up signs the viewer in first, reloads the
                    // league as them (their teams feed the team picker) and then
                    // opens the sign-up — same label, no second tap.
                    Box(Modifier.background(brand.surfacePrimaryBackground).padding(Spacing.lg)) {
                        if (detail.offersSignUpsAlert) SignUpsAlertButton(detail) else SessionsButton(
                            text = stringResource(R.string.leagues_sign_up),
                            onClick = {
                                if (phase is AppPhase.SignedIn) {
                                    signingUp = true
                                } else {
                                    container.session.requestSignIn(
                                        SignInIntent.Purpose(SignInPurpose.join(detail.name, detail.businessName)),
                                    ) {
                                        // Only if sign-ups are still open on the
                                        // reloaded league, as the button that
                                        // started this requires.
                                        vm.load(leagueId) { fresh ->
                                            if (fresh.canSignUp) signingUp = true
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
            if (showingDetails) {
                LeagueDetailsSheet(detail, onDismiss = { showingDetails = false })
            }
            val legendTable = detail.standingsTable
            if (showingLegend && legendTable != null) {
                StandingsLegendSheet(legendTable, onDismiss = { showingLegend = false })
            }
            if (signingUp) {
                LeagueSignUpSheet(
                    detail = detail,
                    onDismiss = { signingUp = false },
                    onFinished = {
                        signingUp = false
                        vm.load(leagueId)
                    },
                )
            }
        }
        LeaguesToastHost(feedback, onDismiss = { vm.clearFeedback() })
    }
}

/**
 * The league page's loading state: the header, then the details card and the
 * divisions — or, when the page comes back on its Standings tab, the tabs and a
 * division's table — as placeholders.
 */
@Composable
private fun LeagueSkeleton(tab: LeagueTab) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier.fillMaxWidth().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // The artwork and name wait in the page's large header; the state badge here.
        SkeletonBadge()
        if (tab == LeagueTab.Standings) {
            LeagueTabs(LeagueTab.Standings, onSelect = {})
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SkeletonText(10, SessionsType.sectionTitle)
                StandingsTableSkeleton(rows = 7)
            }
            return@Column
        }
        SessionsCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                repeat(3) { index ->
                    key(index) {
                        Row {
                            SkeletonText(10, SessionsType.rowSubtitle, Modifier.weight(1f))
                            SkeletonText(7, SessionsType.rowSubtitle)
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SectionHeader(stringResource(R.string.leagues_divisions))
            repeat(3) { index ->
                key(index) {
                    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                SkeletonText(12, SessionsType.rowTitle)
                                SkeletonText(7, SessionsType.caption)
                            }
                            SkeletonBadge()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeagueTabs(selected: LeagueTab, onSelect: (LeagueTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        LeagueTab.entries.forEachIndexed { index, entry ->
            SegmentedButton(
                selected = selected == entry,
                onClick = { onSelect(entry) },
                shape = SegmentedButtonDefaults.itemShape(index, LeagueTab.entries.size),
            ) { Text(stringResource(entry.label)) }
        }
    }
}

/** A placeholder the size of a [StatusBadge]: its caption line in its own padding. */
@Composable
internal fun SkeletonBadge(characters: Int = 6) {
    Box {
        Box(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
            Text("0".repeat(characters), style = SessionsType.caption, color = Color.Transparent, maxLines = 1)
        }
        SkeletonView(Modifier.matchParentSize(), LocalBrandTheme.current.radii.roundShape)
    }
}

@Composable
private fun LeagueHeader(detail: LeagueDetail, onDetails: (() -> Unit)? = null) {
    val brand = LocalBrandTheme.current
    // The artwork, name and sport · season are the page's large header.
    Row(verticalAlignment = Alignment.Top) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            LeagueStateBadge(detail.state, detail.opensLater)
            if (onDetails != null) {
                Row(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clickable(role = Role.Button, onClick = onDetails),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.leagues_details_link),
                        style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.accentText,
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.accentText)
                }
            }
        }
    }
}

/** "How standings work", under the last division: opens the legend sheet. */
@Composable
private fun StandingsLegendLink(onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(
            stringResource(R.string.leagues_standings_how_it_works),
            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
            color = brand.accentText,
        )
    }
}

/** The standings legend — what results are worth, the tie-break steps, the column key — as a sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StandingsLegendSheet(table: StandingsTableSpec, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                stringResource(R.string.leagues_standings_how_it_works),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            StandingsLegend(table)
        }
    }
}

/** The league's public details — prices, venue, season, about, divisions — read-only, from any member tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeagueDetailsSheet(detail: LeagueDetail, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            // Headed by the link that opened it, with the league as the subheading.
            Column {
                Text(
                    stringResource(R.string.leagues_details_link),
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                Text(detail.name, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            LeagueOverviewDetails(detail, showsSeason = true)
        }
    }
}

@Composable
private fun LeagueOverview(
    detail: LeagueDetail,
    navController: NavController,
    roster: LoadStatus<TeamDetail>,
    onLoadRoster: (Id) -> Unit,
    onFullStandings: () -> Unit,
    onTeamClick: (Standing) -> Unit,
) {
    // The viewer's team with a row in the table: its record and the season
    // fill the side column (after the main column on a phone).
    val record = remember(detail) {
        detail.memberTeams.firstNotNullOfOrNull { team ->
            detail.divisions.filter { it.id in team.divisionIds }.firstNotNullOfOrNull { division ->
                TeamPlace.of(division.standings, team.id)?.let { Triple(team, division, it) }
            }
        }
    }
    val season = seasonLabel(detail.startDate, detail.endDate)
    // The roster card reads the Team page's own query for that team.
    val rosterTeam = record?.first?.id
    LaunchedEffect(rosterTeam) { rosterTeam?.let(onLoadRoster) }
    LeagueDashboard(
        main = { LeagueOverviewMain(detail, navController, onFullStandings, onTeamClick) },
        side = record?.let { (team, division, place) ->
            {
                TeamRecordCard(
                    heading = team.name,
                    place = place,
                    table = detail.standingsTable,
                    divisionName = division.name.takeIf { detail.divisions.size > 1 },
                    onHeadingClick = { navController.navigate(LeagueRoutes.team(team.id)) },
                    division = division.standings,
                    viewerTeams = detail.memberTeams.map { it.id }.toSet(),
                    zone = businessZone(LocalBusiness.current.chrome?.timezone),
                    onOpenGame = { navController.navigate(LeagueRoutes.fixture(it)) },
                )
                OverviewRosterCard(
                    roster = roster.takeUnless { it is LoadStatus.Loaded && it.value.id != team.id },
                    onWholeRoster = { navController.navigate(LeagueRoutes.team(team.id)) },
                )
                SeasonCard(dates = season, played = place.standing.played)
            }
        },
        rest = { LeagueOverviewDetails(detail, showsSeason = record == null) },
    )
}

/** The Overview's main column: the viewer's teams and the standings teaser. */
@Composable
private fun LeagueOverviewMain(
    detail: LeagueDetail,
    navController: NavController,
    onFullStandings: () -> Unit,
    onTeamClick: (Standing) -> Unit,
) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        AnimatedVisibility(visible = detail.memberTeams.isNotEmpty(), enter = sessionsEnter(), exit = sessionsExit()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionHeader(stringResource(R.string.leagues_my_teams))
                detail.memberTeams.forEach { team ->
                    key(team.id.raw) {
                        SessionsCard(Modifier.fillMaxWidth().clickable { navController.navigate(LeagueRoutes.team(team.id)) }, padding = Spacing.md) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = brand.accentText)
                                Spacer(Modifier.width(Spacing.sm))
                                Text(team.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                            }
                        }
                    }
                }
            }
        }

        // Members only, as the Standings tab "Full standings" opens is theirs.
        if (detail.isMember && detail.divisions.isNotEmpty()) {
            StandingsTeaser(
                divisions = detail.divisions,
                table = detail.standingsTable,
                viewerTeams = detail.memberTeams.map { it.id }.toSet(),
                viewerDivisions = detail.memberTeams.flatMap { it.divisionIds }.toSet(),
                onFullStandings = onFullStandings,
                onTeamClick = onTeamClick,
            )
        }
    }
}

/**
 * The Overview's details: prices, location, the season (unless the Season
 * card says it), about and the divisions.
 */
@Composable
private fun LeagueOverviewDetails(detail: LeagueDetail, showsSeason: Boolean) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        SessionsCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (detail.teamPriceSubunits != null && detail.divisions.any { it.availability.acceptsTeams }) {
                    DetailRow(stringResource(R.string.leagues_price_team), money(detail.teamPriceSubunits))
                }
                if (detail.individualPriceSubunits != null && detail.divisions.any { it.availability.acceptsIndividuals }) {
                    DetailRow(stringResource(R.string.leagues_price_individual), money(detail.individualPriceSubunits))
                }
                if (detail.locationNames.isNotEmpty()) {
                    DetailRow(stringResource(R.string.leagues_location), detail.locationNames.joinToString(", "))
                }
                seasonLabel(detail.startDate, detail.endDate)?.takeIf { showsSeason }?.let { DetailRow(stringResource(R.string.leagues_season), it) }
            }
        }

        detail.description?.takeIf { it.isNotBlank() }?.let {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionHeader(stringResource(R.string.leagues_about))
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SectionHeader(stringResource(R.string.leagues_divisions))
            if (detail.divisions.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.leagues_divisions_empty_title),
                    icon = Icons.Outlined.Groups,
                    message = stringResource(R.string.leagues_divisions_empty_message),
                    compact = true,
                )
            }
            detail.divisions.forEach { division ->
                key(division.id.raw) {
                    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(division.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                                Text(teamCount(division.teamIds.size), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                            }
                            val opensLater = detail.opensLater
                            when {
                                division.availability.acceptsEntries && opensLater != null -> OpensLaterBadge(opensLater)
                                division.availability.acceptsEntries -> StatusBadge(stringResource(R.string.leagues_state_open), StatusTone.Positive)
                                division.availability.isFull -> StatusBadge(stringResource(R.string.leagues_state_full), StatusTone.Warning)
                                else -> StatusBadge(stringResource(R.string.leagues_state_closed), StatusTone.Neutral)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val brand = LocalBrandTheme.current
    // The label keeps its own width; a long value (two venues) wraps under
    // itself instead of squeezing the label to a letter per line.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        Text(
            value,
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryText,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LeagueSchedule(
    vm: LeagueViewModel,
    detail: LeagueDetail,
    formatters: DateFormatters,
    onSelect: (LeagueFixture) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val schedule by vm.schedule.collectAsState()
    LaunchedEffect(Unit) { if (schedule.fixtures.isEmpty()) vm.loadMore() }

    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (detail.memberTeams.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(stringResource(R.string.leagues_schedule_all_teams), schedule.teamFilter == null) { vm.setTeamFilter(null) }
                // Another team, picked from the standings, gets its own chip.
                val filter = schedule.teamFilter
                if (filter != null && detail.memberTeams.none { it.id == filter }) {
                    detail.divisions.firstNotNullOfOrNull { d -> d.standings.firstOrNull { it.teamId == filter } }?.let { other ->
                        key(other.teamId.raw) { FilterChip(other.teamName, selected = true) { vm.setTeamFilter(filter) } }
                    }
                }
                detail.memberTeams.forEach { team ->
                    key(team.id.raw) {
                        FilterChip(team.name, schedule.teamFilter == team.id) { vm.setTeamFilter(team.id) }
                    }
                }
            }
        }
        val fixtures = schedule.fixtures
        val openGame = stringResource(R.string.leagues_standings_form_open)
        val answerLabels = FixtureAnswer.entries.associateWith { stringResource(it.labelRes()) }
        // "WEEK 6" over each run of fixtures sharing a round, as the league's
        // own site lists them; the list always runs in date order.
        val runs = remember(fixtures) { LeagueFixtureLabel.roundRuns(fixtures.map { it.name }).associateBy { it.indices.first } }
        // A round's nights are the league's, on the business's clock; the rows read on the device's.
        val locale = stringsLocale()
        val night = remember(formatters.businessZone, locale) { localizedFormatter("EEEMMMd", formatters.businessZone, locale) }
        fixtures.forEachIndexed { index, fixture ->
            key(fixture.id.raw) {
                val day = fixture.startAt?.let(formatters::dayKey)
                val run = runs[index]
                // A round played on one night names it, so no day header follows.
                var roundNamesTheDay = false
                if (run != null) {
                    val nights = fixtures.slice(run.indices).mapNotNull { it.startAt }
                        .distinctBy { it.atZone(formatters.businessZone).toLocalDate() }.map(night::format)
                    RoundHeader(run.round, nights.takeIf { it.isNotEmpty() }?.let { listedNames(it) })
                    roundNamesTheDay = nights.size == 1
                }
                val newDay = index == 0 || fixtures[index - 1].startAt?.let(formatters::dayKey) != day
                if ((newDay || run != null) && !roundNamesTheDay) {
                    Text(
                        fixture.startAt?.let(formatters::dayHeader) ?: stringResource(R.string.leagues_schedule_unscheduled),
                        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
                // A press and hold shows the game's large match card, Open game (the tap) first,
                // then the viewer's other answers while they can still give one.
                val answering = fixture.id in schedule.answering
                val peekAnswer = fixture.rowAnswer(Instant.now())?.takeIf { it.canRespond && !answering }
                Peekable(
                    preview = { FixtureMatchCard(fixture, formatters, menus = emptyMap()) },
                    actions = buildList {
                        add(PeekAction(openGame, Icons.Outlined.SportsScore) { onSelect(fixture) })
                        peekAnswer?.let { current ->
                            FixtureAnswer.entries.filter { it != current.answer }.forEach { option ->
                                add(PeekAction(answerLabels.getValue(option), option.icon()) { vm.answer(fixture, option) })
                            }
                        }
                    },
                ) {
                    FixtureRow(
                        fixture,
                        formatters,
                        answering = answering,
                        onAnswer = { answer -> vm.answer(fixture, answer) },
                    ) { onSelect(fixture) }
                }
            }
        }
        when {
            schedule.loading -> repeat(if (schedule.fixtures.isEmpty()) 4 else 2) { index -> key(index) { FixtureRowSkeleton() } }
            schedule.fixtures.isEmpty() && schedule.error == null -> EmptyState(
                title = stringResource(R.string.leagues_schedule_empty_title),
                icon = Icons.Outlined.EventBusy,
                message = stringResource(R.string.leagues_schedule_empty_message),
                compact = true,
            )
            schedule.hasMore -> SessionsButton(
                stringResource(R.string.leagues_schedule_show_more),
                onClick = { vm.loadMore() },
                variant = ButtonVariant.Secondary,
            )
        }
        InlineError(schedule.error?.resolve())
    }
}

/**
 * A round's heading in the schedule: "WEEK 6" as an overline, then the night
 * (or nights) it is played — the web's `ResourceListGroupHeading`.
 */
@Composable
private fun RoundHeader(round: String, nights: String?) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.sm).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(round.uppercase(locale), style = SessionsType.captionStrong.copy(letterSpacing = 0.8.sp), color = brand.surfacePrimaryText)
        nights?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .clip(brand.radii.roundShape)
            .background(if (selected) brand.accent else brand.surfacePrimaryBackground)
            .border(BorderStroke(1.dp, if (selected) brand.accent else brand.surfacePrimaryBorder), brand.radii.roundShape)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
    ) {
        Text(label, style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold), color = if (selected) brand.accentOn else brand.surfacePrimaryText)
    }
}

/** "Lions vs Tigers", the session's own name, or "Game". */
@Composable
internal fun fixtureTitle(fixture: LeagueFixture): String =
    if (fixture.homeName != null && fixture.awayName != null) {
        stringResource(R.string.leagues_fixture_versus, fixture.homeName, fixture.awayName)
    } else {
        fixture.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.leagues_fixture_untitled)
    }

// endregion

// region Teams

/** The viewer's teams on an account screen; nothing when signed out or on none. */
@Composable
fun MyTeamsSection(businessHandle: String?, navController: NavController) {
    val container = Deps.current
    val phase by container.session.phase.collectAsState()
    val vm = rememberViewModel { MyTeamsViewModel(container.leagues) }
    val teams by vm.teams.collectAsState()
    LaunchedEffect(businessHandle, phase) { if (phase is AppPhase.SignedIn) vm.load(businessHandle) }
    AnimatedVisibility(visible = phase is AppPhase.SignedIn && teams.isNotEmpty(), enter = sessionsEnter(), exit = sessionsExit()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SectionHeader(stringResource(R.string.leagues_teams))
            teams.forEach { team ->
                key(team.id.raw) { TeamRow(team) { navController.navigate(LeagueRoutes.team(team.id)) } }
            }
        }
    }
}

@Composable
private fun TeamRow(team: TeamSummary, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth().clickable(onClick = onClick), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(imageUrl = team.imageUrl, initials = initials(team.name))
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(team.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    if (team.isCaptain) Pill(stringResource(R.string.leagues_role_captain), brand.accent)
                }
                Text(
                    (listOf(playerCount(team.playerCount)) + team.leagues).joinToString(" · "),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                    maxLines = 2,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** A team's roster, where it plays and how it stands, and an invite link for members. */
@Composable
fun TeamScreen(teamId: String, navController: NavController) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val vm = rememberViewModel {
        TeamViewModel(container.leagues, container::uploadTeamIcon)
    }
    val state by vm.state.collectAsState()
    val inviteUrl by vm.inviteUrl.collectAsState()
    val creatingInvite by vm.creatingInvite.collectAsState()
    val error by vm.error.collectAsState()
    val feedback by vm.feedback.collectAsState()
    var settingAvailability by remember { mutableStateOf<TeamDetail.Member?>(null) }
    var handingOver by remember { mutableStateOf<TeamDetail.Member?>(null) }
    var updatingBranding by remember { mutableStateOf(false) }
    var pageMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(teamId) { vm.load(teamId) }

    // The team's avatar, name and player count in the large header that
    // folds into the bar, not again in a body header.
    val loadedTeam = state.valueOrNull
    ScreenScaffold(
        title = loadedTeam?.name ?: stringResource(R.string.leagues_team_title),
        onBack = { navController.popBackStack() },
        resource = ResourceHeader(
            name = loadedTeam?.name
                ?: stringResource(R.string.leagues_team_title).takeIf { state is LoadStatus.Failed },
            identifyingLine = loadedTeam?.let { playerCount(it.playerCount) },
            media = { Avatar(imageUrl = loadedTeam?.imageUrl, initials = initials(loadedTeam?.name.orEmpty()), diameter = 56.dp) },
        ),
        actions = {
            if (state.valueOrNull?.isCaptain == true) {
                Box {
                    IconButton(onClick = { pageMenuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.leagues_team_actions))
                    }
                    DropdownMenu(expanded = pageMenuOpen, onDismissRequest = { pageMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.leagues_branding_action)) },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            onClick = {
                                pageMenuOpen = false
                                vm.clearActionError()
                                updatingBranding = true
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        LoadStateContent(
            state,
            onRetry = { vm.load(teamId) },
            skeleton = { TeamSkeleton() },
            modifier = Modifier.padding(padding),
        ) { team ->
            LazyColumn(contentPadding = PaddingValues(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                // The team's record, leading the page: its place, its record
                // in the league's own columns and its last results.
                team.divisions.forEach { division ->
                    TeamPlace.of(division.standings, team.id)?.let { place ->
                        item(key = "record-${division.id.raw}") {
                            TeamRecordCard(
                                heading = stringResource(R.string.leagues_record),
                                place = place,
                                table = division.standingsTable,
                                divisionName = if (team.divisions.size > 1) {
                                    division.leagueName?.let { "$it · ${division.name}" } ?: division.name
                                } else {
                                    null
                                },
                                division = division.standings,
                                viewerTeams = setOf(team.id),
                                zone = businessZone(LocalBusiness.current.chrome?.timezone),
                                onOpenGame = { navController.navigate(LeagueRoutes.fixture(it)) },
                            )
                        }
                    }
                }
                if (team.isMember) {
                    item(key = "invite") {
                        val shareMessage = inviteUrl?.let { stringResource(R.string.leagues_team_invite_message, it) }
                        SessionsCard(Modifier.fillMaxWidth().animateContentSize()) {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                Text(stringResource(R.string.leagues_team_invite_title), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                                Text(stringResource(R.string.leagues_team_invite_help), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                                if (shareMessage == null) {
                                    SessionsButton(
                                        stringResource(R.string.leagues_team_invite_create),
                                        onClick = { vm.createInvite(team.id) },
                                        variant = ButtonVariant.Secondary,
                                        loading = creatingInvite,
                                    )
                                } else {
                                    SessionsButton(stringResource(R.string.leagues_team_invite_share), onClick = {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                                        }
                                        context.startActivity(Intent.createChooser(send, null))
                                    })
                                }
                                InlineError(error?.resolve())
                            }
                        }
                    }
                }
                item(key = "roster") {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        // A captain updates the roster on the team's own page.
                        val manage = team.pageUrl?.takeIf { team.isCaptain }
                        SectionHeader(
                            stringResource(R.string.leagues_roster),
                            actionLabel = manage?.let { stringResource(R.string.leagues_team_roster_update) },
                            onAction = manage?.let { url -> { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) } },
                        )
                        val outCount = team.members.count { it.absence != null }
                        if (outCount > 0) {
                            Text(
                                stringResource(R.string.leagues_availability_out_count, outCount),
                                style = SessionsType.caption,
                                color = brand.surfacePrimaryTextSubdued,
                            )
                        }
                        if (team.members.isEmpty()) {
                            EmptyState(
                                title = stringResource(R.string.leagues_roster_empty),
                                icon = Icons.Outlined.Groups,
                                compact = true,
                            )
                        } else {
                            SessionsCard(Modifier.fillMaxWidth().animateContentSize(), padding = 0.dp) {
                                Column {
                                    team.members.forEachIndexed { index, member ->
                                        key(member.id.raw) {
                                            if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                                            TeamMemberRow(
                                                member = member,
                                                team = team,
                                                onSetAvailability = {
                                                    vm.clearActionError()
                                                    settingAvailability = member
                                                },
                                                onHandOver = {
                                                    vm.clearActionError()
                                                    handingOver = member
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                team.divisions.forEach { division ->
                    item(key = division.id.raw) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            SectionHeader(
                                title = division.leagueName?.let { "$it · ${division.name}" } ?: division.name,
                                actionLabel = division.leagueId?.let { stringResource(R.string.leagues_view_league) },
                                onAction = division.leagueId?.let { id -> { navController.navigate(LeagueRoutes.league(id)) } },
                            )
                            // "Sep 17 – Dec 3 · Thursdays": the season in words.
                            teamSeasonLine(division.seasonStart, division.seasonEnd)?.let {
                                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                            }
                            StandingsTable(
                                standings = division.standings,
                                columns = StandingsFormat.columns(division.standingsTable),
                                scoreUnit = division.standingsTable?.scoreUnit ?: StandingsScoreUnit.Points,
                                viewerTeams = setOf(team.id),
                                showForm = division.standingsTable != null,
                                onOpenGame = { navController.navigate(LeagueRoutes.fixture(it)) },
                                zone = businessZone(LocalBusiness.current.chrome?.timezone),
                            )
                        }
                    }
                }
            }
            settingAvailability?.let { member ->
                TeamAvailabilitySheet(vm, member, onDismiss = { settingAvailability = null })
            }
            handingOver?.let { member ->
                TransferCaptaincySheet(vm, member, team.captainedLeagues, onDismiss = { handingOver = null })
            }
            if (updatingBranding) {
                TeamBrandingSheet(vm, team.branding, onDismiss = { updatingBranding = false })
            }
            LeaguesToastHost(feedback, onDismiss = { vm.clearFeedback() })
        }
    }
}

/** The team page's loading state: the header and the roster card, as placeholders. */
@Composable
private fun TeamSkeleton() {
    val brand = LocalBrandTheme.current
    Column(
        Modifier.fillMaxWidth().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // The avatar and name wait in the page's large header.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SectionHeader(stringResource(R.string.leagues_roster))
            SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                Column {
                    repeat(5) { index ->
                        key(index) {
                            if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                            Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                SkeletonView(Modifier.size(36.dp), brand.radii.roundShape)
                                Spacer(Modifier.width(Spacing.md))
                                SkeletonText(if (index % 2 == 0) 16 else 12, SessionsType.rowTitle)
                            }
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SkeletonText(18, SessionsType.sectionTitle)
            StandingsTableSkeleton(rows = 6)
        }
    }
}

// endregion

/**
 * "Sep 17 – Dec 3 · Thursdays": the season's dates and the weekday it starts
 * on, which a weekly league plays on.
 */
@Composable
private fun teamSeasonLine(start: LocalDate?, end: LocalDate?): String? {
    val dates = seasonLabel(start, end) ?: return null
    val weekday = start?.let { stringArrayResource(R.array.leagues_weekdays_plural)[it.dayOfWeek.value - 1] }
    return listOfNotNull(dates, weekday).joinToString(" · ")
}

@Composable
internal fun playerCount(count: Int): String = pluralStringResource(R.plurals.leagues_players, count, count)

@Composable
internal fun teamCount(count: Int): String = pluralStringResource(R.plurals.leagues_teams, count, count)
