package website.sessions.buyer.ui.products

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.layout.fillMaxSize
import website.sessions.buyer.ui.Routes

import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.util.businessCurrency
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.BusinessChrome
import website.sessions.buyer.data.GuestCheckoutPolicy
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LoadStateContent
import website.sessions.buyer.data.ProductCheckoutGate
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.Product
import website.sessions.buyer.ui.home.blocks.productStat
import website.sessions.buyer.ui.home.blocks.cadence
import website.sessions.buyer.data.HomeProductKind
import website.sessions.buyer.data.billingCycleOf
import website.sessions.buyer.data.BillingCycleConfig
import website.sessions.buyer.data.ProductKind
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.data.shopBoardSections
import website.sessions.buyer.data.HomeAssets
import website.sessions.buyer.data.shopCatalogueOrder
import website.sessions.buyer.data.shopSectionPhotos
import website.sessions.buyer.data.toShopItem
import website.sessions.core.util.businessZone
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.account.RedeemGiftCardSheet
import website.sessions.buyer.ui.home.RedeemGiftCardRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    navController: NavController,
    /** Pushed (the white label's Home "See all"): the back arrow. */
    onBack: (() -> Unit)? = null,
) {
    val container = Deps.current
    val session = container.session
    val handle = LocalBusiness.current.requireHandle
    val chrome = LocalBusiness.current.chrome

    val vm = rememberViewModel { ProductsViewModel(container.repository) }
    val status by vm.state.collectAsState()
    val refreshing by vm.refreshing.collectAsState()

    var selected by remember { mutableStateOf<Product?>(null) }
    var showRedeem by remember { mutableStateOf(false) }
    val phase by session.phase.collectAsState()
    // Redeem a gift card at the foot of the board, as at the foot of Home and the web's Shop page:
    // a signed-in buyer, at a business that sells gift cards.
    val redeems = phase is AppPhase.SignedIn && chrome?.hasGiftCards == true

    LaunchedEffect(handle) { vm.load(handle) }

    // Prices in the business's own currency; a pass's "Use by" date on its clock.
    val currency = businessCurrency()
    val zone = businessZone(chrome?.timezone)

    ScreenScaffold(
        title = stringResource(R.string.tab_products),
        onBack = onBack,
        // Under Home in the business's nav, where the menu calls it Shop.
        navPage = website.sessions.buyer.ui.home.BusinessNavPage.Shop,
    ) { padding ->
        LoadStateContent(
            status = status,
            onRetry = { vm.load(handle) },
            skeleton = {
                ProductsSkeleton(
                    PaddingValues(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = padding.calculateTopPadding() + Spacing.lg,
                        bottom = padding.calculateBottomPadding() + Spacing.lg,
                    ),
                )
            },
            isEmpty = { it.products.isEmpty() },
            empty = {
                EmptyState(
                    title = stringResource(R.string.products_empty_title),
                    icon = Icons.Outlined.ShoppingBag,
                    message = stringResource(R.string.products_empty_message),
                    modifier = Modifier.padding(padding),
                )
            },
        ) { catalogue ->
            // The price board, as the home page's products block draws it: intro
            // offers first, then price low to high, sectioned by `shopBoardSections`.
            val ordered = remember(catalogue) { shopCatalogueOrder(catalogue.products) }
            val largeText = shopBoardLargeText()
            val sections = remember(ordered, largeText) { shopBoardSections(ordered.map { it.toShopItem() }, tables = !largeText) }
            // Each heading on one of the business's photos, as the web's board and
            // the home page's block set them — or every heading plain.
            val photos = remember(catalogue, sections.size) {
                shopSectionPhotos(catalogue.sectionPhotos.mapNotNull { HomeAssets.resolve(it, container.origin) }, sections.size)
            }
            // Pull to refresh re-reads the price list in place, as iPhone's does.
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { vm.refresh(handle) },
                modifier = Modifier.fillMaxSize(),
            ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.lg,
                    end = Spacing.lg,
                    top = padding.calculateTopPadding() + Spacing.lg,
                    bottom = padding.calculateBottomPadding() + Spacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(ShopBoardSectionGap),
            ) {
                sections.forEachIndexed { index, section ->
                    item(key = "section-${section.key}") {
                        // The row opens the product's sheet, for anyone, on its
                        // price and terms, as the web's does; its Buy asks for a
                        // sign-in where the product needs an account
                        // (`ProductCheckoutGate`).
                        ShopBoardSectionView(
                            section = section,
                            photo = photos?.get(index),
                            currency = currency,
                            zone = zone,
                            onOpen = { item -> selected = ordered.firstOrNull { it.id.raw == item.id } },
                            headingStyle = catalogue.headingStyle,
                        )
                    }
                }
                if (redeems) {
                    item(key = "redeem-gift-card") {
                        RedeemGiftCardRow(onRedeem = { showRedeem = true })
                    }
                }
            }
            }
        }
    }

    selected?.let { product ->
        ProductDetailSheet(
            product = product,
            onDismiss = { selected = null },
            guestCheckout = guestCheckoutFor(product, chrome),
            onBook = { navController.navigate(Routes.SCHEDULE) { launchSingleTop = true } },
        )
    }

    if (showRedeem) RedeemGiftCardSheet(onDismiss = { showRedeem = false })
}

/**
 * The line under a product's name, worded as the web's storefront and the
 * home products grid word it: a pass's session count, a membership's
 * allowance ("4 sessions per month", "Unlimited sessions", "4 credits per
 * cycle" for a multi-unit cycle), a physical item's pickup details. Nothing
 * for a gift card, whose name already says what it is.
 */
@Composable
internal fun detailSubtitle(product: Product): String? = when (product.kind) {
    ProductKind.Physical -> product.fulfillmentInstructions?.takeIf { it.isNotBlank() }
    ProductKind.GiftCard, ProductKind.Other -> null
    else -> productStat(product.homeKind(), product.sessionCount, product.billingCycle())
}

/** A membership's price with its cadence — "$40/month", "$90/3 months". */
@Composable
internal fun priceWithCadence(price: String, product: Product): String =
    cadence(product.homeKind(), product.billingCycle())?.let { price + it } ?: price

private fun Product.homeKind(): HomeProductKind = when (kind) {
    ProductKind.Pass -> HomeProductKind.Pass
    ProductKind.Membership -> HomeProductKind.Membership
    ProductKind.GiftCard -> HomeProductKind.GiftCard
    ProductKind.Physical -> HomeProductKind.PhysicalProduct
    ProductKind.Other -> HomeProductKind.Unknown
}

/** `billingCycle { interval count }`, as the board reads it (`billingCycleOf`). */
private fun Product.billingCycle(): BillingCycleConfig? = billingCycleOf(billingInterval, billingCount)

/** The products list while it loads: the board's skeleton, in the list's own padding. */
@Composable
private fun ProductsSkeleton(contentPadding: PaddingValues) {
    ShopBoardSkeleton(Modifier.padding(contentPadding))
}

/** Whether [product] can go to a guest at a business with [chrome]. */
fun guestCheckoutFor(product: Product, chrome: BusinessChrome?): GuestCheckoutPolicy =
    ProductCheckoutGate.guestCheckout(product.kind, chrome?.guestCheckout ?: GuestCheckoutPolicy.Disabled)
