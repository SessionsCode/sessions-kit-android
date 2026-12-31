package website.sessions.buyer.ui.account

import website.sessions.buyer.ui.home.BusinessHomeAccountCard
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import website.sessions.buyer.ui.home.HomeAccountCardActions
import website.sessions.buyer.ui.home.HomeViewModel
import website.sessions.buyer.ui.home.HomeAccountCardLoading
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.IconButton
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ClipDescription
import android.os.PersistableBundle
import androidx.compose.ui.semantics.semantics
import website.sessions.core.design.spelledOutCode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.Search
import website.sessions.core.design.Avatar
import website.sessions.core.design.initials
import website.sessions.core.orders.HeldKindFilter
import website.sessions.core.orders.OrderFilterChip
import website.sessions.core.orders.OrderFilterOption
import website.sessions.core.orders.OrderGroupSegment
import website.sessions.core.orders.OrderRowGroup
import website.sessions.core.orders.OrderSearchHeader
import website.sessions.core.orders.heldKindOptions
import website.sessions.core.orders.heldMatches
import website.sessions.core.orders.maskedLastFour
import website.sessions.core.R as CoreR
import website.sessions.core.util.suspendRunCatching
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import website.sessions.buyer.BuildConfig
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.core.design.ProductCardFace
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductCardRemaining
import website.sessions.core.design.ProductCardStage
import website.sessions.core.design.ProductCardTicket
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.data.AccountSummary
import website.sessions.buyer.data.ChallengeItem
import website.sessions.buyer.data.Purchase
import website.sessions.buyer.data.PurchaseHolding
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.alerts.AlertRoutes
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.StripeCheckout
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.leagues.MyTeamsSection
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.reviews.ReviewRoutes
import website.sessions.buyer.ui.util.businessCurrency
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.ConfirmationState
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.design.EmptyState
import website.sessions.core.design.GiftAudience
import website.sessions.core.design.GiftSummaryRow
import website.sessions.core.design.InlineError
import website.sessions.core.design.LoadStateContent
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalSessionsAccountCardBusiness
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.ProgressRing
import androidx.compose.material.icons.outlined.EmojiEvents
import website.sessions.core.design.PeekAction
import website.sessions.core.design.Peekable
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsAccountBusiness
import website.sessions.core.design.SessionsAccountCard
import website.sessions.core.design.SessionsAccountCardState
import website.sessions.core.design.SessionsAccountPerson
import website.sessions.core.design.SessionsAppAbout
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsSettingsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.Toast
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.rememberDateFormatters
import website.sessions.core.util.stringsLocale
import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.ui.session.SessionPreview
import website.sessions.core.vocabulary.vocabularyText
import website.sessions.core.util.Money
import website.sessions.core.model.MembershipHold

