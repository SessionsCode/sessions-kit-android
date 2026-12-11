package website.sessions.buyer.ui.session

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import website.sessions.buyer.ui.LocalScreenChrome
import website.sessions.buyer.ui.ScreenChrome
import website.sessions.buyer.ui.sessionZoomDestination
import website.sessions.buyer.ui.home.UnderStatusBar
import website.sessions.core.design.prefetchSessionLinkCard
import website.sessions.core.design.rememberReduceMotion
import website.sessions.core.util.businessZone
import website.sessions.core.util.formatDayAndTime
import website.sessions.core.util.formatShortDateTime
import androidx.compose.runtime.CompositionLocalProvider
import website.sessions.core.vocabulary.Vocabulary
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import website.sessions.buyer.ui.widget.BookingSurfaces
import androidx.annotation.StringRes
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.LocalOpenBusinessPage
import website.sessions.buyer.ui.util.businessCurrency
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import website.sessions.buyer.R
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.model.AdmissionAge
import website.sessions.core.model.Id
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.shareActionLabel
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.util.Money
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.DetailPreviews
import website.sessions.core.util.rememberPreviewWhileShown
import website.sessions.core.util.UiText
import website.sessions.buyer.data.EventDateLine
import website.sessions.buyer.data.AvailabilityLabels
import website.sessions.buyer.data.BookingPayment
import website.sessions.buyer.data.CancellationNotice
import website.sessions.buyer.data.MyBooking
import website.sessions.buyer.data.BookingConfirmation
import website.sessions.buyer.data.NextStep
import website.sessions.buyer.data.WhatHappensNext
import website.sessions.buyer.data.SessionDetail
import website.sessions.buyer.data.SessionOtherDates
import website.sessions.buyer.data.StaffDetail
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.schedule.PendingClassSchedule
import website.sessions.core.design.Avatar
import website.sessions.buyer.ui.PinnedActionBar
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.booking.AvailabilityAlertPrompt
import website.sessions.buyer.ui.booking.BookingAttendance
import website.sessions.buyer.ui.booking.BookingDoorButton
import website.sessions.buyer.ui.booking.CheckInStub
import website.sessions.buyer.ui.booking.CheckInRowButtons
import website.sessions.buyer.ui.booking.BookingManagement
import website.sessions.buyer.ui.booking.BookingManagementMenuItems
import website.sessions.buyer.ui.booking.BookingReviewMenuItem
import website.sessions.buyer.ui.booking.BookingManagementSheets
import website.sessions.buyer.ui.booking.BookingReviewPrompt
import website.sessions.buyer.ui.booking.isLoaded
import website.sessions.buyer.ui.booking.rememberBookingManagement
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.leagues.SessionFixtureCover
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.sessions.YourBookingSheet
import website.sessions.buyer.ui.showtimes.ShowtimeRoutes
import website.sessions.core.util.openCustomTab
import website.sessions.buyer.ui.util.openMaps
import java.time.Instant
import java.time.ZoneId
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.util.LoadStatus

