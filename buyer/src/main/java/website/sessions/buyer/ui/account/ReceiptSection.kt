package website.sessions.buyer.ui.account

import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.Money
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.app.AppContainer
import website.sessions.buyer.app.Deps
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.Toast
import website.sessions.core.design.SectionHeader
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Spacing
import website.sessions.core.design.spelledOutCode
import website.sessions.core.model.Id
import website.sessions.buyer.data.BalancePayment
import website.sessions.buyer.data.OutstandingOrderDto
import website.sessions.buyer.data.Receipt
import website.sessions.buyer.data.ReceiptOrderDto
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.StripeCheckout
import website.sessions.buyer.data.TestCard
import java.text.NumberFormat
import java.util.Currency

/**
 * [BalancePayment] over this app's repository and Stripe sheet, remembering
 * Stripe-confirmed purchases in SharedPreferences.
 */
fun balancePayment(container: AppContainer, context: Context, checkout: StripeCheckout, merchantName: String) =
    BalancePayment(
        object : BalancePayment.Steps {
            override suspend fun collection(purchaseId: Id) = container.account.balanceCollection(purchaseId)
            override suspend fun collect(purchaseId: Id, giftCardCode: String?) =
                container.account.collectBalance(purchaseId, giftCardCode)
            override suspend fun present(clientSecret: String, publishableKey: String, stripeAccountId: String?, testCard: TestCard) =
                when (val outcome = checkout.awaitPayment(clientSecret, publishableKey, merchantName, stripeAccountId, testCard)) {
                    is CheckoutOutcome.Completed -> BalancePayment.PaymentSheetResult.Completed
                    is CheckoutOutcome.Canceled -> BalancePayment.PaymentSheetResult.Canceled
                    is CheckoutOutcome.Failed -> BalancePayment.PaymentSheetResult.Failed(outcome.message)
                }
            override suspend fun complete(purchaseId: Id) = container.account.completeBalance(purchaseId)
        },
        BalancePayment.PreferencesConfirmedStore(context, container.build.storagePrefix),
    )

/**
 * A receipt or balance amount: always two places ("$50.00"), as iPhone's
 * `PurchaseReceiptSection.money` and the web's receipt show it, and as
 * `Money.Precision.Cents` says every buyer-facing price is.
 */
fun formatMoney(cents: Int, currency: String): String = Money.format(cents, currency)

/**
 * The receipt for the order behind entitlement [entitlementId]: lines,
 * discount, tax, tip, total, how it was paid and — when something is still
 * owed — the way to pay it. `PurchaseReceiptSection` on iOS.
 */
