package website.sessions.buyer.ui.products

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.onPlaced
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import website.sessions.core.design.rememberReduceMotion
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsIcons
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.SheetDragHandle
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.buyer.ui.session.rememberSessionScrollEffects
import website.sessions.buyer.ui.session.SessionCoverBarHeight
import website.sessions.buyer.ui.session.SessionHeadingFadeSpan
import website.sessions.buyer.ui.session.SessionPhotoBand
import website.sessions.buyer.ui.session.coverWordsScrollFade
import website.sessions.buyer.ui.session.SessionPageBar
import website.sessions.buyer.ui.session.SessionBarPill
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.ProductCardStage
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.vocabulary.LocalVocabulary
import website.sessions.core.vocabulary.vocabularyText
import androidx.compose.runtime.saveable.rememberSaveable
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SummaryToggleRow
import website.sessions.core.design.SummaryTrayScaffold
import website.sessions.core.design.priceLineText
import website.sessions.buyer.data.shopPrice
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.PinnedActionBar
import website.sessions.buyer.ui.ProductHeroHeight
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import website.sessions.buyer.ui.home.blocks.MarkdownText
import website.sessions.buyer.ui.home.blocks.period
import website.sessions.buyer.data.billingCycleOf
import website.sessions.buyer.data.shopCommitmentTerm
import website.sessions.core.vocabulary.vocabularyText
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import website.sessions.core.util.rethrowIfCancellation
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import website.sessions.buyer.data.checkoutTaxRows
import website.sessions.buyer.data.GiftRecipient
import website.sessions.buyer.data.Gifting
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.checkout.GuestBuyerForm
import website.sessions.buyer.ui.checkout.GuestAccountOfferCard
import website.sessions.buyer.ui.checkout.GuestAccountOfferKind
import website.sessions.buyer.app.CompletedGuest
import website.sessions.buyer.data.GuestCheckoutPolicy
import website.sessions.buyer.data.ProductCheckoutGate
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.buyer.data.GuestBuyer
import website.sessions.core.design.InlineError
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.util.Money
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.toUiText
import website.sessions.buyer.data.CheckoutResult
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.ProductKind
import website.sessions.buyer.data.ProductCheckout
import website.sessions.buyer.data.ProductPreview
import website.sessions.buyer.data.ProductPurchaseRequest
import website.sessions.buyer.data.productCheckoutApi
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.buyer.ui.checkout.rememberStripeCheckout
import website.sessions.buyer.ui.checkout.CheckoutPaymentSection
import website.sessions.buyer.ui.checkout.CardPaymentDetails
import website.sessions.buyer.data.HeldGiftCard
import website.sessions.buyer.ui.sessions.PayOption
import website.sessions.buyer.ui.sessions.PayWithList
import website.sessions.buyer.data.TestCard