/**
 * One session, the Android twin of the iOS `SessionDetailView` and the web's
 * session sheet: the photo, the title and when, the availability tag, the
 * booking-status card when the viewer holds a place (status, ⋮ actions,
 * calendar links, accept an offered spot), the instructors, the description,
 * then the facts as one list — price, length, place — and the session's other
 * dates, with Book pinned below. The top bar takes the title once the heading
 * has scrolled away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    id: String,
    navController: NavController,
    openBookingOnLoad: Boolean = false,
    /** The session's title when the opener knew it, for the top bar before it loads. */
    title: String? = null,
) {
    val container = Deps.current
    val session = container.session
    val repo = container.repository
    val phase by session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val handle = LocalBusiness.current.requireHandle
    val user = (phase as? AppPhase.SignedIn)?.user

    // The row tapped to get here, handed ahead so its part of the page draws on the first frame.
    val vm = rememberViewModel { SessionDetailViewModel(repo, DetailPreviews.take(SessionPreview.key(id))) }
    val status by vm.state.collectAsState()
    val preview by vm.preview.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val actionError by vm.actionError.collectAsState()
    val actionWorking by vm.actionWorking.collectAsState()

    LaunchedEffect(id) { vm.load(id) }

    val context = LocalContext.current
    val checkout = rememberStripeCheckout()
    val confirm = rememberConfirmationState()

    var selectedStaff by remember { mutableStateOf<StaffDetail?>(null) }
    /** The class's full details, over the page (See more, About this class). */
    var showsDetails by remember { mutableStateOf(false) }
    // "Your booking", stacked over the session as on the web; Pay stacks over it in turn.
    var bookingOpen by remember { mutableStateOf(false) }
    // Opened with the booking asked for (an AppFunction's startBooking): it opens once, on load.
    var bookingRequested by rememberSaveable { mutableStateOf(openBookingOnLoad) }
    var confirmingOfferAge by remember { mutableStateOf(false) }
    // A booking landing under the sheets covering this screen: its parts swap in at once, so what
    // the sheets reveal as they leave is already settled.
    var bookingArriving by remember { mutableStateOf(false) }
    // Booked from this screen, for themselves: what paid and the code, so the status card reads
    // "You’re in!" with "Confirmation sent · Today" leading its timeline, as the web's booked row.
    var justBooked by remember { mutableStateOf<BookingConfirmation?>(null) }
    // The booking it landed as, once read back: a later booking (or none, after a cancel) isn't it.
    var justBookedFor by remember { mutableStateOf<Id?>(null) }
    val bookedViewReady = remember { mutableStateOf(false) }
    // The just-booked card assembles (BookingLanding) once the sheets over it start to go, and only
    // the once: a redraw later shows it as it stands.
    var bookingRevealed by remember { mutableStateOf(false) }
    var assemblyPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(bookingRevealed) {
        if (bookingRevealed) {
            delay(ASSEMBLY_PLAYED_MS)
            assemblyPlayed = true
        }
    }
    LaunchedEffect(bookingOpen, bookingArriving) {
        if (bookingArriving && !bookingOpen) {
            delay(BOOKING_ARRIVING_MS)
            bookingArriving = false
        }
    }

    // Share: the session's public page as a card, then the ways to send it.
    var sharing by remember { mutableStateOf(false) }
    // The page's own title says it; the bar's pill takes over once that title is half under the bar.
    var headingGone by remember { mutableStateOf(false) }
    // Several people lead it: the staff chip opens them all.
    var showsStaffList by remember { mutableStateOf(false) }
    val shareable = status.valueOrNull?.takeIf { it.goUrl != null }
    // The card's pictures load with the page, so the card is whole the moment Share opens it.
    val shareCard = shareable?.shareCard
    LaunchedEffect(shareCard) {
        if (shareCard != null) prefetchSessionLinkCard(context, shareCard)
    }
    if (sharing && shareable != null) {
        LinkShareSheet(
            url = shareable.goUrl!!,
            preview = LinkSharePreview(
                title = shareable.title,
                card = shareCard,
                photoUrl = shareable.coverImageUrl?.let { absoluteAssetUrl(container.origin, it) },
            ),
            onDismiss = { sharing = false },
        )
    }

    // A session with a photo opens on it, edge to edge up under the status bar and the bar, which
    // holds only its buttons until the title has scrolled under it. A row that knew there was no
    // photo opens on the title; a page opened from an id alone holds the photo's band, since most
    // sessions have one.
    val loadedNow = status.valueOrNull
    val failed = status is LoadStatus.Failed
    val leadsWithCover = when {
        loadedNow != null -> !loadedNow.isLeagueFixture && loadedNow.coverImageUrl != null
        failed -> false
        else -> !vm.rowKnowsNoCover
    }
    val embedded = LocalScreenChrome.current == ScreenChrome.Embedded
    val reduceMotion = rememberReduceMotion()
    val business = chrome?.name?.takeIf { it.isNotBlank() }
    val barZone = remember(chrome?.timezone) { businessZone(chrome?.timezone) }
    // The pill's lines: the session's title, and "Thu, Dec 10 · 7:00 PM" on the business's clock.
    val barTitle = loadedNow?.title ?: preview?.title ?: title.orEmpty()
    val barWhen = (loadedNow?.startAt ?: preview?.startAt)?.let { formatShortDateTime(it, barZone) }
    // "More from <business>": a host that pushes business pages (Go) opens the business's page,
    // as iPhone does; one with the business's schedule in its graph (Blueprint) opens that from
    // today; a host with neither (Sessions Kit) has no row.
    val openBusinessPage = LocalOpenBusinessPage.current
    val businessHandle = LocalBusiness.current.handle
    val offersSchedule = remember(navController) { runCatching { navController.graph.findNode(Routes.SCHEDULE) != null }.getOrDefault(false) }
    val openMoreFromBusiness: (() -> Unit)? = when {
        openBusinessPage != null && businessHandle != null -> { { openBusinessPage(businessHandle) } }
        offersSchedule -> {
            {
                PendingClassSchedule.activityName.value = null
                navController.navigate(Routes.SCHEDULE)
            }
        }
        else -> null
    }
    // Shown only where it goes somewhere, in the preview as on the loaded page.
    val moreFromBusiness = business?.takeIf { openMoreFromBusiness != null }

    val page: @Composable (barBottom: Dp, modifier: Modifier) -> Unit = { barBottom, pageModifier ->
        LoadStateContent(
            status = status,
            onRetry = { vm.load(id) },
            // The preview is the loaded layout, so a fade would only ghost two
            // copies of the same rows; it swaps in place instead.
            swapMillis = if (vm.openedOnPreview) 0 else SessionsMotion.SWAP_MS,
            skeleton = {
                // What the row knew draws for real; the rest, and every action, waits.
                // Held while this skeleton fades out, so the swap is a straight crossfade.
                val shown = rememberPreviewWhileShown(preview)
                SessionDetailPreview(
                    shown,
                    timezone = chrome?.timezone,
                    leadsWithCover = leadsWithCover,
                    barBottom = barBottom,
                    business = business,
                    moreFromBusiness = moreFromBusiness != null,
                    iconUrl = chrome?.iconUrl,
                    title = title,
                )
            },
            modifier = pageModifier,
        ) { detail ->
            val formatters = remember(chrome?.timezone) { DateFormatters(chrome?.timezone) }
            val brand = LocalBrandTheme.current
            val booking = detail.myBooking?.takeIf { it.status.lowercase() != "cancelled" }
            val onWaitlist = booking != null && booking.status.lowercase() != "confirmed"
            LaunchedEffect(booking?.id, justBooked) {
                if (justBooked != null && justBookedFor == null && booking != null) justBookedFor = booking.id
            }
            val landedConfirmation = justBooked?.takeIf { booking != null && (justBookedFor == null || justBookedFor == booking.id) }
            // The booking's own actions: the door code or tickets, Update,
            // Reschedule, Change spot, and whether the viewer is coming.
            val management = booking?.let { rememberBookingManagement(it.id) { vm.reload(id) } }
            BookingManagementSheets(management, merchantName = chrome?.name ?: detail.title)
            // The guests' own bookings each carry a check-in code: the stub and its sheet offer them.
            SideEffect { management?.guests = detail.guests }
            // Laid out: the place is on the screen. Its card's actions get a moment to arrive with
            // it, but a slow read of them never keeps a booking from landing: they fill in after.
            val managementLoaded = management?.isLoaded() == true
            var actionsWaitOver by remember(booking?.id) { mutableStateOf(false) }
            LaunchedEffect(booking?.id) {
                if (booking != null) {
                    delay(BOOKED_ACTIONS_WAIT_MS)
                    actionsWaitOver = true
                }
            }
            // Read here, not in the effect: a read inside SideEffect isn't observed, so the wait
            // ending would never recompose this.
            val readyToLand = booking != null && (managementLoaded || actionsWaitOver)
            SideEffect { bookedViewReady.value = readyToLand }

            // Resolved here so the menu's onClick (not composable) can hand
            // the copy to the confirmation.
            val cancelTitle = CancellationNotice.title(detail.title, onWaitlist).resolve()
            val currency = businessCurrency()
            val cancelMessage = booking?.let { reg ->
                CancellationNotice.message(
                    sessionName = detail.title,
                    onWaitlist = onWaitlist,
                    preview = reg.cancellationPreview,
                    purchaseTotal = reg.purchaseTotal,
                    fundedByMembership = reg.fundedByMembership,
                    money = { Money.format(it, currency) },
                ).resolveJoined()
            }.orEmpty()
            // Under the menu's Cancel: what cancelling does to the payment, before the confirmation.
            val cancelDetail = booking?.let { reg ->
                CancellationNotice.entryDetail(
                    onWaitlist = onWaitlist,
                    preview = reg.cancellationPreview,
                    paidSomething = reg.payment?.paidSomething ?: ((reg.purchaseTotal ?: 0) > 0),
                    fundedByMembership = reg.fundedByMembership,
                    fundedByPass = reg.payment?.credit?.kind == BookingPayment.Credit.Kind.Pass,
                    money = { Money.format(it, currency) },
                )
            }?.resolve()
            val cancelLabel = CancellationNotice.action(onWaitlist).resolve()
            val cancelSuccess = CancellationNotice.success(detail.title, onWaitlist).resolve()
            val cancelFailure = CancellationNotice.failure(detail.title, onWaitlist).resolve()

            fun openBooking() {
                bookingOpen = true
            }

            // The Book button: signed out, it signs in first, reloads as them (they may already
            // hold a place) and then opens the booking, with no second tap.
            fun startBooking() {
                if (user == null) {
                    session.requestSignIn(SignInIntent.Register(id, handle, detail.title)) {
                        vm.reload(id) { fresh ->
                            val hasOwnPlace = fresh.myBooking?.status?.lowercase()?.let { it != "cancelled" } ?: false
                            if (!hasOwnPlace) bookingOpen = true
                        }
                    }
                } else {
                    // Every session books through the shared flow, stacked over this screen:
                    // ticket types and seats, who's coming, the waitlist, payment and the form.
                    openBooking()
                }
            }

            // Asked to book on arrival: the same as tapping Book, unless a place is already held.
            LaunchedEffect(bookingRequested) {
                if (bookingRequested) {
                    bookingRequested = false
                    if (booking == null) startBooking()
                }
            }

            val scroll = rememberScrollState()
            val refreshState = rememberPullToRefreshState()
            val pullThreshold = with(LocalDensity.current) { PullToRefreshDefaults.PositionalThreshold.toPx() }
            // Pulled at the top, the photo grows with the refresh pull and settles back with it.
            val effects = rememberSessionScrollEffects(scroll, barBottom, reduceMotion) {
                if (reduceMotion) 0f else refreshState.distanceFraction.coerceAtLeast(0f) * pullThreshold
            }
            // The bar takes the title over once it is half under the bar: measured on the title
            // block itself, never the mark above it.
            val titleGone by remember(effects) { derivedStateOf { effects.titleProgress() >= 0.5f } }
            LaunchedEffect(titleGone) { headingGone = titleGone }
            val copyLabel = stringResource(R.string.session_copy_address)
            val openMapsLabel = stringResource(R.string.homeblocks_location_open_in_maps)
            val copiedMessage = stringResource(R.string.session_address_copied)
            val toasts = LocalToastCenter.current
            val locale = LocalConfiguration.current.locales[0]
            val priceLabel = sessionPriceLabel(
                detail.price,
                covered = detail.covered,
                credit = detail.credit,
                passesForSale = detail.passesForSale,
            )
            // On a confirmed place what paid is the booked step's payment card. Booked, the price
            // is no longer the buyer's to weigh, paid or not, so the row goes.
            val confirmed = booking != null && !onWaitlist
            val priceRow = if (confirmed) null else priceLabel?.let { priceFact(it) }
            // The booking's own next step, before More like this: Get more tickets on a ticket
            // order that can still grow — the web booked page's card. More from the business is a
            // row of More like this, booked or not.
            val managed = management?.let { it.vm.booking.collectAsState().value }
            val moreTicketsTitle = stringResource(R.string.session_more_tickets)
            val moreTicketsSubtitle = stringResource(moreTicketsSubtitleRes(onSpotMap = managed?.onSpotMap == true))
            val bookingMore = if (!confirmed) emptyList() else buildList {
                if (detail.price.getsTickets && managed?.canUpdate == true && management != null) {
                    add(
                        SessionFact(
                            "more-tickets",
                            Icons.Outlined.ConfirmationNumber,
                            AnnotatedString(moreTicketsTitle),
                            subtitle = moreTicketsSubtitle,
                            // Already holding one new ticket, as the web's `moreTicketsSheet`.
                            onClick = { management.openUpdate(addingGuest = true) },
                        ),
                    )
                }
            }
            val facts = buildList {
                priceRow?.let(::add)
                // The heading says the day: the row is start to end, and how long.
                if (EventDateLine.forOneOff(detail.activityType, detail.showtimeCount, detail.startAt, detail.endAt, formatters.zone) == null) {
                    add(
                        SessionFact(
                            "time",
                            Icons.Outlined.Schedule,
                            AnnotatedString(timeRangeText(detail.startAt, detail.endAt, formatters.zone, locale)),
                            subtitle = durationText(detail.startAt, detail.endAt, locale),
                        ),
                    )
                } else {
                    durationText(detail.startAt, detail.endAt, locale)?.let {
                        add(SessionFact("duration", Icons.Outlined.Schedule, AnnotatedString(it)))
                    }
                }
                detail.location?.let { location ->
                    add(
                        placeFact(
                            context,
                            location.name,
                            location.address,
                            copyLabel,
                            openMapsLabel,
                            onCopied = { toasts.show(copiedMessage) },
                        ) {
                            openMaps(
                                context = context,
                                latitude = location.latitude,
                                longitude = location.longitude,
                                query = location.address ?: location.name,
                            )
                        },
                    )
                }
                // What the details sheet adds that the page doesn't ("Lineup · Details").
                // Booked, About this class opens the same sheet: one way in, not two.
                if (detail.detailsSheetHasMore() && !detail.myBooking?.status.equals("confirmed", ignoreCase = true)) {
                    add(
                        SessionFact(
                            "see-more",
                            Icons.Outlined.MoreHoriz,
                            AnnotatedString(stringResource(R.string.session_see_more)),
                            subtitle = detail.detailsSheetParts(),
                            onClick = { showsDetails = true },
                        ),
                    )
                }
            }

            Column(Modifier.fillMaxSize()) {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { vm.refresh(id) },
                    state = refreshState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    SessionPageColumn(
                        scroll = scroll,
                        effects = effects,
                        leadsWithCover = leadsWithCover,
                        barBottom = barBottom,
                    ) {
                        // A league fixture leads with the match itself: the
                        // two sides and the score (or when it starts) on the
                        // teams' colours, and the way into the match.
                        if (detail.isLeagueFixture) SessionFixtureCover(id, navController)
                        val eventLine = EventDateLine.forOneOff(detail.activityType, detail.showtimeCount, detail.startAt, detail.endAt, formatters.zone)
                        // The day and the start time, so the hour is in view beside Book; a one-off's
                        // own line as it is. The time row under it says start to end and how long.
                        val dateLine = eventLine ?: formatDayAndTime(detail.startAt, formatters.zone, locale)
                        val staff = detail.instructors.map { it.chipPerson() }
                        SessionHero(
                            cover = detail.coverImageUrl?.takeIf { leadsWithCover }?.let { url ->
                                HeroCover(
                                    url = url,
                                    placeholderUrl = vm.rowCover?.url,
                                    thumbHash = detail.coverThumbHash ?: vm.rowCover?.thumbHash,
                                    poster = eventLine != null,
                                )
                            },
                            barBottom = barBottom,
                            business = business,
                            iconUrl = chrome?.iconUrl,
                            title = detail.title,
                            dateLine = dateLine,
                            staff = staff,
                            onOpenStaff = {
                                if (detail.instructors.size == 1) selectedStaff = detail.instructors.first() else showsStaffList = true
                            },
                            effects = effects,
                            handedOff = headingGone,
                            reduceMotion = reduceMotion,
                        )
                        if (showsStaffList) {
                            SessionStaffListSheet(
                                people = staff,
                                onOpen = { person ->
                                    showsStaffList = false
                                    selectedStaff = detail.instructors.firstOrNull { it.id.raw == person.key }
                                },
                                onDismiss = { showsStaffList = false },
                            )
                        }

                        // A held place: how many are left (or that it sold out) is no longer the buyer's
                        // news, as on the web's booked page.
                        AvailabilityLabels.label(detail.availability, detail.waitlistEnabled, booking != null)
                            ?.takeUnless { booking?.status.equals("confirmed", ignoreCase = true) }
                            ?.let { label ->
                            AvailabilityTag(stringResource(label), AvailabilityLabels.isStrong(detail.availability))
                        }
                        // Booked, the web's booked stack: the room with the party on their spots,
                        // then the booking itself (who runs it is the chip beside the day).
                        val bookedPlace = booking?.takeIf { it.status.equals("confirmed", ignoreCase = true) }
                        if (bookedPlace != null) {
                            BookedPartyMapArea(detail.id, bookedPlace, management, user, saysSeats = detail.price.saysTickets, guests = detail.guests)
                        }
                        // Booked only for others: their places still have a card, so the page says
                        // who is coming and opens each receipt.
                        AnimatedVisibility(
                            visible = bookedPlace == null && detail.guests.isNotEmpty(),
                            enter = sessionsEnter(),
                            exit = sessionsExit(),
                        ) {
                            SessionsCard(Modifier.fillMaxWidth()) {
                                BookedGuestsStep(detail.guests, continues = false, saysSeats = detail.price.saysTickets, onChanged = { vm.reload(id) }, lead = true)
                            }
                        }
                        // The status card animates in once the viewer holds a
                        // place and out after a confirmed cancel; it keeps the
                        // last booking on screen while it leaves.
                        val shownBooking = remember { arrayOf<MyBooking?>(null) }
                        if (booking != null) shownBooking[0] = booking
                        AnimatedVisibility(
                            visible = booking != null,
                            enter = if (bookingArriving) EnterTransition.None else sessionsEnter(),
                            exit = sessionsExit(),
                        ) {
                            shownBooking[0]?.let { reg ->
                                val acceptOffer = { bookingId: Id, ageRuleAccepted: Boolean? ->
                                    val pk = detail.cardPublishableKey
                                    vm.acceptOffer(bookingId, id, ageRuleAccepted) { clientSecret, stripeAccountId ->
                                        pk?.let {
                                            checkout.awaitPayment(clientSecret, it, chrome?.name ?: detail.title, stripeAccountId)
                                        }
                                    }
                                }
                                (detail.admissionAge as? AdmissionAge.Minimum)?.takeIf { confirmingOfferAge }?.let { age ->
                                    AgeRuleOfferDialog(
                                        age = age,
                                        tickets = reg.admissions,
                                        onConfirm = {
                                            confirmingOfferAge = false
                                            acceptOffer(reg.id, true)
                                        },
                                        onDismiss = { confirmingOfferAge = false },
                                    )
                                }
                                BookingStatusCard(
                                    detail = detail,
                                    booking = reg,
                                    justBooked = landedConfirmation,
                                    zone = formatters.zone,
                                    arriving = bookingArriving,
                                    assembly = BookingAssembly(plays = !assemblyPlayed, started = bookingRevealed),
                                    actionWorking = actionWorking,
                                    canInviteGuest = detail.startAt.isAfter(Instant.now()),
                                    // One flow reached two ways: a booking that can still grow, at a
                                    // session that takes another guest, takes the guest itself, in
                                    // Update booking with their place already added; otherwise the
                                    // guest books on their own.
                                    onInviteGuest = {
                                        if (management != null) {
                                            management.inviteGuest(detail.availability) { openBooking() }
                                        } else {
                                            openBooking()
                                        }
                                    },
                                    onCancel = {
                                        confirm.request(
                                            ConfirmationRequest(
                                                title = cancelTitle,
                                                message = cancelMessage,
                                                confirmLabel = cancelLabel,
                                                successMessage = cancelSuccess,
                                                failureMessage = cancelFailure,
                                                illustration = if (onWaitlist) ConfirmIllustrationKind.Leave else ConfirmIllustrationKind.Cancel,
                                                tone = ConfirmationRequest.Tone.Destructive,
                                            ) {
                                                vm.cancelBooking(reg.id, id)
                                                // Off the next-booking widget.
                                                BookingSurfaces.cancelled(context.applicationContext, id)
                                            },
                                        )
                                    },
                                    onAcceptOffer = {
                                        if (detail.admissionAge is AdmissionAge.Minimum) {
                                            confirmingOfferAge = true
                                        } else {
                                            acceptOffer(reg.id, null)
                                        }
                                    },
                                    onOpenUrl = { url -> openCustomTab(context, url) },
                                    cancelDetail = cancelDetail,
                                    management = management,
                                    onGuestChanged = { vm.reload(id) },
                                    // Reopened, what paid is a step of the card's timeline.
                                )
                            }
                        }

                        if (booking == null) AvailabilityAlertPrompt(detail.id)

                        val bookedConfirmed = booking?.status.equals("confirmed", ignoreCase = true)
                        if (bookedConfirmed) {
                            // Booked, the class is a reference: "About this class" leads the facts, its
                            // details a sheet away, with start to end and how long under it ("10:00 PM –
                            // 6:00 AM · 8 hours" — the web's About row, with the times its heading
                            // carries). Where it is stays only when the booked card's door step doesn't
                            // already show the place, map and address: the place is said once.
                            val cardShowsPlace = detail.location != null && detail.startAt.isAfter(Instant.now())
                            val about = SessionFact(
                                "about",
                                Icons.Outlined.Info,
                                AnnotatedString(
                                    // A show says "About this show", as the web does; anything else keeps "class".
                                    if (detail.activityType != null && Vocabulary.activitySaysTickets(detail.activityType)) {
                                        stringResource(R.string.booking_about_showtime)
                                    } else {
                                        stringResource(R.string.session_about_this_class)
                                    },
                                ),
                                subtitle = bookedTimeLine(detail.startAt, detail.endAt, formatters.zone, locale),
                                onClick = { showsDetails = true },
                            )
                            SessionFactList(
                                listOf(about) + facts.filter {
                                    it.key != "time" && it.key != "duration" && it.key != "see-more" && !(it.key == "place" && cardShowsPlace)
                                },
                            )
                        } else {
                            detail.description?.takeIf { it.isNotBlank() }?.let {
                                SessionDescriptionText(it, onSeeMore = { showsDetails = true })
                            }
                            if (facts.isNotEmpty()) SessionFactList(facts)
                        }

                        AdmissionAgeFacts(detail.admissionAge)

                        // No "So far" section: what has happened (booked, paid) leads the booked card's
                        // timeline instead.

                        // The booking's own next step (Get more tickets), a group of its own.
                        if (bookingMore.isNotEmpty()) SessionFactList(bookingMore)

                        // "More like this", one group of rows one height: more dates of the class
                        // (its schedule; a show's whole run), more from each instructor (their
                        // sheet), and more from the business (its schedule) — each with its face,
                        // the business's mark or the instructor's photo. Drawn from the first frame.
                        MoreSection(
                            label = stringResource(R.string.session_more_like_this),
                            other = detail.otherDates,
                            instructors = detail.instructors,
                            business = business,
                            moreFromBusiness = moreFromBusiness != null,
                            iconUrl = chrome?.iconUrl,
                            onOpenBusiness = openMoreFromBusiness,
                            onOpenOther = { other ->
                                when (other) {
                                    is SessionOtherDates.Performances -> navController.navigate(ShowtimeRoutes.production(other.activityId))
                                    is SessionOtherDates.Dates -> {
                                        PendingClassSchedule.activityName.value = other.name
                                        navController.navigate(Routes.SCHEDULE)
                                    }
                                }
                            },
                            onOpenInstructor = { selectedStaff = it },
                        )

                        detail.trailer?.let { trailer ->
                            TrailerTile(trailer, onOpen = { openCustomTab(context, it) })
                        }

                        InlineError(actionError?.resolve())

                        if (showsDetails) {
                            SessionDetailsSheet(
                                detail = detail,
                                // The sheet's own time rows say when; its heading keeps the day alone.
                                dateLine = eventLine ?: formatters.dayHeader(detail.startAt),
                                coverUrl = detail.coverImageUrl?.takeIf { !detail.isLeagueFixture },
                                posterWhole = eventLine != null,
                                facts = facts.filter { it.key != "see-more" },
                                origin = container.origin,
                                onOpenUrl = { openCustomTab(context, it) },
                                onDismiss = { showsDetails = false },
                            )
                        }
                    }
                }

                // The sticky primary action: Book, or Get tickets for a session
                // that sells ticket types (signed out, the same button signs in
                // first). A viewer holding a place manages it from the status
                // card, so the bar is gone then.
                AnimatedVisibility(
                    visible = booking == null,
                    enter = sessionsEnter(),
                    exit = if (bookingArriving) ExitTransition.None else sessionsExit(),
                ) {
                    PinnedActionBar {
                        SessionsButton(
                            stringResource(if (detail.price.getsTickets) R.string.showtimes_get_tickets else R.string.session_book),
                            onClick = { startBooking() },
                        )
                    }
                }
            }
        }
    }

    val onShare: (() -> Unit)? = if (shareable != null) ({ sharing = true }) else null
    if (embedded) {
        // Sessions Kit's element sits under the host's own bar: no photo under a bar of ours, and
        // the host's bar takes the title once the page's has gone.
        ScreenScaffold(
            title = if (headingGone || failed) barTitle else "",
            onBack = { navController.popBackStack() },
            actions = {
                if (onShare != null) {
                    IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, contentDescription = shareActionLabel()) }
                }
            },
        ) { padding -> page(0.dp, Modifier.padding(padding)) }
    } else {
        val brand = LocalBrandTheme.current
        // The page runs up under the status bar, the photo edge to edge behind the bar.
        UnderStatusBar(Modifier.fillMaxSize()) { statusBarInset ->
            Box(
                Modifier
                    .fillMaxSize()
                    // The row tapped to get here grows into the page.
                    .sessionZoomDestination(id)
                    .background(brand.surfaceSecondaryBackground),
            ) {
                page(statusBarInset + SessionCoverBarHeight, Modifier)
                SessionPageBar(
                    statusBarInset = statusBarInset,
                    // A failure has no title on the page: the bar names it.
                    takesOver = headingGone || failed,
                    overPhoto = leadsWithCover,
                    reduceMotion = reduceMotion,
                    onBack = { navController.popBackStack() },
                    onShare = onShare,
                    shareLabel = shareActionLabel(),
                    backLabel = stringResource(R.string.common_back),
                    pill = { SessionBarPill(business, chrome?.iconUrl, barTitle, barWhen) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }

    ConfirmationHost(confirm)

    if (bookingOpen) {
        // Closing lets go of whatever the booking held; the session reloads either way, so a place
        // just booked shows in its status card.
        YourBookingSheet(
            id,
            onBooked = { confirmation ->
                justBooked = confirmation
                justBookedFor = null
                bookingArriving = true
                bookingRevealed = false
                assemblyPlayed = false
                vm.reload(id)
            },
            bookedViewReady = { bookedViewReady.value },
            onLeaving = { bookingRevealed = true },
        ) {
            bookingOpen = false
            vm.reload(id)
        }
    }

    selectedStaff?.let { staff ->
        StaffSheet(
            staff = staff,
            timezone = chrome?.timezone,
            onSeeAll = {
                selectedStaff = null
                navController.navigate(Routes.SCHEDULE)
            },
            onOpenSession = { ref ->
                selectedStaff = null
                navController.navigate(Routes.session(ref.id.raw))
            },
            onDismiss = { selectedStaff = null },
        )
    }
}

/** How long a landing booking's parts keep swapping in at once after the sheets start to go. */
private const val BOOKING_ARRIVING_MS = 500L

/** Past this after the sheets start to go, a just-booked card has arrived: redrawn, it is simply there. */
private const val ASSEMBLY_PLAYED_MS = 1_500L

/** How long a landing booking waits on its card's actions before the sheets leave anyway. */
private const val BOOKED_ACTIONS_WAIT_MS = 500L

@Composable
private fun List<UiText>.resolveJoined(): String = map { it.resolve() }.joinToString(" ")

/** "Few left" / "1 left" / "Sold out" / "Waitlist". */
@Composable
private fun AvailabilityTag(label: String, strong: Boolean) {
    val brand = LocalBrandTheme.current
    Text(
        label,
        style = SessionsType.caption.copy(fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold),
        color = brand.accentText,
        modifier = Modifier
            .clip(brand.radii.roundShape)
            .background(brand.accent.copy(alpha = if (strong) 0.2f else 0.1f))
            .padding(horizontal = Spacing.sm, vertical = 2.dp),
    )
}

/**
 * The web-parity booking-status card (the iOS `bookingStatusCard`): the
 * status badge and a ⋮ menu (Update, Reschedule, Change seat; Invite a guest, Add to calendar once
 * confirmed, Write a review; then Cancel / Leave waitlist last in critical), and Accept spot when a
 * waitlist spot has been offered. The web's menu leads with View, its account booking page; here the
 * session screen is the booking's page, so there is no View — the reader is already there.
 */
@Composable
private fun BookingStatusCard(
    detail: SessionDetail,
    booking: MyBooking,
    /** Booked from this screen a moment ago: the card reads "You’re in!" with what paid. */
    justBooked: BookingConfirmation?,
    zone: ZoneId,
    actionWorking: Boolean,
    canInviteGuest: Boolean,
    onInviteGuest: () -> Unit,
    onCancel: () -> Unit,
    onAcceptOffer: () -> Unit,
    onOpenUrl: (String) -> Unit,
    management: BookingManagement? = null,
    arriving: Boolean = false,
    /** Booked from this screen a moment ago: the card's arrival ([BookingLanding]). */
    assembly: BookingAssembly = BookingAssembly(plays = false),
    /** What cancelling does to the payment, under the menu's Cancel: "Past the refund cutoff — no refund". */
    cancelDetail: String? = null,
    /** A guest's booking changed from its own sheet (the "Added" step's rows): the session reloads. */
    onGuestChanged: () -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    val statusKey = booking.status.lowercase()
    val confirmed = statusKey == "confirmed"
    val offered = booking.offeredAt != null || statusKey.contains("offer")
    // A ticketed show is entered on a ticket, not checked in to: it keeps its own title, no check-in step.
    val ticketed = detail.price.sellsTickets ||
        (detail.activityType != null && Vocabulary.activitySaysTickets(detail.activityType))
    var menuOpen by remember { mutableStateOf(false) }

    SessionsCard(Modifier.fillMaxWidth()) {
        Column(
            if (arriving) Modifier else Modifier.animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // Just booked, the card is the confirmation: "You’re in!" and what paid, where the badge
            // would be. Reopened later it is the record: one timeline, as the web's booked page draws
            // it — the filled check ("You’re booked", when, the code), what paid, then what is still
            // to come, every icon in one column and joined by the rail.
            val landed = justBooked?.takeIf { confirmed }
            val context = LocalContext.current
            val toasts = LocalToastCenter.current
            val copyLabel = stringResource(R.string.session_copy_address)
            val copiedMessage = stringResource(R.string.session_address_copied)
            val checkInPlace = detail.location?.let { location ->
                CheckInPlace(
                    address = location.address ?: location.name,
                    onOpenMaps = {
                        openMaps(context = context, latitude = location.latitude, longitude = location.longitude, query = location.address ?: location.name)
                    },
                    latitude = location.latitude,
                    longitude = location.longitude,
                    mapboxToken = detail.mapboxToken,
                    onCopyAddress = location.address?.takeIf { it.isNotBlank() }?.let { address ->
                        {
                            context.getSystemService(android.content.ClipboardManager::class.java)
                                ?.setPrimaryClip(android.content.ClipData.newPlainText(copyLabel, "${location.name}, $address"))
                            toasts.show(copiedMessage)
                        }
                    },
                )
            }
            // Just booked: "Remind me before class", while the app can still ask.
            val reminder = rememberReminderStep()
            val steps = if (confirmed) {
                WhatHappensNext.steps(
                    justBooked = landed != null,
                    freeCancellationUntil = detail.freeCancellationUntil,
                    startAt = detail.startAt,
                    place = detail.location?.name,
                    ticketed = ticketed,
                    reminder = reminder.step.takeIf { landed != null },
                )
            } else {
                emptyList()
            }
            // The check-in code is the check-in step's own ticket stub when the timeline has that
            // step; the card keeps a button for a ticket order's tickets, or a code with no step.
            val managedNow = management?.vm?.booking?.collectAsState()?.value
            // The door's code or tickets are the check-in step's own when the timeline has that step:
            // a ticket stub with the spot, else the step's QR button and ⋮ in its heading.
            val stepCarriesCode = steps.any { it is NextStep.CheckIn } && managedNow?.showsDoorCode == true
            val checkInCode: (@Composable () -> Unit)? = management
                ?.takeIf { stepCarriesCode && !managedNow!!.showsTickets && managedNow.spotLabel != null }
                ?.let { m -> { CheckInStub(m) } }
            val checkInActions: (@Composable () -> Unit)? = management?.takeIf { stepCarriesCode }?.let { m -> { CheckInRowButtons(m) } }
            val actions: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!stepCarriesCode) management?.let { BookingDoorButton(it) }
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = !actionWorking) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.common_more_actions),
                            tint = brand.surfacePrimaryTextSubdued,
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = brand.surfacePrimaryBackground,
                    ) {
                        // The changes (Update first), then what else to do with the
                        // booking; the way out trails. Six or more rows draw a line between
                        // every group; a shorter menu keeps only the one above Cancel. The
                        // same order as the iPhone's BookingStatusCard.
                        val managed = management?.vm?.booking?.collectAsState()?.value
                        val changeCount = managed?.let {
                            listOf(it.canUpdate, it.canReschedule, it.canChangeSpot).count { can -> can }
                        } ?: 0
                        val addsToCalendar = confirmed && (detail.calendarUrl != null || detail.googleCalendarUrl != null)
                        val doCount = (if (canInviteGuest) 1 else 0) +
                            (if (addsToCalendar) 1 else 0) +
                            (if (managed?.canReview == true) 1 else 0)
                        val divided = changeCount + doCount + 1 >= 6
                        management?.let { BookingManagementMenuItems(it) { menuOpen = false } }
                        if (divided && changeCount > 0 && doCount > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                        if (canInviteGuest) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.session_invite_guest), color = brand.surfacePrimaryText) },
                                leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = brand.surfacePrimaryText) },
                                onClick = {
                                    menuOpen = false
                                    onInviteGuest()
                                },
                            )
                        }
                        // Once confirmed, the calendar links: in the menu, not a button under the card.
                        if (addsToCalendar) {
                            AddToCalendarMenuItem(detail.calendarUrl, detail.googleCalendarUrl, onOpen = onOpenUrl) { menuOpen = false }
                        }
                        management?.let { BookingReviewMenuItem(it) { menuOpen = false } }
                        HorizontalDivider(color = brand.surfacePrimaryBorder)
                        // A business can keep cancelling with its staff (`buyerCancellation: none`):
                        // then the menu says who to ask rather than offering a door that's shut.
                        if (managed != null && managed.cancelsThroughBusiness) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(R.string.session_cancel_through_business, managed.businessName.orEmpty()),
                                        color = brand.surfacePrimaryTextSubdued,
                                    )
                                },
                                enabled = false,
                                onClick = {},
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            // The card is the booking, so the bare verb; the sheet it
                                            // opens still says "Cancel booking".
                                            if (confirmed) {
                                                stringResource(R.string.session_cancel_menu)
                                            } else {
                                                CancellationNotice.action(true).resolve()
                                            },
                                            color = brand.critical,
                                        )
                                        // The refund outcome, read before choosing.
                                        cancelDetail?.let {
                                            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                                        }
                                    }
                                },
                                leadingIcon = { Icon(Icons.Outlined.HighlightOff, contentDescription = null, tint = brand.critical) },
                                onClick = {
                                    menuOpen = false
                                    onCancel()
                                },
                            )
                        }
                    }
                }
                }
            }
            if (confirmed && landed == null) {
                val locale = LocalConfiguration.current.locales[0]
                val bookedOn = booking.bookedAt?.let { at ->
                    val day = remember(at, zone, locale) {
                        java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                            .withLocale(locale).withZone(zone).format(at)
                    }
                    stringResource(R.string.session_booked_on, day)
                }
                // The whole width under the title: what paid and the code, on one card with its
                // own ⋮ (View receipt, Copy confirmation code).
                val currency = businessCurrency()
                val money = { cents: Int -> Money.format(cents, currency) }
                val resource: (@Composable () -> Unit)? = if (booking.confirmationCode != null || booking.payment != null) {
                    {
                        BookedPaymentChip(
                            lines = booking.payment?.chipLines(money).orEmpty(),
                            code = booking.confirmationCode,
                            receiptUrl = booking.payment?.receiptUrl,
                        )
                    }
                } else {
                    null
                }
                Column {
                    TimelineRow(
                        icon = Icons.Outlined.Check,
                        title = statusLabel(booking),
                        time = bookedOn,
                        past = true,
                        strong = true,
                        lead = true,
                        last = steps.isEmpty() && detail.guests.isEmpty(),
                        trailing = actions,
                        extra = resource,
                    )
                    // The guests' places, as one "Added" step: each guest's booking a row of its
                    // own, opening that booking, with its receipt a tap away.
                    BookedGuestsStep(detail.guests, continues = steps.isNotEmpty(), saysSeats = detail.price.saysTickets, onChanged = onGuestChanged)
                    WhatHappensNextTimeline(steps, zone, checkInPlace = checkInPlace, ringsDoor = true, checkInCode = checkInCode, checkInActions = checkInActions)
                }
            } else if (confirmed && landed != null) {
                // Booked from this screen a moment ago: one timeline, as iPhone's and the web's
                // booked sheet — "You're in" as the filled head, who and where under it, what paid
                // and the code on its card, then the guests and what happens next on the rail —
                // arriving as the sheets go: the head, then each step dropping in.
                CompositionLocalProvider(LocalBookingAssembly provides assembly) {
                Column {
                    Box(Modifier.bookingAssemblyStep(1)) {
                    TimelineRow(
                        icon = Icons.Outlined.Check,
                        title = stringResource(if (ticketed) R.string.session_booking_going else R.string.booking_confirmation_title),
                        lead = true,
                        detail = bookedPartyLine(booking.admissions, landed.spots.ifEmpty { listOfNotNull(booking.spotLabel) }, tickets = ticketed),
                        past = true,
                        strong = true,
                        last = steps.isEmpty() && detail.guests.isEmpty(),
                        trailing = actions,
                        extra = {
                            BookedPaymentChip(
                                lines = landedChipLines(landed.payment, businessCurrency()),
                                code = landed.confirmationCode ?: booking.confirmationCode,
                                receiptUrl = landed.receiptUrl ?: booking.payment?.receiptUrl,
                            )
                        },
                    )
                    }
                    Box(Modifier.bookingAssemblyStep(2)) {
                        BookedGuestsStep(detail.guests, continues = steps.isNotEmpty(), saysSeats = ticketed, onChanged = onGuestChanged)
                    }
                    WhatHappensNextTimeline(
                        steps,
                        zone,
                        checkInPlace = checkInPlace,
                        ringsDoor = true,
                        checkInCode = checkInCode,
                        checkInActions = checkInActions,
                        onTurnOnReminders = reminder.turnOn,
                        assemblyOrder = if (detail.guests.isEmpty()) 2 else 3,
                    )
                }
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = if (landed != null) Alignment.Top else Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (landed != null) {
                            BookedHeadline(
                                title = stringResource(if (ticketed) R.string.session_booking_going else R.string.booking_confirmation_title),
                                // What paid is the payment card under the headline.
                                paymentLine = null,
                                partyLine = bookedPartyLine(booking.admissions, landed.spots.ifEmpty { listOfNotNull(booking.spotLabel) }, tickets = ticketed),
                                modifier = Modifier.padding(top = Spacing.xs),
                            )
                        } else {
                            StatusBadge(text = statusLabel(booking), tone = statusTone(booking))
                        }
                    }
                    actions()
                }
                if (landed != null) {
                    // What paid and the code, on one card with its own ⋮, as the reopened card's.
                    BookedPaymentChip(
                        lines = landedChipLines(landed.payment, businessCurrency()),
                        code = landed.confirmationCode ?: booking.confirmationCode,
                        receiptUrl = landed.receiptUrl ?: booking.payment?.receiptUrl,
                    )
                }
                if (confirmed) {
                    WhatHappensNextTimeline(steps, zone, Modifier.padding(top = Spacing.xs), checkInPlace = checkInPlace, checkInCode = checkInCode, checkInActions = checkInActions)
                }
            }

            management?.let { BookingAttendance(it) }
            management?.let { BookingReviewPrompt(it) }


            AnimatedVisibility(visible = offered, enter = sessionsEnter(), exit = sessionsExit()) {
                SessionsButton(
                    text = stringResource(R.string.session_accept_offer),
                    onClick = onAcceptOffer,
                    modifier = Modifier.padding(top = Spacing.xs),
                    loading = actionWorking,
                    enabled = !actionWorking,
                )
            }
        }
    }
}

