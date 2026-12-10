package website.sessions.buyer.ui.session

import website.sessions.core.vocabulary.Vocabulary
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import website.sessions.buyer.ui.widget.BookingSurfaces
import androidx.annotation.StringRes
import website.sessions.buyer.ui.LocalBusiness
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import website.sessions.core.design.sessionsImageLoader
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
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
import website.sessions.buyer.ui.overPhotoButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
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
    LaunchedEffect(bookingOpen, bookingArriving) {
        if (bookingArriving && !bookingOpen) {
            delay(BOOKING_ARRIVING_MS)
            bookingArriving = false
        }
    }

    // Share: the session's public page as a card, then the ways to send it.
    var sharing by remember { mutableStateOf(false) }
    // The page's own heading says the title; the top bar says it once that has scrolled away.
    var headingVisible by remember { mutableStateOf(true) }
    val shareable = status.valueOrNull?.takeIf { it.goUrl != null }
    if (sharing && shareable != null) {
        LinkShareSheet(
            url = shareable.goUrl!!,
            preview = LinkSharePreview(
                imageUrl = shareable.linkPreviewImageUrl,
                title = shareable.title,
                photoUrl = shareable.coverImageUrl?.let { absoluteAssetUrl(container.origin, it) },
            ),
            onDismiss = { sharing = false },
        )
    }

    // A session with a photo opens on it, the bar floating clear over it until the heading has
    // scrolled away.
    val leadsWithCover = status.valueOrNull?.let { !it.isLeagueFixture && it.coverImageUrl != null } == true
    ScreenScaffold(
        overPhoto = leadsWithCover && headingVisible,
        // Only the loaded page and the row's preview draw the heading; a skeleton or a failure keeps the
        // title in the bar.
        title = if (headingVisible && (status is LoadStatus.Loaded || (preview != null && status !is LoadStatus.Failed))) {
            ""
        } else {
            status.valueOrNull?.title ?: preview?.title ?: title.orEmpty()
        },
        onBack = { navController.popBackStack() },
        actions = {
            if (shareable != null) {
                IconButton(
                    onClick = { sharing = true },
                    modifier = if (leadsWithCover && headingVisible) Modifier.overPhotoButton() else Modifier,
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = shareActionLabel())
                }
            }
        },
    ) { padding ->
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
                if (shown != null) SessionDetailPreview(shown, chrome?.timezone) else SessionDetailSkeleton()
            },
            modifier = Modifier.padding(padding),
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
            var headingBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }
            // A cover runs the page up under the bar, so the heading has gone once it is behind the
            // bar, not only once it has left the screen: a short booked page could otherwise never
            // scroll it away, leaving it under the back button with no title in the bar.
            val underBar = if (leadsWithCover) with(LocalDensity.current) { SessionCoverBarHeight.roundToPx() } else 0
            val headingOnScreen by remember(underBar) { derivedStateOf { scroll.value + underBar < headingBottom } }
            LaunchedEffect(headingOnScreen) { headingVisible = headingOnScreen }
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
            // The booking's own next steps under More, before more of the class: Get more tickets
            // on a ticket order that can still grow, then Book more at the business — the web
            // booked page's cards.
            val managed = management?.let { it.vm.booking.collectAsState().value }
            val moreTicketsTitle = stringResource(R.string.session_more_tickets)
            val moreTicketsSubtitle = stringResource(moreTicketsSubtitleRes(onSpotMap = managed?.onSpotMap == true))
            val bookMoreTitle = chrome?.name?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.session_book_more_at, it) }
            val bookMoreSubtitle = stringResource(bookMoreSubtitleRes(saysTickets = detail.price.saysTickets))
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
                bookMoreTitle?.let { title ->
                    add(
                        SessionFact(
                            "book-more",
                            Icons.Outlined.CalendarMonth,
                            AnnotatedString(title),
                            subtitle = bookMoreSubtitle,
                            onClick = {
                                PendingClassSchedule.activityName.value = null
                                navController.navigate(Routes.SCHEDULE)
                            },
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
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(horizontal = Spacing.lg)
                            .padding(top = if (leadsWithCover) 0.dp else Spacing.md, bottom = Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    ) {
                        // A league fixture leads with the match itself: the
                        // two sides and the score (or when it starts) on the
                        // teams' colours, and the way into the match.
                        if (detail.isLeagueFixture) SessionFixtureCover(id, navController)
                        val eventLine = EventDateLine.forOneOff(detail.activityType, detail.showtimeCount, detail.startAt, detail.endAt, formatters.zone)
                        // The day alone: the time row under it says start to end and how long.
                        val dateLine = eventLine ?: formatters.dayHeader(detail.startAt)
                        val headingPlaced = Modifier.onGloballyPositioned {
                            headingBottom = (it.positionInParent().y + it.size.height).toInt()
                        }
                        val cover = detail.coverImageUrl?.takeIf { leadsWithCover }
                        if (cover != null && eventLine != null) {
                            // An event's poster carries its own printed title and credits: the
                            // poster whole, the title and when under it, as iOS lays it.
                            SessionCover(cover, null, null, topInset = SessionCoverBarHeight, modifier = Modifier.bleed(Spacing.lg), showsWhole = true)
                            SessionHeading(title = detail.title, dateLine = dateLine, modifier = headingPlaced)
                        } else if (cover != null) {
                            // The class photo across the page, the title and when set over it.
                            SessionCover(cover, detail.title, dateLine, topInset = SessionCoverBarHeight, modifier = Modifier.bleed(Spacing.lg).then(headingPlaced))
                        } else {
                            SessionHeading(title = detail.title, dateLine = dateLine, modifier = headingPlaced)
                        }

                        // A held place: how many are left (or that it sold out) is no longer the buyer's
                        // news, as on the web's booked page.
                        AvailabilityLabels.label(detail.availability, detail.waitlistEnabled, booking != null)
                            ?.takeUnless { booking?.status.equals("confirmed", ignoreCase = true) }
                            ?.let { label ->
                            AvailabilityTag(stringResource(label), AvailabilityLabels.isStrong(detail.availability))
                        }
                        // Booked, the web's booked stack: who runs it, then the room with the
                        // party on their spots, then the booking itself.
                        val bookedPlace = booking?.takeIf { it.status.equals("confirmed", ignoreCase = true) }
                        if (bookedPlace != null) {
                            if (detail.instructors.isNotEmpty()) StaffChips(detail.instructors, onOpen = { selectedStaff = it })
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

                        if (detail.instructors.isNotEmpty() && bookedPlace == null) {
                            StaffChips(detail.instructors, onOpen = { selectedStaff = it })
                        }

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

                        // Where else to go from this one date, as a group of its own after what this
                        // session is: more of the class (its schedule; a show's whole run) and more
                        // from each instructor (their sheet, with their next sessions).
                        if (bookingMore.isNotEmpty()) SessionFactList(bookingMore)

                        // "More like this": more dates and more from each instructor, under their
                        // own small heading, drawn from the first frame.
                        MoreSection(
                            leading = emptyList(),
                            label = stringResource(R.string.session_more_like_this),
                            other = detail.otherDates,
                            instructors = detail.instructors,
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
                                dateLine = dateLine,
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
                vm.reload(id)
            },
            bookedViewReady = { bookedViewReady.value },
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
            val steps = if (confirmed) {
                WhatHappensNext.steps(
                    justBooked = landed != null,
                    freeCancellationUntil = detail.freeCancellationUntil,
                    startAt = detail.startAt,
                    place = detail.location?.name,
                    ticketed = ticketed,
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
                // and the code on its card, then the guests and what happens next on the rail.
                Column {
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
                    BookedGuestsStep(detail.guests, continues = steps.isNotEmpty(), saysSeats = ticketed, onChanged = onGuestChanged)
                    WhatHappensNextTimeline(steps, zone, checkInPlace = checkInPlace, ringsDoor = true, checkInCode = checkInCode, checkInActions = checkInActions)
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
 * The loaded stack drawn from what the tapped row knew ([SessionPreview]): the
 * date line, the viewer's place, the instructors, the location and the About
 * text are the loaded screen's own parts, so nothing moves when the session
 * lands. The price, availability and Book, which the row can't know, stay
 * skeletons, and nothing here acts: the menu and the rows wait for the load.
 */
@Composable
private fun SessionDetailPreview(preview: SessionPreview, timezone: String?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val formatters = remember(timezone) { DateFormatters(timezone) }
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SessionHeading(preview.title, formatters.longDateTime(preview.startAt, preview.endAt))
            if (preview.booking == null) SkeletonText(8, SessionsType.caption)
            preview.booking?.let { booking ->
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
            if (!preview.knowsDetails) {
                InstructorChipPlaceholder()
                SkeletonText(40, SessionsType.rowSubtitle, lines = 4)
            } else {
                if (preview.instructors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        preview.instructors.forEach { staff ->
                            InstructorChip(staff.name, staff.initials, staff.imageUrl, pronouns = null, role = null, onClick = null)
                        }
                    }
                }
                preview.description?.takeIf { it.isNotBlank() }?.let { SessionDescriptionText(it) }
            }
            // The price, which the row can't speak for (a membership may cover it), holds its row.
            SessionFactList(
                buildList {
                    // Two lines, as every loaded price row has (how to pay, or what it is per).
                    add(SessionFact("price", Icons.Outlined.Payments, AnnotatedString("$00.00"), subtitle = "Per person", placeholder = true))
                    // The loaded row's start to end, and how long under it.
                    val locale = LocalConfiguration.current.locales[0]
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
                },
            )
            if (preview.hasOtherDates) OtherDatesRowSkeleton()
        }
        // A viewer holding a place manages it from its card, so there's no Book bar then.
        if (preview.booking == null) BookBarSkeleton()
    }
}

/**
 * The loaded screen's own stack while the session loads — the date line, the
 * availability tag, the instructor card, the location card and the
 * description — in the loaded paddings, with the Book bar pinned below.
 */
@Composable
private fun SessionDetailSkeleton(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            // The heading, availability, an instructor, the description and the facts.
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SkeletonText(16, SessionsType.heroTitle)
                SkeletonText(26, SessionsType.rowSubtitle)
            }
            SkeletonText(8, SessionsType.caption)
            InstructorChipPlaceholder()
            SkeletonText(40, SessionsType.rowSubtitle, lines = 4)
            SessionFactList(
                listOf(
                    SessionFact("price", Icons.Outlined.Payments, AnnotatedString("$00.00"), subtitle = "Per person", placeholder = true),
                    SessionFact("duration", Icons.Outlined.Schedule, AnnotatedString("00 minutes"), placeholder = true),
                    SessionFact("place", Icons.Outlined.Place, AnnotatedString("Placeholder place"), subtitle = "000 Placeholder Street", placeholder = true),
                ),
            )
        }
        BookBarSkeleton()
    }
}

/** [OtherDatesRow]'s card at its size: which of "All dates" or "All performances" it is waits for the load. */
@Composable
private fun OtherDatesRowSkeleton() {
    SessionFactList(listOf(SessionFact("dates", Icons.Outlined.CalendarMonth, AnnotatedString("All dates"), placeholder = true)))
}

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
 * Where to go from this one date, as a group of its own: "More Sunrise Flow" (the class's
 * schedule) or "All performances" of a show, then "More from <instructor>" for each instructor —
 * the web's `MoreLinks`. Nothing when there is nowhere to go.
 */
@Composable
private fun MoreSection(
    /** The booking's own rows, ahead of the rest. */
    leading: List<SessionFact>,
    /** "More", over a booking's group. */
    label: String?,
    other: SessionOtherDates?,
    instructors: List<StaffDetail>,
    onOpenOther: (SessionOtherDates) -> Unit,
    onOpenInstructor: (StaffDetail) -> Unit,
) {
    val facts = buildList {
        addAll(leading)
        other?.let { other ->
            val title = when (other) {
                is SessionOtherDates.Performances -> stringResource(R.string.showtimes_all_performances)
                is SessionOtherDates.Dates -> stringResource(R.string.session_more_of, other.name)
            }
            // A show's row names the show for TalkBack; a class's ("More Sunrise Flow") already does.
            val label = (other as? SessionOtherDates.Performances)?.let {
                stringResource(R.string.showtimes_all_performances_label, it.name)
            }
            add(SessionFact("dates", Icons.Outlined.CalendarMonth, AnnotatedString(title), onClick = { onOpenOther(other) }, contentDescription = label))
        }
        instructors.forEach { staff ->
            add(
                SessionFact(
                    "staff-${staff.id.raw}",
                    Icons.Outlined.CalendarMonth,
                    AnnotatedString(stringResource(R.string.session_more_from, staff.name)),
                    onClick = { onOpenInstructor(staff) },
                    leading = { Avatar(imageUrl = staff.imageUrl, initials = staff.initials, diameter = 28.dp) },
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

/** Under "Book more at <business>": a performance's schedule is shows, not sessions. */
@StringRes
internal fun bookMoreSubtitleRes(saysTickets: Boolean): Int =
    if (saysTickets) R.string.session_book_more_at_subtitle_shows else R.string.session_book_more_at_subtitle
