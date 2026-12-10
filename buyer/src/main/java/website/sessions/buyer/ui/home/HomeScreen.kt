package website.sessions.buyer.ui.home

import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.businessZone
import website.sessions.core.design.Toast
import website.sessions.core.design.LocalToastCenter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.foundation.background
import website.sessions.core.design.LocalBrandTheme
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.core.design.Spacing
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.GuestCheckoutPolicy
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.HeroCtaTargetKind
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.ProductKind
import website.sessions.buyer.data.homeBlockEntries
import website.sessions.buyer.data.homeBlockIndex
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.appointments.BookingList
import website.sessions.buyer.ui.appointments.BookingSectionViewModel
import website.sessions.buyer.data.scheduleRowMarkers
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.buyer.ui.account.AboutRoutes
import website.sessions.buyer.ui.account.PurchasesRoutes
import website.sessions.buyer.ui.account.showMySchedule
import website.sessions.buyer.ui.home.blocks.HomeBlockActions
import website.sessions.buyer.ui.home.blocks.HomeBlockContext
import website.sessions.buyer.ui.home.blocks.HomeBlocksContent
import website.sessions.buyer.ui.home.blocks.HomeBlocksError
import website.sessions.buyer.ui.home.blocks.HomeBlocksSkeleton
import website.sessions.buyer.ui.home.blocks.HeroIdentity
import website.sessions.buyer.ui.home.blocks.ProfileSkeleton
import website.sessions.buyer.data.BusinessPagePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import website.sessions.buyer.ui.home.blocks.ACCOUNT_CARD_OVERLAP
import website.sessions.buyer.ui.home.blocks.HomeUpNext
import website.sessions.buyer.ui.home.blocks.HomeUpNextViewModel
import website.sessions.buyer.ui.leagues.LeagueRoutes
import website.sessions.buyer.ui.leagues.LeaguesList
import website.sessions.buyer.ui.leagues.LeaguesSectionViewModel
import website.sessions.buyer.ui.products.ProductDetailSheet
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.locations.HeroPlaceLine
import website.sessions.buyer.ui.locations.rememberHomeLocationSwitcher
import website.sessions.buyer.ui.reviews.ReviewSheetHost
import website.sessions.buyer.ui.reviews.rememberReviewEntry
import website.sessions.buyer.ui.showtimes.ShowtimeRoutes
import website.sessions.buyer.ui.showtimes.ShowtimesList
import website.sessions.buyer.ui.showtimes.ShowtimesSectionViewModel
import website.sessions.core.util.openCustomTab
import website.sessions.buyer.ui.util.openMaps