/**
 * The loaded stack drawn from what the tapped row knew ([SessionPreview]): the photo band with the
 * cover's ThumbHash and the row's own copy, the business's mark, the title, the day and time, who
 * leads it, the viewer's place, the location and the About text are the loaded screen's own parts,
 * so nothing moves when the session lands. The price, availability and Book, which the row can't
 * know, stay skeletons, and nothing here acts. With no row at all (an id alone) it is the same shape
 * with every value a placeholder: the band held, the title and when as skeletons.
 */
@Composable
private fun SessionDetailPreview(
    preview: SessionPreview?,
    timezone: String?,
    leadsWithCover: Boolean,
    barBottom: Dp,
    business: String?,
    /** Whether "More from <business>" goes anywhere in this host, so the preview holds its row. */
    moreFromBusiness: Boolean,
    iconUrl: String?,
    /** The title the opener knew without a row (a link with `?title=`), else a skeleton. */
    title: String?,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val formatters = remember(timezone) { DateFormatters(timezone) }
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SessionPageColumn(
                scroll = rememberScrollState(),
                effects = null,
                leadsWithCover = leadsWithCover,
                barBottom = barBottom,
            ) {
                SessionHero(
                    cover = if (leadsWithCover) {
                        HeroCover(url = null, placeholderUrl = preview?.cover?.url, thumbHash = preview?.cover?.thumbHash, poster = false)
                    } else {
                        null
                    },
                    barBottom = barBottom,
                    business = business,
                    iconUrl = iconUrl,
                    title = preview?.title ?: title?.takeIf { it.isNotBlank() },
                    dateLine = preview?.let { formatDayAndTime(it.startAt, formatters.zone, locale) },
                    staff = preview?.takeIf { it.knowsDetails }?.instructors?.map {
                        SessionStaffPerson(it.id.raw, it.name, it.initials, it.imageUrl, role = null)
                    },
                    onOpenStaff = null,
                    effects = null,
                    handedOff = false,
                    reduceMotion = true,
                )
                if (preview?.booking == null) SkeletonText(8, SessionsType.caption)
                preview?.booking?.let { booking ->
                    val shown = MyBooking(id = Id(""), status = booking.status, waitlistPosition = booking.waitlistPosition, offeredAt = null)
                    // The loaded card's own stack, at its loaded size: the badge and a
                    // disabled menu, then a skeleton of the button it will add (Accept
                    // spot once offered; the calendar links are in the menu).
                    SessionsCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    StatusBadge(text = statusLabel(shown), tone = statusTone(shown))
                                }
                                IconButton(onClick = {}, enabled = false) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.common_more_actions),
                                        tint = brand.surfacePrimaryTextSubdued,
                                    )
                                }
                            }
                            if (booking.offered) {
                                ButtonSkeleton(
                                    stringResource(R.string.session_accept_offer),
                                    ButtonVariant.Primary,
                                    fullWidth = true,
                                    modifier = Modifier.padding(top = Spacing.xs),
                                )
                            }
                        }
                    }
                }
                if (preview == null || !preview.knowsDetails) {
                    SkeletonText(40, SessionsType.rowSubtitle, lines = 4)
                } else {
                    preview.description?.takeIf { it.isNotBlank() }?.let { SessionDescriptionText(it) }
                }
                // The price, which the row can't speak for (a membership may cover it), holds its row.
                SessionFactList(
                    buildList {
                        // Two lines, as every loaded price row has (how to pay, or what it is per).
                        add(SessionFact("price", Icons.Outlined.Payments, AnnotatedString("$00.00"), subtitle = "Per person", placeholder = true))
                        if (preview != null) {
                            // The loaded row's start to end, and how long under it.
                            add(
                                SessionFact(
                                    "time",
                                    Icons.Outlined.Schedule,
                                    AnnotatedString(timeRangeText(preview.startAt, preview.endAt, formatters.zone, locale)),
                                    subtitle = durationText(preview.startAt, preview.endAt, locale),
                                ),
                            )
                            preview.locationName?.let { name ->
                                add(SessionFact("place", Icons.Outlined.Place, AnnotatedString(name), subtitle = preview.locationAddress))
                            }
                        } else {
                            add(SessionFact("duration", Icons.Outlined.Schedule, AnnotatedString("00 minutes"), placeholder = true))
                            add(SessionFact("place", Icons.Outlined.Place, AnnotatedString("Placeholder place"), subtitle = "000 Placeholder Street", placeholder = true))
                        }
                    },
                )
                // More like this, as far as the row can say: the class's dates held, each
                // instructor, and the business.
                if (preview != null) {
                    MoreSection(
                        label = stringResource(R.string.session_more_like_this),
                        other = null,
                        instructors = emptyList(),
                        business = business,
                        moreFromBusiness = moreFromBusiness,
                        iconUrl = iconUrl,
                        onOpenBusiness = null,
                        onOpenOther = {},
                        onOpenInstructor = {},
                        heldDates = preview.hasOtherDates,
                        heldTitle = preview.title,
                        previewInstructors = preview.instructors.takeIf { preview.knowsDetails }.orEmpty(),
                    )
                }
            }
        }
        // A viewer holding a place manages it from its card, so there's no Book bar then.
        if (preview?.booking == null) BookBarSkeleton()
    }
}

