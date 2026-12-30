package website.sessions.buyer.ui.account

import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.buyer.data.TestCard
import website.sessions.buyer.ui.checkout.CheckoutPaymentSection
import website.sessions.buyer.ui.checkout.CheckoutTrayBar
import website.sessions.buyer.ui.checkout.AppliedCheckoutCode
import website.sessions.buyer.ui.checkout.CheckoutCodeKind
import website.sessions.buyer.ui.checkout.CheckoutCodeSheet
import website.sessions.buyer.ui.checkout.CheckoutCodes
import website.sessions.core.util.UiText
import website.sessions.core.design.SummaryToggleRow
import website.sessions.core.design.SummaryTrayScaffold
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import website.sessions.core.design.SessionsModalBottomSheet
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import website.sessions.core.design.InlineError
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.Toast
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.model.Id
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.data.BalanceCollectionDto
import website.sessions.buyer.data.BalancePayment
import website.sessions.buyer.data.SettlementPreviewDto
import website.sessions.buyer.data.HeldGiftCard
import website.sessions.buyer.data.heldGiftCardsToTry
import website.sessions.buyer.ui.LocalBusiness

/**
 * "Pay <balance>" for one order, on the receipt and in the outstanding list.
 * It reads the balance first: one that moved or is already settled is said so
 * and reloaded; a business that sells gift cards opens [BalancePaySheet] so a
 * card can take its share, and so does a business in test mode, for the test
 * card that stands in for a card form; otherwise it goes straight to Stripe,
 * whose sheet already shows the amount (a one-line ladder would add a tap for
 * nothing).
 */
@Composable
fun BalancePayButton(
    payment: BalancePayment,
    purchaseId: Id,
    amountCents: Int,
    currency: String,
    publishableKey: String?,
    onChanged: () -> Unit,
    fullWidth: Boolean = true,
    enabled: Boolean = true,
    onBusyChange: (Boolean) -> Unit = {},
    /** The business the order is owed to, when known: the gift cards held there are offered. */
    businessId: Id? = null,
) {
    val container = Deps.current
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<BalanceCollectionDto?>(null) }

    fun setBusy(value: Boolean) {
        busy = value
        onBusyChange(value)
    }
    fun report(outcome: BalancePayment.Outcome) {
        val (notice, changed) = balanceNotice(outcome, context)
        notice?.let { toasts.show(it.message, tone = if (it.critical) Toast.Tone.Critical else Toast.Tone.Positive) }
        if (changed) onChanged()
    }

    SessionsButton(
        if (payment.isAwaitingConfirmation(purchaseId)) stringResource(R.string.acct_balance_check_payment)
        else stringResource(R.string.acct_balance_pay, formatMoney(amountCents, currency)),
        fullWidth = fullWidth,
        loading = busy,
        enabled = enabled && !busy,
        onClick = {
            scope.launch {
                setBusy(true)
                try {
                    if (payment.isAwaitingConfirmation(purchaseId)) {
                        report(payment.pay(purchaseId, publishableKey))
                        return@launch
                    }
                    val collection = try {
                        container.account.balanceCollection(purchaseId)
                    } catch (e: Exception) {
                        e.rethrowIfCancellation()
                        null
                    }
                    when {
                        collection == null -> report(BalancePayment.Outcome.Failed(null))
                        collection.status != "due" ->
                            report(BalancePayment.Outcome.Settled(collection.businessName, alreadySettled = true))
                        collection.amountCents != amountCents ->
                            report(BalancePayment.Outcome.AmountChanged(collection.amountCents, collection.currency))
                        collection.businessSellsGiftCards ||
                            TestCard.isTestMode(collection.stripePublishableKey ?: publishableKey) -> sheet = collection
                        else -> report(payment.pay(purchaseId, publishableKey, expectedCents = amountCents))
                    }
                } finally {
                    setBusy(false)
                }
            }
        },
    )

    sheet?.let { collection ->
        BalancePaySheet(
            payment = payment,
            purchaseId = purchaseId,
            initial = collection,
            publishableKey = publishableKey,
            businessId = businessId ?: LocalBusiness.current.chrome?.id,
            onDismiss = { sheet = null },
            onFinished = { outcome ->
                sheet = null
                report(outcome)
            },
        )
    }
}

/**
 * The notice a payment's [outcome] shows, and whether the order changed (so
 * what shows it reloads). Never "failed" once Stripe took the money.
 */
fun balanceNotice(outcome: BalancePayment.Outcome, context: Context): Pair<AccountNotice?, Boolean> = when (outcome) {
    is BalancePayment.Outcome.Settled -> AccountNotice(
        if (outcome.alreadySettled) context.getString(R.string.acct_balance_settled)
        else context.getString(R.string.acct_balance_paid_body, outcome.businessName),
    ) to true
    BalancePayment.Outcome.Confirming -> AccountNotice(context.getString(R.string.acct_balance_confirming)) to true
    is BalancePayment.Outcome.Refused ->
        AccountNotice(outcome.message ?: context.getString(R.string.acct_balance_failed), critical = true) to true
    is BalancePayment.Outcome.Failed ->
        AccountNotice(outcome.message ?: context.getString(R.string.acct_balance_failed), critical = true) to false
    is BalancePayment.Outcome.AmountChanged -> AccountNotice(
        context.getString(R.string.commerce_balance_amountChanged, formatMoney(outcome.amountCents, outcome.currency)),
        critical = true,
    ) to true
    BalancePayment.Outcome.Canceled -> null to false
}

