package website.sessions.buyer.ui.account

import website.sessions.core.orders.receiptUrl
import website.sessions.core.orders.OrderPeek
import website.sessions.core.design.PeekAction
import website.sessions.core.design.Peekable
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.data.OrderBusinessDto
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.booking.TicketPdfFiles
import website.sessions.core.design.Avatar
import website.sessions.core.design.EmptyState
import website.sessions.core.design.ErrorState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.Spacing
import website.sessions.core.design.Toast
import website.sessions.core.design.initials
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.Id
import website.sessions.core.orders.OrderFilterChip
import website.sessions.core.orders.OrderFilterOption
import website.sessions.core.orders.OrderGroupSegment
import website.sessions.core.orders.OrderKindFilter
import website.sessions.core.orders.OrderRow
import website.sessions.core.orders.OrderRowDivider
import website.sessions.core.orders.OrderRowGroup
import website.sessions.core.orders.OrderSearchHeader
import website.sessions.core.orders.OrderSkeletonRow
import website.sessions.core.orders.orderKindOptions
import website.sessions.core.orders.rememberOrderListState
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.DateFormatters
import java.io.File
import website.sessions.core.R as CoreR

/**
 * An order's receipt PDF as a file on the phone. The link is served to the viewer's session, so a
 * browser tab (with none) would get a 401: the app downloads the bytes with its Bearer, writes them
 * to `cache/receipts/`, and hands them to a PDF viewer through the buyer library's FileProvider —
 * the same way as [TicketPdfFiles]. iOS's `ReceiptPdfFile`.
 */
internal object ReceiptPdfFiles {
    private const val FALLBACK = "receipt.pdf"

    /** `cache/receipts/`, in a folder of its own for a graph with a [storagePrefix], as [TicketPdfFiles]. */
    fun directory(context: Context, storagePrefix: String = ""): File =
        File(context.cacheDir, "receipts").let { if (storagePrefix.isEmpty()) it else File(it, storagePrefix.trimEnd('.')) }

    fun fileName(serverName: String?): String =
        serverName?.takeIf { it.endsWith(".pdf", ignoreCase = true) } ?: FALLBACK

    suspend fun download(context: Context, link: String, storagePrefix: String = "", fetch: suspend (String) -> GraphQlClient.Download): File {
        val download = fetch(link)
        return withContext(Dispatchers.IO) {
            val dir = directory(context, storagePrefix).apply { mkdirs() }
            File(dir, fileName(download.filename)).apply { writeBytes(download.bytes) }
        }
    }
}

/** Fetches a receipt and opens it, for a row or a fact that offers one. */
@Stable
class ReceiptOpener internal constructor(
    private val scope: CoroutineScope,
    private val open: suspend (String) -> Unit,
) {
    /** The link on its way down, for its row's spinner. */
    var opening by mutableStateOf<String?>(null)
        private set

    fun open(link: String) {
        if (opening != null) return
        opening = link
        scope.launch {
            try {
                open.invoke(link)
            } finally {
                opening = null
            }
        }
    }
}

@Composable
fun rememberReceiptOpener(): ReceiptOpener {
    val context = LocalContext.current
    val container = Deps.current
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.purchases_orders_receipt_failed)
    val chooserTitle = stringResource(R.string.purchases_orders_view_receipt)
    return remember(context, container, scope) {
        ReceiptOpener(scope) { link ->
            val shown = runCatching {
                val file = ReceiptPdfFiles.download(context, link, container.build.storagePrefix) { container.account.receiptPdf(it) }
                TicketPdfFiles.open(context, file, chooserTitle)
            }.getOrElse { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                false
            }
            if (!shown) toasts.show(failed, tone = Toast.Tone.Critical)
        }
    }
}

/** The Purchases screens' routes: what the viewer holds (Sessions Go's Settings → Purchases) and every order. */
object PurchasesRoutes {
    const val PURCHASES = "purchases"
    const val ORDERS = "purchases/orders"
}

/** The Purchases screen's ⋮: Orders, every checkout the viewer placed. */
@Composable
internal fun PurchasesMenu(onOrders: () -> Unit) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.common_more_actions), tint = brand.surfacePrimaryText)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(CoreR.string.orders_title)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null) },
                onClick = {
                    open = false
                    onOrders()
                },
            )
        }
    }
}

/**
 * Every order the viewer placed, newest first and a page at a time — the bookings among them led
 * by who ran them, the rest by what they bought. Searched on the server; filtered by Type (Any,
 * Bookings, Products) and, on Sessions Go across businesses, by business. The Purchases screen's
 * ⋮ → Orders; the web's account Orders page.
 */