/** Where the page's photo comes from, and how it draws. */
private data class HeroCover(
    /** The full photo; null while only the row's copy (or nothing) is known: the band is held. */
    val url: String?,
    /** The row's own smaller copy, drawn over the ThumbHash until the full photo arrives. */
    val placeholderUrl: String?,
    val thumbHash: String?,
    /** An event's poster: drawn whole at its own shape, its existing treatment. */
    val poster: Boolean,
)

/**
 * The page's scrolling column: the photo runs up under the bar (or, with none, the title starts
 * under it), and a short page gets just enough extra room for the title to reach the bar, so the
 * bar can always take it over. Pulled, the whole page follows the refresh pull while the photo
 * grows to meet the top.
 */
@Composable
private fun SessionPageColumn(
    scroll: ScrollState,
    effects: SessionScrollEffects?,
    leadsWithCover: Boolean,
    barBottom: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The screen, the photo, the mark and a runway: enough for the title to climb its whole
        // fade under the bar however short the page.
        val runway = maxHeight + (if (leadsWithCover) maxWidth * 3f / 4f else barBottom) + SessionMarkSize + SessionHeadingFadeSpan + SessionHeadingRunway
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .graphicsLayer { translationY = effects?.pull?.invoke() ?: 0f }
                // The content's own coordinates, which the parts that fade measure themselves in.
                .onPlaced { effects?.content = it }
                .heightIn(min = runway)
                .padding(horizontal = Spacing.lg)
                .padding(top = if (leadsWithCover) 0.dp else barBottom + Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            content = content,
        )
    }
}

