package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.BrandToken
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlConnection
import website.sessions.core.graphql.GraphQlPageConnection
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.cached
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.buyer.data.GraphQlDocuments as Doc
import java.time.Instant

/** Bundle returned by the business query, feeding the Schedule + Products tabs. */
data class BusinessData(
    val sessions: List<ScheduleSession>,
    val products: List<Product>,
    val locations: List<BusinessLocation>,
    /**
     * `channels.public.locationPages`: the business turned per-location pages
     * on, so (with two or more [locations]) the location switcher picks the
     * schedule's location rather than the filter sheet.
     */
    val locationPages: Boolean = false,
    /**
     * The shop's section-heading photos (`shopSectionImages`), root-relative or
     * absolute: resolve with [HomeAssets.resolve].
     */
    val shopSectionPhotos: List<String> = emptyList(),
    /** The shop's section-heading style, as the home products block sets it (`shopHeadingStyle`). */
    val shopHeadingStyle: ProductsGridHeadingStyle = ProductsGridHeadingStyle.Standard,
) {
    /** Per-location pages are on and there's more than one location to choose from. */
    val hasLocationPages: Boolean
        get() = locationPages && locations.size >= 2
}

/**
 * The single data façade the UI depends on. Owns the [GraphQlClient], runs the
 * 23 public operations, and maps wire DTOs to [Domain] models. The Kotlin
 * counterpart to the iOS `*Operations.swift` files, consolidated.
 */
