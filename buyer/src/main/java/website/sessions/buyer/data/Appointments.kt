package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.time.Instant

/**
 * Appointment documents, transcribed from the iOS `SessionsVerticals`
 * `AppointmentOperations.swift`. The checkout pair keeps the web's
 * `AppointmentCheckout` / `CompleteAppointmentPurchase` names, which are in
 * `CHECKOUT_OPERATION_NAMES`.
 */
internal object AppointmentDocuments {
    const val BOOKABLE_NAME = "BusinessBookableActivities"
    val BOOKABLE = """
        query BusinessBookableActivities(${'$'}handle: String!) {
          services { botChallenge { siteKey } }
          business(handle: ${'$'}handle) {
            id
            name
            guestCheckoutEnabled
            brand { icon { url(width: 96) thumbhash } }
            bookableActivities {
              id name description stripePublishableKey bookingMode fulfilledBy
              coverImage { url(width: 800) thumbhash }
              staff { id role staffMember { id name { full } profileImage { url(width: 96) thumbhash } } }
              # paymentCollection manual: billed later, so no gift card pays at booking.
              registration { acceptsTips paymentCollection }
              slotIncrementMinutes minIncrements maxIncrements bookingPricePerIncrement bookingPricingMode
              bookingServices { id kind sortOrder service { id name description price durationMinutes } }
              bookingPaymentResolution {
                price covered
                options {
                  __typename
                  ... on PassPaymentOption { creditCost entitlement { id creditsRemaining } pass { id name } }
                  ... on MembershipPaymentOption { creditCost entitlement { id creditsRemaining } membership { id name } }
                }
              }
              availableLocations { id name address }
              registrationBlocks {
                __typename
                ... on TextRegistrationBlock { key label placeholder helperText inputType required filters { kind values } }
                ... on ContractRegistrationBlock { title content helperText signatureRequired filters { kind values } }
                ... on SelectRegistrationBlock { key label helperText required options { value label } filters { kind values } }
                ... on AcknowledgementRegistrationBlock { key prompt label helperText required filters { kind values } }
                ... on EmailMarketingRegistrationBlock { descriptor filters { kind values } }
                ... on SectionHeaderRegistrationBlock { sectionTitle: title subtitle filters { kind values } }
              }
            }
          }
        }
    """

    const val SLOTS_NAME = "BookingActivitySlots"
    val SLOTS = """
        query BookingActivitySlots(${'$'}activity: EntityRef!, ${'$'}from: DateTime!, ${'$'}to: DateTime!, ${'$'}services: [EntityRef!]) {
          bookingActivitySlots(activity: ${'$'}activity, from: ${'$'}from, to: ${'$'}to, services: ${'$'}services) {
            startAt endAt capacity spotsRemaining
          }
          next: bookingActivityNextAvailability(activity: ${'$'}activity, after: ${'$'}to, services: ${'$'}services)
        }
    """

    const val PREVIEW_NAME = "PreviewAppointmentCheckout"
    val PREVIEW = """
        query PreviewAppointmentCheckout(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}buyer: BuyerInput
          ${'$'}formData: [RegistrationDataInput!]
          ${'$'}giftCardCode: String
          ${'$'}tipAmount: Int
          ${'$'}taxCalculationId: ID
        ) {
          previewCheckout(
            items: ${'$'}items
            buyer: ${'$'}buyer
            formData: ${'$'}formData
            giftCardCode: ${'$'}giftCardCode
            tipAmount: ${'$'}tipAmount
            taxCalculationId: ${'$'}taxCalculationId
          ) {
            subtotal discountTotal taxTotal taxBreakdown { jurisdiction amount } tipTotal total taxCalculationId
            errors { field message }
          }
        }
    """

    const val CHECKOUT_NAME = "AppointmentCheckout"
    val CHECKOUT = """
        mutation AppointmentCheckout(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}buyer: BuyerInput
          ${'$'}formData: [RegistrationDataInput!]
          ${'$'}giftCardCode: String
          ${'$'}tipAmount: Int
          ${'$'}taxCalculationId: ID
          ${'$'}attribution: AttributionInput
        ) {
          checkout(
            items: ${'$'}items
            buyer: ${'$'}buyer
            formData: ${'$'}formData
            giftCardCode: ${'$'}giftCardCode
            tipAmount: ${'$'}tipAmount
            taxCalculationId: ${'$'}taxCalculationId
            attribution: ${'$'}attribution
          ) {
            purchase { id status bookings { id status session { id startAt endAt calendar { url googleUrl } } } }
            checkoutSession { clientSecret paymentId stripeAccountId }
            errors { field message }
          }
        }
    """