/**
 * One [Product], as two stacked sheets, as iPhone's and the web's are. The product's sheet opens
 * on its hero edge to edge (the card on its lit stage, or a good's photo), the name under it, then
 * the price, the description and what it includes; a bar along its top holds the X and takes the
 * name over as it scrolls under. Buy (Subscribe) stacks the checkout's own sheet over it: the
 * purchase-page blocks (contract, signature, acknowledgement, form fields), codes, how it pays and
 * the recurring consent, with the total and Pay pinned. Pay routes through [purchaseProduct] and,
 * when a payment intent comes back, the Stripe PaymentSheet and [completeCheckout]. Bought, the
 * checkout slides away onto the product, which shows the purchase.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductDetailSheet(
    product: Product,
    onDismiss: () -> Unit,
    /** Whether a signed-out viewer can buy this as a guest. */
    guestCheckout: GuestCheckoutPolicy = GuestCheckoutPolicy.Disabled,
    /** Opens straight onto the checkout, stacked over the details: a storefront row's Buy pill. */
    startsAtCheckout: Boolean = false,
    /** Takes a buyer from the bought view to the schedule ("Book a class"). */
    onBook: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val container = Deps.current
    val session = container.session
    val repo = container.repository
    val phase by session.phase.collectAsState()
    val chrome = LocalBusiness.current.chrome
    val user = (phase as? AppPhase.SignedIn)?.user

    val checkout = rememberStripeCheckout()
    val scope = rememberCoroutineScope()
    val events = website.sessions.buyer.app.LocalBuyerEvents.current

    val isMembership = product.kind == ProductKind.Membership
    // Nothing to buy: none left, or an intro offer the viewer has bought past. The sheet still
    // shows the product; the pinned bar says which instead of offering Buy.
    val unavailable = product.soldOut || product.firstTimeOnly

    var consent by remember { mutableStateOf(false) }
    // The test card Buy pays with at a business in test mode (every demo business).
    var testCard by rememberSaveable { mutableStateOf(TestCard.Success) }
    // A membership's minimum commitment ("4 months"): its default agreement names it, and the
    // price says "Minimum 4 months" under it, as the price board does.
    val shopCopy = rememberShopBoardCopy()
    val minimumTerm = remember(product, shopCopy) {
        if (product.kind != ProductKind.Membership) {
            null
        } else {
            shopCommitmentTerm(product.minimumBillingIntervals, billingCycleOf(product.billingInterval, product.billingCount), shopCopy)
        }
    }
    val initialBlocks = rememberPurchaseBlockAnswers(product.purchaseBlocks, minimumTerm)
    var allBlocks by remember(initialBlocks) { mutableStateOf(initialBlocks) }
    // What's typed in the code fields; nothing is sent until the preview
    // accepts it.
    var discountCode by remember { mutableStateOf("") }
    var giftCardCode by remember { mutableStateOf("") }
    var appliedDiscountCode by remember { mutableStateOf<String?>(null) }
    var appliedGiftCardCode by remember { mutableStateOf<String?>(null) }
    var discountCodeError by remember { mutableStateOf<UiText?>(null) }
    var giftCardCodeError by remember { mutableStateOf<UiText?>(null) }
    var applyingCode by remember { mutableStateOf(false) }
    /** The server's price for the basket; null until the first preview lands. */
    var preview by remember { mutableStateOf<ProductPreview?>(null) }
    /** A preview has run to the end, priced or not: a failed one leaves [preview] null for good. */
    var previewSettled by remember { mutableStateOf(false) }
    // Remembers a purchase Stripe charged but `completePurchase` didn't
    // fulfil, so Buy completes it instead of charging again.
    val purchaseFlow = remember(product.id) { ProductCheckout(repo.productCheckoutApi()) }
    val currency = chrome?.currency ?: "CAD"
    var working by remember { mutableStateOf(false) }
    /** The server's message or a localized fallback — never an exception's own text. */
    var error by remember { mutableStateOf<UiText?>(null) }
    var success by remember { mutableStateOf(false) }
    var guest by remember { mutableStateOf(GuestBuyer.from(guestCheckout)) }
    /** Buying as a guest: signed out, and this product and business allow it. */
    val asGuest = user == null && guest != null
    // The sheet opens for anyone; a viewer who needs an account is asked to
    // sign in by Buy, and the fields to fill in wait for that account.
    val gate = ProductCheckoutGate.resolve(isSignedIn = user != null, guestCheckout = guestCheckout)
    val needsSignIn = gate == ProductCheckoutGate.SignIn
    // The challenge token is single use: a purchase that didn't complete
    // needs a fresh one for the next attempt.
    val spendChallenge = { if (asGuest) guest = guest?.resetChallenge() }

    // Gifting, as on the web: a guest can't be the gifter, and a gift card
    // opens on "As a gift" when gifting is optional.
    val showsGiftChoice = user != null && product.gifting == Gifting.Optional
    var isGift by remember(product, user != null) {
        mutableStateOf(
            user != null && (product.gifting == Gifting.Required ||
                (product.kind == ProductKind.GiftCard && product.gifting == Gifting.Optional)),
        )
    }
    // A membership bought as a gift is one prepaid period, as on the web: no
    // renewal to consent to, so neither the switch nor the consent block.
    val givenAway = isMembership && isGift
    val blocks = if (givenAway) allBlocks.withoutRenewalTerms() else allBlocks
    val needsConsent = product.requiresRecurringConsent && !givenAway
    // A required acknowledgement is the membership's billing consent (the
    // default blocks carry one), so the switch below steps aside for it.
    val blocksCarryConsent = blocks.carriesRecurringConsent
    var recipientName by remember { mutableStateOf("") }
    var recipientEmail by remember { mutableStateOf("") }
    var giftMessage by remember { mutableStateOf("") }
    // "Schedule": the local date and time the gift email goes out.
    var giftScheduled by remember { mutableStateOf(false) }
    var giftSendAt by remember { mutableStateOf<LocalDateTime?>(null) }
    val giftSendInstant = giftSendAt?.takeIf { giftScheduled }?.let { GiftSchedule.instant(it) }
    // Optional: the buyer's name on the alias boards of the challenges this
    // signs them up for. A gift signs nobody up, so it's not offered there.
    var leaderboardAlias by remember(product) { mutableStateOf("") }
    val aliasBoards = product.challenges.filter { it.asksForAlias }
    val showsLeaderboardAlias = aliasBoards.isNotEmpty() && !isGift
    val giftComplete = recipientName.isNotBlank() && recipientEmail.trim().contains("@")
    // Gift cards take no discount or gift-card code, and nor does an intro
    // offer this buyer can't buy (there's nothing to apply one to).
    val showsCodes = product.kind != ProductKind.GiftCard && !product.firstTimeOnly

    // A gift card the buyer holds here, read for whoever is signed in: the best of them leads the
    // ways to pay, as on a session's checkout, and is chosen until the buyer picks their card or
    // types a gift card code (one order spends one gift card).
    var heldGiftCards by remember { mutableStateOf<List<HeldGiftCard>>(emptyList()) }
    LaunchedEffect(user?.id, chrome?.id) {
        val business = chrome?.id
        heldGiftCards = if (user != null && business != null) repo.heldGiftCards(business) else emptyList()
    }
    /** The buyer's pick: true pays with the held gift card, false with their card; null until they pick. */
    var heldGiftCardChosen by remember(product.id) { mutableStateOf<Boolean?>(null) }
    // Sized against the total before any gift card: what's due drops once it pays, and mustn't take it away.
    val totalBeforeGiftCard = preview?.total ?: product.effectivePriceSubunits
    // Never on a gift card (one never pays for another) or an intro offer, as the codes aren't.
    val heldGiftCard = if (user != null && showsCodes && !unavailable && totalBeforeGiftCard > 0) {
        HeldGiftCard.preferred(heldGiftCards, totalBeforeGiftCard)
    } else {
        null
    }
    val paysWithHeldGiftCard = heldGiftCard != null && (heldGiftCardChosen ?: (appliedGiftCardCode == null))
    /** The gift card code the order spends: the typed one, or the held card's while it pays. */
    val checkoutGiftCardCode = appliedGiftCardCode ?: heldGiftCard?.code?.takeIf { paysWithHeldGiftCard }

    /** The basket as checkout and the preview both take it. */
    fun request(discount: String?, giftCard: String?, forSubmit: Boolean) = ProductPurchaseRequest(
        productId = product.id,
        discountCode = if (showsCodes) discount else null,
        giftCardCode = if (showsCodes) giftCard else null,
        recurringConsentAccepted = blocks.recurringConsentAccepted(isMembership, needsConsent, consent),
        buyer = if (asGuest) (if (forSubmit) guest?.input else guest?.previewInput) else null,
        formData = blocks.formData(),
        gift = if (isGift) GiftRecipient(recipientName, recipientEmail, giftMessage, giftSendInstant) else null,
        leaderboardAlias = if (showsLeaderboardAlias) leaderboardAlias else null,
        taxCalculationId = preview?.taxCalculationId,
    )

    // Re-price whenever the basket changes: the gift choice and recipient,
    // and the applied codes. A preview the server refused (a gift whose
    // recipient is still blank) leaves the last quote in place, as the web does.
    LaunchedEffect(product.id, needsSignIn, isGift, giftComplete, giftSendInstant, appliedDiscountCode, checkoutGiftCardCode) {
        // Nothing to price for a product the viewer can't buy (its preview would fail anyway).
        if (needsSignIn || unavailable) return@LaunchedEffect
        runCatching { repo.previewProduct(request(appliedDiscountCode, checkoutGiftCardCode, forSubmit = false)) }
            .getOrNull()
            ?.takeIf { it.errors.isEmpty() }
            ?.let { preview = it.preview }
        previewSettled = true
    }

    /** Tries a typed code through the preview; it sticks only when the server credits it. */
    fun applyCode(giftCard: Boolean) {
        val candidate = (if (giftCard) giftCardCode else discountCode).trim().ifEmpty { return }
        scope.launch {
            applyingCode = true
            if (giftCard) giftCardCodeError = null else discountCodeError = null
            try {
                val result = repo.previewProduct(
                    request(
                        if (giftCard) appliedDiscountCode else candidate,
                        if (giftCard) candidate else checkoutGiftCardCode,
                        forSubmit = false,
                    ),
                )
                val accepted = if (giftCard) result.preview.giftCard > 0 else result.preview.discountApplied
                if (accepted) {
                    preview = result.preview
                    if (giftCard) {
                        appliedGiftCardCode = candidate
                        giftCardCode = ""
                        // The typed card replaces a held one that was paying.
                        if (heldGiftCardChosen == true) heldGiftCardChosen = false
                    }
                    else { appliedDiscountCode = candidate; discountCode = "" }
                } else {
                    val message = result.message(if (giftCard) "giftCardCode" else "discountCode")
                    val fallback = if (giftCard) R.string.checkout_gift_card_invalid else R.string.checkout_discount_invalid
                    val text = message.orUiText(fallback)
                    if (giftCard) giftCardCodeError = text else discountCodeError = text
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                val text = e.toUiText(R.string.design_generic_error)
                if (giftCard) giftCardCodeError = text else discountCodeError = text
            }
            applyingCode = false
        }
    }

    // One sheet, top to bottom, as the web's product sheet: the photo with the name on it, the
    // description and the facts, then what buying it asks for; the total and the button stay pinned.
    val free = stringResource(R.string.common_free)
    // A product surface's price: "$149", "$12.50" (checkout's amount due keeps its cents).
    val listAmount = shopPrice(product.effectivePriceSubunits, currency, free)
    val listPrice = priceWithCadence(listAmount, product)
    // "+ tax" after the list price where checkout adds it, as the web's sheet says it.
    val taxNote = if (productShowsTaxNote(product, chrome?.taxAddedAtCheckout == true)) stringResource(R.string.session_price_plus_tax) else null
    // "$149.00 per month" aloud, where the drawn "/month" would read as "slash month".
    val spokenListPrice = listOfNotNull(spokenPrice(listAmount, product), taxNote).joinToString(" ")
    val zone = remember(chrome?.timezone) { runCatching { ZoneId.of(chrome?.timezone) }.getOrDefault(ZoneId.systemDefault()) }
    val subheading = productSubheading(product.kind, chrome?.name)

    // Whether the checkout's own sheet stands over the product's (straight there from a storefront
    // row's Buy). Bought, the checkout slides away onto the product, which shows the purchase.
    var atCheckout by rememberSaveable { mutableStateOf(startsAtCheckout && !unavailable && !needsSignIn) }
    var completed by remember { mutableStateOf<CompletedProductPurchase?>(null) }
    var showsSummary by remember { mutableStateOf(false) }
    var showsMore by remember { mutableStateOf(false) }
    // Pay running holds the checkout up: no swipe or Back sets it down with the order in flight.
    val checkoutSheet = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !working },
    )
    // Bought or put away, the checkout slides down off the product sheet before it goes.
    fun closeCheckout() {
        showsSummary = false
        scope.launch { checkoutSheet.hide() }.invokeOnCompletion { atCheckout = false }
    }
    val checkoutTitle = stringResource(R.string.product_card_checkout_title)
    val term = LocalVocabulary.current.session
    val testMode = TestCard.isTestMode(product.stripePublishableKey)
    val iconUrl = chrome?.iconUrl
    // A good leads with its featured photo, else its first (the web's sheet does the same), and its
    // gallery keeps every photo; a card product's photos are those beyond its card's art.
    val physical = product.kind == ProductKind.Physical
    val leadPhoto = if (physical) (product.imageUrl?.takeIf { it.isNotBlank() } ?: product.mediaUrls.firstOrNull()) else null
    val gallery = if (physical) product.mediaUrls else product.galleryUrls

    fun requestSignIn() = session.requestSignIn(SignInIntent.Purpose(SignInPurpose.buy(product.name, chrome?.name)))
    fun beginCheckout() { if (needsSignIn) requestSignIn() else atCheckout = true }

    /** Bought: what it came to and what paid, then the checkout closes onto the product. */
    fun finish(confirmationCode: String?) {
        val paysByCard = showsCardPayment(unavailable, preview?.amountDue)
        completed = CompletedProductPurchase(
            amount = preview?.amountDue ?: product.effectivePriceSubunits,
            total = preview?.total ?: product.effectivePriceSubunits,
            cardBrand = if (testMode && paysByCard) testCard.brand else null,
            cardLast4 = if (testMode && paysByCard) testCard.last4 else null,
            confirmationCode = confirmationCode,
            wasGift = isGift,
            // Snapshotted now: once the guest signs in, `asGuest` turns false.
            guest = CompletedGuest.of(asGuest, guest),
        )
        closeCheckout()
        success = true
        events.purchased(product.id.raw, product.name)
    }

    fun pay() {
        if (needsSignIn) { requestSignIn(); return }
        scope.launch {
            working = true
            error = null
            try {
                val pk = product.stripePublishableKey
                // A purchase already paid for only completes.
                when (val result = purchaseFlow.start(request(appliedDiscountCode, checkoutGiftCardCode, forSubmit = true))) {
                    is CheckoutResult.Purchased -> finish(result.confirmationCode)
                    is CheckoutResult.Booked -> finish(null)
                    is CheckoutResult.NeedsPayment -> {
                        if (pk == null) {
                            error = UiText.Res(R.string.products_payments_unavailable)
                        } else {
                            // Keep `working` true while the Stripe sheet is up; the outcome resets it.
                            checkout.present(
                                clientSecret = result.clientSecret,
                                publishableKey = pk,
                                merchantName = chrome?.name ?: product.name,
                                stripeAccountId = result.stripeAccountId,
                                testCard = testCard,
                                currencyCode = currency,
                            ) { outcome ->
                                scope.launch {
                                    when (outcome) {
                                        is CheckoutOutcome.Completed -> {
                                            try {
                                                purchaseFlow.completeAfterPayment(result.purchaseId)
                                                finish(result.confirmationCode)
                                            } catch (e: Exception) {
                                                e.rethrowIfCancellation()
                                                // Charged but not fulfilled: Pay now only completes this purchase.
                                                error = e.toUiText(R.string.products_checkout_incomplete)
                                            }
                                        }
                                        is CheckoutOutcome.Canceled -> spendChallenge()
                                        is CheckoutOutcome.Failed -> {
                                            error = outcome.message.orUiText(R.string.common_payment_failed)
                                            spendChallenge()
                                        }
                                    }
                                    working = false
                                }
                            }
                            return@launch
                        }
                    }
                    is CheckoutResult.Failed -> {
                        error = result.message.orUiText(R.string.design_generic_error)
                        spendChallenge()
                    }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                error = e.toUiText(R.string.design_generic_error)
                spendChallenge()
            }
            working = false
        }
    }

    // A refusal is said in the sheet under the order summary: put it away so the buyer reads it.
    LaunchedEffect(error) { if (error != null) showsSummary = false }

    val books = (product.kind == ProductKind.Pass || product.kind == ProductKind.Membership) && completed?.wasGift != true
    val bookAndClose: (() -> Unit)? = onBook?.let { book -> { onDismiss(); book() } }
    // The X and Done slide the sheet down, as a swipe or Back does, before it goes.
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    val reduceMotion = rememberReduceMotion()

    // What checkout asks for, top to bottom: the product, For me / As a gift and the recipient,
    // the alias, the purchase blocks, codes, how it pays, the renewal consent and a guest's details.
    val checkoutBody: @Composable ColumnScope.() -> Unit = {
        // The card goes back to the product beneath, as the X does — never while paying.
        CheckoutSummaryCard(product, chrome?.name, iconUrl, onBack = { if (!working) closeCheckout() })
        if (showsGiftChoice) {
            GiftModeChip(isGift, giftFirst = product.kind == ProductKind.GiftCard, onChange = { isGift = it })
        }
        if (!needsSignIn && (showsGiftChoice || isGift)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AnimatedVisibility(visible = isGift, enter = sessionsEnter(), exit = sessionsExit()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(stringResource(R.string.product_gift_heading), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        OutlinedTextField(
                            value = recipientName,
                            onValueChange = { recipientName = it },
                            shape = brandFieldShape(),
                            label = { Text(stringResource(R.string.product_gift_recipient_name)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = recipientEmail,
                            onValueChange = { recipientEmail = it },
                            shape = brandFieldShape(),
                            label = { Text(stringResource(R.string.product_gift_recipient_email)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = giftMessage,
                            onValueChange = { giftMessage = it },
                            shape = brandFieldShape(),
                            label = { Text(stringResource(R.string.product_gift_message)) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        GiftSendScheduleField(
                            scheduled = giftScheduled,
                            onScheduledChange = { giftScheduled = it },
                            sendAt = giftSendAt,
                            onSendAtChange = { giftSendAt = it },
                        )
                    }
                }
            }
        }

        if (!needsSignIn) {
            AnimatedVisibility(visible = showsLeaderboardAlias, enter = sessionsEnter(), exit = sessionsExit()) {
                OutlinedTextField(
                    value = leaderboardAlias,
                    onValueChange = { leaderboardAlias = it },
                    shape = brandFieldShape(),
                    label = { Text(stringResource(R.string.product_leaderboard_alias_label)) },
                    supportingText = {
                        Text(
                            aliasBoards.singleOrNull()?.let {
                                stringResource(R.string.product_leaderboard_alias_help_named, it.name)
                            } ?: stringResource(R.string.product_leaderboard_alias_help),
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (!needsSignIn && blocks.rendered.isNotEmpty()) {
            // Answers merge back over every block, so a consent block the
            // gift hid is still there if the buyer switches back.
            PurchaseBlocksForm(
                answers = blocks,
                onChange = { allBlocks = it.copy(blocks = allBlocks.blocks) },
                businessName = chrome?.name.orEmpty(),
            )
        }

        // The discount and gift-card codes sit in the card's row (below), as they take money off
        // what the card pays: one "Add a code" row folding both fields, and an applied code always
        // shows.
        val showsCodeEntry = !needsSignIn && showsCodes
        var codesOpen by remember { mutableStateOf(false) }
        val codes: @Composable () -> Unit = {
            val allApplied = appliedDiscountCode != null && appliedGiftCardCode != null
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (!allApplied) {
                    Row(
                        Modifier
                            .clickable(role = Role.Button) { codesOpen = !codesOpen }
                            .minimumInteractiveComponentSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Icon(
                            if (codesOpen) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = brand.accentText,
                        )
                        Text(
                            stringResource(R.string.session_booking_add_code),
                            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = brand.accentText,
                        )
                    }
                }
                if (appliedDiscountCode != null || codesOpen) {
                    CodeEntry(
                        label = stringResource(R.string.checkout_discount_code),
                        value = discountCode,
                        onValueChange = { discountCode = it },
                        applied = appliedDiscountCode,
                        error = discountCodeError?.resolve(),
                        applying = applyingCode,
                        onApply = { applyCode(giftCard = false) },
                        onRemove = { appliedDiscountCode = null; discountCodeError = null },
                    )
                }
                if (appliedGiftCardCode != null || codesOpen) {
                    CodeEntry(
                        label = stringResource(R.string.checkout_gift_card_code),
                        value = giftCardCode,
                        onValueChange = { giftCardCode = it },
                        applied = appliedGiftCardCode,
                        error = giftCardCodeError?.resolve(),
                        applying = applyingCode,
                        onApply = { applyCode(giftCard = true) },
                        onRemove = { appliedGiftCardCode = null; giftCardCodeError = null },
                    )
                }
            }
        }
        val cardShown = !needsSignIn && showsCardPayment(unavailable, preview?.amountDue)

        if (!needsSignIn && givenAway) {
            Text(
                stringResource(R.string.products_gifted_membership_note),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
            )
        }

        // How Buy / Subscribe pays, before it's tapped: the web's Payment section,
        // iPhone's too. The card is entered on Stripe's sheet next, and nothing is
        // charged until it's confirmed there. Shown once the server has priced the
        // basket, so a code that covers it all never shows it only to take it away.
        // A gift card the buyer holds here leads, as on a session's checkout. Short of the total, it
        // pays what it can and the card's form for the rest sits under it.
        val testMode = TestCard.isTestMode(product.stripePublishableKey)
        AnimatedVisibility(
            visible = !needsSignIn && heldGiftCard != null,
            enter = sessionsEnter(),
            exit = sessionsExit(),
        ) {
            val held = heldGiftCard ?: return@AnimatedVisibility
            val split = held.split(totalBeforeGiftCard)
            val form: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    if (!paysWithHeldGiftCard || cardShown) {
                        CardPaymentDetails(testMode, testCard, { testCard = it }, enabled = !working)
                    }
                    if (showsCodeEntry) codes()
                }
            }
            PayWithList(
                listOf(
                    PayOption(
                        stringResource(R.string.checkout_gift_card),
                        selected = paysWithHeldGiftCard,
                        secondary = if (split.remainder > 0) {
                            stringResource(
                                R.string.checkout_held_gift_card_split,
                                held.last4,
                                Money.format(split.covered, currency),
                                Money.format(split.remainder, currency),
                            )
                        } else {
                            stringResource(R.string.checkout_held_gift_card_balance, held.last4, Money.format(held.balance, currency))
                        },
                        passOf = chrome?.name.orEmpty(),
                        passIconUrl = chrome?.iconUrl,
                        passGiftCard = true,
                        details = form,
                    ) {
                        if (!working) {
                            heldGiftCardChosen = true
                            appliedGiftCardCode = null
                            giftCardCodeError = null
                        }
                    },
                    PayOption(
                        stringResource(R.string.checkout_payment_card),
                        selected = !paysWithHeldGiftCard,
                        cardBrand = if (testMode) testCard.brand else null,
                        tagsTestMode = testMode,
                        details = form,
                    ) {
                        if (!working) heldGiftCardChosen = false
                    },
                ),
            )
        }
        AnimatedVisibility(
            visible = cardShown && heldGiftCard == null,
            enter = sessionsEnter(),
            exit = sessionsExit(),
        ) {
            CheckoutPaymentSection(
                tagsCardRow = true,
                testMode = TestCard.isTestMode(product.stripePublishableKey),
                testCard = testCard,
                onTestCardChange = { testCard = it },
                enabled = !working,
                cardExtra = codes.takeIf { showsCodeEntry },
            )
        }
        // A code that covers the whole price takes the card away with it, so then an applied one
        // stays in the card's place, removable.
        AnimatedVisibility(
            visible = showsCodeEntry && !cardShown && heldGiftCard == null && (appliedDiscountCode != null || appliedGiftCardCode != null),
            enter = sessionsEnter(),
            exit = sessionsExit(),
        ) { codes() }

        if (!needsSignIn && isMembership && needsConsent && !blocksCarryConsent) {
            // One toggleable row, so TalkBack reads the authorization as the
            // switch's name (the email opt-in's `SwitchRow` does the same).
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = consent, role = Role.Switch, onValueChange = { consent = it }),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The authorization itself, as iPhone and the web's default consent block word it.
                Text(
                    membershipBillingConsentDefault(minimumTerm),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Spacing.md))
                Switch(
                    checked = consent,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = brand.accentOn,
                        checkedTrackColor = brand.accent,
                    ),
                )
            }
        }

        // A guest's own details, the last thing filled in before the price — iPhone's order.
        val currentGuest = guest
        if (asGuest && currentGuest != null) GuestBuyerForm(currentGuest, onChange = { guest = it })
    }
    // The product, as the session page draws a session: its hero edge to edge across the sheet's
    // top (the card on its lit stage, or a good's photo), the name under it, then the price, what
    // it is and what it includes. A bar along the sheet's top holds only its X over the hero, and
    // takes the name over once it has scrolled under it. Buy stacks the checkout over this sheet.
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
        // The hero runs to the sheet's top edge; its handle is drawn over it.
        reservesDragHandle = false,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().semantics { paneTitle = product.name }) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                val scroll = rememberScrollState()
                val effects = rememberSessionScrollEffects(scroll, SessionCoverBarHeight, reduceMotion)
                val titleGone by remember(effects) { derivedStateOf { effects.titleProgress() >= 0.5f } }
                // The title finishes fading once the bar has taken it, so it never reads twice.
                val handoff by animateFloatAsState(
                    if (titleGone) 0f else 1f,
                    tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 180),
                    label = "product-heading-handoff",
                )
                val photo = leadPhoto != null
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val heroHeight = SessionCoverBarHeight + maxWidth * 3f / 4f
                    // Just enough scroll for the bar to take the name over, however short the
                    // product: the name's distance to the bar, plus the fade. Measured once the name
                    // is laid out (its top never depends on this), estimated from the hero until then.
                    val density = LocalDensity.current
                    val titleTop = effects.titleTop.takeUnless { it.isNaN() }?.let { with(density) { it.toDp() } }
                        ?: ((if (product.kind == ProductKind.Physical && !photo) SessionCoverBarHeight else heroHeight) + Spacing.lg)
                    val runway = maxHeight + (titleTop - SessionCoverBarHeight).coerceAtLeast(0.dp) + SessionHeadingFadeSpan
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .onPlaced { effects.content = it }
                            .heightIn(min = runway)
                            .padding(bottom = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    ) {
                        when {
                            photo -> SessionPhotoBand(
                                url = leadPhoto,
                                placeholderUrl = null,
                                thumbHash = null,
                                topInset = SessionCoverBarHeight,
                                effects = effects,
                            )
                            product.kind != ProductKind.Physical -> ProductCardStage(
                                // A picture of what the name under it says: not read (the web's
                                // stage is aria-hidden too).
                                Modifier.heightIn(min = heroHeight).clearAndSetSemantics {},
                                fullBleed = true,
                                topInset = SessionCoverBarHeight,
                            ) { ProductOfferCard(product, chrome?.name, iconUrl, currency, zone) }
                            else -> Spacer(Modifier.height(SessionCoverBarHeight))
                        }
                        ProductHeading(
                            name = product.name,
                            subheading = subheading,
                            badge = when {
                                completed != null -> boughtTag(product, completed!!) to StatusTone.Positive
                                product.soldOut -> stringResource(R.string.products_sold_out) to StatusTone.Neutral
                                else -> null
                            },
                            businessName = chrome?.name,
                            iconUrl = iconUrl,
                            modifier = Modifier
                                .padding(horizontal = Spacing.lg)
                                .coverWordsScrollFade(effects, extraAlpha = { handoff }) { top, height ->
                                    effects.titleTop = top
                                    effects.titleHeight = height
                                }
                                // Once the bar has taken the name, the faded copy isn't read twice.
                                .then(if (titleGone) Modifier.clearAndSetSemantics {} else Modifier),
                        )
                        Column(
                            Modifier.padding(horizontal = Spacing.lg).animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                        ) {
                            val done = completed
                            if (done != null) {
                                // The Book step taps through to the schedule, as the bar's button does.
                                ProductPurchasedArea(product, done, currency, if (books) bookAndClose else null)
                                // Bought as a guest: their Sessions account, a tap away.
                                GuestAccountOfferCard(done.guest, GuestAccountOfferKind.Purchase, chrome?.name, iconUrl)
                                // "About this pass" between hairlines, as a booked class's About row sits.
                                Column {
                                    HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.1f))
                                    AboutProductRow(product, currency, zone, onClick = { showsMore = true })
                                    HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.1f))
                                }
                            } else {
                                ProductDetailPrice(product, currency, taxNote, minimumTerm?.let(shopCopy::minimumTerm), spokenListPrice)
                                // What it is, then what it includes: the description leads the facts.
                                product.description?.takeIf { it.isNotBlank() }?.let { MarkdownText(it, style = SessionsType.rowSubtitle) }
                                ProductFactList(productFacts(product, currency, zone))
                                ProductGallery(gallery)
                            }
                        }
                    }
                }
                SessionPageBar(
                    statusBarInset = 0.dp,
                    takesOver = titleGone,
                    overPhoto = photo,
                    reduceMotion = reduceMotion,
                    onBack = { close() },
                    onShare = null,
                    backLabel = stringResource(R.string.common_close),
                    navigationIcon = SessionsIcons.Close,
                    surface = brand.surfacePrimaryBackground,
                    pill = {
                        SessionBarPill(
                            chrome?.name,
                            iconUrl,
                            product.name,
                            subheading,
                            mark = {
                                ProductMiniCard(
                                    product.kind.cardKind,
                                    ProductCardIssuer(chrome?.name.orEmpty(), iconUrl),
                                    artUrl = product.imageUrl?.takeIf { it.isNotBlank() },
                                    size = ProductMiniCardSize.Row,
                                )
                            },
                        )
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                // The sheet's handle, over the hero; it steps aside once the bar takes the name, and
                // while the checkout stands over this sheet (one handle, Checkout's).
                val handleAlpha by animateFloatAsState(if (titleGone || atCheckout) 0f else 1f, label = "product-handle")
                SheetDragHandle(Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = handleAlpha })
            }
            PinnedActionBar {
                Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    when {
                        completed != null -> {
                            if (books && bookAndClose != null) {
                                SessionsButton(bookLabel(term), onClick = bookAndClose)
                            } else {
                                SessionsButton(stringResource(R.string.common_done), onClick = { close() })
                            }
                        }
                        product.soldOut -> SessionsButton(stringResource(R.string.products_sold_out), onClick = {}, enabled = false)
                        product.firstTimeOnly -> {
                            SessionsButton(stringResource(R.string.products_first_time_only), onClick = {}, enabled = false)
                            Text(
                                // The price board's tooltip says the same, naming the business.
                                chrome?.name?.let { stringResource(R.string.products_first_time_only_explainer, it) }
                                    ?: stringResource(R.string.products_first_time_only_reason),
                                style = SessionsType.caption,
                                color = brand.surfacePrimaryTextSubdued,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        else -> {
                            // The verb alone, as the web's and iPhone's product sheets say it: the
                            // price stands over it, and checkout's Subscribe carries the amount and
                            // its period ("$168.37/month").
                            val subscribes = isMembership && !givenAway
                            val label = stringResource(if (subscribes) R.string.product_subscribe else R.string.product_detail_buy)
                            SessionsButton(
                                label,
                                onClick = { beginCheckout() },
                            )
                        }
                    }
                }
            }
        }
    }

    if (atCheckout) {
        // The checkout, stacked over the product as the session's checkout stacks over "Your
        // booking": its own sheet, headed Checkout, the X leading back to the product.
        SessionsModalBottomSheet(
            onDismissRequest = { if (!working) closeCheckout() },
            sheetState = checkoutSheet,
            containerColor = brand.surfacePrimaryBackground,
            shape = brandSheetShape(),
            // Back is the sheet's own (below), so the tray's handler, registered after it, puts the
            // tray away first, and nothing closes the checkout while Pay runs.
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        ) {
            BackHandler { if (!working) closeCheckout() }
            Column(Modifier.fillMaxWidth()) {
            // One header row above the scroll, so the X stays in reach on a long contract: the X
            // leading, as the session checkout's, then the heading. It holds still while Pay runs.
            Row(Modifier.padding(start = Spacing.xs, end = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                SessionsCloseButton(onClick = { closeCheckout() }, enabled = !working)
                Text(
                    checkoutTitle,
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            // The bar's summary raises the itemized order out of the bar as a tray over the dimmed
            // sheet, as the session checkout and add-places do.
            SummaryTrayScaffold(
                open = showsSummary,
                onOpenChange = { showsSummary = it },
                trayLabel = stringResource(R.string.product_card_checkout_order_summary),
                tray = { ProductOrderSummary(product, preview, chrome?.name, iconUrl, currency) },
                surface = brand.surfacePrimaryBackground,
                // Paying: the progress line runs along the bar (or the order summary, which Pay keeps
                // up) — never while Stripe's own sheet stands over the checkout.
                busy = working && !checkout.isPresentingPayment,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).semantics { paneTitle = checkoutTitle },
                bar = {
                    PinnedActionBar {
                        Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        val subscribes = isMembership && !givenAway
                        val due = preview?.amountDue
                        // "/month" after the amount only while today's charge is what renews: a
                        // gift card or discount comes off the first period alone.
                        val carriesPeriod = subscribes && preview?.reducesTodaysCharge != true
                        // The amount due once the order is priced (tax in); until then the list
                        // price, which says "+ tax" where checkout will add it — on one line.
                        val amount = when {
                            due == 0 -> null
                            due != null -> Money.format(due, currency).let { if (carriesPeriod) priceWithCadence(it, product) else it }
                            product.effectivePriceSubunits > 0 -> priceLineText(
                                listAmount,
                                if (subscribes) priceWithCadence("", product) else null,
                                taxNote,
                            )
                            else -> null
                        }
                        // A membership's checkout subscribes, as the web's does: "Subscribe | $168.37/month".
                        val payVerb = stringResource(if (subscribes) R.string.product_subscribe else R.string.product_card_checkout_pay)
                        val summaryLabel = stringResource(R.string.product_card_checkout_order_summary)
                        // The session checkout's bar: the total on one line, its chevron beside the
                        // label, raising the itemized order; Pay full width under it.
                        // The recurring line under Total: "Then $50/month" once a gift card or
                        // discount took today's charge below what renews. Otherwise none: Total
                        // already says "$168.37/month", and the period is said once.
                        val cycle = billingCycleOf(product.billingInterval, product.billingCount)
                        val recurringLine = when {
                            !subscribes || cycle == null || carriesPeriod -> null
                            else -> stringResource(
                                R.string.product_checkout_renews_then,
                                priceLineText(listAmount, priceWithCadence("", product), taxNote),
                            )
                        }
                        // TalkBack hears the amount once, here, with "per month" spoken, and today's
                        // charge before what renews: "Total, $30.00, Then $50 per month + tax".
                        val totalLabel = stringResource(R.string.session_booking_total)
                        val spokenAmount = amount?.let {
                            val money = Money.format(due ?: product.effectivePriceSubunits, currency)
                            listOfNotNull(if (carriesPeriod) spokenPrice(money, product) else money, taxNote.takeIf { due == null }).joinToString(" ")
                        } ?: stringResource(R.string.common_free)
                        val spokenRenewal = if (recurringLine == null) null else stringResource(
                            R.string.product_checkout_renews_then,
                            listOfNotNull(spokenPrice(listAmount, product), taxNote).joinToString(" "),
                        )
                        // Why Subscribe is off, when the buyer can fix it — the same reasons, in
                        // the same place (the bar's line, over the button), as the web, the
                        // embeds and iPhone: the required items, the gift's recipient, a guest's
                        // details.
                        val blockedReason = when {
                            needsSignIn || working -> null
                            !blocks.readyToBuy(needsConsent, consent) -> stringResource(R.string.purchase_blocks_incomplete_hint)
                            isGift && !giftComplete -> stringResource(R.string.product_checkout_blocked_gift_recipient)
                            asGuest && guest?.isComplete != true -> stringResource(R.string.product_checkout_blocked_buyer_details)
                            else -> null
                        }
                        // Until the server has priced it with its tax, Total is a placeholder the
                        // size of the taxed figure, never "$149/month + tax" turning into
                        // "$168.37/month" (iPhone, the web and the embed hold it too).
                        val pricingTax = taxNote != null && due == null && !previewSettled && !needsSignIn && !unavailable
                        SummaryToggleRow(
                            label = totalLabel,
                            value = if (pricingTax) {
                                // A stand-in as wide as the taxed figure (a total with tax has cents).
                                Money.format(product.effectivePriceSubunits, currency).let { if (carriesPeriod) priceWithCadence(it, product) else it }
                            } else {
                                amount ?: stringResource(R.string.common_free)
                            },
                            valuePending = pricingTax,
                            open = showsSummary,
                            onToggle = { showsSummary = !showsSummary },
                            onClickLabel = summaryLabel,
                            // What renews after a reduced first charge is never hidden.
                            detail = recurringLine ?: blockedReason,
                            spokenDescription = listOfNotNull(totalLabel, spokenAmount.takeUnless { pricingTax }, spokenRenewal, blockedReason).joinToString(", "),
                            // Said politely as it changes, as the caption under Pay used to be: the
                            // reason going away, or a price the quote settled.
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        SessionsButton(
                            text = payVerb,
                            // The amount is the bar's, heard there: Subscribe is its verb, as on iPhone.
                            // A dimmed one says why.
                            contentDescription = listOfNotNull(payVerb, blockedReason).joinToString(", "),
                            onClick = { pay() },
                            enabled = !working &&
                                (needsSignIn || (blocks.readyToBuy(needsConsent, consent) && (!isGift || giftComplete) && (!asGuest || guest?.isComplete == true))),
                            loading = working,
                        )
                        InlineError(error?.resolve())
                        }
                    }
                },
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.lg)
                        .padding(top = Spacing.sm, bottom = Spacing.lg)
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    content = checkoutBody,
                )
            }
            }
        }
    }

    if (showsMore) {
        SessionsModalBottomSheet(
            onDismissRequest = { showsMore = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = brand.surfacePrimaryBackground,
            shape = brandSheetShape(),
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    ProductHeading(product.name, subheading, badge = null, businessName = chrome?.name, iconUrl = iconUrl)
                    // Under its handle strip, the card on its inset stage, as iPhone's About sheet has it.
                    if (product.kind != ProductKind.Physical) {
                        ProductCardStage(Modifier.clearAndSetSemantics {}) { ProductOfferCard(product, chrome?.name, iconUrl, currency, zone) }
                    }
                    product.description?.takeIf { it.isNotBlank() }?.let { MarkdownText(it, style = SessionsType.rowSubtitle) }
                    ProductFactList(productFacts(product, currency, zone))
                    ProductGallery(gallery)
                }
            }
        }
    }
}

