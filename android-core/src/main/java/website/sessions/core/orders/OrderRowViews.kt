package website.sessions.core.orders

import android.icu.text.ListFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import website.sessions.core.R
import website.sessions.core.design.Avatar
import website.sessions.core.design.BookingPeopleLead
import website.sessions.core.design.BookingSummaryPerson
import website.sessions.core.design.CardBrandIcon
import website.sessions.core.design.CardBrandTone
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.ScheduleFilterChip
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.cardBrandLabel
import website.sessions.core.design.initials
import website.sessions.core.util.Money
import website.sessions.core.util.localizedFormatter
import website.sessions.core.util.rethrowIfCancellation
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** [OrderTitleCopy] from the core string table, in the device's locale. */
@Composable
fun rememberOrderTitleCopy(): OrderTitleCopy {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(context, locale) {
        object : OrderTitleCopy {
            override fun quantity(quantity: Int, name: String) = context.getString(R.string.orders_item_with_quantity, quantity, name)
            override fun list(items: List<String>) =
                if (items.size <= 1) items.firstOrNull().orEmpty() else ListFormatter.getInstance(locale).format(items)
        }
    }
}

/**
 * One order as every orders list draws it — the web's `OrderListItem`. Four tight lines beside
 * what leads it, the total at the end:
 *
 * - an order that booked a session (outside a [productsOnly] list) leads with who runs it, the
 *   business's mark on the photo's corner (the mark alone when nobody is named), then the class,
 *   its day and time (on a list that [showsBusiness], the business ahead of them), and how it was
 *   paid;
 * - any other order leads with the product's small card in its business's brand (or its photo),
 *   then what it bought, the day it was placed (and where), and how it was paid.
 *
 * Only a problem is tagged. A tap opens the receipt. Draws no container: the list groups its rows
 * in one surface. [issuer] is the business every row belongs to on a list that is one business's
 * own (the Business app), so its marks match that business's wallet rows; else each order's own.
 * [resolveUrl] makes a host-relative upload URL absolute.
 */