    const val COMPLETE_NAME = "CompleteAppointmentPurchase"
    val COMPLETE = """
        mutation CompleteAppointmentPurchase(${'$'}purchase: ID!) {
          completePurchase(purchase: ${'$'}purchase) {
            purchase { id status bookings { id status session { id startAt endAt calendar { url googleUrl } } } }
            errors { field message }
          }
        }
    """
}

// region Domain

data class BookableService(
    val id: Id,
    val name: String,
    val description: String?,
    val price: Int,
    val durationMinutes: Int,
    val isAddOn: Boolean,
)

data class Practitioner(val id: Id, val name: String, val imageUrl: String?)

data class BookingCreditOption(
    val id: Id,
    val name: String,
    val creditsRemaining: Int?,
    val kind: Kind = Kind.Pass,
    /** What one place (or increment) costs on it. */
    val creditCost: Int = 1,
    /** The pass or membership it was bought as, when the answer names it. */
    val productId: Id? = null,
    /** When the grant runs out, when the answer says. */
    val expiresAt: Instant? = null,
    /** Its pass's or membership's artwork, for the booked card's tile right after booking. */
    val artUrl: String? = null,
) {
    enum class Kind { Pass, Membership }

    /** What [units] places spend: [creditCost] each, so three tickets on a one-credit pass are three. */
    fun credits(units: Int): Int = creditCost * maxOf(1, units)

    /** An unlimited membership or unlimited pass: no balance to count down. */
    val isUnlimited: Boolean get() = creditsRemaining == null

    /**
     * Whether it holds enough for [units] places (or an appointment's increments, one person's
     * [places]). A null balance is unlimited: a membership covers any party, but an unlimited pass
     * covers its holder's own place only, never a guest's, so it pays only for a single place.
     */
    fun covers(units: Int, places: Int = units): Boolean =
        creditsRemaining?.let { it >= credits(units) } ?: (!isUnlimitedPass || places <= 1)

    /** An unlimited pass, by what it holds ([isUnlimitedPass]). */
    val isUnlimitedPass: Boolean get() = isUnlimitedPass(kind == Kind.Pass, creditsRemaining)

    /**
     * Whether it is an unlimited pass that will have expired by a class starting at [startsAt].
     * Checkout refuses one ("That class is after your pass expires"), so it isn't offered, as on
     * the web (`passExpiresBy`). A pass whose clock starts at its first class has no expiry yet,
     * and the server still checks it.
     */
    fun lapsesBefore(startsAt: Instant?): Boolean {
        val expires = expiresAt ?: return false
        if (!isUnlimitedPass || startsAt == null) return false
        return !startsAt.isBefore(expires)
    }

    /** "10-class pack · 10 left", or "10-class pack · uses 3 of 10 left" when the booking spends more than one. */
    fun label(units: Int = 1): String {
        val remaining = creditsRemaining ?: return name
        val spent = credits(units)
        return if (spent > 1) "$name · uses $spent of $remaining left" else "$name · $remaining left"
    }

    companion object {
        /**
         * The options to offer for [units] places: one row per pass or membership, as the web's
         * `mergeSameProductPaymentOptions`. Two grants of the same pass ("Drop-In Class", 3 left and
         * 4 left) read as one row with their balances summed (7 left). The row spends the first grant
         * that covers the party, in the server's order, which puts the soonest to lapse first. A
         * product none of whose grants covers the party isn't offered, nor an unlimited pass gone by
         * the time the class [startsAt].
         */
        fun offered(
            options: List<BookingCreditOption>,
            units: Int,
            places: Int = units,
            startsAt: Instant? = null,
        ): List<BookingCreditOption> =
            options
                // Without a product to group on, a grant is its own row.
                .groupBy { option -> option.productId?.let { "${option.kind}:$it" } ?: "entitlement:${option.id}" }
                .values
                .mapNotNull { grants ->
                    val spent = grants.firstOrNull { it.covers(units, places) && !it.lapsesBefore(startsAt) }
                        ?: return@mapNotNull null
                    if (grants.size == 1) return@mapNotNull spent
                    // A null balance is unlimited, and so is a row holding one.
                    val balances = grants.map { it.creditsRemaining }
                    spent.copy(creditsRemaining = if (balances.any { it == null }) null else balances.sumOf { it ?: 0 })
                }
    }
}