@Composable
fun ReceiptSection(
    entitlementId: Id,
    checkout: StripeCheckout,
    merchantName: String,
) {
    val toasts = LocalToastCenter.current
    val onNotice: (AccountNotice) -> Unit = {
        toasts.show(it.message, tone = if (it.critical) Toast.Tone.Critical else Toast.Tone.Positive)
    }
    val container = Deps.current
    val context = LocalContext.current
    val brand = LocalBrandTheme.current
    val payment = remember(checkout, merchantName) { balancePayment(container, context, checkout, merchantName) }
    // The receipt kept from the last visit draws at once; the fresh one follows.
    val kept = remember(entitlementId) { fromResponseCache { container.account.receipt(entitlementId) } }
    var receipt by remember { mutableStateOf(kept) }
    var loading by remember { mutableStateOf(kept == null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        val fresh = runCatching { cachingResponses { container.account.receipt(entitlementId) } }.getOrNull()
        if (fresh != null || receipt == null) receipt = fresh
        loading = false
    }

    if (loading) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SkeletonText(8, SessionsType.sectionTitle)
            AccountSkeletonList(4)
        }
        return
    }
    val shown = receipt ?: return
    val order = shown.order
    val money = { cents: Int -> formatMoney(cents, order.currency) }

    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(stringResource(R.string.acct_receipt_heading))
        AccountDates.parse(order.placedAt)?.let {
            Text(stringResource(R.string.acct_receipt_purchased_on, AccountDates.mediumDate(it)), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                order.items.forEach { item ->
                    ReceiptLine(
                        when {
                            (item.price?.quantityStep ?: 1) > 1 -> stringResource(R.string.acct_receipt_ticket_set, item.quantity.toString(), item.name)
                            item.quantity > 1 -> stringResource(R.string.acct_receipt_quantity, item.name, item.quantity.toString())
                            else -> item.name
                        },
                        money(item.totalAmount),
                    )
                }
                Divider()
                ReceiptLine(stringResource(R.string.acct_receipt_subtotal), money(order.subtotal), subdued = true)
                if (order.discountTotal > 0) ReceiptLine(stringResource(R.string.acct_receipt_discount), "−${money(order.discountTotal)}", subdued = true)
                if (order.taxTotal > 0) ReceiptLine(stringResource(R.string.acct_receipt_tax), money(order.taxTotal), subdued = true)
                if (order.tipTotal > 0) ReceiptLine(stringResource(R.string.acct_receipt_tip), money(order.tipTotal), subdued = true)
                if (order.donationTotal > 0) ReceiptLine(stringResource(R.string.acct_receipt_donation), money(order.donationTotal), subdued = true)
                ReceiptLine(
                    stringResource(R.string.acct_receipt_total),
                    if (order.total == 0) stringResource(R.string.acct_receipt_free) else money(order.total),
                    strong = true,
                )
                val paid = order.fundings.filter { it.source != "waived" && it.source != "released" }
                if (paid.isNotEmpty()) {
                    Divider()
                    paid.forEach { ReceiptLine(method(it), money(it.amount), subdued = true) }
                }
                if (order.balanceDue > 0) {
                    Divider()
                    ReceiptLine(stringResource(R.string.acct_receipt_balance), money(order.balanceDue), strong = true, critical = true)
                }
                Divider()
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    val label = stringResource(R.string.acct_receipt_confirmation)
                    // Read as one stop, the code a character at a time ("E 0 Y 5 - Z M 3 S"), as the gift card
                    // code's row and ConfirmationCodeChip read theirs — never as a word.
                    val spelled = remember(order.confirmationCode) { spelledOutCode(order.confirmationCode) }
                    Row(
                        Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "$label, $spelled" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
                        Text(order.confirmationCode, style = SessionsType.rowSubtitle.copy(fontFamily = FontFamily.Monospace), color = brand.surfacePrimaryText)
                    }
                    val copied = stringResource(R.string.acct_common_copied)
                    IconButton(onClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("code", order.confirmationCode))
                        onNotice(AccountNotice(copied))
                    }) {
                        // The sheet's other copy buttons (a gift card's GiftCardCodeRow above it): one glyph, one size.
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.booking_confirmation_code_copy),
                            tint = brand.accentText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        if (order.balanceDue > 0) {
            BalancePayButton(
                payment = payment,
                purchaseId = order.id,
                amountCents = order.balanceDue,
                currency = order.currency,
                publishableKey = shown.publishableKey,
                onChanged = { attempt++ },
            )
            Text(stringResource(R.string.acct_balance_tax_note), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(Modifier.padding(horizontal = Spacing.md), color = LocalBrandTheme.current.surfacePrimaryBorder.copy(alpha = 0.4f))
}

@Composable
private fun ReceiptLine(label: String, value: String, subdued: Boolean = false, strong: Boolean = false, critical: Boolean = false) {
    val brand = LocalBrandTheme.current
    val style = if (strong) SessionsType.rowTitleStrong else SessionsType.rowSubtitle
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
        Text(label, style = style, color = if (subdued) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Spacing.sm))
        Text(value, style = style, color = when {
            critical -> brand.critical
            subdued -> brand.surfacePrimaryTextSubdued
            else -> brand.surfacePrimaryText
        })
    }
}

@Composable
private fun method(funding: ReceiptOrderDto.Funding): String = when (funding.source) {
    "giftCard" -> listOfNotNull(
        stringResource(R.string.acct_receipt_gift_card),
        funding.giftCard?.giftCardCode?.takeLast(4)?.let { "•••• $it" },
    ).joinToString(" ")
    "external" -> stringResource(R.string.acct_receipt_in_person)
    else -> {
        val brand = funding.payment?.card?.brand?.replaceFirstChar { it.uppercase() } ?: stringResource(R.string.acct_receipt_card)
        funding.payment?.card?.last4?.let { "$brand •••• $it" } ?: brand
    }
}

/** Orders still owing something, each with its own Pay. Renders nothing when nothing is owed. */
@Composable
fun OutstandingBalancesSection(
    businessId: Id?,
    checkout: StripeCheckout,
    merchantName: String,
) {
    val container = Deps.current
    val context = LocalContext.current
    val brand = LocalBrandTheme.current
    val payment = remember(checkout, merchantName) { balancePayment(container, context, checkout, merchantName) }
    // Never drawn from a kept answer, as on iPhone: a balance paid since
    // would come back with a Pay button until the refresh landed.
    var orders by remember(businessId) { mutableStateOf(emptyList<OutstandingOrderDto>()) }
    var paying by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(businessId, attempt) {
        runCatching { container.account.outstandingOrders(businessId) }.onSuccess { orders = it }
    }
    if (orders.isEmpty()) return
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(stringResource(R.string.acct_balance_heading))
        AccountCardList(orders, key = { it.id.raw }) { order ->
            val placed = AccountDates.parse(order.placedAt)?.let(AccountDates::mediumDate).orEmpty()
            val title = order.items.firstOrNull()?.name ?: stringResource(R.string.acct_balance_order_description, placed)
            val amount = formatMoney(order.balanceDue, order.currency)
            Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Error, contentDescription = null, tint = brand.critical)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    Text(stringResource(R.string.acct_balance_due, amount), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
                Box {
                    BalancePayButton(
                        payment = payment,
                        purchaseId = order.id,
                        amountCents = order.balanceDue,
                        currency = order.currency,
                        publishableKey = null,
                        onChanged = { attempt++ },
                        fullWidth = false,
                        enabled = paying == null || paying == order.id.raw,
                        onBusyChange = { busy -> paying = if (busy) order.id.raw else null },
                        businessId = order.owedBusinessId,
                    )
                }
            }
        }
    }
}