class SessionsRepository(
    private val client: GraphQlClient,
    /** Told of every business chrome loaded from the network (the identity store keeps it). */
    private val onChrome: (BusinessChrome) -> Unit = {},
    /** The buyer's kept marketing touches, sent with each checkout ([AttributionStore.input]). */
    private val attribution: () -> AttributionInput? = { null },
) {

    // region Queries
    /** The viewer, with a host-relative photo URL resolved against [origin] (`https://host`). */
    suspend fun meSummary(origin: String): CurrentUser? =
        client.execute<EmptyVars, MeSummaryData>(Doc.ME_SUMMARY_NAME, Doc.ME_SUMMARY, EmptyVars(), cacheResponse = true)
            .toCurrentUser(origin)

    /**
     * The viewer [meSummary] last loaded, from the response cache: who to
     * draw signed in at launch while the fresh `me` loads. Null when nothing
     * is kept, or it was signed out.
     */
    fun cachedMeSummary(origin: String): CurrentUser? =
        client.cached<EmptyVars, MeSummaryData>(Doc.ME_SUMMARY_NAME, EmptyVars())?.toCurrentUser(origin)

    private fun MeSummaryData.toCurrentUser(origin: String): CurrentUser? = me?.user?.let { user ->
        val photo = user.avatar?.url?.let { if (it.startsWith("/")) origin + it else it }
        CurrentUser(user.id, user.name?.full, user.email, photo)
    }

    /** The platform's own Stripe key, for Sessions Go's account wallet. */
    suspend fun platformStripeKey(): String? {
        val data: ChromeData = client.execute(Doc.PLATFORM_STRIPE_KEY_NAME, Doc.PLATFORM_STRIPE_KEY, EmptyVars())
        return data.services?.stripe?.publishableKey
    }

    suspend fun businessChrome(handle: String): BusinessChrome =
        client.execute<HandleVars, ChromeData>(Doc.CHROME_NAME, Doc.CHROME, HandleVars(handle), cacheResponse = true)
            .toChrome()
            .also { chrome -> runCatching { onChrome(chrome) } }

    /**
     * The chrome [businessChrome] last loaded for [handle], from the response
     * cache — so the business's brand draws from the first frame rather than
     * flashing from the default once it loads.
     */
    fun cachedBusinessChrome(handle: String): BusinessChrome? =
        client.cached<HandleVars, ChromeData>(Doc.CHROME_NAME, HandleVars(handle))
            ?.let { runCatching { it.toChrome() }.getOrNull() }

    private fun ChromeData.toChrome(): BusinessChrome {
        val data = this
        val b = data.business ?: error("Business not found")
        return BusinessChrome(
            id = b.id,
            handle = b.handle,
            name = b.name,
            timezone = b.localization?.timezone,
            currency = b.localization?.currency?.takeIf { it.isNotBlank() } ?: "CAD",
            goUrl = b.url?.go,
            calendarUrl = b.calendar?.url,
            googleCalendarUrl = b.calendar?.googleUrl,
            iconUrl = b.brand?.icon?.url,
            platformStripePublishableKey = data.services?.stripe?.publishableKey,
            brand = b.brand.toBrandTheme(),
            hasProducts = (b.products?.nodes?.size ?: 0) > 0,
            hasChallenges = (b.challenges?.nodes?.size ?: 0) > 0,
            hasGiftCards = b.hasGiftCards,
            guestCheckout = GuestCheckoutPolicy(b.guestCheckoutEnabled, data.services?.botChallenge?.siteKey),
            taxAddedAtCheckout = b.taxAddedAtCheckout,
            vocabulary = Vocabulary.resolve(b.structures, b.activityTypes),
            organization = b.organization?.let { organization ->
                OrganizationLink(
                    name = organization.name,
                    handle = organization.handle,
                    businesses = organization.businesses.map { business ->
                        OrganizationPlaceBusiness(
                            id = business.id.raw,
                            name = business.name,
                            handle = business.handle,
                            iconUrl = business.brand?.icon?.url,
                            locations = business.locations.edges.map {
                                OrganizationPlaceBusiness.Location(
                                    city = it.node.addressCity,
                                    regionCode = it.node.addressRegion,
                                    regionName = it.node.addressRegionName,
                                    country = it.node.addressCountry,
                                )
                            },
                            locationCount = business.locations.totalCount ?: business.locations.edges.size,
                        )
                    },
                    near = data.inferredLocation?.let { OrganizationPlaceNear(it.country, it.region) },
                )
            },
        )
    }

    suspend fun businessData(handle: String): BusinessData {
        val data: BusinessQueryData = client.execute(Doc.BUSINESS_NAME, Doc.BUSINESS, HandleVars(handle))
        val b = data.business ?: error("Business not found")
        return BusinessData(
            sessions = b.sessions.filterNot { it.isHiddenLeagueFixture }.map { it.toSchedule() },
            products = b.products?.nodes?.map { it.toProduct().copy(introOfferEligible = b.viewerEligibleForIntroOffers) }.orEmpty(),
            locations = b.locations?.nodes?.map {
                BusinessLocation(
                    it.id,
                    it.name,
                    it.address,
                    detail = it.addressCity?.takeIf { city -> city.isNotBlank() } ?: it.addressStreet?.takeIf { street -> street.isNotBlank() },
                    slug = it.slug,
                )
            }.orEmpty(),
            locationPages = b.channels?.public?.locationPages ?: false,
            shopSectionPhotos = b.shopSectionImages.map { it.url },
            shopHeadingStyle = b.shopHeadingStyle,
        )
    }

    suspend fun sessionDetail(id: Id): SessionDetail {
        val data: SessionDetailData = client.execute(Doc.SESSION_NAME, Doc.SESSION, IdVars(id.raw))
        return data.session?.toDetail()?.copy(mapboxToken = data.services?.mapBox?.token?.takeIf { it.isNotBlank() })
            ?: error("Session not found")
    }

    /**
     * The name of [id]'s playlist, as its streaming service gives it; null when it has none or
     * the lookup fails.
     */
    suspend fun sessionPlaylistName(id: Id): String? =
        client.execute<IdVars, SessionPlaylistNameData>(Doc.SESSION_PLAYLIST_NAME_NAME, Doc.SESSION_PLAYLIST_NAME, IdVars(id.raw))
            .session?.playlist?.name?.takeIf { it.isNotBlank() }

    /** The viewer's account at [handle], or at every business when null (Sessions Go). */
    suspend fun account(handle: String?): AccountSummary =
        client.execute<EmptyVars, AccountData>(Doc.ACCOUNT_NAME, Doc.ACCOUNT, EmptyVars(), cacheResponse = true)
            .toAccount(handle)

    /** The account [account] last loaded, from the response cache, to draw while it refreshes. */
    fun cachedAccount(handle: String?): AccountSummary? =
        client.cached<EmptyVars, AccountData>(Doc.ACCOUNT_NAME, EmptyVars())
            ?.let { runCatching { it.toAccount(handle) }.getOrNull() }

    /**
     * The viewer's own summary at [business] for the home page's account card:
     * their next place there, what they hold to spend, and their milestone.
     */
    suspend fun homeAccount(business: Id): BusinessHomeAccount =
        // A nested path that fails (a challenge elsewhere, a participant's
        // count) leaves the rest of the card standing.
        client.execute<HomeAccountVars, HomeAccountData>(Doc.HOME_ACCOUNT_NAME, Doc.HOME_ACCOUNT, HomeAccountVars(business.raw), allowPartialData = true)
            .toHomeAccount(business)

    private fun AccountData.toAccount(handle: String?): AccountSummary {
        val me = this.me ?: error("Not signed in")
        val user = me.user
        fun inBusiness(h: String?) = handle == null || h == null || h == handle
        return AccountSummary(
            user = CurrentUser(user.id, user.name?.full, user.email),
            upcoming = me.upcomingBookings.nodes
                .filter { inBusiness(it.session?.activity?.business?.handle) }
                .mapNotNull { it.toAccountBooking() },
            previous = me.previousBookings.nodes
                .filter { inBusiness(it.session?.activity?.business?.handle) }
                .mapNotNull { it.toAccountBooking() },
            purchases = me.purchases
                .filter { inBusiness(it.participant?.business?.handle) }
                .map { it.toPurchase() },
            challenges = me.challengeRegistrations.nodes
                .filter { inBusiness(it.challenge?.business?.handle) }
                .mapNotNull { it.toChallengeItem() },
        )
    }

    suspend fun accountSettings(): Pair<CurrentUser, List<PaymentMethod>> {
        val data: SettingsData = client.execute(Doc.SETTINGS_NAME, Doc.SETTINGS, EmptyVars())
        val me = data.me ?: error("Not signed in")
        val user = CurrentUser(me.user.id, me.user.name?.full, me.user.email)
        val cards = me.paymentMethods.map {
            PaymentMethod(it.id, it.brand, it.last4, it.expiryMonth, it.expiryYear, it.isDefault)
        }
        return user to cards
    }

    suspend fun challenges(handle: String): List<ChallengeItem> {
        val data: ChallengesData = client.execute(Doc.CHALLENGES_NAME, Doc.CHALLENGES, HandleVars(handle))
        val progressById = data.me?.challengeRegistrations?.nodes
            ?.mapNotNull { reg -> reg.challenge?.id?.let { id -> id to reg.progress } }
            ?.toMap() ?: emptyMap()
        return data.business?.challenges?.nodes?.map { node ->
            ChallengeItem(
                id = node.id,
                name = node.name,
                description = node.description,
                startAt = node.startAt,
                endAt = node.endAt,
                goalSessionCount = node.sessionCount,
                active = node.active,
                participantCount = node.registrationCount,
                progress = progressById[node.id]?.toProgress(),
                handle = handle,
            )
        }.orEmpty().sortedByDescending { it.active }
    }
    // endregion

    // region Mutations
    suspend fun acceptWaitlistOffer(bookingId: Id, ageRuleAccepted: Boolean? = null): CheckoutResult {
        val data: AcceptOfferData = client.execute(
            Doc.ACCEPT_OFFER_NAME, Doc.ACCEPT_OFFER, AcceptOfferVars(bookingId.raw, ageRuleAccepted),
        )
        return data.acceptBookingOffer.toCheckoutResult()
    }

    suspend fun cancelBooking(bookingId: Id) {
        val data: CancelData = client.execute(Doc.CANCEL_NAME, Doc.CANCEL, BookingVars(bookingId.raw))
        data.cancelBooking.errors.throwIfPresent()
    }

    /**
     * Joins a challenge with the name an alias board shows; blank or null
     * lists them as Anonymous. On a registration that has none (a pass
     * purchase's sign-up), [alias] fills the board name in; it never
     * overwrites one already chosen.
     */
    suspend fun registerForChallenge(challengeId: Id, alias: String? = null): ChallengeProgress? {
        val data: JoinChallengeData = client.execute(
            Doc.JOIN_CHALLENGE_NAME,
            Doc.JOIN_CHALLENGE,
            ChallengeRefVars(EntityRef(challengeId), alias?.trim()?.takeIf { it.isNotEmpty() }),
        )
        data.registerForChallenge.errors.throwIfPresent()
        return data.registerForChallenge.registration?.progress?.toProgress()
    }

    /**
     * Buys a catalog product through `checkout`: the purchase-page answers ride
     * on the order as `formData`, a gift names its recipient on the product
     * line, and the previewed tax quote is handed back.
     */
    suspend fun purchaseProduct(request: ProductPurchaseRequest): CheckoutResult {
        val data: CheckoutData = client.execute(Doc.PURCHASE_NAME, Doc.PURCHASE, request.checkoutVars(forSubmit = true).copy(attribution = attribution()))
        return data.checkout.toCheckoutResult()
    }

    /** Prices the basket without minting anything; a bad code comes back in `errors`. */
    suspend fun previewProduct(request: ProductPurchaseRequest): ProductPreviewResult {
        val data: PreviewProductData = client.execute(
            ProductCheckoutDocuments.PREVIEW_NAME,
            ProductCheckoutDocuments.PREVIEW,
            request.checkoutVars(forSubmit = false),
        )
        return data.previewCheckout.toResult()
    }

    /** The checkout variables; a preview leaves out what only the mint takes. */
    private fun ProductPurchaseRequest.checkoutVars(forSubmit: Boolean) = CheckoutVars(
        items = listOf(CheckoutItemInput(product = ProductItemInput(
            id = productId,
            gift = gift?.toInput(),
            // Only on the mint: the name changes nothing a preview prices.
            leaderboardAlias = if (forSubmit) leaderboardAlias?.trim()?.ifBlank { null } else null,
        ))),
        discountCode = discountCode?.ifBlank { null },
        giftCardCode = giftCardCode?.ifBlank { null },
        recurringConsentAccepted = if (forSubmit) recurringConsentAccepted else null,
        buyer = buyer,
        formData = if (forSubmit) formData?.map { RegistrationDataInput(it.first, it.second) } else null,
        taxCalculationId = if (forSubmit) taxCalculationId else null,
    )

    /** Fulfils the order [purchaseId] once Stripe has confirmed its payment. */
    suspend fun completeCheckout(purchaseId: Id): CheckoutResult {
        val data: CompleteData = client.execute(Doc.COMPLETE_NAME, Doc.COMPLETE, PurchaseIdVars(purchaseId.raw))
        val p = data.completePurchase
        p.errors.throwIfPresent()
        return p.purchase?.toCompleted() ?: error("Checkout did not complete")
    }

    suspend fun cancelMembership(purchaseId: Id, reason: String?) {
        val data: SubscriptionData = client.execute(
            Doc.CANCEL_SUB_NAME, Doc.CANCEL_SUB, CancelSubVars(EntityRef(purchaseId), reason),
        )
        data.cancelMembershipSubscription.errors.throwIfPresent()
    }

    suspend fun resumeMembership(purchaseId: Id) {
        val data: ResumeData = client.execute(
            Doc.RESUME_SUB_NAME, Doc.RESUME_SUB, PurchaseRefVars(EntityRef(purchaseId)),
        )
        data.resumeMembershipSubscription.errors.throwIfPresent()
    }

    /** Resends a gift's email; a non-null [recipientEmail] replaces its address. */
    suspend fun resendGiftEmail(giftId: Id, recipientEmail: String?) {
        val data: ResendGiftData = client.execute(
            Doc.RESEND_GIFT_NAME, Doc.RESEND_GIFT, ResendGiftVars(giftId.raw, recipientEmail),
        )
        data.resendGiftEmail.errors.throwIfPresent()
    }

    /** Keeps a gift nobody has claimed; it becomes the buyer's own. */
    suspend fun keepGift(giftId: Id) {
        val data: KeepGiftData = client.execute(Doc.KEEP_GIFT_NAME, Doc.KEEP_GIFT, KeepGiftVars(giftId.raw))
        data.keepGift.errors.throwIfPresent()
    }

    /** The SetupIntent a membership's new card is collected against. */
    internal suspend fun beginCardUpdate(purchaseId: Id): CardUpdateIntent {
        val data: CardUpdateData = client.execute(
            Doc.PREPARE_CARD_NAME, Doc.PREPARE_CARD, PurchaseRefVars(EntityRef(purchaseId)),
        )
        data.prepareSubscriptionCardUpdate.errors.throwIfPresent()
        return data.prepareSubscriptionCardUpdate.cardUpdate ?: error("No card update")
    }

    /** Installs the confirmed card; until this lands the old one still renews. */
    suspend fun completeCardUpdate(purchaseId: Id, setupIntentId: String) {
        val data: CompleteCardUpdateData = client.execute(
            Doc.COMPLETE_CARD_NAME,
            Doc.COMPLETE_CARD,
            CardUpdateVars(EntityRef(purchaseId), setupIntentId),
        )
        data.completeSubscriptionCardUpdate.errors.throwIfPresent()
    }

    suspend fun createSetupIntent(): String {
        val data: SetupIntentData = client.execute(Doc.SETUP_INTENT_NAME, Doc.SETUP_INTENT, EmptyVars())
        data.createPaymentMethodSetupIntent.errors.throwIfPresent()
        return data.createPaymentMethodSetupIntent.setupIntent?.clientSecret ?: error("No setup intent")
    }

    suspend fun recordPaymentMethodAttached(paymentMethodId: String) {
        val data: RecordPmData = client.execute(
            Doc.RECORD_PM_NAME, Doc.RECORD_PM, PaymentMethodVars(paymentMethodId),
        )
        data.recordPaymentMethodAttached.errors.throwIfPresent()
    }

    suspend fun setDefaultPaymentMethod(paymentMethodId: String) {
        val data: SetDefaultData = client.execute(
            Doc.SET_DEFAULT_PM_NAME, Doc.SET_DEFAULT_PM, PaymentMethodVars(paymentMethodId),
        )
        data.setDefaultPaymentMethod.errors.throwIfPresent()
    }

    suspend fun removePaymentMethod(paymentMethodId: String) {
        val data: RemovePmData = client.execute(
            Doc.REMOVE_PM_NAME, Doc.REMOVE_PM, PaymentMethodVars(paymentMethodId),
        )
        data.removePaymentMethod.errors.throwIfPresent()
    }

    suspend fun deleteAccount() {
        val data: DeleteData = client.execute(Doc.DELETE_NAME, Doc.DELETE, EmptyVars())
        data.deleteAccount.errors.throwIfPresent()
    }
    // endregion

    // region Mapping + helpers
    /**
     * A free or fully credit-funded basket comes back completed with no
     * `checkoutSession`; anything owing carries both, and the purchase is what
     * [completeCheckout] fulfils after Stripe confirms.
     */
    private fun CheckoutPayload.toCheckoutResult(): CheckoutResult {
        errors.firstOrNull()?.let { return CheckoutResult.Failed(it.message) }
        val purchase = purchase ?: return CheckoutResult.Failed("")
        val purchaseId = purchase.id ?: return CheckoutResult.Failed("")
        val session = checkoutSession ?: return purchase.toCompleted()
        return CheckoutResult.NeedsPayment(session.clientSecret, purchaseId, session.stripeAccountId, purchase.confirmationCode)
    }

    /** A purchase that booked places reads as a booking; otherwise as a purchase. */
    private fun PurchaseLite.toCompleted(): CheckoutResult {
        val booking = bookings.firstOrNull()
            ?: return CheckoutResult.Purchased(id, confirmationCode)
        return CheckoutResult.Booked(booking.id, booking.status, booking.waitlistPosition)
    }

    private fun List<OperationError>.throwIfPresent() {
        if (isNotEmpty()) throw OperationException(this)
    }
    // endregion
}