/**
 * The Account tab (`Routes.ACCOUNT`), the business's Home · Schedule · Account. Signed out it is
 * a designed sign-in state ([BusinessSignInPrompt]); signed in it leads with Home's "You at
 * <business>" card, then upcoming sessions, products/passes, challenges, the account links and
 * who's signed in. Mirrors the iOS `AccountView`: the card already says what's next and what
 * they hold, so there are no count tiles, as on iPhone and the web.
 *
 * Sessions Go pushes it over a business's page as that business's own account
 * (`/@handle/account`): [onBack] gives it the back arrow. [onShowMySchedule] (the Schedule
 * link, the card's Bookings and Upcoming's See all) pushes Account › Schedule, the buyer's own
 * bookings here (`Routes.MY_SCHEDULE`, the web's account Schedule page). Go has no developer settings route, so
 * [showsDeveloperSettings] leaves that button out, [title] and [subtitle] name the
 * screen there (the business, then "Your account") rather than the white label's tab, and
 * [listsUpcoming] lists the upcoming bookings under the card, as iPhone Go and the web do —
 * Go has no Schedule tab to hold them.
 *
 * [offersPasskey] lets the card offer a passkey while the person has none (a strip at its
 * foot and "Add a passkey" in its ⋯ menu; Add opens Account settings with the passkey
 * started), as the web's account card does. The white label sets it: it has no Sessions-wide
 * account page to carry the offer, so the top card does (the Sessions account card at the
 * page's foot stays without it, so the page offers it once). Go offers it on its own Account
 * tab instead, and Sessions Kit, inside a business's own app, can't hold a passkey
 * ([website.sessions.buyer.app.BuyerBuild.passkeys]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    navController: NavController,
    onBack: (() -> Unit)? = null,
    onShowMySchedule: () -> Unit = { navController.navigate(Routes.MY_SCHEDULE) { launchSingleTop = true } },
    showsDeveloperSettings: Boolean = true,
    title: String = stringResource(R.string.account_title),
    subtitle: String? = null,
    listsUpcoming: Boolean = false,
    offersPasskey: Boolean = false,
) {
    val developerSettings: @Composable () -> Unit = {
        if (showsDeveloperSettings) DeveloperSettingsAction { navController.navigate(Routes.SETTINGS) }
    }
    val container = Deps.current
    val session = container.session
    val phase by session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val handle = LocalBusiness.current.requireHandle
    val user = (phase as? AppPhase.SignedIn)?.user

    fun openSchedule() = navController.navigate(Routes.SCHEDULE) {
        // The white label's Schedule is a tab: switch to it rather than stacking it.
        if (onBack == null) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            restoreState = true
        }
        launchSingleTop = true
    }

    if (user == null) {
        SignedOutPrompt(
            onSignIn = { session.requestSignIn(SignInIntent.Account) },
            onSeeSchedule = { openSchedule() },
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            actions = developerSettings,
        )
        return
    }

    val vm = rememberViewModel { AccountViewModel(container.repository) }
    val status by vm.state.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val brand = LocalBrandTheme.current
    val needsPasskey = offersPasskey && container.build.passkeys && rememberNeedsPasskey()

    LaunchedEffect(handle) { vm.load(handle) }
    // The same "You at <business>" summary Home opens on leads the page.
    val home = rememberViewModel { HomeViewModel(container.repository, container.homeBlocks, container.locationSelections) }
    val homeAccount by home.homeAccount.collectAsState()
    val businessId = chrome?.id
    LaunchedEffect(businessId, user.id) { if (businessId != null) home.loadHomeAccount(businessId) }

    var showRedeem by remember { mutableStateOf(false) }
    // A gift card link this app was opened with, for this business: the redeem sheet, its code
    // filled in, even where the Redeem row is hidden (the person holds the card in their hand).
    var redeemCode by remember { mutableStateOf("") }
    val pendingRedeem by PendingGiftCardRedeem.target.collectAsState()
    LaunchedEffect(pendingRedeem, handle) {
        PendingGiftCardRedeem.take(handle)?.let { code ->
            redeemCode = code
            showRedeem = true
        }
    }
    // One sheet per screen, remembered here: the detail sheet's content is in
    // this same composition, and `rememberPaymentSheet` needs a stable owner.
    val purchases = rememberPurchaseSheets(vm)
    val checkout = purchases.checkout

    ScreenScaffold(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        actions = developerSettings,
        navPage = website.sessions.buyer.ui.home.BusinessNavPage.Account,
        navHeading = stringResource(R.string.businessnav_account),
    ) { padding ->
        LoadStateContent(
            status = status,
            onRetry = { vm.load(handle) },
            skeleton = { AccountSkeleton(padding) },
        ) { summary ->
            val zone = rememberDateFormatters(chrome?.timezone)
            val pullState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    vm.refresh(handle)
                    businessId?.let(home::loadHomeAccount)
                },
                state = pullState,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        color = brand.accent,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = padding.calculateTopPadding()),
                    )
                },
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = Spacing.lg,
                            end = Spacing.lg,
                            top = padding.calculateTopPadding() + Spacing.lg,
                            bottom = padding.calculateBottomPadding() + Spacing.lg,
                        ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    // You, at this business: Home's own card — who they are here,
                    // their next place and what they hold — its identity row
                    // opening Account (profile, sign-in, payment, your data).
                    BusinessHomeAccountCard(
                        status = homeAccount,
                        businessName = chrome?.name.orEmpty(),
                        iconUrl = chrome?.iconUrl,
                        timezone = chrome?.timezone,
                        currency = chrome?.currency ?: "USD",
                        actions = HomeAccountCardActions(
                            // This is their account: the name leads nowhere new.
                            onOpenAccount = null,
                            onOpenSchedule = ::openSchedule,
                            onOpenSession = { booking -> navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title)) },
                            onOpenPurchases = { navController.navigate(PurchasesRoutes.PURCHASES) },
                            onOpenProducts = { navController.navigate(Routes.PRODUCTS) { launchSingleTop = true } },
                            onOpenChallenge = { id -> navController.navigate(Routes.challenge(id.raw)) },
                            onOpenBookings = onShowMySchedule,
                            onOpenSettings = { navController.navigate(Routes.ACCOUNT_SETTINGS) },
                            onSignOut = { session.signOut() },
                            // No passkey yet: Add opens Account settings, which starts
                            // adding it once it has loaded.
                            onAddPasskey = if (needsPasskey) {
                                {
                                    PendingPasskey.requested.value = true
                                    navController.navigate(Routes.ACCOUNT_SETTINGS)
                                }
                            } else {
                                null
                            },
                        ),
                    )

                    // The bookings themselves are Account › Schedule, the links' first
                    // row. Go, with no Schedule tab, lists the next few, with See all.
                    if (listsUpcoming) {
                        UpcomingSection(summary.upcoming, zone, onSeeAll = onShowMySchedule, onBook = ::openSchedule) { booking ->
                            SessionPreview.of(booking).handOff(booking.sessionId.raw)
                            navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title))
                        }
                    }

                    MyTeamsSection(businessHandle = handle, navController = navController)

                    OutstandingBalancesSection(
                        businessId = chrome?.id,
                        checkout = checkout,
                        merchantName = chrome?.name ?: stringResource(R.string.merchant_name_fallback),
                    )

                    ProductsSection(summary.purchases, zone, onBook = ::openSchedule) { purchases.selected = it }

                    ChallengesSection(summary.challenges) { item ->
                        navController.navigate(Routes.challenge(item.id.raw))
                    }

                    LinksCard(
                        onSchedule = onShowMySchedule,
                        onPurchases = { navController.navigate(PurchasesRoutes.PURCHASES) },
                        // Only a business that sells gift cards offers to redeem one.
                        onRedeem = if (chrome?.hasGiftCards == true) {
                            {
                                redeemCode = ""
                                showRedeem = true
                            }
                        } else {
                            null
                        },
                        onReviews = { navController.navigate(ReviewRoutes.MY_REVIEWS) },
                        onAlerts = { navController.navigate(AlertRoutes.MY_ALERTS) },
                    )

                    // Who's signed in, as every Sessions app's settings show it, with
                    // Sign out in its menu; a tap opens Account.
                    CompositionLocalProvider(
                        LocalSessionsAccountCardBusiness provides chrome?.let { SessionsAccountBusiness(it.name, it.iconUrl) },
                    ) {
                        SessionsAccountCard(
                            state = SessionsAccountCardState.SignedIn(
                                SessionsAccountPerson(summary.user.name, summary.user.email, user.avatarUrl),
                            ),
                            onSignIn = {},
                            onSignOut = { session.signOut() },
                            onOpen = { navController.navigate(Routes.ACCOUNT_SETTINGS) },
                        )
                    }

                    // The app and its version, as every Sessions app's settings end.
                    SessionsAppAbout()
                }
            }
        }
    }

    if (showRedeem) {
        // Keyed by the code, so a second link while it's up starts the field over.
        key(redeemCode) {
            RedeemGiftCardSheet(onDismiss = { showRedeem = false }, onRedeemed = { vm.refresh(handle) }, initialCode = redeemCode)
        }
    }

    val merchantName = chrome?.name ?: stringResource(R.string.merchant_name_fallback)
    CompositionLocalProvider(LocalOpenSession provides navController.sessionOpener()) {
        purchases.Host(status, rememberDateFormatters(chrome?.timezone), handle) { merchantName }
    }
}

/**
 * A screen's purchase detail sheet — the purchase picked ([selected]), the
 * Stripe checkout and the confirmations it raises — so the account, the
 * Purchases screen and Sessions Kit's passes share one wiring.
 */
@Stable
internal class PurchaseSheets(val vm: AccountViewModel, val checkout: StripeCheckout, val confirm: ConfirmationState) {
    var selected by mutableStateOf<Purchase?>(null)
}

@Composable
internal fun rememberPurchaseSheets(vm: AccountViewModel): PurchaseSheets {
    val checkout = rememberStripeCheckout()
    val confirm = rememberConfirmationState()
    return remember(vm, checkout, confirm) { PurchaseSheets(vm, checkout, confirm) }
}