/** One activity a buyer books a time for, as the web's booking chooser reads it. */
data class BookableActivity(
    val id: Id,
    val name: String,
    val description: String?,
    val imageUrl: String?,
    val businessId: Id,
    val businessName: String,
    val stripePublishableKey: String?,
    /** `request` bookings wait for the business to approve them. */
    val requiresApproval: Boolean,
    val acceptsTips: Boolean,
    val pricingMode: PricingMode,
    val incrementMinutes: Int,
    val minIncrements: Int,
    val pricePerIncrement: Int,
    val services: List<BookableService>,
    val practitioners: List<Practitioner>,
    val locationName: String?,
    val creditOptions: List<BookingCreditOption>,
    val blocks: List<FormBlock>,
    /** Whether a signed-out buyer can book this as a guest. */
    val guestCheckout: GuestCheckoutPolicy = GuestCheckoutPolicy.Disabled,
    /** What the booking reserves: `staff`, `facility` or `location`. */
    val fulfilledBy: String? = null,
    /** The business's mark, on the corner of the booking's summary card. */
    val businessIconUrl: String? = null,
    /** The place's address, on the booked view's check-in step. */
    val locationAddress: String? = null,
    /**
     * The business collects payment after booking (`registration.paymentCollection: manual`): no
     * money moves at booking time, so a held gift card isn't offered.
     */
    val defersPayment: Boolean = false,
) {
    enum class PricingMode { Services, Duration }

    /**
     * The practitioner the appointment is booked with: the lone one a
     * staff-fulfilled activity lists. With several the server assigns. A room
     * or location can list an instructor too, but its schedule isn't theirs,
     * and checkout refuses a named practitioner on it.
     */
    val bookedWith: Practitioner? get() = practitioners.singleOrNull()?.takeIf { fulfilledBy == "staff" }

    val primaryServices: List<BookableService> get() = services.filterNot { it.isAddOn }
    val addOns: List<BookableService> get() = services.filter { it.isAddOn }
}

data class BookingSlot(val startAt: Instant, val endAt: Instant, val spotsRemaining: Int?, val capacity: Int?)

data class SlotWindow(val slots: List<BookingSlot>, val nextAvailability: Instant?)

object AppointmentSlots {
    /**
     * Where "Next available" goes when [day] has no times: the first loaded opening
     * on a later day (a dotted day further along the strip), and only past the
     * loaded week the server's [afterWindow]. iOS's `AppointmentBookingModel.nextOpening`.
     */
    fun nextOpening(day: java.time.LocalDate, slots: List<BookingSlot>, afterWindow: Instant?, zone: java.time.ZoneId): Instant? {
        val nextDay = day.plusDays(1).atStartOfDay(zone).toInstant()
        return slots.map { it.startAt }.filter { it >= nextDay }.minOrNull() ?: afterWindow
    }
}

data class AppointmentQuote(val subtotal: Int, val taxTotal: Int, val tipTotal: Int, val total: Int, val taxCalculationId: String?, val taxLines: List<CheckoutTaxLine> = emptyList())

/** The selection a booking is checked out with. */
data class AppointmentSelection(
    val activity: BookableActivity,
    val startAt: Instant,
    val serviceIds: List<Id>?,
    val creditId: Id?,
    val tipAmount: Int?,
    val formData: List<Pair<String, String>>?,
    /** A guest's details, on checkout — with the challenge token. */
    val buyer: BuyerInput? = null,
    /** A guest's email alone, on the preview. */
    val previewBuyer: BuyerInput? = null,
    /** The held gift card's code while it pays: what it covers comes off, the card takes the rest. */
    val giftCardCode: String? = null,
)