/**
 * The landing tab: the business's configured public home page, rendered block
 * by block (`ui/home/blocks`) under the brand top bar ([BusinessHomeTopBar]),
 * opening on its cover (the leading hero, or a synthesized brand cover), with
 * the signed-in viewer's "Your <business>" card ([BusinessHomeAccountCard])
 * right after it — iOS Blueprint's layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(navController: NavController) {
    val container = Deps.current
    val session = container.session
    val handle = LocalBusiness.current.requireHandle
    val phase by session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val user = (phase as? AppPhase.SignedIn)?.user
    val androidContext = LocalContext.current
    val scope = rememberCoroutineScope()

    val vm = rememberViewModel { HomeViewModel(container.repository, container.homeBlocks, container.locationSelections) }
    // Per-location pages: the location picked in the hero's switcher.
    val selectedLocationId by vm.selectedLocation(handle).collectAsState()
    val account by vm.state.collectAsState()
    val pageStatus by vm.page.collectAsState()
    val leadForms by vm.leadForms.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val showtimesVm = rememberViewModel { ShowtimesSectionViewModel(container.showtimes) }
    val showtimes by showtimesVm.blocks.collectAsState()
    // The schedule block: bookable times, leagues and "Up next".
    val upNextVm = rememberViewModel { HomeUpNextViewModel(container.repository) }
    val upNext by upNextVm.status.collectAsState()
    val leaguesVm = rememberViewModel { LeaguesSectionViewModel(container.leagues) }
    val leagues by leaguesVm.leagues.collectAsState()
    val bookingVm = rememberViewModel { BookingSectionViewModel(container.appointments) }
    val bookable by bookingVm.activities.collectAsState()

    LaunchedEffect(handle) {
        vm.loadPage(handle)
        showtimesVm.load(handle)
        upNextVm.load(handle)
        leaguesVm.load(handle)
        bookingVm.load(handle)
    }
    LaunchedEffect(handle, user?.id) { if (user != null) vm.load(handle) }
    // The "Your <business>" card: signed in only, read by the business's id.
    val businessId = chrome?.id
    LaunchedEffect(businessId, user?.id) {
        if (user != null && businessId != null) vm.loadHomeAccount(businessId) else vm.clearHomeAccount()
    }
    val homeAccount by vm.homeAccount.collectAsState()

    // "Write a review" / "Update your review" on the reviews block; the block's
    // reviews re-read in place after any write, update or delete.
    val reviewEntry = rememberReviewEntry(handle)
    val reviewChanges by container.reviews.changes.collectAsState()
    LaunchedEffect(reviewChanges) { if (reviewChanges > 0) vm.refreshPage(handle) }
    val toasts = LocalToastCenter.current

    val listState = rememberLazyListState()
    var selectedProduct by remember { mutableStateOf<Pair<Product, GuestCheckoutPolicy>?>(null) }

    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Products push over Home (no tab of their own): "See all", a hero's Shop
    // button and an unknown product open the page here.
    fun openProducts() {
        navController.navigate(Routes.PRODUCTS) { launchSingleTop = true }
    }

    fun openProduct(id: String) {
        scope.launch {
            val product = vm.product(handle, id) ?: return@launch openProducts()
            // A gift card or physical product can go to a guest; a pass or
            // membership attaches to an account, so its buyer signs in first.
            val guest = if (product.kind == ProductKind.GiftCard || product.kind == ProductKind.Physical) {
                chrome?.guestCheckout ?: GuestCheckoutPolicy.Disabled
            } else {
                GuestCheckoutPolicy.Disabled
            }
            if (session.currentUser == null && guest.enabled) {
                selectedProduct = product to guest
            } else {
                session.whenSignedIn(SignInIntent.Purpose(SignInPurpose.buy(product.name, chrome?.name))) {
                    selectedProduct = product to guest
                }
            }
        }
    }

    val placeSwitcher = rememberHomeLocationSwitcher(pageStatus.valueOrNull, selectedLocationId)
    val brand = LocalBrandTheme.current
    // The header as it last drew here, else the business's kept name and mark
    // (or the white-label build's baked one): the skeleton's profile header.
    val loadingPreview = remember(handle, chrome?.name) {
        container.pagePreviews.load(handle)
            ?: chrome?.let { BusinessPagePreview(it.name, it.iconUrl) }
            ?: container.identities.load(handle)?.let { BusinessPagePreview(it.name, it.iconUrl, it.iconThumbHash) }
    }
    // Whether the profile header's name has gone under the bar, which then carries it.
    var nameUnderBar by remember { mutableStateOf(false) }
    fun scrollToTop() {
        scope.launch { listState.animateScrollToItem(0) }
    }
    // The page opens on its profile header: the cover photo alone, running up
    // under the status bar and the clear bar, the mark, name and calls to
    // action under it. The bar's title (the business's mark and name, never
    // "Home") comes in once the name has scrolled under it; both open the
    // business's nav (its tabs). The bar has no other actions.
    UnderStatusBar(Modifier.fillMaxSize()) { statusBarInset ->
        val coverInset = BusinessHomeTopBarDefaults.CoverInset + statusBarInset
        val titleShown = pageStatus is LoadStatus.Failed ||
            (pageStatus is LoadStatus.Loaded && (listState.firstVisibleItemIndex > 0 || nameUnderBar))
        Box(Modifier.fillMaxSize().background(brand.surfaceSecondaryBackground)) {
            // Pull to refresh re-reads the page and the account card in place.
            val pullState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    vm.refresh(handle, signedIn = user != null, business = businessId)
                    showtimesVm.load(handle)
                    upNextVm.load(handle)
                },
                state = pullState,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        color = brand.accent,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = coverInset),
                    )
                },
            ) {
                // Fades between skeleton, error and page only: a refresh that
                // lands on a page already drawn (the cached one) updates in place.
                AnimatedContent(
                    targetState = pageStatus,
                    label = "home-page",
                    modifier = Modifier.fillMaxSize(),
                    contentKey = { it::class },
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
                ) { status ->
                    when (status) {
                        is LoadStatus.Idle, is LoadStatus.Loading -> HomeBlocksSkeleton(
                            coverTopInset = coverInset,
                            profile = ProfileSkeleton(loadingPreview, container.origin),
                            accountCard = if (user != null) {
                                { HomeAccountCardLoading(chrome?.name.orEmpty(), chrome?.iconUrl) }
                            } else {
                                null
                            },
                        )
                        is LoadStatus.Failed -> HomeBlocksError(
                            onRetry = { vm.loadPage(handle) },
                            modifier = Modifier.padding(top = coverInset),
                        )
                        is LoadStatus.Loaded -> {
                            // The page as it reads at the picked location: its blocks, hero line and location block.
                            val page = remember(status.value, selectedLocationId) { status.value.atLocation(selectedLocationId) }
                            // The nights the viewer holds: a featured one offers their tickets, not "Get tickets".
                            val heldSessionIds = remember(homeAccount, user) {
                                if (user == null) {
                                    emptySet()
                                } else {
                                    homeAccount.valueOrNull?.heldSessionIds.orEmpty()
                                }
                            }
                            val context = remember(page, chrome?.timezone, heldSessionIds) {
                                HomeBlockContext(page, container.origin, businessZone(chrome?.timezone), heldSessionIds)
                            }
                            // The header as it drew, for the next open's skeleton.
                            LaunchedEffect(page, chrome?.iconUrl) {
                                val preview = BusinessPagePreview.page(page, chrome?.iconUrl)
                                withContext(Dispatchers.IO) { container.pagePreviews.save(preview, handle) }
                            }
                            val showtimesIds = remember(showtimes) { showtimes.map { it.id.raw }.toSet() }

                            fun onCta(cta: HeroCta) {
                                when (cta.targetKind) {
                                    // The Schedule tab opens on today; it has no per-activity entry.
                                    HeroCtaTargetKind.Schedule, HeroCtaTargetKind.ScheduleToday, HeroCtaTargetKind.Activity -> openTab(Routes.SCHEDULE)
                                    HeroCtaTargetKind.Products -> openProducts()
                                    HeroCtaTargetKind.SignUp -> session.requestSignIn(SignInIntent.Browse)
                                    HeroCtaTargetKind.Url -> cta.targetValue?.takeIf { it.isNotBlank() }?.let { openCustomTab(androidContext, it) }
                                    HeroCtaTargetKind.Block -> homeBlockIndex(homeBlockEntries(page, showtimesIds), cta.targetValue)?.let { index ->
                                        scope.launch { listState.animateScrollToItem(index) }
                                    }
                                    HeroCtaTargetKind.Unknown -> Unit
                                }
                            }

                            val actions = HomeBlockActions(
                                onCta = ::onCta,
                                onOpenSchedule = { openTab(Routes.SCHEDULE) },
                                onOpenProducts = { openProducts() },
                                onOpenProduct = { openProduct(it) },
                                onSelectStaff = { openTab(Routes.SCHEDULE) },
                                onSelectActivity = { openTab(Routes.SCHEDULE) },
                                onOpenUrl = { url -> openCustomTab(androidContext, url) },
                                onOpenMaps = { location ->
                                    openMaps(androidContext, location.latitude, location.longitude, location.address.ifBlank { location.name })
                                },
                                onOpenChallenge = { id -> navController.navigate(Routes.challenge(Uri.encode(id))) },
                                onOpenLeague = { id -> navController.navigate(LeagueRoutes.league(Id(id))) },
                                onOpenSession = { id -> navController.navigate(Routes.session(id)) },
                                onOpenProduction = { id -> navController.navigate(ShowtimeRoutes.production(Id(id))) },
                            )
                            val challengeProgress = remember(account) {
                                account.valueOrNull?.challenges.orEmpty()
                                    .mapNotNull { item -> item.progress?.let { item.id.raw to it } }
                                    .toMap()
                            }

                            HomeBlocksContent(
                                // Per-location pages: the hero's secondary line names
                                // the place (the switcher) and its street, as on the web.
                                heroPlaceLine = placeSwitcher?.let { switcher ->
                                    { style ->
                                        HeroPlaceLine(
                                            switcher,
                                            street = page.heroStreet,
                                            darkText = style.darkText,
                                            horizontalAlignment = style.horizontalAlignment,
                                            shadow = style.shadow,
                                            ink = style.ink,
                                            onSelect = { vm.selectLocation(handle, it) },
                                        )
                                    }
                                },
                                context = context,
                                actions = actions,
                                listState = listState,
                                showtimesBlockIds = showtimesIds,
                                leadForms = leadForms,
                                leadBotChallengeUrl = if (user == null) {
                                    chrome?.guestCheckout?.siteKey?.let(container.environment::botChallengeUrl)
                                } else {
                                    null
                                },
                                onLeadChange = vm::updateLead,
                                onLeadSubmit = { blockId -> vm.submitLead(handle, blockId) },
                                challengeProgress = challengeProgress,
                                contentPadding = PaddingValues(bottom = Spacing.xl),
                                onWriteReview = reviewEntry.onWriteReview,
                                reviewActionLabel = reviewEntry.actionLabel,
                                // Every home opens on a cover running up under the bar.
                                synthesizeCover = true,
                                coverTopInset = coverInset,
                                // Right after the cover, riding up over its foot: the
                                // signed-in viewer's own card, as on the web and iOS.
                                heroAccessory = if (user != null) {
                                    {
                                        BusinessHomeAccountCard(
                                            status = homeAccount,
                                            businessName = chrome?.name ?: page.businessName,
                                            iconUrl = chrome?.iconUrl,
                                            timezone = chrome?.timezone,
                                            currency = chrome?.currency ?: page.currencyCode,
                                            actions = HomeAccountCardActions(
                                                onOpenAccount = { openTab(Routes.ACCOUNT) },
                                                onOpenSchedule = { openTab(Routes.SCHEDULE) },
                                                onOpenSession = { booking -> navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title)) },
                                                onOpenPurchases = { navController.navigate(PurchasesRoutes.PURCHASES) },
                                                onOpenProducts = { openProducts() },
                                                onOpenChallenge = { id -> navController.navigate(Routes.challenge(Uri.encode(id.raw))) },
                                                // "N booked": their own bookings, as Account's Upcoming tile opens them.
                                                onOpenBookings = { navController.showMySchedule() },
                                                onOpenSettings = { navController.navigate(Routes.ACCOUNT_SETTINGS) },
                                                onSignOut = { session.signOut() },
                                            ),
                                        )
                                    }
                                } else {
                                    null
                                },
                                heroAccessoryOverlap = ACCOUNT_CARD_OVERLAP,
                                heroIdentity = HeroIdentity(
                                    iconUrl = chrome?.iconUrl,
                                    barInset = coverInset,
                                    scrolled = {
                                        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else Int.MAX_VALUE / 4
                                    },
                                    pull = { pullState.distanceFraction },
                                    onNameUnderBar = { nameUnderBar = it },
                                    onReselect = ::scrollToTop,
                                ),
                                scheduleContent = {
                                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                                        // The web's schedule block lists a league business's
                                        // leagues and an appointments business's services,
                                        // then the next few sessions. The home blocks run
                                        // edge to edge, so each section keeps the page gutter.
                                        BookingList(bookable, navController, Modifier.padding(horizontal = Spacing.lg))
                                        LeaguesList(leagues, navController, Modifier.padding(horizontal = Spacing.lg))
                                        HomeUpNext(
                                            status = upNext,
                                            locationId = page.currentLocation?.id,
                                            timezone = chrome?.timezone,
                                            // More than one location, and not one location's page:
                                            // each row names its place with its dot.
                                            markers = remember(page) {
                                                scheduleRowMarkers(
                                                    page.locations.map { it.id to it.name },
                                                    page.businessName,
                                                    scoped = page.currentLocation != null,
                                                )
                                            },
                                            hasOtherSchedule = leagues.isNotEmpty() || bookable.isNotEmpty() || showtimes.isNotEmpty(),
                                            onRetry = { upNextVm.load(handle) },
                                            onOpen = { row, listed ->
                                                // The row's title, time, place and instructors draw on the session's first frame.
                                                SessionPreview.of(row, listed).handOff(row.id.raw)
                                                navController.navigate(Routes.session(row.id.raw, title = row.title))
                                            },
                                            onOpenSchedule = { openTab(Routes.SCHEDULE) },
                                        )
                                    }
                                },
                                showtimesContent = { block ->
                                    ShowtimesList(
                                        showtimes.filter { it.id.raw == block.id },
                                        navController,
                                        Modifier.padding(horizontal = Spacing.lg),
                                    )
                                },
                                // Social links and policies, quietly at the foot.
                                footer = {
                                    HomeFooter(
                                        page = page,
                                        origin = container.origin,
                                        onOpenPolicy = { slug, label -> navController.navigate(AboutRoutes.policy(slug, label)) },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            BusinessHomeTopBar(
                name = chrome?.name ?: pageStatus.valueOrNull?.businessName,
                iconUrl = chrome?.iconUrl,
                // Clear over the cover (and its skeleton); solid once the header is under it.
                solid = titleShown,
                titleShown = titleShown,
                onReselect = ::scrollToTop,
                modifier = Modifier.align(Alignment.TopCenter),
                statusBarInset = statusBarInset,
            )
        }
    }

    ReviewSheetHost(
        controller = reviewEntry,
        onSaved = { outcome -> toasts.show(androidContext.getString(outcome.message)) },
        onMessage = { message -> toasts.show(message, tone = Toast.Tone.Neutral) },
    )

    selectedProduct?.let { (product, guest) ->
        ProductDetailSheet(
            product = product,
            onDismiss = { selectedProduct = null },
            guestCheckout = guest,
            onBook = { openTab(Routes.SCHEDULE) },
        )
    }
}