/**
 * The top of the page: the photo edge to edge (an event's poster whole), then the business's mark
 * riding the photo's foot (above the title without a photo), the title, and the day and time with
 * who leads it beside it on one line where it fits, under it where it doesn't. Null values draw as
 * skeletons at their real sizes; [staff] null holds the chip's place. iPhone's `heading`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionHero(
    cover: HeroCover?,
    barBottom: Dp,
    business: String?,
    iconUrl: String?,
    title: String?,
    dateLine: String?,
    staff: List<SessionStaffPerson>?,
    onOpenStaff: (() -> Unit)?,
    effects: SessionScrollEffects?,
    handedOff: Boolean,
    reduceMotion: Boolean,
) {
    val brand = LocalBrandTheme.current
    val cropped = cover != null && !cover.poster
    if (cover != null && cover.poster && cover.url != null) {
        // An event's poster carries its own printed title and credits: the poster whole, the title
        // and when under it.
        SessionCover(cover.url, null, null, topInset = barBottom, modifier = Modifier.bleed(Spacing.lg), showsWhole = true)
    } else if (cover != null) {
        SessionPhotoBand(
            url = cover.url,
            placeholderUrl = cover.placeholderUrl,
            thumbHash = cover.thumbHash,
            topInset = barBottom,
            effects = effects,
            modifier = Modifier.bleed(Spacing.lg),
        )
    }
    // The title finishes fading once the bar has taken it, so it never reads twice.
    val handoff by animateFloatAsState(
        if (handedOff && effects != null) 0f else 1f,
        tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 180),
        label = "session-heading-handoff",
    )
    Column(Modifier.fillMaxWidth()) {
        if (business != null) {
            SessionBusinessMark(
                business,
                iconUrl,
                Modifier
                    // Its centre on the photo's foot: lifted by half its ringed height and the gap
                    // above it.
                    .then(if (cropped) Modifier.liftedBy(SessionMarkSize / 2 + 3.dp + Spacing.lg) else Modifier)
                    // It lifts off on its own as it nears the bar, measured where it is drawn (after
                    // the lift), and has gone by the time its top reaches the bar's foot.
                    .coverWordsScrollFade(effects, goneAtBar = true)
                    .padding(bottom = Spacing.xs),
            )
            Spacer(Modifier.height(Spacing.xs))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .coverWordsScrollFade(effects, extraAlpha = { handoff }) { top, height ->
                    effects?.titleTop = top
                    effects?.titleHeight = height
                }
                // Once the bar has taken the title, the faded copy isn't read twice.
                .then(if (handedOff && effects != null) Modifier.clearAndSetSemantics {} else Modifier),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (title == null) {
                SkeletonText(16, SessionsType.heroTitle)
            } else {
                Text(title, style = SessionsType.heroTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
            }
            // The day, and who leads it beside it: one line where it fits.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (dateLine != null) {
                    Text(
                        dateLine,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                } else {
                    SkeletonText(22, SessionsType.rowSubtitle, modifier = Modifier.align(Alignment.CenterVertically))
                }
                when {
                    staff == null -> Box(Modifier.align(Alignment.CenterVertically)) { SessionStaffCompactChipPlaceholder() }
                    staff.isNotEmpty() -> SessionStaffCompactChip(staff, onOpenStaff, Modifier.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

/** One instructor as the staff chip and the Staff sheet show them: with their role on the session. */
@Composable
private fun StaffDetail.chipPerson(): SessionStaffPerson =
    SessionStaffPerson(id.raw, name, initials, imageUrl, staffRoleLabel(role, pronouns))