sealed interface AppointmentCheckoutResult {
    /** Booked outright; [confirmationCode] when the checkout read it back, and the [bookings] it made. */
    data class Completed(
        val confirmationCode: String? = null,
        val receiptUrl: String? = null,
        val bookings: List<CheckoutBooking> = emptyList(),
    ) : AppointmentCheckoutResult
    data class NeedsPayment(
        val clientSecret: String,
        val stripeAccountId: String?,
        val purchaseId: Id,
        val confirmationCode: String? = null,
    ) : AppointmentCheckoutResult
    /**
     * [placesLeft] is set when a session checkout was refused because the places went before any
     * charge (`refusal: notEnoughPlaces`): the most the buyer could have instead, 0 when sold out.
     */
    data class Failed(val message: String, val placesLeft: Int? = null, val field: String? = null) : AppointmentCheckoutResult
}

/** The checkout argument, and error field, of the door age rule's confirmation. */
const val AGE_RULE_FIELD = "ageRuleAccepted"

// endregion

// region Wire

@Serializable internal data class BookableData(val services: BotChallengeServicesDto? = null, val business: BookableBusinessDto? = null)
@Serializable internal data class BookableBusinessDto(
    val id: Id,
    val name: String = "",
    val guestCheckoutEnabled: Boolean = false,
    /** The business's mark, on the corner of the booking's summary card. */
    val brand: AppointmentBrandDto? = null,
    val bookableActivities: List<BookableActivityDto> = emptyList(),
)
@Serializable internal data class PersonNameLiteDto(val full: String = "")
@Serializable internal data class BookingStaffMemberDto(val id: Id, val name: PersonNameLiteDto = PersonNameLiteDto(), val profileImage: CoverDto? = null)
@Serializable internal data class BookingStaffDto(val id: Id, val role: String? = null, val staffMember: BookingStaffMemberDto)
@Serializable internal data class TipsDto(val acceptsTips: Boolean = false, val paymentCollection: String? = null)
@Serializable internal data class ServiceDto(val id: Id, val name: String, val description: String? = null, val price: Int = 0, val durationMinutes: Int = 0)
@Serializable internal data class ServiceLinkDto(val id: Id, val kind: String, val sortOrder: Int = 0, val service: ServiceDto)
@Serializable internal data class CreditEntitlementDto(
    val id: Id,
    val creditsRemaining: Int? = null,
    val guestCreditsRemaining: Int? = null,
    /** When a pass runs out; only asked of a pass. */
    @Contextual val expiresAt: Instant? = null,
    /** A gift card's: what is left on it, and the code checkout settles it by. */
    val balanceRemaining: Int? = null,
    val giftCardCode: String? = null,
)
@Serializable internal data class CreditProductDto(
    val id: Id,
    val name: String? = null,
    /** Its artwork, the face of its wallet card; asked by the session sheet only. */
    val featuredImage: CoverDto? = null,
)
@Serializable internal data class CreditOptionDto(
    @SerialName("__typename") val typename: String? = null,
    val creditCost: Int? = null,
    val entitlement: CreditEntitlementDto? = null,
    val pass: CreditProductDto? = null,
    val membership: CreditProductDto? = null,
    /** `BuyPassPaymentOption`: the passes on offer, and what one place costs on each. */
    val passes: List<BuyablePassDto>? = null,
    val passCreditCosts: List<PassCreditCostDto>? = null,
)
@Serializable internal data class BuyablePassDto(
    val id: Id,
    val name: String? = null,
    val price: Int = 0,
    val effectivePrice: Int? = null,
    val sessionCount: Int? = null,
    val stripePublishableKey: String? = null,
    val purchaseRules: BuyablePassRulesDto? = null,
    /** Its artwork, the face of its wallet card at checkout. */
    val featuredImage: CoverDto? = null,
    /** How long it lasts once bought; an unlimited pass always has one. */
    val expiration: ExpirationDto? = null,
)
@Serializable internal data class BuyablePassRulesDto(val introOffer: Boolean? = null)
@Serializable internal data class PassCreditCostDto(val passId: Id, val creditCost: Int)
@Serializable internal data class BookingResolutionDto(
    val price: Int = 0,
    val covered: Boolean = false,
    val options: List<CreditOptionDto> = emptyList(),
    /** Memberships that would have paid but are on hold on the session's day; only a session's booking asks. */
    val heldMemberships: List<HeldMembershipDto> = emptyList(),
)
/** A membership `PaymentResolution.heldMemberships` names: on hold on the session's day. */
@Serializable internal data class HeldMembershipDto(val id: Id, val hold: HoldDto? = null, val product: HeldMembershipProductDto)
@Serializable internal data class HeldMembershipProductDto(@SerialName("__typename") val typename: String? = null, val name: String? = null)
@Serializable internal data class AppointmentBrandDto(val icon: CoverDto? = null)
@Serializable internal data class AppointmentLocationDto(val id: Id, val name: String = "", val address: String? = null)
@Serializable internal data class BookableActivityDto(
    val id: Id,
    val name: String,
    val description: String? = null,
    val stripePublishableKey: String? = null,
    val bookingMode: String = "instant",
    val fulfilledBy: String? = null,
    val coverImage: CoverDto? = null,
    val staff: List<BookingStaffDto> = emptyList(),
    val registration: TipsDto = TipsDto(),
    val slotIncrementMinutes: Int? = null,
    val minIncrements: Int? = null,
    val bookingPricePerIncrement: Int? = null,
    val bookingPricingMode: String = "duration",
    val bookingServices: List<ServiceLinkDto> = emptyList(),
    val bookingPaymentResolution: BookingResolutionDto? = null,
    val availableLocations: List<AppointmentLocationDto> = emptyList(),
    val registrationBlocks: List<RegistrationBlockWireDto> = emptyList(),
)

