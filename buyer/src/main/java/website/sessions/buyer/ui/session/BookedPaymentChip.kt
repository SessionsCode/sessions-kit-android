package website.sessions.buyer.ui.session

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.BookedPayment
import website.sessions.buyer.data.BookedPaymentChipLine
import website.sessions.buyer.ui.account.PurchaseSheetFor
import website.sessions.buyer.ui.account.rememberReceiptOpener
import website.sessions.core.model.BookingBill
import website.sessions.core.model.Id
import website.sessions.core.model.SeatAdditionBill
import website.sessions.core.design.ButtonVariant
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import kotlinx.coroutines.launch
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.CardBrandIcon
import website.sessions.core.design.PaymentWalletMark
import website.sessions.core.design.walletHasMark
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.util.Money
import website.sessions.core.util.UiText
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.Peekable
import website.sessions.core.design.ResourceCard
import website.sessions.core.design.resourceCard

/**
 * What a booking just made paid, as the payment card's lines — the web's
 * `bookedPaymentLinesFromRecord`: the pass or membership with what is left on it, or the card and
 * what it was charged. Empty when nothing paid.
 */
@Composable
internal fun landedChipLines(payment: BookedPayment?, currency: String): List<BookedPaymentChipLine> = when (payment) {
    null -> emptyList()
    // The cards read back once it paid, each its brand's tile and "Visa •••• 4242"; one card keeps
    // what the place cost as its amount.
    is BookedPayment.Card -> if (payment.cards.isNotEmpty()) {
        payment.cards.map { card ->
            card.chipLine(Money.format(if (payment.cards.size == 1) payment.amount else card.amount, currency))
        }
    } else {
        listOf(
            BookedPaymentChipLine(
                id = "card",
                method = BookedPaymentChipLine.Method.Card,
                label = UiText.Res(R.string.session_booking_card),
                amount = Money.format(payment.amount, currency),
            ),
        )
    }
    is BookedPayment.Credit -> listOf(
        BookedPaymentChipLine(
            id = "credit",
            method = if (payment.membership) BookedPaymentChipLine.Method.Membership else BookedPaymentChipLine.Method.Pass,
            label = UiText.Raw(payment.name),
            // Its own artwork from the sheet's credit options, so the tile is right before a reload.
            artUrl = payment.artUrl,
            // Opens its purchase sheet, which lists every booking made with it.
            target = payment.entitlementId?.let { BookedPaymentChipLine.Target.Entitlement(it) },
            detail = when (val remaining = payment.remaining) {
                null -> emptyList()
                0 -> listOf(UiText.Raw(stringResource(R.string.booking_confirmation_none_remaining)))
                else -> listOf(UiText.Raw(pluralStringResource(R.plurals.booking_confirmation_remaining, remaining, remaining)))
            },
        ),
    )
}

/**
 * What paid for a booking, as one resource card on the booked step (the surface the place card and
 * the check-in stub share, [website.sessions.core.design.ResourceCard]): each method's mark, its
 * name and what it has left or owes, and the amount tight beside a ⋮ on the first line's trailing
 * edge; the booking's confirmation code once, under the first line (on a split payment, on its own
 * row after the last method, so it never reads as one pass's code); and an inset hairline between a
 * split payment's methods. The ⋮ holds Payment details (the bill, in its own sheet), View receipt
 * and Copy confirmation code (the code under it).
 *
 * Each line opens what paid: a pass or membership its purchase sheet (the account's own, with every
 * booking made with it), a card the order's receipt. The web's `BookedPaymentCard`. Nothing when
 * there is neither a payment nor a code.
 */
@Composable
fun BookedPaymentChip(
    lines: List<BookedPaymentChipLine>,
    code: String?,
    receiptUrl: String?,
    modifier: Modifier = Modifier,
    /** What the order was made of, for the ⋮'s Payment details; null where there is no bill. */
    bill: BookingBill? = null,
    /** An amount in the booking's currency, for the bill. */
    money: (Int) -> String = { it.toString() },
) {
    if (lines.isEmpty() && code == null) return
    // A press and hold shows it whole: the full pass name and the code, large.
    Peekable(preview = { BookedPaymentPeek(lines, code) }, modifier = modifier) {
        BookedPaymentCard(lines, code, receiptUrl, bill, money)
    }
}