/** The picked purchase's sheet, following a refetch (a resent or kept gift), and the confirmations. */
@Composable
internal fun PurchaseSheets.Host(
    status: LoadStatus<AccountSummary>,
    zone: DateFormatters,
    handle: String?,
    merchantName: (Purchase) -> String,
) {
    selected?.let { picked ->
        val purchase = status.valueOrNull?.purchases?.firstOrNull { it.id == picked.id } ?: picked
        PurchaseDetailSheet(
            purchase = purchase,
            zone = zone,
            vm = vm,
            handle = handle,
            checkout = checkout,
            confirm = confirm,
            merchantName = merchantName(purchase),
            onDismiss = {
                vm.clearError()
                selected = null
            },
        )
    }
    ConfirmationHost(confirm)
}

/**
 * A pass's or membership's purchase sheet opened by its id — from the booked page's payment card —
 * found among the viewer's purchases and drawn in the same sheet the account's Purchases opens, with
 * every booking made with it. [onDismiss] once it closes, or when it isn't among them.
 */
@Composable
internal fun PurchaseSheetFor(id: Id, onDismiss: () -> Unit) {
    val container = Deps.current
    val business = LocalBusiness.current
    val handle = business.handle
    val chrome = business.chrome
    val vm = rememberViewModel { AccountViewModel(container.repository) }
    val status by vm.state.collectAsState()
    val sheets = rememberPurchaseSheets(vm)
    val zone = rememberDateFormatters(chrome?.timezone)
    val merchantName = chrome?.name ?: stringResource(R.string.merchant_name_fallback)
    var opened by remember { mutableStateOf(false) }
    var fresh by remember { mutableStateOf(false) }
    LaunchedEffect(handle) {
        // The account kept from the last visit opens it at once; only the fresh read can say the
        // purchase isn't there (a pass bought since the cache was written is missing from it).
        container.repository.cachedAccount(handle)?.purchases?.firstOrNull { it.id == id }?.let {
            sheets.selected = it
            opened = true
        }
        vm.refetch(handle)
        fresh = true
    }
    LaunchedEffect(status, fresh) {
        if (opened) return@LaunchedEffect
        val purchase = status.valueOrNull?.purchases?.firstOrNull { it.id == id }
        if (purchase != null) {
            sheets.selected = purchase
            opened = true
        } else if (fresh) {
            onDismiss()
        }
    }
    // Closing the sheet hands back to the card.
    LaunchedEffect(sheets.selected) { if (opened && sheets.selected == null) onDismiss() }
    sheets.Host(status, zone, handle) { merchantName }
}

/**
 * The Account tab's loading footprint: the account card and two product cards, in the loaded
 * screen's paddings
 * and type styles.
 */
@Composable
private fun AccountSkeleton(padding: PaddingValues, accountCard: Boolean = true) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(
                start = Spacing.lg,
                end = Spacing.lg,
                top = padding.calculateTopPadding() + Spacing.lg,
                bottom = padding.calculateBottomPadding() + Spacing.lg,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // Home's account card, in its own loading state.
        if (accountCard) {
            val chrome = LocalBusiness.current.chrome
            HomeAccountCardLoading(chrome?.name.orEmpty(), chrome?.iconUrl)
        }

        if (accountCard) {
            // The account tab's products, under their heading.
            SectionHeader(stringResource(R.string.account_section_products))
        } else {
            // The Purchases screen: its search field and Type chip, no heading.
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SkeletonView(Modifier.fillMaxWidth().height(56.dp), CircleShape)
                SkeletonView(Modifier.size(width = 84.dp, height = 36.dp), CircleShape)
            }
        }
        // The rows, in their one card, as [PurchaseRow] draws them.
        OrderRowGroup {
            repeat(if (accountCard) 2 else 3) { index ->
                key(index) {
                    if (index > 0) PurchaseRowDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        SkeletonView(Modifier.size(ProductMiniCardSize.List.width, ProductMiniCardSize.List.width / 1.586f), brand.radii.smShape)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                            SkeletonText(listOf(16, 12, 20)[index % 3], SessionsType.rowTitleStrong)
                            SkeletonText(listOf(22, 18, 26)[index % 3], SessionsType.caption)
                        }
                        SkeletonText(3, SessionsType.rowTitleStrong)
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedOutPrompt(
    onSignIn: () -> Unit,
    onSeeSchedule: () -> Unit,
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit,
) {
    ScreenScaffold(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        actions = actions,
        navPage = website.sessions.buyer.ui.home.BusinessNavPage.Account,
        navHeading = stringResource(R.string.businessnav_account),
    ) { padding ->
        // The card leads the page under the title, as on iPhone, and scrolls
        // so large text never clips it.
        Box(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            BusinessSignInPrompt(onSignIn = onSignIn, onSeeSchedule = onSeeSchedule)
        }
    }
}

/**
 * The buyer's upcoming bookings here, as iPhone Go's account lists them under Upcoming; with
 * none, the account schedule's empty state in the business's vocabulary.
 */
@Composable
private fun UpcomingSection(
    bookings: List<AccountBooking>,
    zone: DateFormatters,
    onSeeAll: () -> Unit,
    onBook: () -> Unit,
    onOpen: (AccountBooking) -> Unit,
) {
    val vocabulary = vocabularyText()
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // See all: every booking here, as the Schedule's My bookings view (iPhone Go's too).
        SectionHeader(
            stringResource(R.string.acct_schedule_upcoming),
            actionLabel = if (bookings.isEmpty()) null else stringResource(R.string.common_see_all),
            onAction = if (bookings.isEmpty()) null else onSeeAll,
        )
        if (bookings.isEmpty()) {
            AccountEmptyCard(Icons.Outlined.CalendarMonth, vocabulary.accountEmptyHeading, vocabulary.accountEmptySubheading)
        } else {
            bookings.forEach { booking ->
                key(booking.id.raw) { MyBookingCard(booking, zone) { onOpen(booking) } }
            }
        }
        // Booking another ends Upcoming, where the eye is after the last row,
        // as on iPhone Go and the web's schedule footer.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(brand.radii.cardShape)
                .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
                .clickable(role = Role.Button, onClick = onBook)
                .heightIn(min = 48.dp)
                .padding(vertical = Spacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text(
                stringResource(R.string.home_account_book),
                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                color = brand.surfacePrimaryText,
            )
        }
    }
}

@Composable
private fun ProductsSection(
    purchases: List<Purchase>,
    zone: DateFormatters,
    /** Opens the business's schedule, for a held pass's Book under its peek; null where there is none to open. */
    onBook: (() -> Unit)? = null,
    onClick: (Purchase) -> Unit,
) {
    SectionHeader(stringResource(R.string.account_section_products))
    if (purchases.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.account_empty_products_title),
            icon = Icons.Outlined.ConfirmationNumber,
            message = stringResource(R.string.account_empty_products_message),
            compact = true,
        )
        return
    }
    OrderRowGroup(Modifier.animateContentSize()) {
        purchases.forEachIndexed { index, purchase ->
            key(purchase.id.raw) {
                if (index > 0) PurchaseRowDivider()
                PeekablePurchaseRow(purchase = purchase, zone = zone, onBook = onBook, onClick = { onClick(purchase) })
            }
        }
    }
}