@Serializable internal data class SlotDto(
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant,
    val capacity: Int? = null,
    val spotsRemaining: Int? = null,
)
@Serializable internal data class SlotsData(val bookingActivitySlots: List<SlotDto> = emptyList(), @Contextual val next: Instant? = null)

@Serializable internal data class PreviewDto(
    val subtotal: Int = 0,
    val discountTotal: Int = 0,
    val taxTotal: Int = 0,
    val taxBreakdown: List<CheckoutTaxLine> = emptyList(),
    val tipTotal: Int = 0,
    val donationTotal: Int = 0,
    val total: Int = 0,
    val taxCalculationId: String? = null,
    /** The credits the codes took off (the session preview selects them; the appointment's doesn't). */
    val applied: List<AppliedCreditDto> = emptyList(),
    val errors: List<OperationError> = emptyList(),
)
@Serializable internal data class PreviewData(val previewCheckout: PreviewDto)

@Serializable internal data class AppointmentCheckoutData(val checkout: EntryCheckoutPayload)
@Serializable internal data class CompleteAppointmentData(val completePurchase: CompleteEntryPayload)

@Serializable private data class SlotsVars(val activity: EntityRef, @Contextual val from: Instant, @Contextual val to: Instant, val services: List<EntityRef>?)
/** The checkout's top-level arguments, sent as the operation's variables. */
@Serializable internal data class AppointmentInput(
    val items: List<AppointmentItem>,
    val formData: List<AppointmentFormEntry>? = null,
    val giftCardCode: String? = null,
    val tipAmount: Int? = null,
    val taxCalculationId: String? = null,
    val buyer: BuyerInput? = null,
    /** The buyer's marketing touches; only the checkout declares it. */
    val attribution: AttributionInput? = null,
)
@Serializable internal data class AppointmentItem(val appointment: AppointmentItemInput)
@Serializable internal data class AppointmentItemInput(
    val activity: Id,
    @Contextual val startAt: Instant,
    // No default: the client doesn't encode defaults, and the line must name the buyer.
    val participant: SelfParticipant,
    val services: List<Id>? = null,
    val staffMember: Id? = null,
    val useEntitlement: Id? = null,
)
@Serializable internal data class SelfParticipant(val self: Boolean)
@Serializable internal data class AppointmentFormEntry(val key: String, val value: String)
@Serializable private data class HandleOnlyVars(val handle: String)
@Serializable private data class PurchaseOnlyVars(val purchase: String)

// endregion