@Composable
fun OrderRow(
    order: PurchaseOrder,
    showsBusiness: Boolean,
    resolveUrl: (String) -> String,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    issuer: ProductCardIssuer? = null,
    productsOnly: Boolean = false,
    opening: Boolean = false,
    onOpenReceipt: ((String) -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val copy = rememberOrderTitleCopy()
    val receipt = order.receiptUrl
    val viewReceipt = stringResource(R.string.orders_view_receipt)
    val business = order.business
    val cardIssuer = issuer ?: business?.let {
        ProductCardIssuer(it.name, it.brand?.icon?.url?.let(resolveUrl), it.brand?.colors?.accent?.value)
    }
    val tags = order.tags
    val session = order.firstSession.takeIf { order.rowKind(productsOnly) == OrderRowKind.Session }
    val dayFormat = remember(zone) { localizedFormatter("MMMEd", zone) }
    val timeFormat = remember(zone) { localizedFormatter("jmm", zone) }

    val title: String
    val meta: String
    if (session != null) {
        title = order.sessionTitle(copy)
        val startAt = session.startAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: order.placedInstant
        val day = startAt?.let(dayFormat::format).orEmpty()
        val time = startAt?.let(timeFormat::format).orEmpty()
        // The day and time first, so a long business name is what truncation eats.
        meta = if (showsBusiness && business != null) {
            stringResource(R.string.orders_session_when_where, day, time, business.name)
        } else {
            stringResource(R.string.orders_session_when, day, time)
        }
    } else {
        title = order.productTitle(copy)
        val date = order.placedInstant?.let { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(zone).format(it) }.orEmpty()
        meta = if (showsBusiness && business != null) stringResource(R.string.orders_placed_at, date, business.name) else date
    }

    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (receipt != null && onOpenReceipt != null) {
                    Modifier.clickable(enabled = !opening, role = Role.Button, onClickLabel = viewReceipt) { onOpenReceipt(receipt) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // One width for every lead, so the text lines up row to row.
        Box(Modifier.width(OrderLeadWidth), contentAlignment = Alignment.Center) {
            if (session != null) {
                // Who runs it — one face; the business's mark rides its corner.
                val person = session.staff.firstNotNullOfOrNull { it.staffMember }?.let { member ->
                    member.name?.full?.let { BookingSummaryPerson(it, member.profileImage?.url?.let(resolveUrl), member.profileImage?.thumbhash) }
                }
                BookingPeopleLead(listOfNotNull(person), cardIssuer?.name.orEmpty(), cardIssuer?.iconUrl)
            } else {
                OrderMedia(order, cardIssuer, resolveUrl)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                title,
                style = SessionsType.rowTitleStrong,
                color = brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotEmpty()) {
                Text(meta, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OrderPaymentMarks(order.paymentMethods(), issuer = cardIssuer)
            // Below the payment, as iPhone has it: the date stays right under the title.
            if (tags.isNotEmpty()) OrderTags(order, tags)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(Money.format(order.total, order.currency), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 1)
            if (opening) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

/** The width every order row's lead takes: a person's photo, or a product's small card. */
private val OrderLeadWidth = 56.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderTags(order: PurchaseOrder, tags: List<OrderTag>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        tags.forEach { tag ->
            when (tag) {
                OrderTag.BalanceDue -> StatusBadge(
                    stringResource(R.string.orders_balance_due, Money.format(order.balanceDue, order.currency)),
                    StatusTone.Warning,
                )
                OrderTag.Pending -> StatusBadge(stringResource(R.string.orders_status_pending), StatusTone.Neutral)
                OrderTag.Cancelled -> StatusBadge(stringResource(R.string.orders_status_cancelled), StatusTone.Neutral)
                OrderTag.AwaitingPickup -> StatusBadge(stringResource(R.string.orders_awaiting_pickup), StatusTone.Neutral)
            }
        }
    }
}

/**
 * A product row's art: the product's small card (its photo cropped in, else its business's brand),
 * as the Purchases list draws what is held; merchandise is its own photo. A service or a fee leads
 * with the business's mark.
 */
@Composable
private fun OrderMedia(order: PurchaseOrder, issuer: ProductCardIssuer?, resolveUrl: (String) -> String) {
    val modifier = Modifier.clearAndSetSemantics {}
    when (val art = order.artwork) {
        is OrderArtwork.Product -> {
            val kind = productCardKind(art.product.typename)
            val photo = art.product.featuredImage?.url?.let(resolveUrl)
            if (kind == ProductCardKind.Other && photo != null) {
                Avatar(photo, initials(art.product.name.orEmpty()), modifier, diameter = 44.dp, thumbHash = art.product.featuredImage.thumbhash, rounded = true)
            } else {
                ProductMiniCard(kind, issuer, modifier, artUrl = photo, size = ProductMiniCardSize.List)
            }
        }
        is OrderArtwork.Activity, OrderArtwork.Business ->
            Avatar(issuer?.iconUrl, initials(issuer?.name.orEmpty()), modifier, diameter = 44.dp, brandFill = true, rounded = true)
    }
}

/**
 * How an order was paid, as small marks set in the caption's own colour: a card's brand glyph and
 * "•••• 4242", a gift card's glyph and its last four, the pass or membership that covered it by
 * name, "In person" for the desk. Read aloud as one sentence ("Paid with Visa ending in 4242").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderPaymentMarks(methods: List<OrderPaymentMethod>, modifier: Modifier = Modifier, issuer: ProductCardIssuer? = null) {
    if (methods.isEmpty()) return
    val ink = LocalBrandTheme.current.surfacePrimaryTextSubdued
    val spoken = orderPaymentSentence(methods)
    FlowRow(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        methods.forEach { method ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                val glyph: ImageVector? = when (method) {
                    is OrderPaymentMethod.Card -> {
                        CardBrandIcon(method.brand, height = 11.dp, tone = CardBrandTone.Mono(ink))
                        null
                    }
                    is OrderPaymentMethod.GiftCard -> Icons.Outlined.CardGiftcard
                    is OrderPaymentMethod.Entitlement -> {
                        // The business's small card, as everywhere a pass or membership stands.
                        ProductMiniCard(method.kind, issuer, size = ProductMiniCardSize.Mark)
                        null
                    }
                    OrderPaymentMethod.InPerson -> Icons.Outlined.Storefront
                }
                glyph?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp)) }
                val text = when (method) {
                    is OrderPaymentMethod.Card -> method.last4?.let(::maskedLastFour)
                    is OrderPaymentMethod.GiftCard -> method.last4?.let(::maskedLastFour)
                    is OrderPaymentMethod.Entitlement -> AnnotatedString(method.name)
                    OrderPaymentMethod.InPerson -> AnnotatedString(stringResource(R.string.orders_in_person_short))
                }
                text?.let {
                    Text(
                        it,
                        style = SessionsType.caption,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // A pass's name may be long: it shares the line, never takes it.
                        modifier = if (method is OrderPaymentMethod.Entitlement) Modifier.widthIn(max = 180.dp) else Modifier,
                    )
                }
            }
        }
    }
}

/**
 * "•••• 4242" as every client sets it: the dots spaced a little apart, a space, then the last
 * four — a card's or a gift card's.
 */
fun maskedLastFour(lastFour: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(letterSpacing = 0.12.em)) { append("••••") }
    append(" ")
    append(lastFour)
}

/** "Paid with Visa ending in 4242 and gift card ending in 1234 · Paid in person": the web's `orderPaymentLabel`. */
@Composable
fun orderPaymentSentence(methods: List<OrderPaymentMethod>): String {
    val copy = rememberOrderTitleCopy()
    val names = methods.mapNotNull { method ->
        when (method) {
            is OrderPaymentMethod.Card ->
                if (method.brand == null || method.last4 == null) {
                    stringResource(R.string.orders_card_unknown)
                } else {
                    stringResource(R.string.orders_card, cardBrandLabel(method.brand), method.last4)
                }
            is OrderPaymentMethod.GiftCard ->
                method.last4?.let { stringResource(R.string.orders_gift_card, it) } ?: stringResource(R.string.orders_gift_card_unknown)
            is OrderPaymentMethod.Entitlement -> method.name
            OrderPaymentMethod.InPerson -> null
        }
    }
    val sentences = buildList {
        if (names.isNotEmpty()) add(stringResource(R.string.orders_paid_with, copy.list(names)))
        if (OrderPaymentMethod.InPerson in methods) add(stringResource(R.string.orders_in_person))
    }
    return sentences.joinToString(" · ")
}

/**
 * A list's search field — Orders (searched on the server) or Purchases (filtered on the phone) —
 * in Material 3's search-bar style: filled with the cards' surface, fully rounded, no outline.
 */
@Composable
fun OrderSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.orders_search),
) {
    val brand = LocalBrandTheme.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = brand.surfacePrimaryTextSubdued) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (value.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.orders_search_clear))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = brand.surfacePrimaryBackground,
            unfocusedContainerColor = brand.surfacePrimaryBackground,
            focusedTextColor = brand.surfacePrimaryText,
            unfocusedTextColor = brand.surfacePrimaryText,
            focusedLeadingIconColor = brand.surfacePrimaryTextSubdued,
            unfocusedLeadingIconColor = brand.surfacePrimaryTextSubdued,
            focusedTrailingIconColor = brand.surfacePrimaryTextSubdued,
            unfocusedTrailingIconColor = brand.surfacePrimaryTextSubdued,
            cursorColor = brand.accent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.fillMaxWidth(),
    )
}