/**
 * The product's name under its hero, as the session page's title sits under its photo: the name,
 * then whose it is ("Membership for TREMBLE Ottawa") with its tag beside it where it fits (under it
 * where it doesn't) — once bought, "Purchased"; sold out, "Sold out".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductHeading(
    name: String,
    subheading: String?,
    badge: Pair<String, StatusTone>?,
    businessName: String?,
    iconUrl: String?,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(name, style = SessionsType.heroTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
        if (subheading != null || badge != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                subheading?.let {
                    // Led by the business's small avatar, as the web's subheading is.
                    ProductSellerLine(it, businessName, iconUrl, Modifier.align(Alignment.CenterVertically))
                }
                badge?.let { (text, tone) -> Box(Modifier.align(Alignment.CenterVertically)) { StatusBadge(text, tone) } }
            }
        }
    }
}

/** Markdown as one plain run, for the bought view's three-line preview. */
internal fun plainMarkdown(markdown: String): String =
    markdown.replace(Regex("(?m)^\\s*[-*+]\\s+"), "").replace(Regex("[#*_`>]+"), "").replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1").replace(Regex("\\s+"), " ").trim()

/** The order itemized, in the bar's tray: the product's line with its small card, then what the server priced it at. */
@Composable
private fun ProductOrderSummary(product: Product, preview: ProductPreview?, businessName: String?, iconUrl: String?, currency: String) {
    val brand = LocalBrandTheme.current
    val words = vocabularyText()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ProductMiniCard(product.kind.cardKind, ProductCardIssuer(businessName.orEmpty(), iconUrl), artUrl = product.imageUrl?.takeIf { it.isNotBlank() })
            Column(Modifier.weight(1f)) {
                Text(product.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                val detail = when (product.kind) {
                    ProductKind.Pass -> product.sessionCount?.let(words::productSessionCount) ?: words.productUnlimitedSessions
                    else -> null
                }
                detail?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
            }
            Text(Money.format(preview?.subtotal ?: product.effectivePriceSubunits, currency), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        }
        // What changes the price, under the product's line. The total is the bar's, right under the
        // tray: never said twice.
        if (preview != null && (preview.discount > 0 || preview.tax > 0 || preview.giftCard > 0)) PaymentSummary(preview, currency)
    }
}

