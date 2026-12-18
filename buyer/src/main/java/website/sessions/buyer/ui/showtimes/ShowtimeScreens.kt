package website.sessions.buyer.ui.showtimes

import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Place
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.unit.Dp
import website.sessions.buyer.ui.LocalScreenChrome
import website.sessions.buyer.ui.ScreenChrome
import website.sessions.buyer.ui.home.UnderStatusBar
import website.sessions.buyer.ui.session.SessionBarPill
import website.sessions.buyer.ui.session.SessionCoverBarHeight
import website.sessions.buyer.ui.session.SessionHero
import website.sessions.buyer.ui.session.SessionPageBar
import website.sessions.buyer.ui.session.SessionPageColumn
import website.sessions.buyer.ui.session.SessionPhotoBand
import website.sessions.buyer.ui.session.bleed
import website.sessions.buyer.ui.session.coverArt
import website.sessions.buyer.ui.session.heroCover
import website.sessions.buyer.ui.session.rememberSessionScrollEffects
import website.sessions.core.design.rememberReduceMotion
import website.sessions.buyer.ui.session.SessionFact
import website.sessions.buyer.ui.session.SessionFactList
import website.sessions.buyer.ui.session.SessionDescriptionText
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.session.LineupSection
import website.sessions.buyer.ui.session.TrailerTile
import website.sessions.core.util.openCustomTab
import androidx.compose.ui.platform.LocalContext
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.buyer.ui.util.businessCurrency
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import android.text.format.DateFormat
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.model.Id
import website.sessions.core.util.Money
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.AppointmentCheckoutResult
import website.sessions.buyer.data.PerformanceFacts
import website.sessions.buyer.data.PerformanceListTerm
import website.sessions.buyer.data.Production
import website.sessions.buyer.data.QuoteResult
import website.sessions.buyer.data.RegistrationFormState
import website.sessions.buyer.data.Seat
import website.sessions.buyer.data.SeatLayout
import website.sessions.buyer.data.SeatSection
import website.sessions.buyer.data.SessionOrder
import website.sessions.buyer.data.SessionQuote
import website.sessions.buyer.data.BookableSession
import website.sessions.buyer.data.ShowtimeSummary
import website.sessions.buyer.data.ShowtimesBlock
import website.sessions.buyer.data.ShowtimesPage
import website.sessions.buyer.data.EventDateLine
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import website.sessions.buyer.ui.session.DateTile
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import java.time.YearMonth
import java.time.ZoneId
import website.sessions.buyer.data.ShowtimesRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.SpotIds
import website.sessions.buyer.data.TicketSelection
import website.sessions.buyer.data.TicketType
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.registration.RegistrationBlocksForm
import website.sessions.buyer.ui.rememberViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max

object ShowtimeRoutes {
    const val PRODUCTION = "production/{id}"
    fun production(id: Id) = "production/${android.net.Uri.encode(id.raw)}"
}

/** A price, or the localized "Free" for zero. */
@Composable
private fun money(subunits: Int) = Money.formatOrFree(subunits, stringResource(R.string.common_free), businessCurrency())

/** How many showtimes a card lists before "All showtimes". */
private const val SHOWTIME_LIST_LIMIT = 4

// region View models

class ShowtimesSectionViewModel(private val repository: ShowtimesRepository) : ViewModel() {
    private val _blocks = MutableStateFlow<List<ShowtimesBlock>>(emptyList())
    val blocks: StateFlow<List<ShowtimesBlock>> = _blocks.asStateFlow()

    /** The whole page (blocks and featured events) as a load state, for the production page's skeleton and error. */
    private val _status = MutableStateFlow<LoadStatus<ShowtimesPage>>(LoadStatus.Idle)
    val status: StateFlow<LoadStatus<ShowtimesPage>> = _status.asStateFlow()