/** One choice in an [OrderFilterChip]'s menu. */
data class OrderFilterOption<T>(val value: T, val label: String, val leading: (@Composable () -> Unit)? = null)

/**
 * One filter under a list's search field: a chip naming the filter ("Type") until something is
 * picked, then the pick ("Bookings"), opening a menu of [options] with a check on the current one.
 * [any] is the option that clears it.
 */
@Composable
fun <T> OrderFilterChip(
    title: String,
    options: List<OrderFilterOption<T>>,
    selected: T,
    any: T,
    onSelect: (T) -> Unit,
) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val picked = options.firstOrNull { it.value == selected }?.takeIf { selected != any }
    Box {
        ScheduleFilterChip(
            title = picked?.label ?: title,
            isOn = picked != null,
            onClick = { open = true },
            showsChevron = true,
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = option.leading,
                    trailingIcon = if (option.value == selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText) }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}

/** The Orders screen's Type choices: Any, Bookings, Products. */
@Composable
fun orderKindOptions(): List<OrderFilterOption<OrderKindFilter>> = listOf(
    OrderFilterOption(OrderKindFilter.Any, stringResource(R.string.orders_filter_any)),
    OrderFilterOption(OrderKindFilter.Bookings, stringResource(R.string.orders_kind_bookings)),
    OrderFilterOption(OrderKindFilter.Products, stringResource(R.string.orders_kind_products)),
)

/** The Purchases screen's Type choices: Any, Passes, Memberships, Gift cards. */
@Composable
fun heldKindOptions(): List<OrderFilterOption<HeldKindFilter>> = listOf(
    OrderFilterOption(HeldKindFilter.Any, stringResource(R.string.orders_filter_any)),
    OrderFilterOption(HeldKindFilter.Passes, stringResource(R.string.orders_kind_passes)),
    OrderFilterOption(HeldKindFilter.Memberships, stringResource(R.string.orders_kind_memberships)),
    OrderFilterOption(HeldKindFilter.GiftCards, stringResource(R.string.orders_kind_gift_cards)),
)

