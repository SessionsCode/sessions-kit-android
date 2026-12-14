package website.sessions.buyer.ui.home

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.ScheduleRequests
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.data.BusinessPagePreview
import website.sessions.buyer.data.GuestCheckoutPolicy
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.HeroCtaTargetKind
import website.sessions.buyer.data.HomeBlockKind
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.homeBlockEntries
import website.sessions.buyer.data.homeBlockIndex
import website.sessions.buyer.data.scheduleRowMarkers
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.account.AboutRoutes
import website.sessions.buyer.ui.account.PurchasesRoutes
import website.sessions.buyer.ui.account.RedeemGiftCardSheet
import website.sessions.buyer.ui.appointments.BookingList
import website.sessions.buyer.ui.appointments.BookingSectionViewModel
import website.sessions.buyer.ui.booking.FavoriteBusinessButton
import website.sessions.buyer.ui.home.blocks.ACCOUNT_CARD_OVERLAP
import website.sessions.buyer.ui.home.blocks.HeroIdentity
import website.sessions.buyer.ui.home.blocks.HomeBlockActions
import website.sessions.buyer.ui.home.blocks.HomeBlockContext
import website.sessions.buyer.ui.home.blocks.HomeBlocksContent
import website.sessions.buyer.ui.home.blocks.HomeBlocksError
import website.sessions.buyer.ui.home.blocks.HomeBlocksSkeleton
import website.sessions.buyer.ui.home.blocks.HomeUpNext
import website.sessions.buyer.ui.home.blocks.HomeUpNextViewModel
import website.sessions.buyer.ui.home.blocks.ProfileSkeleton
import website.sessions.buyer.ui.leagues.LeagueRoutes
import website.sessions.buyer.ui.leagues.LeaguesList
import website.sessions.buyer.ui.leagues.LeaguesSectionViewModel
import website.sessions.buyer.ui.locations.HeroPlaceLine
import website.sessions.buyer.ui.locations.rememberHomeLocationSwitcher
import website.sessions.buyer.ui.locations.rememberOrganizationSwitcher
import website.sessions.buyer.ui.products.ProductDetailSheet
import website.sessions.buyer.ui.products.guestCheckoutFor
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.reviews.ReviewSheetHost
import website.sessions.buyer.ui.reviews.rememberReviewEntry
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.buyer.ui.showtimes.ShowtimeRoutes
import website.sessions.buyer.ui.showtimes.ShowtimesList
import website.sessions.buyer.ui.showtimes.ShowtimesSectionViewModel
import website.sessions.buyer.ui.util.openMaps
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SkeletonScreen
import website.sessions.core.design.Spacing
import website.sessions.core.design.Toast
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.businessZone
import website.sessions.core.util.openCustomTab

/**
 * What the app around a business's home adds to it: where its other pages
 * are, and the chrome only that app has. The page itself — the profile
 * header, the business nav, the blocks, Up next, the account card, the place
 * switcher and the footer — is [BusinessHomePage], the same in Sessions Go
 * and in the white label. The page loads its own data (iPhone's host loads
 * it and hands it over, so its `BusinessHomeHost` is links only).
 */
class BusinessHomeHost(
    /** The business's Schedule: Blueprint's tab, a page pushed over Home in Go. */
    val openSchedule: () -> Unit,
    /** The business's own account: Blueprint's tab, a page pushed over Home in Go. */
    val openAccount: () -> Unit,
    /** Everything the viewer has booked here (the account card's "N booked"). */
    val openBookings: () -> Unit,
    /** Back to where the page was opened from (Go's Discover); null on a tab's root. */
    val onBack: (() -> Unit)? = null,
    /** Open on this location's page (its slug): a brand's finder card names one. */
    val locationSlug: String? = null,
    /** The favourite heart beside the cover's mark (Go, where favourites fill Discover). */
    val showsFavorite: Boolean = false,
    /**
     * The brand's other businesses, from the place switcher. Null in an app
     * that is one business's own (it has nowhere else to go), which also keeps
     * the switcher to the business's own locations.
     */
    val onOpenBusiness: ((handle: String) -> Unit)? = null,
    /** The brand's own page, from the place switcher's "All <brand> locations". */
    val onOpenOrganization: ((handle: String) -> Unit)? = null,
    /** The app's own row in the footer, between the policies and the socials (Go's link to the brand's page). */
    val footerExtras: (@Composable () -> Unit)? = null,
)