/**
 * A [PurchaseRow] whose press and hold shows its card whole ([PurchasePeek]), View details (the
 * tap) leading its choices, then Book and, for a gift card, Copy code.
 */
@Composable
private fun PeekablePurchaseRow(
    purchase: Purchase,
    zone: DateFormatters,
    onBook: (() -> Unit)?,
    onClick: () -> Unit,
    showsBusiness: Boolean = false,
) {
    val currency = businessCurrency()
    Peekable(
        preview = { PurchasePeek(purchase, zone, currency) },
        actions = purchasePeekActions(purchase, onOpen = onClick, onBook = onBook),
    ) {
        PurchaseRow(purchase = purchase, zone = zone, onClick = onClick, showsBusiness = showsBusiness)
    }
}

/**
 * One purchase in a buyer's list, a row of the list's one surface: its small card, its name, one
 * line for the date that matters, and at the trailing edge the count left. A live purchase carries
 * no tag — only one that has ended or needs attention says so (Expired, Used up, Cancelled, Gift
 * not claimed, Past due). The line under the name is when it renews, ends or runs out, its hold,
 * or — with no end date — when it was bought; a billing problem takes its place. A money line
 * follows only while its order still owes something. The Business app's customer lists keep their
 * full detail.
 */
@Composable
private fun PurchaseRow(purchase: Purchase, zone: DateFormatters, onClick: () -> Unit, showsBusiness: Boolean = false) {
    val brand = LocalBrandTheme.current
    // A cancelled membership stays listed and only its lines change, so the
    // row resizes rather than leaving.
    Box(
        Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            // Its small card: the product's art or its business's accent, the mark, and a meter of
            // what's left — so the row keeps just the number.
            ProductMiniCard(
                kind = purchase.cardKind,
                issuer = purchase.cardIssuer(),
                artUrl = purchase.artUrl?.let { absoluteAssetUrl(Deps.current.origin, it) },
                remaining = purchase.leftFraction(),
                total = purchase.creditTotal(),
                size = ProductMiniCardSize.List,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        purchase.name,
                        style = SessionsType.rowTitleStrong,
                        color = brand.surfacePrimaryText,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // A gift card's code is what it is spent by: beside its name, never a
                    // tag. Its last four, as a payment mark names it — the whole code is on
                    // the card's own page, and a long one would squeeze the name.
                    purchase.giftCardCode?.takeIf { purchase.cardKind == ProductCardKind.GiftCard && it.isNotBlank() }?.let { code ->
                        Text(
                            maskedLastFour(code.takeLast(4)),
                            softWrap = false,
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                        )
                    }
                    if (statusTagged(purchase.status)) {
                        StatusBadge(text = statusLabel(purchase.status), tone = statusTone(purchase.status))
                    }
                }
                val issue = purchase.billingIssueReason?.takeIf { it.isNotBlank() }
                if (issue != null) {
                    Text(issue, style = SessionsType.caption, color = brand.critical)
                } else {
                    // Sessions Go lists every business's purchases, so each names its own — after the
                    // date, on one line, so a long business name is what truncates, never the date.
                    val business = if (showsBusiness) purchase.businessName ?: purchase.handle?.let { "@$it" } else null
                    val date = renewalLine(purchase, zone)
                        ?: purchase.purchasedAt?.let { stringResource(R.string.account_purchased_on, zone.mediumDate(it)) }
                    listOfNotNull(date, business).takeIf { it.isNotEmpty() }?.let {
                        Text(
                            it.joinToString(" · "),
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Only while something is still owed on it.
                purchase.balanceDueSubunits?.takeIf { it > 0 }?.let { due ->
                    Text(
                        stringResource(R.string.acct_balance_due, Money.format(due, businessCurrency())),
                        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.warning,
                    )
                }
            }
            when {
                purchase.sessionsRemaining != null -> RemainingCount(purchase.sessionsRemaining, purchase.totalSessions)
                purchase.cardKind == ProductCardKind.GiftCard && purchase.balanceRemainingSubunits != null ->
                    RemainingAmount(Money.format(purchase.balanceRemainingSubunits, businessCurrency()))
            }
        }
    }
}

/** The hairline between two purchase rows, starting where the text does (past the 56dp card). */
@Composable
private fun PurchaseRowDivider() {
    HorizontalDivider(
        Modifier.padding(start = Spacing.lg + ProductMiniCardSize.List.width + Spacing.md),
        color = LocalBrandTheme.current.surfacePrimaryBorder.copy(alpha = 0.5f),
    )
}

/** A gift card's balance over "REMAINING", where a pass's count sits. */
@Composable
private fun RemainingAmount(amount: String) {
    val brand = LocalBrandTheme.current
    val spoken = stringResource(R.string.account_balance, amount)
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Text(amount, style = SessionsType.rowTitleStrong.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = brand.surfacePrimaryText)
        Text(
            stringResource(R.string.product_card_card_remaining).uppercase(),
            style = SessionsType.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, fontSize = 10.sp),
            color = brand.surfacePrimaryTextSubdued,
        )
    }
}

/** "2 /5" over "REMAINING", at a purchase row's trailing edge. */
@Composable
private fun RemainingCount(remaining: Int, total: Int?) {
    val brand = LocalBrandTheme.current
    val spoken = pluralStringResource(R.plurals.account_sessions_left, remaining, remaining)
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = brand.surfacePrimaryText)) { append("$remaining") }
                // More left than one pass holds (credits stacked at the
                // desk): the count alone, not "4 /1".
                total?.takeIf { it >= remaining }?.let { withStyle(SpanStyle(fontSize = 15.sp, color = brand.surfacePrimaryTextSubdued)) { append(" /$it") } }
            },
        )
        Text(
            stringResource(R.string.product_card_card_remaining).uppercase(),
            style = SessionsType.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, fontSize = 10.sp),
            color = brand.surfacePrimaryTextSubdued,
        )
    }
}

/** The business a purchase belongs to, for the Purchases filter: its handle, else its name. */
private val Purchase.businessKey: String?
    get() = handle ?: businessName

internal val Purchase.cardKind: ProductCardKind
    get() = when (productType ?: kind) {
        "Membership", "membership" -> ProductCardKind.Membership
        "GiftCard", "giftCard" -> ProductCardKind.GiftCard
        else -> ProductCardKind.Pass
    }