/** The appointment half of the data façade, beside [SessionsRepository]. */
class AppointmentsRepository(
    private val client: GraphQlClient,
    /** The buyer's kept marketing touches, sent with each checkout ([AttributionStore.input]). */
    private val attribution: () -> AttributionInput? = { null },
) {

    suspend fun bookableActivities(handle: String): List<BookableActivity> {
        val data: BookableData = client.execute(AppointmentDocuments.BOOKABLE_NAME, AppointmentDocuments.BOOKABLE, HandleOnlyVars(handle))
        val business = data.business ?: return emptyList()
        val guestCheckout = GuestCheckoutPolicy(business.guestCheckoutEnabled, data.services?.botChallenge?.siteKey)
        return business.bookableActivities.map { a ->
            val hasPrimary = a.bookingServices.any { it.kind == "primary" }
            BookableActivity(
                id = a.id,
                name = a.name,
                description = a.description,
                imageUrl = a.coverImage?.url,
                businessId = business.id,
                businessName = business.name,
                stripePublishableKey = a.stripePublishableKey,
                requiresApproval = a.bookingMode == "request",
                acceptsTips = a.registration.acceptsTips,
                pricingMode = if (a.bookingPricingMode == "services" && hasPrimary) BookableActivity.PricingMode.Services
                else BookableActivity.PricingMode.Duration,
                incrementMinutes = a.slotIncrementMinutes ?: 30,
                minIncrements = a.minIncrements ?: 1,
                pricePerIncrement = a.bookingPricePerIncrement ?: 0,
                services = a.bookingServices.sortedBy { it.sortOrder }.map {
                    BookableService(it.service.id, it.service.name, it.service.description, it.service.price, it.service.durationMinutes, it.kind == "addOn")
                },
                practitioners = a.staff.map { Practitioner(it.staffMember.id, it.staffMember.name.full, it.staffMember.profileImage?.url) },
                fulfilledBy = a.fulfilledBy,
                locationName = a.availableLocations.firstOrNull()?.name,
                locationAddress = a.availableLocations.firstOrNull()?.address?.takeIf { it.isNotBlank() },
                businessIconUrl = business.brand?.icon?.url,
                creditOptions = a.bookingPaymentResolution?.options.orEmpty().mapNotNull { option ->
                    val entitlement = option.entitlement ?: return@mapNotNull null
                    BookingCreditOption(
                        entitlement.id,
                        option.pass?.name ?: option.membership?.name ?: "Pass",
                        entitlement.creditsRemaining,
                        if (option.typename == "PassPaymentOption") BookingCreditOption.Kind.Pass else BookingCreditOption.Kind.Membership,
                        creditCost = option.creditCost ?: 1,
                    )
                },
                blocks = a.registrationBlocks.mapIndexedNotNull { index, block -> block.toFormBlock(index) },
                guestCheckout = guestCheckout,
                defersPayment = a.registration.paymentCollection == "manual",
            )
        }
    }

    /** The gift cards the signed-in viewer holds at [business] that can pay; empty signed out. */
    suspend fun heldGiftCards(business: Id): List<HeldGiftCard> = client.heldGiftCards(business)

    suspend fun slots(activity: Id, from: Instant, to: Instant, services: List<Id>?): SlotWindow {
        val data: SlotsData = client.execute(
            AppointmentDocuments.SLOTS_NAME,
            AppointmentDocuments.SLOTS,
            SlotsVars(EntityRef(activity), from, to, services?.map { EntityRef(it) }),
        )
        val now = Instant.now()
        return SlotWindow(
            slots = data.bookingActivitySlots.filter { it.startAt > now }.map { BookingSlot(it.startAt, it.endAt, it.spotsRemaining, it.capacity) },
            nextAvailability = data.next,
        )
    }

    suspend fun quote(selection: AppointmentSelection): AppointmentQuote? {
        val data: PreviewData = client.execute(
            AppointmentDocuments.PREVIEW_NAME,
            AppointmentDocuments.PREVIEW,
            selection.input(null).copy(buyer = selection.previewBuyer),
        )
        val p = data.previewCheckout
        if (p.errors.isNotEmpty()) return null
        return AppointmentQuote(p.subtotal, p.taxTotal, p.tipTotal, p.total, p.taxCalculationId, p.taxBreakdown)
    }

    suspend fun checkout(selection: AppointmentSelection, taxCalculationId: String?): AppointmentCheckoutResult {
        val data: AppointmentCheckoutData = client.execute(
            AppointmentDocuments.CHECKOUT_NAME, AppointmentDocuments.CHECKOUT, selection.input(taxCalculationId).copy(attribution = attribution()),
        )
        val payload = data.checkout
        payload.errors.firstOrNull()?.let { return AppointmentCheckoutResult.Failed(it.message) }
        val purchaseId = payload.purchase?.id ?: return AppointmentCheckoutResult.Failed("")
        val session = payload.checkoutSession ?: return AppointmentCheckoutResult.Completed()
        return AppointmentCheckoutResult.NeedsPayment(session.clientSecret, session.stripeAccountId, purchaseId)
    }

    suspend fun complete(purchaseId: Id) {
        val data: CompleteAppointmentData = client.execute(
            AppointmentDocuments.COMPLETE_NAME, AppointmentDocuments.COMPLETE, PurchaseOnlyVars(purchaseId.raw),
        )
        if (data.completePurchase.errors.isNotEmpty()) throw OperationException(data.completePurchase.errors)
    }
}