/**
 * A business's home: the configured public home page, rendered block by block
 * (`ui/home/blocks`) under the brand top bar ([BusinessHomeTopBar]), opening
 * on its profile header, with the signed-in viewer's "Your <business>" card
 * ([BusinessHomeAccountCard]) riding up over the cover's foot — iPhone's
 * `BusinessHomePage`, and the web's home. Blueprint's Home tab and Go's
 * business page both draw it; [host] says where the rest of the business is.
 *
 * Its calls to action go where the web's do: Schedule and an activity open
 * the Schedule, "Today" scrolls to the page's own schedule (the Schedule
 * where the page has none), a block scrolls to it, Shop opens the price list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessHomePage(navController: NavController, host: BusinessHomeHost) {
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
    // Opened on a location (a brand's finder card): select it once it loads.
    var openedOnLocation by rememberSaveable(host.locationSlug) { mutableStateOf(false) }
    LaunchedEffect(pageStatus, host.locationSlug) {
        val page = pageStatus.valueOrNull ?: return@LaunchedEffect
        val slug = host.locationSlug
        if (slug == null || openedOnLocation) return@LaunchedEffect
        openedOnLocation = true
        page.locations.firstOrNull { it.slug.equals(slug, ignoreCase = true) }
            ?.let { vm.selectLocation(handle, it.id) }
    }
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

    fun loadSections() {
        showtimesVm.load(handle)
        upNextVm.load(handle)
        leaguesVm.load(handle)
        bookingVm.load(handle)
    }
    LaunchedEffect(handle) {
        vm.loadPage(handle)
        loadSections()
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
    var showRedeem by remember { mutableStateOf(false) }

    // Products push over Home (Shop has no tab of its own): "See all", a
    // hero's Shop button and an unknown product open the price list.
    fun openProducts() {
        navController.navigate(Routes.PRODUCTS) { launchSingleTop = true }
    }

    fun openProduct(id: String) {
        scope.launch {
            val product = vm.product(handle, id) ?: return@launch openProducts()
            // The sheet opens for anyone, on the product's price and terms, as
            // the products page, iPhone and the web open it; its Buy asks for
            // a sign-in where the product needs an account.
            selectedProduct = product to guestCheckoutFor(product, chrome)
        }
    }

    // The business's locations, and — where the app can open them — the
    // brand's other businesses and its own page.
    val placeSwitcher = rememberOrganizationSwitcher(
        rememberHomeLocationSwitcher(pageStatus.valueOrNull, selectedLocationId),
        chrome?.organization?.takeIf { host.onOpenOrganization != null || host.onOpenBusiness != null },
        chrome?.id?.raw,
    )
    val brand = LocalBrandTheme.current
    // The header as it last drew here, else what the row that opened the page
    // knew (Go's Discover card), else the business's kept name and mark (or
    // the white-label build's baked one): the skeleton's profile header.
    val handedPreview = remember(handle) { BusinessPagePreview.take(handle) }
    val loadingPreview = remember(handle, handedPreview, chrome?.name) {
        container.pagePreviews.load(handle)
            ?: handedPreview
            // The kept identity carries the mark's ThumbHash; the chrome doesn't.
            ?: container.identities.load(handle)?.let { BusinessPagePreview(it.name, it.iconUrl, it.iconThumbHash) }
            ?: chrome?.let { BusinessPagePreview(it.name, it.iconUrl) }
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
    // business's nav. The bar has no other actions (Go adds back).
    UnderStatusBar(Modifier.fillMaxSize()) { statusBarInset ->
        val coverInset = BusinessHomeTopBarDefaults.CoverInset + statusBarInset
        val titleShown = pageStatus is LoadStatus.Failed ||
            (pageStatus is LoadStatus.Loaded && (listState.firstVisibleItemIndex > 0 || nameUnderBar))
        Box(Modifier.fillMaxSize().background(brand.surfaceSecondaryBackground)) {
            // Pull to refresh re-reads the page, its sections and the account card in place.
            val pullState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    vm.refresh(handle, signedIn = user != null, business = businessId)
                    loadSections()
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
                        // Read out as "Loading", as every skeleton screen is.
                        is LoadStatus.Idle, is LoadStatus.Loading -> SkeletonScreen {
                            HomeBlocksSkeleton(
                                coverTopInset = coverInset,
                                profile = ProfileSkeleton(loadingPreview, container.origin),
                                accountCard = if (user != null) {
                                    { HomeAccountCardLoading(chrome?.name.orEmpty(), chrome?.iconUrl) }
                                } else {
                                    null
                                },
                            )
                        }
                        is LoadStatus.Failed -> HomeBlocksError(
                            onRetry = { vm.loadPage(handle) },
                            modifier = Modifier.padding(top = coverInset),
                        )
                        is LoadStatus.Loaded -> {
                            // The page as it reads at the picked location: its blocks, hero line and location block.
                            val page = remember(status.value, selectedLocationId) { status.value.atLocation(selectedLocationId) }
                            // The nights the viewer holds: a featured one offers their tickets, not "Get tickets".
                            val heldSessionIds = remember(homeAccount, user) {
                                if (user == null) emptySet() else homeAccount.valueOrNull?.heldSessionIds.orEmpty()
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
                            // The same rows HomeBlocksContent lays out, to scroll to a block by its id.
                            val hasAccountCard = user != null
                            val entries = remember(page, showtimesIds, reviewEntry.onWriteReview != null, hasAccountCard) {
                                homeBlockEntries(
                                    page,
                                    showtimesIds,
                                    canWriteReview = reviewEntry.onWriteReview != null,
                                    hasHeroAccessory = hasAccountCard,
                                    synthesizeCover = true,
                                )
                            }
                            // The web's `scheduleTodayBlockId`: the first schedule
                            // surface on the page, showtimes included.
                            val scheduleBlockId = page.renderedBlocks.firstOrNull {
                                it.kind == HomeBlockKind.Schedule || it.kind == HomeBlockKind.Booking || it.kind == HomeBlockKind.Showtimes
                            }?.id

                            // The Schedule on one activity or instructor, as the
                            // web's `/schedule?activity=` and `?staff=` open.
                            fun openScheduleFor(activityId: String? = null, staffId: String? = null) {
                                val activity = activityId?.let { id -> page.activities.firstOrNull { it.id == id }?.name }
                                val instructor = staffId?.let { id -> page.staff.firstOrNull { it.id == id }?.name }
                                if (activity != null || instructor != null) {
                                    container.scheduleRequests.request(handle, ScheduleRequests.Request(activity, instructor))
                                }
                                host.openSchedule()
                            }

                            // Today with nothing filtered out, as iPhone's `.today`.
                            fun openScheduleToday() {
                                container.scheduleRequests.request(handle, ScheduleRequests.Request())
                                host.openSchedule()
                            }

                            fun scrollTo(index: Int?): Boolean {
                                if (index == null) return false
                                scope.launch { listState.animateScrollToItem(index) }
                                return true
                            }

                            fun onCta(cta: HeroCta) {
                                when (cta.targetKind) {
                                    // As the web's: the Schedule (which opens on today).
                                    HeroCtaTargetKind.Schedule -> host.openSchedule()
                                    HeroCtaTargetKind.Activity -> openScheduleFor(activityId = cta.targetValue)
                                    // Today on the page's own schedule, else the Schedule.
                                    HeroCtaTargetKind.ScheduleToday ->
                                        if (!scrollTo(homeBlockIndex(entries, scheduleBlockId))) openScheduleToday()
                                    // The page's own price board, as the web's; else the products page.
                                    HeroCtaTargetKind.Products ->
                                        if (!scrollTo(homeBlockIndex(entries, page.renderedBlocks.firstOrNull { it.kind == HomeBlockKind.ProductsGrid }?.id))) openProducts()
                                    HeroCtaTargetKind.SignUp -> session.requestSignIn(SignInIntent.Browse)
                                    HeroCtaTargetKind.Url -> cta.targetValue?.takeIf { it.isNotBlank() }?.let { openCustomTab(androidContext, it) }
                                    HeroCtaTargetKind.Block -> scrollTo(homeBlockIndex(entries, cta.targetValue))
                                    HeroCtaTargetKind.Unknown -> Unit
                                }
                            }

                            val actions = HomeBlockActions(
                                onCta = ::onCta,
                                onOpenSchedule = host.openSchedule,
                                // See all sits on the products block itself, so it
                                // opens the whole price list on a page of its own.
                                onOpenProducts = ::openProducts,
                                onOpenProduct = ::openProduct,
                                onSelectStaff = { id -> openScheduleFor(staffId = id) },
                                onSelectActivity = { id -> openScheduleFor(activityId = id) },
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
                                // The page's place switcher is the hero's secondary
                                // line, as on the web: the business's locations, the
                                // brand's other businesses, or both — then the street.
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
                                            onOpenBusiness = host.onOpenBusiness?.let { open -> { siblingHandle, _ -> open(siblingHandle) } },
                                            onOpenOrganization = host.onOpenOrganization,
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
                                heroAccessory = if (hasAccountCard) {
                                    {
                                        BusinessHomeAccountCard(
                                            status = homeAccount,
                                            businessName = chrome?.name ?: page.businessName,
                                            iconUrl = chrome?.iconUrl,
                                            timezone = chrome?.timezone,
                                            currency = chrome?.currency ?: page.currencyCode,
                                            actions = HomeAccountCardActions(
                                                onOpenAccount = host.openAccount,
                                                onOpenSchedule = host.openSchedule,
                                                onOpenSession = { booking -> navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title)) },
                                                onOpenPurchases = { navController.navigate(PurchasesRoutes.PURCHASES) },
                                                onOpenProducts = ::openProducts,
                                                onOpenChallenge = { id -> navController.navigate(Routes.challenge(Uri.encode(id.raw))) },
                                                // "N booked": their own bookings here.
                                                onOpenBookings = host.openBookings,
                                                onOpenSettings = { navController.navigate(Routes.ACCOUNT_SETTINGS) },
                                                onSignOut = { session.signOut() },
                                            ),
                                        )
                                    }
                                } else {
                                    null
                                },
                                heroAccessoryOverlap = ACCOUNT_CARD_OVERLAP,
                                // The cover is the page's profile header: the business's
                                // mark over its foot, the name (which opens the nav) under it.
                                heroIdentity = HeroIdentity(
                                    iconUrl = chrome?.iconUrl,
                                    barInset = coverInset,
                                    scrolled = {
                                        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else Int.MAX_VALUE / 4
                                    },
                                    pull = { pullState.distanceFraction },
                                    onNameUnderBar = { nameUnderBar = it },
                                    onReselect = ::scrollToTop,
                                    corner = chrome?.takeIf { host.showsFavorite }?.let { business ->
                                        { FavoriteBusinessButton(businessId = business.id, name = business.name, onProfile = true) }
                                    },
                                ),
                                scheduleContent = {
                                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                                        // The web's schedule block lists a league business's
                                        // leagues, then an appointments business's services,
                                        // then the next few sessions. The home blocks run
                                        // edge to edge, so each section keeps the page gutter.
                                        LeaguesList(leagues, navController, Modifier.padding(horizontal = Spacing.lg))
                                        BookingList(bookable, navController, Modifier.padding(horizontal = Spacing.lg))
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
                                            onOpenSchedule = host.openSchedule,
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
                                // The quiet foot: Redeem a gift card above the hairline,
                                // then the policies, the app's own rows and the socials.
                                footer = {
                                    val redeems = user != null && chrome?.hasGiftCards == true
                                    HomeFooter(
                                        page = page,
                                        origin = container.origin,
                                        onOpenPolicy = { slug, label -> navController.navigate(AboutRoutes.policy(slug, label)) },
                                        // Only a business that sells gift cards offers to redeem one.
                                        leading = if (redeems) {
                                            {
                                                SessionsButton(
                                                    text = stringResource(R.string.account_link_redeem),
                                                    onClick = { showRedeem = true },
                                                    variant = ButtonVariant.Secondary,
                                                    icon = Icons.Outlined.CardGiftcard,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        brand = host.footerExtras,
                                    )
                                },
                            )
                        }
                    }
                }
            }
            BusinessHomeTopBar(
                // The business's name: the loaded one, never the handle.
                name = chrome?.name ?: pageStatus.valueOrNull?.businessName,
                iconUrl = chrome?.iconUrl,
                // Clear over the cover (and its skeleton); solid once the header is under it.
                solid = titleShown,
                titleShown = titleShown,
                onReselect = ::scrollToTop,
                onBack = host.onBack,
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
            onBook = host.openSchedule,
        )
    }

    if (showRedeem) {
        RedeemGiftCardSheet(
            onDismiss = { showRedeem = false },
            // The account card's balance and passes re-read in place.
            onRedeemed = { vm.refresh(handle, signedIn = user != null, business = businessId) },
        )
    }
}