    fun load(handle: String) {
        if (_status.value !is LoadStatus.Loaded) {
            // The showtimes kept from the last visit draw with the page.
            val kept = fromResponseCache { repository.showtimes(handle) }
            kept?.let { _blocks.value = it.blocks }
            _status.value = kept?.let { LoadStatus.Loaded(it) } ?: LoadStatus.Loading
        }
        viewModelScope.launch {
            try {
                val page = cachingResponses { repository.showtimes(handle) }
                _blocks.value = page.blocks
                _status.value = LoadStatus.Loaded(page)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (e is kotlinx.coroutines.CancellationException) throw e
                // A reload that fails keeps what is on screen.
                if (_status.value !is LoadStatus.Loaded) _status.value = LoadStatus.Failed(e.message ?: "Showtimes failed to load")
            }
        }
    }
}

// endregion

// region Section

/** The business's productions with their upcoming showtimes — the web's `showtimes` home block. */
@Composable
fun ShowtimesSection(handle: String, navController: NavController, modifier: Modifier = Modifier) {
    val container = Deps.current
    val vm = rememberViewModel { ShowtimesSectionViewModel(container.showtimes) }
    val blocks by vm.blocks.collectAsState()
    LaunchedEffect(handle) { vm.load(handle) }
    ShowtimesList(blocks, navController, modifier)
}

/** The term's heading in the app's language: a stage lists "Performances", a screen "Showtimes". */
@Composable
private fun PerformanceListTerm.localizedHeading(): String = stringResource(
    when (this) {
        PerformanceListTerm.PERFORMANCE -> R.string.showtimes_performances
        PerformanceListTerm.SHOWTIME -> R.string.showtimes_title
    },
)

@Composable
fun ShowtimesList(blocks: List<ShowtimesBlock>, navController: NavController, modifier: Modifier = Modifier) {
    if (blocks.isEmpty()) return
    val timezone = LocalBusiness.current.chrome?.timezone
    val formatters = remember(timezone) { DateFormatters(timezone) }
    val currency = businessCurrency()
    val openSession: (Id) -> Unit = { navController.navigate(Routes.session(it.raw)) }
    val seeDates: (Id) -> Unit = { navController.navigate(ShowtimeRoutes.production(it)) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        blocks.forEach { block ->
            key(block.id.raw) {
                // One production in all is an event, not a listing: it leads as a featured card.
                val only = (block.nowPlaying + block.comingSoon).singleOrNull()
                if (only != null) {
                    FeaturedEventCard(only, formatters.zone, currency, openSession, seeDates, eyebrow = block.title)
                } else {
                    ShowtimesBlockListing(block, formatters, navController, openSession, seeDates)
                }
            }
        }
    }
}

/** A showtimes block of several productions: its heading, then each group's production cards. */
@Composable
private fun ShowtimesBlockListing(
    block: ShowtimesBlock,
    formatters: DateFormatters,
    navController: NavController,
    openSession: (Id) -> Unit,
    seeDates: (Id) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val nowPlaying = stringResource(R.string.showtimes_now_playing)
    val comingSoon = stringResource(R.string.showtimes_coming_soon)
    val title = block.title ?: block.listTerm.localizedHeading()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader(title)
        listOf(nowPlaying to block.nowPlaying, comingSoon to block.comingSoon).forEach { (heading, productions) ->
            if (productions.isEmpty()) return@forEach
            // The block is often titled after its only group.
            if (!heading.equals(title, ignoreCase = true)) {
                Text(heading, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryTextSubdued)
            }
            productions.forEach { production ->
                key(production.id.raw) { ProductionCard(production, formatters, navController, openSession, seeDates) }
            }
        }
    }
}

@Composable
private fun ProductionCard(
    production: Production,
    formatters: DateFormatters,
    navController: NavController,
    onOpenSession: (Id) -> Unit,
    onSeeDates: (Id) -> Unit,
) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // One night's one screen is its tickets; a run's is the screen that picks a date.
            Box(Modifier.clickable { eventAction(production.eventPresentation().action, production.eventPresentation().showtime, production, onOpenSession, onSeeDates) }) {
                ProductionHeader(production, posterWidth = 72, zone = formatters.zone)
            }
            if (production.isOneOff) {
                OneOffEventRow(production, formatters.zone, onOpenSession, onSeeDates)
            } else if (production.showtimes.isEmpty()) {
                Text(stringResource(R.string.showtimes_none), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            } else {
                production.showtimes.take(SHOWTIME_LIST_LIMIT).forEach { showtime ->
                    key(showtime.id.raw) {
                        ShowtimeRow(showtime, formatters) { navController.navigate(Routes.session(showtime.id.raw)) }
                    }
                }
                if (production.showtimes.size > SHOWTIME_LIST_LIMIT) {
                    Text(
                        stringResource(R.string.showtimes_all),
                        style = SessionsType.rowTitleStrong,
                        color = brand.accentText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { navController.navigate(ShowtimeRoutes.production(production.id)) }
                            .padding(vertical = Spacing.sm),
                    )
                }
            }
        }
    }
}