/**
 * "Pay balance": what's owed, a gift card's share once one is applied, and the
 * total a card is charged — the web pay page's ladder and gift-card field. A
 * card that covers it all settles the order with no Stripe sheet at all.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BalancePaySheet(
    payment: BalancePayment,
    purchaseId: Id,
    initial: BalanceCollectionDto,
    publishableKey: String?,
    businessId: Id?,
    onDismiss: () -> Unit,
    onFinished: (BalancePayment.Outcome) -> Unit,
) {
    val container = Deps.current
    val context = LocalContext.current
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    var collection by remember { mutableStateOf(initial) }
    var applied by remember { mutableStateOf<SettlementPreviewDto?>(null) }
    // The gift card's sheet, from its pill; and why an applied card stopped applying at Pay.
    var codeSheet by remember { mutableStateOf(false) }
    /** The held gift card is being tried for the buyer: the pill waits for it. */
    var applying by remember { mutableStateOf(false) }
    var codeError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var paying by remember { mutableStateOf(false) }
    var testCard by rememberSaveable { mutableStateOf(TestCard.Success) }
    /** The balance's lines, risen from the bar's total. */
    var showsSummary by remember { mutableStateOf(false) }
    /** The gift cards the buyer holds, so an applied one reads by its last four. */
    var heldGiftCards by remember { mutableStateOf<List<HeldGiftCard>>(emptyList()) }
    /** The buyer took the held gift card applied for them off: it isn't put back. */
    var heldGiftCardRemoved by remember { mutableStateOf(false) }
    val presentingPayment by payment.isPresentingPayment.collectAsState()

    val currency = collection.currency
    val balance = applied?.balanceCents ?: collection.amountCents
    val credit = applied?.giftCardCreditCents ?: 0
    val due = applied?.amountDueCents ?: balance
    val coversAll = applied?.coversFullBalance == true
    val failed = stringResource(R.string.acct_balance_failed)

    /**
     * Prices [candidate] against the balance: it sticks once the server credits it. Null when it
     * took, else why not.
     */
    suspend fun tryCode(candidate: String): UiText? = try {
        val preview = container.account.balanceSettlementPreview(purchaseId, candidate)
        when {
            preview == null -> UiText.Raw(failed)
            preview.errors.isNotEmpty() -> UiText.Raw(preview.errors.first().message)
            preview.giftCardCode == null -> UiText.Res(R.string.checkout_gift_card_invalid)
            else -> {
                applied = preview
                codeError = null
                null
            }
        }
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        UiText.Raw(e.accountMessage(failed))
    }

    // A gift card the buyer holds here pays the balance first, applied for them through the same
    // preview a typed code goes through, so the gift card line shows its share. Each card is tried
    // once and the first the server takes stays; one the buyer removes isn't applied again.
    LaunchedEffect(Unit) {
        if (!collection.businessSellsGiftCards) return@LaunchedEffect
        val cards = container.account.heldGiftCards(businessId)
        heldGiftCards = cards
        val candidates = heldGiftCardsToTry(cards, collection.amountCents)
        if (candidates.isEmpty()) return@LaunchedEffect
        applying = true
        try {
            for (card in candidates) {
                if (heldGiftCardRemoved || applied != null || paying) break
                val preview = try {
                    container.account.balanceSettlementPreview(purchaseId, card.code)
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    null
                }
                if (preview != null && preview.errors.isEmpty() && preview.giftCardCode != null) {
                    if (!heldGiftCardRemoved && applied == null) applied = preview
                    break
                }
            }
        } finally {
            applying = false
        }
    }

    fun payNow() {
        scope.launch {
            paying = true
            error = null
            codeError = null
            val outcome = payment.pay(
                purchaseId,
                publishableKey,
                expectedCents = collection.amountCents,
                giftCardCode = applied?.giftCardCode,
                expectedChargeCents = due,
                testCard = testCard,
            )
            when (outcome) {
                is BalancePayment.Outcome.AmountChanged -> {
                    // Re-read what's owed now and re-price it, keeping the card if it still applies.
                    runCatching { container.account.balanceCollection(purchaseId) }.getOrNull()?.let { collection = it }
                    applied = applied?.giftCardCode?.let { appliedCode ->
                        runCatching { container.account.balanceSettlementPreview(purchaseId, appliedCode) }
                            .getOrNull()
                            ?.takeIf { it.errors.isEmpty() && it.giftCardCode != null }
                    }
                    error = context.getString(
                        R.string.commerce_balance_amountChanged,
                        formatMoney(outcome.amountCents, outcome.currency),
                    )
                }
                is BalancePayment.Outcome.Failed ->
                    if (outcome.field == "giftCardCode") {
                        // The card no longer applies: back to the plain ladder, the pill back, and why.
                        applied = null
                        codeError = outcome.message ?: failed
                    } else {
                        error = outcome.message ?: failed
                    }
                BalancePayment.Outcome.Canceled -> Unit
                else -> onFinished(outcome)
            }
            paying = false
        }
    }

    if (codeSheet) {
        CheckoutCodeSheet(
            kind = CheckoutCodeKind.GiftCard,
            onDismiss = { codeSheet = false },
            onApply = { candidate -> tryCode(candidate) },
            businessName = collection.businessName,
            // The business's mark when the sheet is opened inside it; its initials otherwise.
            businessIconUrl = LocalBusiness.current.chrome?.takeIf { it.name == collection.businessName }?.iconUrl,
        )
    }

    SessionsModalBottomSheet(
        onDismissRequest = { if (!paying) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        // A refusal is said in the sheet under the lines: put them away so the buyer reads it.
        LaunchedEffect(error) { if (error != null) showsSummary = false }
        // Paying: the progress line runs — never while Stripe's own sheet stands over it.
        val busy = paying && !presentingPayment
        val giftCardLabel = stringResource(R.string.commerce_balance_giftCard)
        // Every checkout's bar: what is left to pay on one line over a full-width Pay, raising the
        // balance's lines as a tray.
        SummaryTrayScaffold(
            open = showsSummary,
            onOpenChange = { showsSummary = it },
            trayLabel = stringResource(R.string.session_booking_order_summary),
            busy = busy,
            surface = brand.surfacePrimaryBackground,
            // No size animation of its own: the bar growing into the summary is already eased.
            modifier = Modifier.fillMaxWidth(),
            tray = {
                // Outstanding balance and the gift card's share. What is left to pay is the bar's,
                // right under it: never said twice.
                SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                    Column {
                        LadderLine(stringResource(R.string.commerce_balance_outstanding), formatMoney(balance, currency), strong = credit == 0)
                        if (credit > 0) {
                            LadderLine(giftCardLabel, "−${formatMoney(credit, currency)}")
                        }
                    }
                }
            },
            bar = {
                CheckoutTrayBar(open = showsSummary, busy = busy, surface = brand.surfacePrimaryBackground) {
                    SummaryToggleRow(
                        label = stringResource(R.string.commerce_balance_total),
                        open = showsSummary,
                        onToggle = { showsSummary = !showsSummary },
                        onClickLabel = stringResource(R.string.session_booking_order_summary),
                        // A gift card's share, said where the amount is, so the figure explains itself.
                        detail = if (credit > 0) "$giftCardLabel −${formatMoney(credit, currency)}" else null,
                    )
                    // The amount is the button's, "Pay | $40.00", never the bar's. The lines stay up
                    // while it is paid, the progress line running along their top.
                    SessionsButton(
                        if (coversAll) stringResource(R.string.commerce_balance_settleWithGiftCard)
                        else stringResource(R.string.product_card_checkout_pay),
                        trailing = if (coversAll) null else formatMoney(due, currency),
                        loading = paying,
                        enabled = !paying,
                        onClick = { payNow() },
                    )
                }
            },
        ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(stringResource(R.string.commerce_balance_sheetTitle), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)

            // A sheet opened for the test cards alone has no gift card to offer. Otherwise the Gift
            // card pill opens its sheet, and an applied card shows what it takes off, removable.
            if (collection.businessSellsGiftCards) {
                Column {
                    CheckoutCodes(
                        discount = null,
                        giftCard = applied?.giftCardCode?.let { AppliedCheckoutCode(CheckoutCodeKind.GiftCard, it, credit) },
                        offersDiscount = false,
                        offersGiftCard = true,
                        currency = currency,
                        enabled = !paying && !applying,
                        onAdd = { codeSheet = true },
                        // Removing the held card the sheet applied keeps it off.
                        onRemove = { applied = null; codeError = null; heldGiftCardRemoved = true },
                    )
                    InlineError(codeError)
                }
            }

            AnimatedVisibility(!coversAll && due > 0) {
                CheckoutPaymentSection(
                    testMode = TestCard.isTestMode(collection.stripePublishableKey ?: publishableKey),
                    testCard = testCard,
                    onTestCardChange = { testCard = it },
                    enabled = !paying,
                )
            }

            AnimatedVisibility(coversAll) {
                Text(stringResource(R.string.commerce_balance_coversAll), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }

            InlineError(error)
        }
        }
    }
}

@Composable
private fun LadderLine(label: String, value: String, strong: Boolean = false) {
    val brand = LocalBrandTheme.current
    val style = if (strong) SessionsType.rowTitleStrong else SessionsType.rowSubtitle
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
        Text(label, style = style, color = if (strong) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Spacing.sm))
        Text(value, style = style, color = brand.surfacePrimaryText)
    }
}