/**
 * Whether the list price says "+ tax" — the web's `detailPriceTaxNote`: the business adds tax at
 * checkout, and the product costs something. Never a gift card, which is taxed when it's spent.
 */
internal fun productShowsTaxNote(product: Product, taxAddedAtCheckout: Boolean): Boolean =
    taxAddedAtCheckout && product.effectivePriceSubunits > 0 && product.kind != ProductKind.GiftCard

/** The summary while the first preview loads: its Amount due row, the amount a skeleton. */
/**
 * Whether the sheet says Buy / Subscribe goes on to a card: something is due once the server has
 * priced the basket ([previewedAmountDue]). Not before, so a code that covers it all never shows the
 * section only to take it away. iPhone's `ProductPurchaseModel.paysByCard` is the same rule.
 */
internal fun showsCardPayment(soldOut: Boolean, previewedAmountDue: Int?): Boolean =
    !soldOut && previewedAmountDue != null && previewedAmountDue > 0

/** Subtotal, discount, tax and gift card, under a rule: what changes the price, never the total. */
@Composable
private fun PaymentSummary(preview: ProductPreview, currency: String) {
    val brand = LocalBrandTheme.current
    @Composable
    fun row(label: String, amount: Int) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                label,
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (amount < 0) "−" + Money.format(-amount, currency)
                else Money.formatOrFree(amount, stringResource(R.string.common_free), currency),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryText,
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        HorizontalDivider(color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.16f))
        row(stringResource(R.string.checkout_subtotal), preview.subtotal)
        if (preview.discount > 0) row(stringResource(R.string.checkout_discount), -preview.discount)
        checkoutTaxRows(preview.taxLines, preview.tax, stringResource(R.string.checkout_tax)).forEach { (label, cents) -> row(label, cents) }
        if (preview.giftCard > 0) row(stringResource(R.string.checkout_gift_card), -minOf(preview.giftCard, preview.total))
    }
}