/**
 * A list's search field with its filter chips beneath ([filters], laid out in a row that scrolls
 * sideways when they run long).
 */
@Composable
fun OrderSearchHeader(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.orders_search),
    filters: @Composable RowScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        OrderSearchField(value, onValueChange, placeholder = placeholder)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            content = filters,
        )
    }
}

/**
 * A list's rows in one surface — the grouped list every Sessions screen draws, the iPhone's inset
 * section: one card, a hairline between rows (inset past the lead).
 */
@Composable
fun OrderRowGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SessionsCard(modifier.fillMaxWidth(), padding = 0.dp) {
        Column { content() }
    }
}

/**
 * One row of an [OrderRowGroup] listed lazily (a paged list, one item a row): the group's surface,
 * its top corners rounded on the first row and its bottom corners on the last, so the rows read
 * as one card.
 */
@Composable
fun OrderGroupSegment(isFirst: Boolean, isLast: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    val radius = brand.radii.card
    val shape = RoundedCornerShape(
        topStart = if (isFirst) radius else 0.dp,
        topEnd = if (isFirst) radius else 0.dp,
        bottomStart = if (isLast) radius else 0.dp,
        bottomEnd = if (isLast) radius else 0.dp,
    )
    Column(modifier.fillMaxWidth().clip(shape).background(brand.surfacePrimaryBackground)) { content() }
}

/** The hairline between two rows of an [OrderRowGroup], starting where the text does. */
@Composable
fun OrderRowDivider() {
    HorizontalDivider(
        Modifier.padding(start = Spacing.lg + OrderLeadWidth + Spacing.md),
        color = LocalBrandTheme.current.surfacePrimaryBorder.copy(alpha = 0.5f),
    )
}

/** An order row while it loads: the lead, two lines and the total. */
@Composable
fun OrderSkeletonRow(index: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.width(OrderLeadWidth), contentAlignment = Alignment.Center) { SkeletonView(Modifier.size(ProductMiniCardSize.List.width, ProductMiniCardSize.List.width / 1.586f)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            SkeletonText(listOf(16, 12, 20)[index % 3], SessionsType.rowTitleStrong)
            SkeletonText(listOf(22, 18, 26)[index % 3], SessionsType.caption)
        }
        SkeletonText(6, SessionsType.rowSubtitle)
    }
}

/**
 * A searchable, paged orders list: the first page on [reload] (or ~250 ms after the search
 * changes), the next on [loadMore]. [fetch] runs one page for the search text and a cursor.
 */
@Stable
class OrderListState internal constructor(
    private val scope: CoroutineScope,
    private val fetch: suspend (search: String, after: String?) -> PurchaseOrderConnection,
) {
    var search by mutableStateOf("")
        private set

    /** Null until the first page answers. */
    var orders by mutableStateOf<List<PurchaseOrder>?>(null)
        private set

    /** The first page failed with nothing on screen. */
    var failed by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var hasNextPage by mutableStateOf(false)
        private set
    private var endCursor: String? = null
    private var job: Job? = null

    /** Whether the search is narrowing the list. */
    val searching: Boolean get() = search.isNotBlank()

    fun updateSearch(text: String) {
        if (text == search) return
        search = text
        load(debounce = true)
    }

    fun reload() = load(debounce = false)

    private fun load(debounce: Boolean) {
        job?.cancel()
        job = scope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MS)
            try {
                val page = fetch(search.trim(), null)
                orders = page.nodes
                endCursor = page.pageInfo.endCursor
                hasNextPage = page.pageInfo.hasNextPage
                failed = false
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (orders == null) failed = true
            }
        }
    }

    fun loadMore() {
        val current = orders ?: return
        if (!hasNextPage || loadingMore) return
        loadingMore = true
        scope.launch {
            try {
                val page = fetch(search.trim(), endCursor)
                val known = current.map { it.id }.toSet()
                orders = current + page.nodes.filter { it.id !in known }
                endCursor = page.pageInfo.endCursor
                hasNextPage = page.pageInfo.hasNextPage
            } catch (e: Exception) {
                // The rows already shown stay; scrolling back down tries again.
                e.rethrowIfCancellation()
            } finally {
                loadingMore = false
            }
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}

/** An [OrderListState] for this composition; call [OrderListState.reload] to load it. */
@Composable
fun rememberOrderListState(fetch: suspend (search: String, after: String?) -> PurchaseOrderConnection): OrderListState {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(fetch)
    return remember(scope) { OrderListState(scope) { search, after -> latest(search, after) } }
}