internal fun AppointmentSelection.input(taxCalculationId: String?) = AppointmentInput(
    items = listOf(
        AppointmentItem(
            AppointmentItemInput(
                activity = activity.id,
                startAt = startAt,
                participant = SelfParticipant(self = true),
                services = serviceIds,
                staffMember = activity.bookedWith?.id,
                useEntitlement = creditId,
            ),
        ),
    ),
    formData = formData?.map { AppointmentFormEntry(it.first, it.second) },
    giftCardCode = giftCardCode?.takeIf { it.isNotBlank() },
    tipAmount = tipAmount,
    taxCalculationId = taxCalculationId,
    buyer = buyer,
)

/** Length and price of a selection, as the web's booking summary adds them up. */
object AppointmentPricing {
    fun durationMinutes(activity: BookableActivity, primaryId: Id?, addOnIds: Set<Id>): Int = when (activity.pricingMode) {
        BookableActivity.PricingMode.Services ->
            activity.services.filter { it.id == primaryId || it.id in addOnIds }.sumOf { it.durationMinutes }
        BookableActivity.PricingMode.Duration -> activity.incrementMinutes * maxOf(activity.minIncrements, 1)
    }

    /**
     * The slot increments the booking occupies, counted the way the server's
     * `resolveAppointmentRange` counts them: the chosen services' length rounded
     * up to whole increments, or — with no services, and no end sent, which this
     * app never does — the activity's shortest allowed run. A pass spends its
     * credit cost for each one.
     */
    fun increments(activity: BookableActivity, primaryId: Id?, addOnIds: Set<Id>): Int {
        val serviceMinutes = if (activity.pricingMode == BookableActivity.PricingMode.Services) {
            activity.services.filter { it.id == primaryId || it.id in addOnIds }.sumOf { it.durationMinutes }
        } else {
            0
        }
        val step = maxOf(1, activity.incrementMinutes)
        return if (serviceMinutes > 0) maxOf(1, (serviceMinutes + step - 1) / step) else maxOf(1, activity.minIncrements)
    }

    fun basePrice(activity: BookableActivity, primaryId: Id?, addOnIds: Set<Id>): Int = when (activity.pricingMode) {
        BookableActivity.PricingMode.Services ->
            activity.services.filter { it.id == primaryId || it.id in addOnIds }.sumOf { it.price }
        BookableActivity.PricingMode.Duration -> activity.pricePerIncrement * maxOf(activity.minIncrements, 1)
    }

    /** "From $45" / "$40 per 30 min" / "30 min · Free". */
    fun summary(activity: BookableActivity, money: (Int) -> String): String? = when (activity.pricingMode) {
        BookableActivity.PricingMode.Services -> activity.primaryServices.minOfOrNull { it.price }?.let { "From ${money(it)}" }
        BookableActivity.PricingMode.Duration -> {
            val minutes = activity.incrementMinutes * maxOf(activity.minIncrements, 1)
            if (activity.pricePerIncrement == 0) "$minutes min · Free"
            else "${money(activity.pricePerIncrement)} per ${activity.incrementMinutes} min"
        }
    }
}