/** Thrown when a mutation returns `errors` and the caller didn't expect a checkout step. */
class OperationException(val errors: List<OperationError>) :
    Exception(errors.firstOrNull()?.message ?: "Operation failed")

// region Shared variable payloads
@Serializable private class EmptyVars
@Serializable private data class HandleVars(val handle: String)
@Serializable private data class IdVars(val id: String)
@Serializable private data class PurchaseIdVars(val purchase: String)
@Serializable private data class PaymentMethodVars(val paymentMethod: String)
@Serializable private data class BookingVars(val booking: String)
@Serializable private data class AcceptOfferVars(val booking: String, val ageRuleAccepted: Boolean? = null)
@Serializable private data class PurchaseRefVars(val purchase: EntityRef)
@Serializable private data class CardUpdateVars(val purchase: EntityRef, val setupIntent: String)
/** `alias` null is left out by `explicitNulls = false`. */
@Serializable private data class ChallengeRefVars(val challenge: EntityRef, val alias: String? = null)
@Serializable private data class CancelSubVars(val purchase: EntityRef, val reason: String?)
@Serializable private data class RegistrationDataInput(val key: String, val value: String)
@Serializable private data class CheckoutVars(
    val items: List<CheckoutItemInput>,
    val discountCode: String? = null,
    val giftCardCode: String? = null,
    val formData: List<RegistrationDataInput>? = null,
    val recurringConsentAccepted: Boolean? = null,
    val buyer: BuyerInput? = null,
    val taxCalculationId: String? = null,
    /** Only the checkout declares it; the preview never sends it. */
    val attribution: AttributionInput? = null,
)
/**
 * `@oneOf` inputs: the server rejects an item naming more than one branch, so
 * an unused branch has to be absent rather than null — which the client's
 * `explicitNulls = false` keeps true.
 */
@Serializable private data class CheckoutItemInput(
    val product: ProductItemInput? = null,
)
@Serializable private data class ProductItemInput(
    val id: Id,
    val gift: ProductGiftInput? = null,
    val leaderboardAlias: String? = null,
)
// endregion