/** A date in the person's locale's own order, from a skeleton such as `MMMMd`. */
@Composable
private fun rememberDatePattern(skeleton: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return remember(locale, skeleton) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
}

/** "March 4 – 22" / "From March 4" / "Through March 22". */
@Composable
private fun runDatesLine(production: Production): String? {
    val format = rememberDatePattern("MMMMd")
    val start = production.runStartDate?.format(format)
    val end = production.runEndDate?.format(format)
    return when {
        start != null && end != null -> stringResource(R.string.showtimes_run, start, end)
        start != null -> stringResource(R.string.showtimes_run_from, start)
        end != null -> stringResource(R.string.showtimes_run_until, end)
        else -> null
    }
}

/** Runtime, rating and a distinguishing format — [Production.chips], localized. */
@Composable
private fun productionChips(production: Production): List<String> {
    val runtime = production.runtimeMinutes?.let { minutes ->
        val hours = minutes / 60
        val rest = minutes % 60
        when {
            hours == 0 -> stringResource(R.string.showtimes_runtime_minutes, rest)
            rest == 0 -> stringResource(R.string.showtimes_runtime_hours, hours)
            else -> stringResource(R.string.showtimes_runtime_hours_minutes, hours, rest)
        }
    }
    val rating = production.contentRating?.let { stringResource(R.string.showtimes_rated, it) }
    val format = production.presentationFormat?.let {
        if (it == "digital") stringResource(R.string.showtimes_format_digital) else PerformanceFacts.formatLabel(it)
    }
    return listOfNotNull(runtime, rating, format)
}

@Composable
private fun ProductionHeader(
    production: Production,
    posterWidth: Int,
    zone: ZoneId,
    /** False on the production's own page, whose large header holds the poster, name and dates. */
    showsIdentity: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    // Without its identity there may be nothing left to say: no empty row holding a gap.
    if (!showsIdentity && productionChips(production).isEmpty() && production.venueName == null && !production.isOneOff) return
    Row(verticalAlignment = Alignment.Top) {
        if (showsIdentity) {
            Poster(production.posterUrl, production.name, posterWidth)
            Spacer(Modifier.width(Spacing.md))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (showsIdentity) Text(production.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            // A one-off's single night stands where a run's dates go.
            val oneOff = production.showtimes.singleOrNull()?.takeIf { production.isOneOff }
            val dates = productionDates(production, zone)
            if (oneOff != null && oneOff.accessibility.isNotEmpty()) {
                // A single night's access features travel with its date, as its showtime row would carry them.
                DateLineWithAccessibility(dates.orEmpty(), oneOff, SessionsType.rowSubtitle, brand.surfacePrimaryTextSubdued)
            } else if (showsIdentity) {
                dates?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
            }
            val chips = productionChips(production)
            if (chips.isNotEmpty()) {
                Text(chips.joinToString(" · "), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
            production.venueName?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
        }
    }
}

/** A production's dates: a one-off's single night, or its run. */
@Composable
private fun productionDates(production: Production, zone: ZoneId): String? {
    val oneOff = production.showtimes.singleOrNull()?.takeIf { production.isOneOff }
    return oneOff?.let { EventDateLine.format(it.startAt, it.endAt, zone) } ?: runDatesLine(production)
}

@Composable
internal fun Poster(url: String?, name: String, width: Int) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier.width(width.dp).height((width * 1.5).dp).clip(brand.radii.nested.xsShape).background(brand.accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.width(width.dp).height((width * 1.5).dp))
        } else {
            Text(name.take(1).uppercase(), style = SessionsType.sectionTitle, color = brand.accentText)
        }
    }
}