/**
 * A pass the session's checkout offers to buy and book with at once — the
 * web's "Buy a pass" (`BuyPassPaymentOption`): bought first, as its own order,
 * then spent on this booking. iOS's `BuyablePass`.
 */
data class BuyablePass(
    val id: Id,
    val name: String,
    val price: Int,
    val effectivePrice: Int,
    /** Credits it holds; null for an unlimited pass, which covers its holder's own place only. */
    val sessionCount: Int?,
    /** What one place costs on it. */
    val creditCost: Int = 1,
    /** A first-purchase-only offer: badged, and listed first. */
    val introOffer: Boolean = false,
    /** The business-mode key its checkout confirms with. */
    val stripePublishableKey: String? = null,
    /** Its artwork — the face of its wallet card — or null for the brand's card. */
    val imageUrl: String? = null,
    /** How long it lasts once bought ("Use within 30 days"); null when it never expires. */
    val validity: ShopValidity? = null,
) {
    val onSale: Boolean get() = effectivePrice < price

    val isUnlimited: Boolean get() = sessionCount == null

    /** What one session costs on it, for a pack of two or more; null otherwise (an unlimited pass has none). */
    val perSessionPrice: Int? get() = sessionCount?.takeIf { it > 1 }?.let { Math.round(effectivePrice.toDouble() / it).toInt() }

    /** Whether it holds enough for [units] places. An unlimited pass pays for one place, never a guest's. */
    fun covers(units: Int): Boolean = sessionCount?.let { it >= creditCost * maxOf(1, units) } ?: (units <= 1)

    companion object {
        /**
         * The pass to tag "Best value": the lowest price per session among the packs that aren't
         * intro offers, and only when there is a real difference to point at — the web's rule.
         */
        fun bestValueId(passes: List<BuyablePass>): Id? {
            val packs = passes.filterNot { it.introOffer }.mapNotNull { pass -> pass.perSessionPrice?.let { pass.id to it } }
            if (packs.size < 2 || packs.map { it.second }.toSet().size < 2) return null
            return packs.minByOrNull { it.second }?.first
        }

        /**
         * The pass a checkout starts on when the buyer holds nothing to spend: the first offered, but
         * only when it costs less than one place paid for by card ([cardSubtotal], before tax). A
         * buyer is never started on a $395 pack, or a drop-in at the class's own price, they didn't
         * choose. The web's `passToPreselect`.
         */
        fun preselected(passes: List<BuyablePass>, cardSubtotal: Int): BuyablePass? =
            passes.firstOrNull()?.takeIf { it.effectivePrice < cardSubtotal }

        /**
         * The passes the answer offers: intro offers first, cheapest first among them, and the rest in
         * the server's (the business's) order — the web's `introOffersFirst`.
         */
        internal fun offered(options: List<CreditOptionDto>, fallbackName: String = "Pass"): List<BuyablePass> {
            val option = options.firstOrNull { it.typename == "BuyPassPaymentOption" } ?: return emptyList()
            val costs = option.passCreditCosts.orEmpty().associate { it.passId to it.creditCost }
            val passes = option.passes.orEmpty().map { pass ->
                BuyablePass(
                    id = pass.id,
                    name = pass.name?.takeIf { it.isNotBlank() } ?: fallbackName,
                    price = pass.price,
                    effectivePrice = pass.effectivePrice ?: pass.price,
                    sessionCount = pass.sessionCount,
                    creditCost = maxOf(1, costs[pass.id] ?: 1),
                    introOffer = pass.purchaseRules?.introOffer == true,
                    stripePublishableKey = pass.stripePublishableKey,
                    imageUrl = pass.featuredImage?.url,
                    validity = pass.expiration?.let { ShopValidity(it.after?.value, it.after?.unit, it.at) },
                )
            }
            // `sortedBy` is stable, so intro offers at one price keep the server's order.
            return passes.filter { it.introOffer }.sortedBy { it.effectivePrice } + passes.filterNot { it.introOffer }
        }
    }
}