/**
 * One code: a field with Apply, or — once the preview credited it — the code
 * with Remove. A code the server didn't credit says why under the field.
 */
@Composable
private fun CodeEntry(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    applied: String?,
    error: String?,
    applying: Boolean,
    onApply: () -> Unit,
    onRemove: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    if (applied != null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Check, contentDescription = null, tint = brand.positive)
            Spacer(Modifier.width(Spacing.sm))
            Text(
                stringResource(R.string.checkout_code_applied, label, applied),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRemove) { Text(stringResource(R.string.checkout_remove_code)) }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                shape = brandFieldShape(),
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(Spacing.sm))
            TextButton(onClick = onApply, enabled = value.isNotBlank() && !applying) {
                Text(stringResource(R.string.checkout_apply_code))
            }
        }
        InlineError(error)
    }
}

/**
 * [amount] as said aloud: a membership's "$149.00 per month" (drawn "$149.00/month"), anything
 * else the amount itself.
 */
@Composable
internal fun spokenPrice(amount: String, product: Product): String {
    if (product.kind != ProductKind.Membership) return amount
    val cycle = billingCycleOf(product.billingInterval, product.billingCount) ?: return amount
    return stringResource(R.string.product_detail_price_per, amount, period(cycle))
}

/** "Membership for Harbour Yoga Downtown", "Pass for …": what it is and whose. Null without a business name. */
@Composable
private fun productSubheading(kind: ProductKind, businessName: String?): String? {
    val name = businessName?.takeIf { it.isNotBlank() } ?: return null
    return when (kind) {
        ProductKind.Membership -> stringResource(R.string.product_detail_membership_for, name)
        ProductKind.Pass -> stringResource(R.string.product_detail_pass_for, name)
        ProductKind.GiftCard -> stringResource(R.string.product_detail_gift_card_for, name)
        ProductKind.Physical, ProductKind.Other -> stringResource(R.string.product_detail_product_by, name)
    }
}