@Composable
private fun BookedPaymentCard(
    lines: List<BookedPaymentChipLine>,
    code: String?,
    receiptUrl: String?,
    bill: BookingBill?,
    money: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val receipts = rememberReceiptOpener()
    val eyebrow = stringResource(R.string.booking_confirmation_code_eyebrow)
    val copied = stringResource(R.string.booking_confirmation_code_copied)
    var menuOpen by remember { mutableStateOf(false) }
    var showsDetails by remember { mutableStateOf(false) }
    if (showsDetails && bill != null) {
        BookedPaymentDetailsSheet(bill, lines, receiptUrl, money) { showsDetails = false }
    }
    // The pass or membership a tapped line opens, in the account's own purchase sheet.
    var opening by remember { mutableStateOf<Id?>(null) }
    opening?.let { id -> PurchaseSheetFor(id) { opening = null } }
    // With nothing that paid to name, the code is the card's one line.
    val shown = lines.ifEmpty { listOf(BookedPaymentChipLine(id = "code", method = null, label = UiText.Raw(eyebrow))) }
    val hasMenu = bill != null || receiptUrl != null || code != null
    // A split payment's code belongs to the booking, not to the first method: its own row after the
    // last one.
    val split = lines.size > 1

    Row(
        modifier
            .fillMaxWidth()
            .resourceCard(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(
                    start = ResourceCard.LeadingPadding,
                    end = if (hasMenu) 0.dp else ResourceCard.LeadingPadding,
                    top = ResourceCard.VerticalPadding,
                    bottom = ResourceCard.VerticalPadding,
                ),
        ) {
            shown.forEachIndexed { index, line ->
                if (index > 0) {
                    // Between a split payment's methods: a hairline from the text column, inset past
                    // the marks.
                    PaymentHairline()
                }
                val opens = when (val target = line.target) {
                    is BookedPaymentChipLine.Target.Entitlement -> {
                        val hint = stringResource(R.string.session_booking_payment_open_action, line.label.resolve())
                        Modifier.clickable(onClickLabel = hint) { opening = target.id }
                    }
                    BookedPaymentChipLine.Target.Receipt -> receiptUrl?.let { url ->
                        val hint = stringResource(R.string.session_booking_payment_open_receipt_action)
                        Modifier.clickable(onClickLabel = hint) { receipts.open(url) }
                    }
                    null -> null
                }
                // The mark sits with the line's first row, the height of the leading column, never
                // centred on a two-line line.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .then(opens ?: Modifier)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Box(Modifier.size(ResourceCard.LeadingColumn, ResourceCard.LineHeight), contentAlignment = Alignment.Center) { Tile(line) }
                    // The method and its amount on one line, the amount tight to the trailing edge;
                    // what it has left, and on the first line the booking's code, under the label.
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.heightIn(min = ResourceCard.LineHeight),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            val spoken = line.spokenLabel?.resolve()
                            Text(
                                line.label.resolve(),
                                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                                color = brand.surfacePrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).then(
                                    if (spoken != null) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier,
                                ),
                            )
                            line.amount?.let {
                                Text(it, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryText, maxLines = 1, softWrap = false)
                            }
                            if (lines.isEmpty() && code != null) {
                                // A booking nothing paid for: the code where an amount would be, never
                                // broken or truncated.
                                Text(code, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1, softWrap = false)
                            }
                        }
                        if (line.detail.isNotEmpty()) {
                            Text(
                                line.detail.map { it.resolve() }.joinToString(" · "),
                                style = SessionsType.rowSubtitle,
                                color = brand.surfacePrimaryTextSubdued,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (index == 0 && lines.size == 1 && code != null) {
                            ConfirmationCodeLine(eyebrow, code)
                        }
                    }
                }
            }
            if (split && code != null) {
                // The split payment's code, after the last method and its own hairline, in the text
                // column.
                PaymentHairline()
                ConfirmationCodeLine(eyebrow, code, Modifier.padding(start = ResourceCard.LeadingColumn + Spacing.sm))
            }
        }
        if (hasMenu) {
            // On the first line, as tall as a one-line card and narrow, so the amount sits tight
            // beside it; the button keeps its full 48dp hit area, overhanging the box rather than
            // growing the card.
            Box(Modifier.size(36.dp, ResourceCard.LineHeight + ResourceCard.VerticalPadding * 2), contentAlignment = Alignment.Center) {
                val opening = receiptUrl != null && receipts.opening == receiptUrl
                IconButton(onClick = { menuOpen = true }, enabled = !opening, modifier = Modifier.requiredSize(48.dp)) {
                    if (opening) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = brand.surfacePrimaryTextSubdued)
                    } else {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.session_booking_payment_actions),
                            tint = brand.surfacePrimaryTextSubdued,
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = brand.surfacePrimaryBackground,
                ) {
                    // Payment details first, then the receipt: the web's `PaymentRowMenuItems`.
                    if (bill != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.session_booking_payment_details), color = brand.surfacePrimaryText) },
                            leadingIcon = { Icon(Icons.Outlined.CreditCard, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = {
                                menuOpen = false
                                showsDetails = true
                            },
                        )
                    }
                    receiptUrl?.let { url ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.purchases_orders_view_receipt), color = brand.surfacePrimaryText) },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = {
                                menuOpen = false
                                receipts.open(url)
                            },
                        )
                    }
                    code?.let { value ->
                        DropdownMenuItem(
                            // The code under the item's name, so it can be read off without copying it.
                            text = {
                                Column {
                                    Text(stringResource(R.string.booking_confirmation_code_copy), color = brand.surfacePrimaryText)
                                    Text(value, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                                }
                            },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = {
                                menuOpen = false
                                context.getSystemService(ClipboardManager::class.java)
                                    ?.setPrimaryClip(ClipData.newPlainText(eyebrow, value))
                                toasts.show(copied)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A card tile's width over its height: the card art's 780 × 500. */
private const val CARD_TILE_RATIO = 780f / 500f

/** A line's method: its small card, a blank one for nothing paid yet, else a receipt mark. */
@Composable
private fun Tile(line: BookedPaymentChipLine) {
    val brand = LocalBrandTheme.current
    when (line.method) {
        // Its own card, as the wallet draws it: the artwork when it has one, else the business's mark.
        BookedPaymentChipLine.Method.Pass ->
            ProductMiniCard(ProductCardKind.Pass, currentBusinessIssuer(), artUrl = line.artUrl, size = ProductMiniCardSize.Mark)
        BookedPaymentChipLine.Method.Membership ->
            ProductMiniCard(ProductCardKind.Membership, currentBusinessIssuer(), artUrl = line.artUrl, size = ProductMiniCardSize.Mark)
        // Apple Pay's or Google Pay's own mark, as published, the width of a card's tile (the 32dp
        // column keeps its clear space); else the card as its brand's own little card (the generic
        // card for a brand without art).
        BookedPaymentChipLine.Method.Card ->
            if (walletHasMark(line.cardWallet)) {
                PaymentWalletMark(line.cardWallet, width = 15.dp * CARD_TILE_RATIO)
            } else {
                CardBrandIcon(line.cardBrand, Modifier.clip(RoundedCornerShape(3.dp)), height = 15.dp)
            }
        BookedPaymentChipLine.Method.Later -> Box(
            Modifier
                .size(width = 24.dp, height = 15.dp)
                .border(1.dp, brand.surfacePrimaryBorder, RoundedCornerShape(3.dp)),
        )
        null -> Box(
            Modifier
                .size(ResourceCard.LineHeight)
                .background(brand.accent.copy(alpha = 0.14f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * The business on screen, as a pass or membership card's issuer: its name and icon, so every small
 * card wears the business's own mark (its initials when it has no icon), never a bare glyph.
 */
@Composable
internal fun currentBusinessIssuer(): ProductCardIssuer? =
    LocalBusiness.current.chrome?.let { ProductCardIssuer(it.name, it.iconUrl) }

/** Between a split payment's methods, and before its code: a hairline from the text column, inset past the marks. */
@Composable
private fun PaymentHairline() {
    val brand = LocalBrandTheme.current
    HorizontalDivider(
        Modifier.padding(start = ResourceCard.LeadingColumn + Spacing.sm, top = 6.dp, bottom = 6.dp),
        thickness = Dp.Hairline,
        color = brand.surfacePrimaryText.copy(alpha = 0.1f),
    )
}

/**
 * A reference, not the news: the booking's code once, a step quieter than what paid. The word gives
 * way before the code, which is never cut.
 */
@Composable
private fun ConfirmationCodeLine(eyebrow: String, code: String, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Row(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            eyebrow,
            style = SessionsType.caption,
            color = brand.surfacePrimaryTextSubdued,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(code, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, softWrap = false)
    }
}

/**
 * The booked session's Payment details, opened from the payment card's ⋮: the bill the order was
 * made of (each line before its fee, the subtotal, the booking fee by its name, what came off, each
 * tax by name with its rate, the tip and donation, to the total), then what paid it, the card's own
 * lines, so the payments read as what settled that total, and the receipt under it. The web's
 * account booking page `PaymentSheet` over `buildBookingBill`; iPhone's `BookedPaymentDetailsSheet`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookedPaymentDetailsSheet(
    bill: BookingBill,
    lines: List<BookedPaymentChipLine>,
    receiptUrl: String?,
    money: (Int) -> String,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val receipts = rememberReceiptOpener()
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.session_booking_payment_details)
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        // The header: the X at the start, then the heading, as every sheet has a visible way out
        // (AGENTS.md, "Close where the platform puts it"); the gift card's code sheet's.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.xs).semantics { paneTitle = title },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionsCloseButton(onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } })
            Text(
                title,
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.xs).semantics { heading() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.sm, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            bill.items.forEach { BillLine(it, money, SessionsType.rowTitle) }
            if (bill.showsSubtotal) {
                HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.08f))
                BillLine(bill.subtotal, money, SessionsType.rowSubtitle)
            }
            bill.adjustments.forEach { BillLine(it, money, SessionsType.rowSubtitle) }
            HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.08f))
            BillLine(bill.total, money, SessionsType.rowTitleStrong)
            // What settled the total: each way it was paid, as the payment card lists them.
            lines.forEach { line ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xs)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Box(Modifier.size(ResourceCard.LeadingColumn, ResourceCard.LineHeight), contentAlignment = Alignment.Center) { Tile(line) }
                    Column(Modifier.weight(1f)) {
                        val spoken = line.spokenLabel?.resolve()
                        Text(
                            line.label.resolve(),
                            style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                            color = brand.surfacePrimaryText,
                            modifier = if (spoken != null) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier,
                        )
                        if (line.detail.isNotEmpty()) {
                            Text(line.detail.map { it.resolve() }.joinToString(" · "), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    line.amount?.let {
                        Text(it, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryText, maxLines = 1, softWrap = false)
                    }
                }
            }
            receiptUrl?.let { url ->
                SessionsButton(
                    text = stringResource(R.string.purchases_orders_view_receipt),
                    variant = ButtonVariant.Secondary,
                    loading = receipts.opening == url,
                    onClick = { receipts.open(url) },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
            }
        }
    }
}

/** One row of the bill: its label, with "2 × $45.00" under it, and its amount; a discount in the positive colour. */
@Composable
private fun BillLine(row: SeatAdditionBill.Row, money: (Int) -> String, style: androidx.compose.ui.text.TextStyle) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.label, style = style, color = brand.surfacePrimaryText)
            row.detail?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
        }
        Text(money(row.cents), style = style, color = if (row.cents < 0) brand.positive else brand.surfacePrimaryText, maxLines = 1, softWrap = false)
    }
}

/** The booking's bill as the Payment details sheet draws it, or null where there is none. */
@Composable
fun rememberBookingBill(payment: website.sessions.buyer.data.BookingPayment?, money: (Int) -> String): BookingBill? {
    val orders = payment?.billOrders.orEmpty()
    val quantityFormat = stringResource(R.string.manage_update_money_quantity)
    val taxWithRateFormat = stringResource(R.string.manage_update_money_tax_with_rate)
    val resources = LocalContext.current.resources
    val labels = BookingBill.Labels(
        subtotal = stringResource(R.string.acct_receipt_subtotal),
        total = stringResource(R.string.acct_receipt_total),
        discount = stringResource(R.string.manage_update_money_discount),
        fee = stringResource(R.string.manage_update_money_fee),
        tax = stringResource(R.string.manage_update_money_tax),
        otherTax = stringResource(R.string.manage_update_money_other_tax),
        tip = stringResource(R.string.acct_receipt_tip),
        donation = stringResource(R.string.acct_receipt_donation),
        quantity = { quantity, amount -> String.format(quantityFormat, quantity, amount) },
        ticketCount = { count -> resources.getQuantityString(R.plurals.session_booking_bill_ticket_count, count, count) },
        taxWithRate = { name, rate -> String.format(taxWithRateFormat, name, rate) },
    )
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    // Built on every pass rather than remembered: `money` carries the business's currency, which
    // can arrive after the first composition, and a remembered bill would keep its "2 × $34.00"
    // details in the old one. It is a few rows of arithmetic.
    return BookingBill.of(orders, payment?.sessionId, labels, money) { SeatAdditionBill.formatRate(it, locale) }
}