/** A skeleton the size of a [SessionsButton] with [text]: the button drawn invisible, the skeleton over it. */
@Composable
private fun ButtonSkeleton(text: String, variant: ButtonVariant, fullWidth: Boolean, modifier: Modifier = Modifier) {
    Box(modifier) {
        SessionsButton(text, onClick = {}, modifier = Modifier.alpha(0f), variant = variant, enabled = false, fullWidth = fullWidth)
        SkeletonView(Modifier.matchParentSize(), LocalBrandTheme.current.radii.buttonShape)
    }
}

/** The pinned Book bar, as a skeleton of the button's own box. */
@Composable
private fun BookBarSkeleton() {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .padding(top = Spacing.sm, bottom = Spacing.md),
    ) {
        // The Book button's own box: its label's line plus its padding.
        Box(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.session_book),
                style = SessionsType.rowTitleStrong,
                modifier = Modifier.padding(vertical = Spacing.md).alpha(0f),
            )
            SkeletonView(Modifier.matchParentSize(), brand.radii.buttonShape)
        }
    }
}

/**
 * "More like this", one group of rows one height, none with a subtitle: "More dates for Sunrise
 * Flow" (the class's schedule) or "All performances" of a show, led by the business's mark; "More
 * from <instructor>" for each instructor, led by their photo; and "More from <business>", led by
 * its mark, wherever there is a schedule to send it to — the web's `MoreLinks`. Nothing when there
 * is nowhere to go. [heldDates] and [previewInstructors] draw a preview's rows, which don't act.
 */