@Composable
internal fun Purchase.cardIssuer(): ProductCardIssuer {
    val origin = Deps.current.origin
    return ProductCardIssuer(
        name = businessName ?: LocalBusiness.current.chrome?.name.orEmpty(),
        iconUrl = businessIconUrl?.let { absoluteAssetUrl(origin, it) } ?: LocalBusiness.current.chrome?.iconUrl,
        accentHex = businessAccentHex,
    )
}

/**
 * Its card, full size: a pass's stub punched for what's been used with its last day; a
 * membership's remaining count, meter and billing; a gift card's balance.
 */
@Composable
internal fun PurchaseWalletCard(purchase: Purchase, zone: DateFormatters, currency: String) {
    val kind = purchase.cardKind
    val locale = stringsLocale()
    val total = purchase.totalSessions
    val punches = if (kind == ProductCardKind.Pass) total?.takeIf { it in 2..20 } else null
    val used = punches?.let { (it - (purchase.sessionsRemaining ?: it).coerceAtLeast(0)).coerceAtLeast(0) } ?: 0
    val expires = (purchase.expiresAt ?: if (kind == ProductCardKind.Membership) null else purchase.currentPeriodEnd)
        ?.let { java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale).format(it.atZone(zone.businessZone)) }
    val shopCopy = website.sessions.buyer.ui.products.rememberShopBoardCopy()
    ProductCardFace(
        name = purchase.name,
        kind = kind,
        kindLabel = stringResource(
            when (kind) {
                ProductCardKind.Membership -> R.string.product_card_card_kind_membership
                ProductCardKind.GiftCard -> R.string.product_card_card_kind_gift_card
                else -> R.string.product_card_card_kind_pass
            },
        ),
        issuer = purchase.cardIssuer(),
        artUrl = purchase.artUrl?.let { absoluteAssetUrl(Deps.current.origin, it) },
        ticket = if (kind == ProductCardKind.Pass && (punches != null || expires != null)) {
            ProductCardTicket(punches, used, expires?.let { stringResource(R.string.product_card_card_expires) }, expires)
        } else {
            null
        },
        meta = listOfNotNull(purchase.businessName),
        footNote = if (kind == ProductCardKind.Membership) {
            website.sessions.buyer.data.billingCycleOf(purchase.billingInterval, 1)?.let { website.sessions.buyer.data.shopBilledNote(it, shopCopy) }
        } else {
            null
        },
        footValue = if (kind == ProductCardKind.GiftCard) purchase.balanceRemainingSubunits?.let { Money.format(it, currency) } else null,
        remaining = if (kind == ProductCardKind.Membership && total != null && purchase.sessionsRemaining != null) {
            ProductCardRemaining(purchase.sessionsRemaining, total, stringResource(R.string.product_card_card_remaining))
        } else {
            null
        },
        meterShare = if (kind == ProductCardKind.Membership && total != null) purchase.leftFraction() else null,
    )
}