/** [ShowtimeSummary.availabilityNote], localized: "Sold out", "N seats left" or "Few left". */
@Composable
internal fun availabilityLabel(showtime: ShowtimeSummary): String? =
    when (val note = showtime.availabilityNote) {
        ShowtimeSummary.AvailabilityNote.SoldOut -> stringResource(R.string.showtimes_sold_out)
        is ShowtimeSummary.AvailabilityNote.SeatsLeft -> pluralStringResource(R.plurals.showtimes_seats_left, note.count, note.count)
        ShowtimeSummary.AvailabilityNote.FewLeft -> stringResource(R.string.schedule_row_few_left)
        null -> null
    }

@Composable
private fun accessibilityLabel(option: String): String =
    if (option == "relaxed") stringResource(R.string.showtimes_accessibility_relaxed) else PerformanceFacts.abbreviation(option)

/** A showtime's accessibility features ("ASL", "AD", "CC", "Relaxed") as outlined tags. */
@Composable
internal fun AccessibilityTags(showtime: ShowtimeSummary) {
    val brand = LocalBrandTheme.current
    showtime.accessibility.forEach { option ->
        key(option) {
            Text(
                accessibilityLabel(option),
                style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = brand.surfacePrimaryText,
                modifier = Modifier
                    .border(BorderStroke(1.dp, brand.surfacePrimaryBorder), brand.radii.roundShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/** A one-off's date line with its showtime's accessibility tags beside it, wrapping under it when narrow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DateLineWithAccessibility(dateLine: String, showtime: ShowtimeSummary, style: TextStyle, color: Color) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (dateLine.isNotEmpty()) Text(dateLine, style = style, color = color, modifier = Modifier.align(Alignment.CenterVertically))
        Row(Modifier.align(Alignment.CenterVertically), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { AccessibilityTags(showtime) }
    }
}

@Composable
private fun ShowtimeRow(showtime: ShowtimeSummary, formatters: DateFormatters, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val dayFormat = rememberDatePattern("EEEMMMd")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column {
            Text(
                dayFormat.format(showtime.startAt.atZone(formatters.zone)),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )
            Text(
                formatters.time(showtime.startAt),
                style = SessionsType.rowTitleStrong,
                color = if (showtime.soldOut) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
            )
        }
        AccessibilityTags(showtime)
        Spacer(Modifier.weight(1f))
        availabilityLabel(showtime)?.let {
            Text(it, style = SessionsType.caption, color = if (showtime.soldOut) brand.critical else brand.surfacePrimaryTextSubdued)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
    }
}

/** A [ShowtimeRow] placeholder: the day and the time. */
@Composable
private fun ShowtimeRowSkeleton() {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SkeletonText(10, SessionsType.rowSubtitle)
            SkeletonText(6, SessionsType.rowTitleStrong)
        }
    }
}

// endregion

// region Production

/**
 * A production with all its upcoming showtimes — the web's production sheet. It opens as the
 * session page does: the show's band edge to edge up under the bar (its one-sheet whole in front
 * of its production photo blurred, or the photo alone), the business's mark on its foot, the name
 * and run dates, then the performances. The bar names the show once the name has scrolled under it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductionScreen(productionId: String, navController: NavController) {
    val container = Deps.current
    val context = LocalContext.current
    val brand = LocalBrandTheme.current
    val handle = LocalBusiness.current.requireHandle
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { ShowtimesSectionViewModel(container.showtimes) }
    val status by vm.status.collectAsState()
    val formatters = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }
    LaunchedEffect(handle) { vm.load(handle) }
    fun find(page: ShowtimesPage): Production? = page.production(productionId)
    val production = status.valueOrNull?.let(::find)
    // Above the load-state swap, so the details sheet stays open across a reload or rotation.
    var showsDetails by rememberSaveable { mutableStateOf(false) }
    var headingGone by remember { mutableStateOf(false) }
    val reduceMotion = rememberReduceMotion()
    val embedded = LocalScreenChrome.current == ScreenChrome.Embedded
    val business = chrome?.name?.takeIf { it.isNotBlank() }
    val art = production?.coverArt()
    // Nothing to show but the bar's own title: a failure, or a show the page doesn't list.
    val missing = status is LoadStatus.Failed || (status.valueOrNull != null && production == null)
    // While it loads the band holds its place, since most shows have art.
    val leadsWithCover = when {
        production != null -> art != null
        missing -> false
        else -> true
    }
    val barTitle = production?.name ?: stringResource(R.string.showtimes_title)
    val runLine = production?.let { productionDates(it, formatters.zone) }

    val page: @Composable (barBottom: Dp, modifier: Modifier) -> Unit = { barBottom, pageModifier ->
        LoadStateContent(
            status,
            onRetry = { vm.load(handle) },
            skeleton = { ProductionSkeleton(barBottom) },
            modifier = pageModifier.then(if (missing) Modifier.padding(top = barBottom) else Modifier),
            isEmpty = { find(it) == null },
            empty = {
                EmptyState(
                    title = stringResource(R.string.showtimes_production_missing_title),
                    icon = Icons.Outlined.TheaterComedy,
                    message = stringResource(R.string.showtimes_production_missing_message),
                )
            },
        ) { page ->
            val shown = find(page) ?: return@LoadStateContent
            // One night has no run to pick from: a link that named the show moves on to the night's
            // own screen, which holds everything about it. Nothing paints here meanwhile.
            val single = shown.showtimes.singleOrNull()?.takeIf { shown.isOneOff }
            if (single != null) {
                LaunchedEffect(single.id) {
                    navController.popBackStack()
                    navController.navigate(Routes.session(single.id.raw))
                }
                ProductionSkeleton(barBottom)
                return@LoadStateContent
            }
            val shownArt = shown.coverArt()
            val scroll = rememberScrollState()
            val effects = rememberSessionScrollEffects(scroll, barBottom, reduceMotion)
            // The bar takes the name over once it is half under the bar.
            val titleGone by remember(effects) { derivedStateOf { effects.titleProgress() >= 0.5f } }
            LaunchedEffect(titleGone) { headingGone = titleGone }
            SessionPageColumn(
                scroll = scroll,
                effects = effects,
                leadsWithCover = shownArt != null,
                barBottom = barBottom,
            ) {
                SessionHero(
                    cover = shownArt?.heroCover(),
                    barBottom = barBottom,
                    business = business,
                    iconUrl = chrome?.iconUrl,
                    title = shown.name,
                    dateLine = productionDates(shown, formatters.zone).orEmpty(),
                    staff = emptyList(),
                    onOpenStaff = null,
                    effects = effects,
                    handedOff = headingGone,
                    reduceMotion = reduceMotion,
                )
                // The web's production sheet order: the headline facts and the price under the
                // band whose mark is the poster, then the synopsis — what the show is — and then
                // the performances to pick a night from. Everything secondary closes the page.
                val price = eventPriceLabel(shown, businessCurrency())
                if (productionChips(shown).isNotEmpty() || shown.venueName != null || price != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        ProductionHeader(shown, posterWidth = 0, zone = formatters.zone, showsIdentity = false)
                        price?.let { Text(it, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText) }
                    }
                }
                // The synopsis as the session page clamps it: four lines, See more only when the
                // text is cut off, never clamped at large font scales.
                shown.synopsis?.let { SessionDescriptionText(it, onSeeMore = { showsDetails = true }) }
                SectionHeader(PerformanceListTerm.resolve(listOf(shown.type)).localizedHeading())
                ProductionShowtimes(shown, formatters, navController)
                // The session page's place and See more rows, naming what the sheet holds.
                if (shown.lineup?.sets?.isNotEmpty() == true) {
                    SessionFactList(
                        listOfNotNull(
                            shown.venueName?.let { SessionFact("place", Icons.Outlined.Place, AnnotatedString(it)) },
                            SessionFact(
                                "see-more",
                                Icons.Outlined.MoreHoriz,
                                AnnotatedString(stringResource(R.string.session_see_more)),
                                subtitle = stringResource(R.string.session_see_more_part_lineup),
                                onClick = { showsDetails = true },
                            ),
                        ),
                    )
                }
                shown.trailer?.let { trailer ->
                    TrailerTile(trailer, posterUrl = shown.posterUrl, onOpen = { openCustomTab(context, it) })
                }
                if (showsDetails) {
                    // The show whole, over the page, opening on the same band so it reads as the
                    // same show, opened up: the name and run, the headline facts, the full
                    // synopsis and who performs.
                    SessionsModalBottomSheet(
                        onDismissRequest = { showsDetails = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = brand.surfacePrimaryBackground,
                        shape = brandSheetShape(),
                        // The handle over the band, light, as the session's See more draws it.
                        dragHandleOverContent = if (shownArt != null) Color.White.copy(alpha = 0.75f) else null,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
                            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                        ) {
                            if (shownArt != null) {
                                SessionHero(
                                    cover = shownArt.heroCover(),
                                    barBottom = 0.dp,
                                    business = business,
                                    iconUrl = chrome?.iconUrl,
                                    title = shown.name,
                                    dateLine = productionDates(shown, formatters.zone).orEmpty(),
                                    staff = emptyList(),
                                    onOpenStaff = null,
                                    effects = null,
                                    handedOff = false,
                                    reduceMotion = true,
                                )
                                ProductionHeader(shown, posterWidth = 0, zone = formatters.zone, showsIdentity = false)
                            } else {
                                ProductionHeader(shown, posterWidth = 96, zone = formatters.zone)
                            }
                            shown.synopsis?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
                            shown.lineup?.let { lineup ->
                                LineupSection(lineup, origin = container.origin, onOpen = { openCustomTab(context, it) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (embedded) {
        // Sessions Kit's element sits under the host's own bar: no band under a bar of ours, and the
        // host's bar takes the name once the page's has gone.
        ScreenScaffold(
            title = if (headingGone || missing) barTitle else "",
            onBack = { navController.popBackStack() },
        ) { padding -> page(0.dp, Modifier.padding(padding)) }
    } else {
        // The page runs up under the status bar, the band edge to edge behind the bar.
        UnderStatusBar(Modifier.fillMaxSize()) { statusBarInset ->
            Box(Modifier.fillMaxSize().background(brand.surfaceSecondaryBackground)) {
                page(statusBarInset + SessionCoverBarHeight, Modifier)
                SessionPageBar(
                    statusBarInset = statusBarInset,
                    takesOver = headingGone || missing,
                    overPhoto = leadsWithCover,
                    reduceMotion = reduceMotion,
                    onBack = { navController.popBackStack() },
                    onShare = null,
                    backLabel = stringResource(R.string.common_back),
                    pill = { SessionBarPill(business, chrome?.iconUrl, barTitle, runLine) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}

/** The production page's showtime rows, or "No showtimes". */
@Composable
private fun ProductionShowtimes(shown: Production, formatters: DateFormatters, navController: NavController) {
    if (shown.showtimes.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.showtimes_none),
            icon = Icons.Outlined.EventBusy,
            compact = true,
        )
    } else {
        PerformanceSchedule(shown.showtimes, formatters.zone) { navController.navigate(Routes.session(it.id.raw)) }
    }
}

/**
 * A production's performances as a box office prints them — the web's `ShowtimeSchedule`: grouped
 * by month under an overline ("DECEMBER"), one card per month, a row per day led by its date tile.
 * A day with one performance is a plain row to open: its time as the title, what is left as a tag
 * when it is scarce or gone (a sold-out row dimmed), its access features under it, and a chevron.
 * A day with several shows its times as chips, each opening its own performance, each with its note.
 */
@Composable
private fun PerformanceSchedule(showtimes: List<ShowtimeSummary>, zone: ZoneId, onOpen: (ShowtimeSummary) -> Unit) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0]
    val months = remember(showtimes, zone) {
        showtimes
            .groupBy { it.startAt.atZone(zone).toLocalDate() }
            .entries
            .groupBy { YearMonth.from(it.key) }
    }
    val thisYear = remember(zone) { YearMonth.now(zone).year }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        months.forEach { (month, days) ->
            key(month) {
                val pattern = remember(locale, month.year == thisYear) {
                    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (month.year == thisYear) "LLLL" else "LLLLy"), locale)
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        pattern.format(month).uppercase(locale),
                        style = SessionsType.captionStrong,
                        color = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.semantics { heading() },
                    )
                    SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                        Column {
                            days.forEachIndexed { index, (_, performances) ->
                                key(performances.first().id.raw) {
                                    if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.6f))
                                    if (performances.size == 1) {
                                        PerformanceDayRow(performances.first(), zone, onOpen)
                                    } else {
                                        PerformanceDayChips(performances, zone, onOpen)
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

/** A time a visitor scans down the list for: the row's strong weight with even figures. */
private val ScheduleTimeStyle @Composable get() = SessionsType.rowTitleStrong.copy(fontFeatureSettings = "tnum")

/** A day's one performance: a plain navigation row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceDayRow(showtime: ShowtimeSummary, zone: ZoneId, onOpen: (ShowtimeSummary) -> Unit) {
    val brand = LocalBrandTheme.current
    val time = remember(showtime.startAt, zone) { DateFormatters(zone.id).time(showtime.startAt) }
    val note = availabilityLabel(showtime)
    val access = showtime.accessibility.map { accessibilityLabel(it) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button) { onOpen(showtime) }
            .padding(vertical = Spacing.sm)
            // Sold out: still opens (to join a waitlist or look), but reads as spent.
            .alpha(if (showtime.soldOut) 0.6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        DateTile(showtime.startAt, zone)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(time, style = ScheduleTimeStyle, color = brand.surfacePrimaryText, modifier = Modifier.align(Alignment.CenterVertically))
                note?.let {
                    Box(Modifier.align(Alignment.CenterVertically)) {
                        StatusBadge(it, if (showtime.soldOut) StatusTone.Neutral else StatusTone.Warning, singleLine = true)
                    }
                }
            }
            if (access.isNotEmpty()) {
                Text(access.joinToString(" · "), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
    }
}

/** A day with several performances: its date tile, then each time as a pill that opens it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceDayChips(performances: List<ShowtimeSummary>, zone: ZoneId, onOpen: (ShowtimeSummary) -> Unit) {
    val brand = LocalBrandTheme.current
    val formatters = remember(zone) { DateFormatters(zone.id) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        DateTile(performances.first().startAt, zone)
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            performances.forEach { showtime ->
                key(showtime.id.raw) {
                    val note = availabilityLabel(showtime)
                    val detail = listOfNotNull(note) + showtime.accessibility.map { accessibilityLabel(it) }
                    Column(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(brand.radii.roundShape)
                            .border(BorderStroke(1.dp, brand.surfacePrimaryBorder), brand.radii.roundShape)
                            .clickable(role = Role.Button) { onOpen(showtime) }
                            .alpha(if (showtime.soldOut) 0.6f else 1f)
                            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(formatters.time(showtime.startAt), style = ScheduleTimeStyle, color = brand.surfacePrimaryText)
                        if (detail.isNotEmpty()) {
                            Text(
                                detail.joinToString(" · "),
                                style = SessionsType.caption,
                                color = when {
                                    note == null || showtime.soldOut -> brand.surfacePrimaryTextSubdued
                                    else -> brand.warning
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The production page's loading state: the band held under the bar, the name and run, the facts,
 * the synopsis and the showtimes card.
 */
@Composable
private fun ProductionSkeleton(barBottom: Dp) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SessionPhotoBand(url = null, placeholderUrl = null, thumbHash = null, topInset = barBottom, effects = null, modifier = Modifier.bleed(Spacing.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            SkeletonText(16, SessionsType.heroTitle)
            SkeletonText(22, SessionsType.rowSubtitle)
        }
        SkeletonText(16, SessionsType.caption)
        SkeletonText(40, SessionsType.rowSubtitle, lines = 4)
        SectionHeader(stringResource(R.string.showtimes_showtimes))
        SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
            Column {
                repeat(4) { index -> key(index) { ShowtimeRowSkeleton() } }
            }
        }
    }
}

// endregion