@Composable
private fun MoreSection(
    /** "More like this", over the group. */
    label: String?,
    other: SessionOtherDates?,
    instructors: List<StaffDetail>,
    business: String?,
    /** Whether the business's own row shows: the host has somewhere to send it. */
    moreFromBusiness: Boolean,
    iconUrl: String?,
    /** Opens the business's page or schedule; null in a preview, whose rows wait for the load. */
    onOpenBusiness: (() -> Unit)?,
    onOpenOther: (SessionOtherDates) -> Unit,
    onOpenInstructor: (StaffDetail) -> Unit,
    heldDates: Boolean = false,
    /** The class's name, for the held dates row's size. */
    heldTitle: String = "",
    previewInstructors: List<website.sessions.buyer.data.StaffRef> = emptyList(),
) {
    val mark: (@Composable () -> Unit)? = business?.let { name -> { SessionMoreMark(name, iconUrl) } }
    val facts = buildList {
        other?.let { other ->
            val title = when (other) {
                is SessionOtherDates.Performances -> stringResource(R.string.showtimes_all_performances)
                is SessionOtherDates.Dates -> stringResource(R.string.session_more_of, other.name)
            }
            // A show's row names the show for TalkBack; a class's ("More Sunrise Flow") already does.
            val label = (other as? SessionOtherDates.Performances)?.let {
                stringResource(R.string.showtimes_all_performances_label, it.name)
            }
            add(SessionFact("dates", Icons.Outlined.CalendarMonth, AnnotatedString(title), onClick = { onOpenOther(other) }, contentDescription = label, leading = mark))
        }
        if (other == null && heldDates) {
            add(SessionFact("dates", Icons.Outlined.CalendarMonth, AnnotatedString(stringResource(R.string.session_more_of, heldTitle)), placeholder = true, leading = mark))
        }
        instructors.forEach { staff ->
            add(
                SessionFact(
                    "staff-${staff.id.raw}",
                    Icons.Outlined.CalendarMonth,
                    AnnotatedString(stringResource(R.string.session_more_from, staff.name)),
                    onClick = { onOpenInstructor(staff) },
                    leading = { Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = SessionMoreFaceSize, colorSeed = staff.name) },
                ),
            )
        }
        previewInstructors.forEach { staff ->
            add(
                SessionFact(
                    "staff-${staff.id.raw}",
                    Icons.Outlined.CalendarMonth,
                    AnnotatedString(stringResource(R.string.session_more_from, staff.name)),
                    leading = { Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = SessionMoreFaceSize, colorSeed = staff.name) },
                ),
            )
        }
        business?.takeIf { moreFromBusiness }?.let { name ->
            add(
                SessionFact(
                    "business",
                    Icons.Outlined.CalendarMonth,
                    AnnotatedString(stringResource(R.string.session_more_from_business, name)),
                    onClick = onOpenBusiness,
                    leading = mark,
                ),
            )
        }
    }
    if (facts.isNotEmpty()) FactGroup(label) { SessionFactList(facts) }
}