@Composable
private fun ChallengesSection(
    challenges: List<ChallengeItem>,
    onClick: (ChallengeItem) -> Unit,
) {
    // Not every business runs challenges, so an empty list hides the section.
    if (challenges.isEmpty()) return
    val brand = LocalBrandTheme.current
    val viewChallenge = stringResource(R.string.homeblocks_challenge_view)
    SectionHeader(stringResource(R.string.account_section_challenges))
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.sm) {
        Column {
            challenges.forEachIndexed { index, item ->
                key(item.id.raw) {
                    if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                    val fraction = item.progress?.fraction ?: 0f
                    val completed = item.progress?.completed ?: 0
                    // A press and hold shows the challenge larger, View challenge (the tap) under it.
                    Peekable(
                        preview = { ChallengePeek(item) },
                        actions = listOf(PeekAction(viewChallenge, Icons.Outlined.EmojiEvents) { onClick(item) }),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onClick(item) }
                                .padding(Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProgressRing(
                                fraction = fraction,
                                diameter = 48.dp,
                                center = {
                                    Text(
                                        stringResource(
                                            R.string.account_challenge_percent,
                                            (fraction.coerceIn(0f, 1f) * 100).toInt(),
                                        ),
                                        style = SessionsType.caption,
                                        color = brand.surfacePrimaryText,
                                    )
                                },
                            )
                            Spacer(Modifier.width(Spacing.md))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(item.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                                Text(
                                    stringResource(R.string.account_challenge_progress, completed, item.goalSessionCount),
                                    style = SessionsType.caption,
                                    color = brand.surfacePrimaryTextSubdued,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinksCard(
    onSchedule: () -> Unit,
    onPurchases: () -> Unit,
    onRedeem: (() -> Unit)?,
    onReviews: () -> Unit,
    onAlerts: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    // A leading icon on every row, as every buyer app draws its account links (iPhone's
    // AccountLinkRow): calendar, bag, gift, review, bell.
    val divider = @Composable { HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f)) }
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        Column {
            // Schedule leads: the viewer's own bookings here (Account › Schedule), then
            // Purchases: every pass, membership and gift card bought here — the web's
            // account Schedule and Purchases pages.
            AccountLinkRow(stringResource(R.string.tab_schedule), Icons.Outlined.EventAvailable, onClick = onSchedule)
            divider()
            AccountLinkRow(stringResource(R.string.purchases_title), Icons.Outlined.ShoppingBag, onClick = onPurchases)
            divider()
            if (onRedeem != null) {
                AccountLinkRow(stringResource(R.string.account_link_redeem), Icons.Outlined.CardGiftcard, onClick = onRedeem)
                divider()
            }
            AccountLinkRow(stringResource(R.string.reviews_mine_row), Icons.Outlined.RateReview, onClick = onReviews)
            divider()
            AccountLinkRow(stringResource(R.string.acct_notifications_heading), Icons.Outlined.NotificationsNone, onClick = onAlerts)
        }
    }
}

/**
 * A gift card's whole code on its purchase sheet: a "Gift card code" caption over the code in
 * monospace, selectable, with a copy button that puts it on the clipboard and says so. iPhone's
 * `PurchaseDetailView.giftCard`.
 */
@Composable
private fun GiftCardCodeRow(code: String) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val label = stringResource(R.string.checkout_gift_card_code)
    val copied = stringResource(R.string.acct_common_copied)
    Row(
        Modifier
            .fillMaxWidth()
            .background(brand.surfaceTertiaryBackground, brand.radii.mdShape)
            .padding(start = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Read out a character at a time ("0 1 M A C …"), as it is read to the desk — never as a word.
        val spelled = remember(code) { spelledOutCode(code) }
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { contentDescription = "$label, $spelled" },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            SelectionContainer {
                Text(
                    code,
                    style = SessionsType.rowTitleStrong.copy(fontFamily = FontFamily.Monospace),
                    color = brand.surfacePrimaryText,
                )
            }
        }
        IconButton(onClick = {
            // Whoever holds the code can spend it: marked sensitive, so Android 13+ hides it from the
            // clipboard preview and the keyboard's clipboard suggestions.
            val clip = ClipData.newPlainText(label, code).apply {
                description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
            }
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
            toasts.show(copied)
        }) {
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.account_gift_card_copy_code),
                tint = brand.accentText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Bottom sheet with the purchase summary and membership actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseDetailSheet(
    purchase: Purchase,
    zone: DateFormatters,
    vm: AccountViewModel,
    handle: String?,
    checkout: StripeCheckout,
    confirm: ConfirmationState,
    merchantName: String,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val toasts = LocalToastCenter.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val working by vm.working.collectAsState()
    val error by vm.error.collectAsState()

    val isMembership = purchase.billingInterval != null
    val isCanceled = purchase.cancellationAt != null
    // A gift card still to be added to an account: its QR code, for the phone it's handed to.
    val qrHandle = purchase.handle?.takeIf { it.isNotBlank() }
    val qrCode = purchase.giftCardCode?.trim()?.takeIf {
        it.isNotEmpty() && purchase.cardKind == ProductCardKind.GiftCard &&
            purchase.status.equals("active", ignoreCase = true) && !purchase.redeemed && qrHandle != null
    }
    var showQr by remember(purchase.id) { mutableStateOf(false) }

    // Resolved here, while composing, so the confirmation and toasts carry the
    // person's language.
    val cancelRequest = ConfirmationRequest(
        title = stringResource(R.string.account_cancel_title, purchase.name),
        message = stringResource(R.string.account_cancel_message),
        confirmLabel = stringResource(R.string.account_cancel_membership),
        successMessage = stringResource(R.string.account_cancel_success, purchase.name),
        failureMessage = stringResource(R.string.account_cancel_failure, purchase.name),
        illustration = ConfirmIllustrationKind.Cancel,
        // Reversible (Resume brings it back), so the quieter tone, as on iOS.
        tone = ConfirmationRequest.Tone.Neutral,
    ) {
        vm.cancelMembership(purchase.id, handle)
    }
    val resumedMessage = stringResource(R.string.account_resume_success, purchase.name)
    val cardUpdatedMessage = stringResource(R.string.account_update_card_success, purchase.name)

    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
        // The QR sheet stacks over this one: one handle, its own.
        showsDragHandle = !showQr,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .animateContentSize()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            ProductCardStage {
                PurchaseWalletCard(purchase, zone, LocalBusiness.current.chrome?.currency ?: "CAD")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    purchase.name,
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f),
                )
                // A live purchase carries no tag.
                if (statusTagged(purchase.status)) {
                    StatusBadge(text = statusLabel(purchase.status), tone = statusTone(purchase.status))
                }
            }

            entitlementLine(purchase)?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
            }
            renewalLine(purchase, zone)?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            if (isMembership) {
                purchase.card?.let {
                    Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                }
            }
            purchase.billingIssueReason?.takeIf { it.isNotBlank() }?.let { reason ->
                Text(reason, style = SessionsType.rowSubtitle, color = brand.critical)
            }

            // Bought for someone else: who, where the email went, and — while
            // it waits — resend or keep it.
            purchase.gift?.let { gift ->
                HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                GiftSummaryRow(
                    gift = gift,
                    audience = GiftAudience.Buyer,
                    productName = purchase.name,
                    zone = zone.zone,
                    confirm = confirm,
                    resend = { email -> vm.resendGift(gift.id, email, handle) },
                    keep = { vm.keepGift(gift.id, handle) },
                    // The confirmation is its own sheet; this one steps aside.
                    beforeConfirm = onDismiss,
                )
                HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
            }

            Spacer(Modifier.height(Spacing.xs))

            // The whole code, to read out or copy: the card face shows only its last four.
            // iPhone's "Gift card code" row, above Show QR code.
            purchase.giftCardCode?.trim()?.takeIf { it.isNotEmpty() && purchase.cardKind == ProductCardKind.GiftCard }?.let { code ->
                GiftCardCodeRow(code)
            }

            if (qrCode != null) {
                SessionsButton(
                    text = stringResource(R.string.account_gift_card_show_qr),
                    variant = ButtonVariant.Secondary,
                    icon = Icons.Outlined.QrCode2,
                    onClick = { showQr = true },
                )
            }

            if (isCanceled) {
                SessionsButton(
                    text = stringResource(R.string.account_resume_membership),
                    enabled = !working,
                    loading = working,
                    onClick = {
                        scope.launch {
                            if (vm.resumePurchase(purchase.id)) {
                                vm.reload(handle)
                                toasts.show(resumedMessage, tone = Toast.Tone.Positive)
                                onDismiss()
                            }
                        }
                    },
                )
            }

            // Memberships only — a pass or a gift card has no card to change.
            // Offered even once cancelling, because the card is still charged
            // until the last renewal.
            if (isMembership) {
                SessionsButton(
                    text = stringResource(R.string.account_update_card),
                    variant = ButtonVariant.Secondary,
                    enabled = !working,
                    loading = working,
                    onClick = {
                        scope.launch {
                            val update = vm.beginCardUpdate(purchase.id) ?: return@launch
                            checkout.present(
                                clientSecret = update.clientSecret,
                                publishableKey = update.publishableKey,
                                merchantName = merchantName,
                                stripeAccountId = update.stripeAccountId,
                                isSetupIntent = true,
                                // A demo business saves the success test card,
                                // never a typed one.
                                testCard = TestCard.Success,
                            ) { outcome ->
                                scope.launch {
                                    when (outcome) {
                                        // The sheet collected the card; nothing
                                        // renews on it until the server
                                        // installs it.
                                        is CheckoutOutcome.Completed -> {
                                            if (vm.finishCardUpdate(purchase.id, update.id)) {
                                                vm.reload(handle)
                                                toasts.show(cardUpdatedMessage, tone = Toast.Tone.Positive)
                                                onDismiss()
                                            }
                                        }
                                        // Backing out keeps the old card.
                                        is CheckoutOutcome.Canceled -> Unit
                                        is CheckoutOutcome.Failed ->
                                            vm.failCardUpdate(outcome.message)
                                    }
                                }
                            }
                        }
                    },
                )
            }

            // The cancel trails: it confirms first, never runs on tap. Resume
            // brings it back, so it is drawn in the same quiet tone as its confirmation.
            if (isMembership && !isCanceled) {
                SessionsButton(
                    text = stringResource(R.string.account_cancel_membership),
                    variant = ButtonVariant.Secondary,
                    enabled = !working,
                    onClick = {
                        onDismiss()
                        confirm.request(cancelRequest)
                    },
                )
            }

            InlineError(error?.resolve())

            // Every booking it has paid for, as the web's purchase page lists them.
            if (purchase.cardKind != ProductCardKind.GiftCard) {
                PurchaseBookingsSection(purchase.id)
            }

            // The order behind it: lines, tax, total, how it was paid, and a
            // way to pay what is still owed.
            ReceiptSection(
                entitlementId = purchase.id,
                checkout = checkout,
                merchantName = merchantName,
            )
        }
    }

    if (showQr && qrCode != null && qrHandle != null) {
        val origin = Deps.current.origin
        GiftCardQrSheet(
            host = Deps.current.environment.host,
            businessHandle = qrHandle,
            code = qrCode,
            businessName = purchase.businessName ?: merchantName,
            businessIconUrl = purchase.businessIconUrl?.let { absoluteAssetUrl(origin, it) } ?: LocalBusiness.current.chrome?.iconUrl,
            onDismiss = { showQr = false },
        )
    }
}