@Composable
fun OrdersScreen(navController: NavController) {
    val container = Deps.current
    val business = LocalBusiness.current
    val chrome = business.chrome
    val origin = container.origin
    val zone = remember(chrome?.timezone) { DateFormatters(chrome?.timezone).zone }
    val spansBusinesses = business.handle == null
    var kind by remember { mutableStateOf(OrderKindFilter.Any) }
    var businessFilter by remember { mutableStateOf<OrderBusinessDto?>(null) }
    var businesses by remember { mutableStateOf<List<OrderBusinessDto>>(emptyList()) }
    val orders = rememberOrderListState { search, after ->
        container.account.orderPage(chrome?.id ?: businessFilter?.id, kind.kinds, search, after)
    }
    val receipts = rememberReceiptOpener()
    // Inside a business, its orders only: wait for its id rather than list every business's first.
    LaunchedEffect(chrome?.id, kind, businessFilter?.id) { if (spansBusinesses || chrome != null) orders.reload() }
    LaunchedEffect(spansBusinesses) {
        if (spansBusinesses) businesses = suspendRunCatching { container.account.purchaseBusinesses() }.getOrNull().orEmpty()
    }
    val narrowed = orders.searching || kind != OrderKindFilter.Any || businessFilter != null
    val viewReceipt = stringResource(CoreR.string.orders_view_receipt)
    ScreenScaffold(title = stringResource(CoreR.string.orders_title), onBack = { navController.popBackStack() }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.lg,
                end = Spacing.lg,
                top = padding.calculateTopPadding() + Spacing.lg,
                bottom = padding.calculateBottomPadding() + Spacing.lg,
            ),
        ) {
            item(key = "search") {
                OrderSearchHeader(orders.search, orders::updateSearch, Modifier.padding(bottom = Spacing.md)) {
                    OrderFilterChip(
                        title = stringResource(CoreR.string.orders_filter_type),
                        options = orderKindOptions(),
                        selected = kind,
                        any = OrderKindFilter.Any,
                        onSelect = { kind = it },
                    )
                    if (spansBusinesses && (businesses.size > 1 || businessFilter != null)) {
                        OrderFilterChip(
                            title = stringResource(CoreR.string.orders_filter_business),
                            options = listOf(OrderFilterOption<Id?>(null, stringResource(CoreR.string.orders_all_businesses))) +
                                businesses.map { option ->
                                    OrderFilterOption<Id?>(option.id, option.name) {
                                        Avatar(
                                            option.brand?.icon?.url?.let { absoluteAssetUrl(origin, it) },
                                            initials(option.name),
                                            diameter = 24.dp,
                                            brandFill = true,
                                            rounded = true,
                                        )
                                    }
                                },
                            selected = businessFilter?.id,
                            any = null,
                            onSelect = { id -> businessFilter = businesses.firstOrNull { it.id == id } },
                        )
                    }
                }
            }
            val rows = orders.orders
            when {
                rows == null && orders.failed -> item(key = "error") {
                    ErrorState(onRetry = orders::reload, modifier = Modifier.fillMaxWidth())
                }
                rows == null -> item(key = "skeleton") {
                    OrderRowGroup {
                        repeat(3) {
                            if (it > 0) OrderRowDivider()
                            OrderSkeletonRow(it)
                        }
                    }
                }
                rows.isEmpty() -> item(key = "empty") {
                    EmptyState(
                        title = stringResource(if (narrowed) CoreR.string.orders_empty_search else CoreR.string.orders_empty_title),
                        icon = if (narrowed) Icons.Outlined.Search else Icons.AutoMirrored.Outlined.ReceiptLong,
                        compact = true,
                    )
                }
                else -> itemsIndexed(rows, key = { _, order -> "order-${order.id.raw}" }) { index, order ->
                    if (index == rows.lastIndex) LaunchedEffect(order.id, rows.size) { orders.loadMore() }
                    OrderGroupSegment(isFirst = index == 0, isLast = index == rows.lastIndex && !orders.loadingMore) {
                        if (index > 0) OrderRowDivider()
                        val showsBusiness = spansBusinesses && businessFilter == null
                        val receipt = order.receiptUrl
                        // A press and hold shows the whole order, View receipt (the tap) under it.
                        Peekable(
                            preview = {
                                OrderPeek(order, zone, showsBusiness, resolveUrl = { absoluteAssetUrl(origin, it) }, productsOnly = kind.productsOnly)
                            },
                            actions = receipt?.let { listOf(PeekAction(viewReceipt, Icons.AutoMirrored.Outlined.ReceiptLong) { receipts.open(it) }) }.orEmpty(),
                        ) {
                            OrderRow(
                                order = order,
                                showsBusiness = showsBusiness,
                                resolveUrl = { absoluteAssetUrl(origin, it) },
                                zone = zone,
                                productsOnly = kind.productsOnly,
                                opening = receipts.opening != null && receipts.opening == order.receipt?.url,
                                onOpenReceipt = receipts::open,
                            )
                        }
                    }
                }
            }
            if (orders.loadingMore) {
                item(key = "more") {
                    OrderGroupSegment(isFirst = false, isLast = true) {
                        OrderRowDivider()
                        OrderSkeletonRow(0)
                    }
                }
            }
        }
    }
}