/** A fact list under a small caption ("So far", "More"), as the web booked page labels its groups. */
@Composable
private fun FactGroup(label: String?, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        label?.let {
            Text(
                it.uppercase(),
                style = SessionsType.captionStrong,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.semantics { heading() },
            )
        }
        content()
    }
}

private fun statusTone(booking: MyBooking): StatusTone = when (booking.status.lowercase()) {
    "confirmed" -> StatusTone.Positive
    "waitlisted" -> StatusTone.Warning
    "offered" -> StatusTone.Accent
    else -> StatusTone.Neutral
}

/** The iOS `statusLabel(for:)` copy. */
@Composable
private fun statusLabel(booking: MyBooking): String = when (booking.status.lowercase()) {
    "confirmed" -> stringResource(R.string.session_status_confirmed)
    "waitlisted" -> booking.waitlistPosition
        ?.let { stringResource(R.string.session_status_waitlisted_at, it) }
        ?: stringResource(R.string.session_status_waitlisted)
    "offered" -> stringResource(R.string.session_status_offered)
    "cancelled" -> stringResource(R.string.session_status_cancelled)
    else -> stringResource(R.string.session_status_confirmed)
}

/** Under "Get more tickets": a seat map's order adds seats, a general-admission night's adds tickets. */
@StringRes
internal fun moreTicketsSubtitleRes(onSpotMap: Boolean): Int =
    if (onSpotMap) R.string.session_more_tickets_subtitle else R.string.session_more_tickets_subtitle_tickets