/** Whether a buyer's list tags it: never a live purchase, only one that has ended or needs attention. */
private fun statusTagged(status: String): Boolean = status.lowercase() !in setOf("active", "trialing")

private fun statusTone(status: String): StatusTone = when (status.lowercase()) {
    "active" -> StatusTone.Positive
    "past_due", "pastdue" -> StatusTone.Critical
    else -> StatusTone.Neutral
}

@Composable
private fun statusLabel(status: String): String = when (status.lowercase()) {
    "active" -> stringResource(R.string.account_status_active)
    "past_due", "pastdue" -> stringResource(R.string.account_status_past_due)
    "canceled", "cancelled" -> stringResource(R.string.account_status_canceled)
    "expired" -> stringResource(R.string.account_status_expired)
    "pending" -> stringResource(R.string.account_status_pending)
    "paused" -> stringResource(R.string.account_status_paused)
    // A pass or membership bought as a gift, not yet claimed by its recipient.
    "awaitingclaim" -> stringResource(R.string.account_status_awaiting_claim)
    // An unknown server status: its own words, tidied.
    else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/**
 * The share of its sessions still to use — remaining over remaining plus used — or null when there is
 * no count (an unlimited membership, a gift card) to measure it by.
 */
/** A counted pass's or membership's credit count, splitting its small card's meter; null when unlimited. */
internal fun Purchase.creditTotal(): Int? {
    val remaining = sessionsRemaining ?: return null
    val total = remaining + (sessionsUsed ?: return null)
    return total.takeIf { it > 0 }
}

internal fun Purchase.leftFraction(): Float? {
    val remaining = sessionsRemaining ?: return null
    val total = remaining + (sessionsUsed ?: return null)
    if (total <= 0) return null
    return (remaining.toFloat() / total).coerceIn(0f, 1f)
}

@Composable
internal fun entitlementLine(purchase: Purchase): String? = when (val holding = purchase.holding) {
    is PurchaseHolding.Left -> pluralStringResource(R.plurals.account_sessions_left, holding.count, holding.count)
    PurchaseHolding.Unlimited -> stringResource(R.string.account_unlimited)
    is PurchaseHolding.Used -> pluralStringResource(R.plurals.account_sessions_used, holding.count, holding.count)
    is PurchaseHolding.Balance -> stringResource(R.string.account_balance, Money.format(holding.subunits, businessCurrency()))
    null -> null
}

@Composable
internal fun renewalLine(purchase: Purchase, zone: DateFormatters): String? {
    // On hold: why booking with it doesn't work, and when it will again.
    purchase.hold?.let { hold ->
        return when (val line = hold.buyerLine()) {
            MembershipHold.Line.OnHold -> stringResource(R.string.account_on_hold)
            is MembershipHold.Line.OnHoldUntil -> stringResource(R.string.account_on_hold_until, zone.mediumDate(line.lastDay))
            is MembershipHold.Line.Scheduled ->
                stringResource(R.string.account_hold_scheduled, zone.mediumDate(line.from), zone.mediumDate(line.lastDay))
        }
    }
    purchase.cancellationAt?.let { return stringResource(R.string.account_ends, zone.mediumDate(it)) }
    purchase.currentPeriodEnd?.let { return stringResource(R.string.account_renews, zone.mediumDate(it)) }
    purchase.expiresAt?.let { return stringResource(R.string.account_expires, zone.mediumDate(it)) }
    return null
}

/** Debug builds only: the developer settings (business handle, environment). */
@Composable
private fun DeveloperSettingsAction(onClick: () -> Unit) {
    if (!BuildConfig.DEBUG) return
    SessionsSettingsButton(onClick = onClick)
}

/**
 * What the viewer holds — iOS's `PurchasesScreen`, the web's account Purchases page. What they
 * still owe leads, with the way to pay it. Then one list: every pass, membership and gift card,
 * each opening the same detail sheet the account tab uses, searched on the phone (its name, its
 * business's, a gift card's last four) and filtered by Type and, when it spans more than one
 * business, by business. Every order they placed is one step away, in the ⋮ (Orders). Sessions
 * Go lists every business's (no [LocalBusiness]), naming each.
 */
@Composable
fun PurchasesScreen(navController: NavController) {
    val container = Deps.current
    val business = LocalBusiness.current
    val handle = business.handle
    val chrome = business.chrome
    val vm = rememberViewModel { AccountViewModel(container.repository) }
    val status by vm.state.collectAsState()
    val purchases = rememberPurchaseSheets(vm)
    val checkout = purchases.checkout
    val zone = rememberDateFormatters(chrome?.timezone)
    val merchantName = chrome?.name ?: stringResource(R.string.merchant_name_fallback)
    val spansBusinesses = handle == null
    val origin = container.origin
    var search by rememberSaveable { mutableStateOf("") }
    var kind by remember { mutableStateOf(HeldKindFilter.Any) }
    var businessKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(handle) { vm.load(handle) }

    ScreenScaffold(
        title = stringResource(R.string.purchases_title),
        onBack = { navController.popBackStack() },
        actions = { PurchasesMenu { navController.navigate(PurchasesRoutes.ORDERS) } },
    ) { padding ->
        LoadStateContent(
            status = status,
            onRetry = { vm.load(handle) },
            skeleton = { AccountSkeleton(padding, accountCard = false) },
        ) { summary ->
            // The businesses the list spans, each once, for its filter.
            val businesses = remember(summary.purchases) {
                summary.purchases.mapNotNull { purchase -> purchase.businessKey?.let { it to purchase } }.distinctBy { it.first }
            }
            val shown = summary.purchases.filter { purchase ->
                kind.matches(purchase.cardKind) &&
                    (businessKey == null || purchase.businessKey == businessKey) &&
                    heldMatches(search, purchase.name, purchase.businessName, purchase.giftCardCode.takeIf { purchase.cardKind == ProductCardKind.GiftCard })
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.lg,
                    end = Spacing.lg,
                    top = padding.calculateTopPadding() + Spacing.lg,
                    bottom = padding.calculateBottomPadding() + Spacing.lg,
                ),
            ) {
                item(key = "balances") {
                    OutstandingBalancesSection(businessId = chrome?.id, checkout = checkout, merchantName = merchantName)
                }
                if (summary.purchases.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            title = stringResource(R.string.purchases_empty_title),
                            icon = Icons.Outlined.ConfirmationNumber,
                            message = stringResource(R.string.account_empty_products_message),
                        )
                    }
                } else {
                    item(key = "search") {
                        OrderSearchHeader(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = stringResource(CoreR.string.orders_search_purchases),
                            modifier = Modifier.padding(bottom = Spacing.md),
                        ) {
                            OrderFilterChip(
                                title = stringResource(CoreR.string.orders_filter_type),
                                options = heldKindOptions(),
                                selected = kind,
                                any = HeldKindFilter.Any,
                                onSelect = { kind = it },
                            )
                            if (businesses.size > 1) {
                                OrderFilterChip(
                                    title = stringResource(CoreR.string.orders_filter_business),
                                    options = listOf(OrderFilterOption<String?>(null, stringResource(CoreR.string.orders_all_businesses))) +
                                        businesses.map { (key, purchase) ->
                                            val name = purchase.businessName ?: "@$key"
                                            OrderFilterOption<String?>(key, name) {
                                                Avatar(
                                                    purchase.businessIconUrl?.let { absoluteAssetUrl(origin, it) },
                                                    initials(name),
                                                    diameter = 24.dp,
                                                    brandFill = true,
                                                    rounded = true,
                                                )
                                            }
                                        },
                                    selected = businessKey,
                                    any = null,
                                    onSelect = { businessKey = it },
                                )
                            }
                        }
                    }
                    if (shown.isEmpty()) {
                        item(key = "no-match") {
                            EmptyState(
                                title = stringResource(CoreR.string.orders_purchases_empty_search),
                                icon = Icons.Outlined.Search,
                                compact = true,
                            )
                        }
                    }
                    itemsIndexed(shown, key = { _, purchase -> "purchase-${purchase.id.raw}" }) { index, purchase ->
                        OrderGroupSegment(isFirst = index == 0, isLast = index == shown.lastIndex, modifier = Modifier.animateItem()) {
                            if (index > 0) PurchaseRowDivider()
                            // Book only inside one business: across businesses there is no one schedule to open.
                            PeekablePurchaseRow(
                                purchase = purchase,
                                zone = zone,
                                onBook = if (spansBusinesses) null else ({ navController.navigate(Routes.SCHEDULE) { launchSingleTop = true } }),
                                onClick = { purchases.selected = purchase },
                                showsBusiness = spansBusinesses,
                            )
                        }
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalOpenSession provides navController.sessionOpener()) {
        purchases.Host(status, zone, handle) { it.businessName ?: merchantName }
    }
}

/**
 * Which part of the account [AccountPart] draws: the viewer's upcoming bookings here
 * ([Upcoming], the web's `<sessions-reservations>`), or what they hold ([Passes], its
 * `<sessions-active-products>`).
 */
enum class AccountPartKind { Upcoming, Passes }

/**
 * One part of the Account screen on its own, for Sessions Kit's elements: the same
 * sections, rows, purchase sheet and empty states, sized to its content (it doesn't scroll
 * by itself). Signed out it is the designed sign-in prompt, without the perks.
 */
@Composable
fun AccountPart(
    kind: AccountPartKind,
    navController: NavController,
    modifier: Modifier = Modifier,
    onBook: () -> Unit = { navController.navigate(Routes.SCHEDULE) { launchSingleTop = true } },
) {
    val container = Deps.current
    val session = container.session
    val phase by session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val handle = LocalBusiness.current.requireHandle
    if (phase !is AppPhase.SignedIn) {
        if (phase is AppPhase.Anonymous) {
            BusinessSignInPrompt(
                onSignIn = { session.requestSignIn(SignInIntent.Account) },
                modifier = modifier,
                title = stringResource(
                    when (kind) {
                        AccountPartKind.Upcoming -> R.string.account_part_signed_out_upcoming
                        AccountPartKind.Passes -> R.string.account_part_signed_out_passes
                    },
                ),
                message = null,
                showsPerks = false,
            )
        }
        return
    }
    val vm = rememberViewModel { AccountViewModel(container.repository) }
    val status by vm.state.collectAsState()
    LaunchedEffect(handle) { vm.load(handle) }
    val zone = rememberDateFormatters(chrome?.timezone)
    val purchases = rememberPurchaseSheets(vm)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        LoadStateContent(
            status = status,
            onRetry = { vm.load(handle) },
            skeleton = { AccountSkeletonList(rows = 2) },
        ) { summary ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                when (kind) {
                    AccountPartKind.Upcoming -> UpcomingSection(
                        summary.upcoming,
                        zone,
                        onSeeAll = { navController.navigate(Routes.MY_SCHEDULE) },
                        onBook = onBook,
                    ) { booking ->
                        SessionPreview.of(booking).handOff(booking.sessionId.raw)
                        navController.navigate(Routes.session(booking.sessionId.raw, title = booking.title))
                    }
                    AccountPartKind.Passes -> ProductsSection(summary.purchases, zone, onBook = onBook) { purchases.selected = it }
                }
            }
        }
    }
    val merchantName = chrome?.name ?: stringResource(R.string.merchant_name_fallback)
    CompositionLocalProvider(LocalOpenSession provides navController.sessionOpener()) {
        purchases.Host(status, zone, handle) { merchantName }
    }
}

/** A purchase sheet's booking row opening its session's page (`LocalOpenSession`). */
internal fun NavController.sessionOpener(): (Id, String) -> Unit = { id, title ->
    navigate(Routes.session(id.raw, title = title))
}
