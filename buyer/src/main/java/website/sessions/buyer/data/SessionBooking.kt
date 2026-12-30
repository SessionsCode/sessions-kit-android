package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import website.sessions.core.design.RowSpacingPoint
import website.sessions.core.design.separatedPositions
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.AdmissionAge
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import website.sessions.core.model.MembershipHold
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.vocabulary.Vocabulary
import java.time.Instant
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/**
 * Documents for booking one session, transcribed from the iOS `SessionsVerticals`
 * `SessionBookingOperations.swift`. The checkout pair keeps the native apps'
 * frozen `RegisterForActivity` / `CompleteCheckout` names, which are in
 * `CHECKOUT_OPERATION_NAMES`.
 */
internal object SessionBookingDocuments {
    const val DETAILS_NAME = "SessionBooking"
    val DETAILS = """
        query SessionBooking(${'$'}id: ID!, ${'$'}spotHolderKey: String, ${'$'}forGuest: Boolean = false) {
          services { botChallenge { siteKey } mapBox { token } }
          me {
            managedChildren { id age user { name { full } } }
            # The viewer's own face, on their party row and the booked card.
            user { id name { full } avatar { url(width: 96, height: 96) thumbhash } }
          }
          session(id: ${'$'}id) {
            id
            name
            startAt
            endAt
            status
            price
            availability
            freeCancellationUntil
            admissionCount
            holdsPlaces
            viewerTicketsRemaining
            calendar { url googleUrl }
            location { name address latitude longitude }
            # Who runs it: the checkout's summary names them with their photo.
            staff { id staffMember { id name { full } profileImage { url(width: 96) thumbhash } } }
            # The trailer link rides in here, merged with the activity's.
            metadata { name values }
            # Who performs on this date: its own lineup, else the activity's.
            lineup { presentation sets { id headliner artists { id name image { url thumbhash } metadata { name values } } } }
            activity {
              id
              name
              type
              showtimeCount
              description
              stripePublishableKey
              # Upright key art first: a production's one-sheet; a cover otherwise.
              posterImage { url(width: 400) thumbhash }
              coverImage { url(width: 400) thumbhash }
              business { id name guestCheckoutEnabled hasDiscounts hasGiftCards localization { timezone } brand { icon { url(width: 96, height: 96) thumbhash } } stripe { testRecordClearing } }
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
            registration {
              status
              acceptsTips
              acceptsDonations
              donationMessage
              # manual: no money moves at booking time, so a held gift card isn't offered.
              paymentCollection
              maxTicketsPerOrder
              highDemand
              restrictions {
                individuals { allowed limit }
                # checkedAtDoor: the door age rule.
                age { minimumAge maximumAge checkedAtDoor }
              }
              waitlist { enabled automatic countVisibility }
              participants { mode guestDetails }
            }
            prices {
              id
              selection
              name
              description
              amount
              effectiveAmount
              feeAmount
              feeName
              feeEntitlementPolicy
              maxPerOrder
              available
              onSale
              quantityStep
              saleStatus
              showWhenClosed
            }
            myBooking { id status admissions waitlistPosition spot { id label } }
            myWaitlistBooking { id status admissions waitlistPosition spot { id label } }
            spotMap(holderKey: ${'$'}spotHolderKey) {
              map {
                id
                name
                holdSeconds
                stage { kind label x y width depth rotation icon labelDisplay }
                elements { kind label x y width height rotation }
                sections { id name assignment capacity priceCents priceLabel sortOrder }
              }
              sections { section { id } available total priceCents }
              viewerHeldSpotIds
              viewerSpotIds
              viewerHoldExpiresAt
              availableSpotCount
            }
            # places: the party the sheet opens with. Without it the server leaves unlimited passes
            # out of "Buy a pass"; the model drops one again once the party grows past one.
            # partialGiftCards: a held gift card short of the order is offered too, since the
            # sheet takes a card for the rest (giftCardSplit).
            paymentResolution(forGuest: ${'$'}forGuest, places: 1, partialGiftCards: true) {
              covered
              price
              # Memberships left out of `options` because they're on hold on this session's day: the
              # payment list shows them as rows that can't be chosen, saying so, as on the web.
              heldMemberships { id hold { from until } product { __typename ... on Membership { name } } }
              options {
                __typename
                # Its artwork too, for the booked card's tile right after booking.
                ... on PassPaymentOption { creditCost entitlement { id creditsRemaining expiresAt } pass { id name featuredImage { url(width: 480) } } }
                ... on MembershipPaymentOption { creditCost entitlement { id creditsRemaining } membership { id name featuredImage { url(width: 480) } } }
                ... on MembershipGuestPassPaymentOption { creditCost entitlement { id guestCreditsRemaining } membership { id name featuredImage { url(width: 480) } } }
                # A gift card the buyer holds here, offered when its balance covers one place; settled by its code.
                ... on GiftCardPaymentOption { entitlement { id balanceRemaining giftCardCode } }
                # A pass the buyer can buy here and book with, as the web's "Buy a pass" offers it.
                ... on BuyPassPaymentOption {
                  passes { id name price effectivePrice sessionCount stripePublishableKey purchaseRules { introOffer } featuredImage { url(width: 480) thumbhash } expiration { after { value unit } at } }
                  passCreditCosts { passId creditCost }
                }
              }
            }
          }
        }
    """

    const val JOIN_WAITLIST_NAME = "JoinBookingWaitlist"
    val JOIN_WAITLIST = """
        mutation JoinBookingWaitlist(${'$'}session: EntityRef!, ${'$'}participant: ParticipantSelectionInput, ${'$'}buyer: BuyerInput, ${'$'}admissions: Int, ${'$'}intendedPaymentMethod: BookingIntendedPaymentMethod, ${'$'}formData: [RegistrationDataInput!]) {
          joinBookingWaitlist(session: ${'$'}session, participant: ${'$'}participant, buyer: ${'$'}buyer, admissions: ${'$'}admissions, intendedPaymentMethod: ${'$'}intendedPaymentMethod, formData: ${'$'}formData) {
            booking { id status admissions waitlistPosition }
            errors { field message }
          }
        }
    """

    const val SECTION_SPOTS_NAME = "SessionSectionSpots"
    val SECTION_SPOTS = """
        query SessionSectionSpots(${'$'}id: ID!, ${'$'}section: EntityRef!, ${'$'}spotHolderKey: String) {
          session(id: ${'$'}id) {
            id
            spotMap(holderKey: ${'$'}spotHolderKey) {
              map {
                id
                spots(section: ${'$'}section) {
                  id label rowLabel spotLabel rowIndex x y rotation kind accessible obstructedView holdReason
                }
                blocks { id icon spotSpacing rowSpacing }
              }
              unavailable(section: ${'$'}section) { blockId rowIndex runs }
              viewerHeldSpotIds
              viewerSpotIds
              viewerHoldExpiresAt
              pairedCompanionSpots { spotId wheelchairSpotIds }
            }
          }
        }
    """

    const val HOLD_NAME = "HoldSpots"
    val HOLD = """
        mutation HoldSpots(${'$'}session: EntityRef!, ${'$'}spots: [EntityRef!]!, ${'$'}holderKey: String!, ${'$'}admissionToken: String) {
          holdSpots(session: ${'$'}session, spots: ${'$'}spots, holderKey: ${'$'}holderKey, admissionToken: ${'$'}admissionToken) {
            heldSpots { id label }
            unavailableSpots { id label }
            expiresAt
            errors { field message }
          }
        }
    """

    const val HOLD_PLACES_NAME = "HoldSessionPlaces"
    val HOLD_PLACES = """
        mutation HoldSessionPlaces(${'$'}session: EntityRef!, ${'$'}places: Int!, ${'$'}holderKey: String!, ${'$'}admissionToken: String) {
          holdSessionPlaces(session: ${'$'}session, places: ${'$'}places, holderKey: ${'$'}holderKey, admissionToken: ${'$'}admissionToken) {
            hold { places expiresAt scarce }
            refusal
            placesLeft
            serverTime
            errors { field message }
          }
        }
    """

    const val RELEASE_PLACES_NAME = "ReleaseSessionPlaces"
    val RELEASE_PLACES = """
        mutation ReleaseSessionPlaces(${'$'}session: EntityRef!, ${'$'}holderKey: String!) {
          releaseSessionPlaces(session: ${'$'}session, holderKey: ${'$'}holderKey) {
            errors { field message }
          }
        }
    """

    const val RELEASE_NAME = "ReleaseSpots"
    val RELEASE = """
        mutation ReleaseSpots(${'$'}session: EntityRef!, ${'$'}holderKey: String!, ${'$'}spots: [EntityRef!]) {
          releaseSpots(session: ${'$'}session, holderKey: ${'$'}holderKey, spots: ${'$'}spots) {
            releasedCount
            errors { field message }
          }
        }
    """

    const val PREVIEW_NAME = "PreviewSessionCheckout"
    val PREVIEW = """
        query PreviewSessionCheckout(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}buyer: BuyerInput
          ${'$'}formData: [RegistrationDataInput!]
          ${'$'}discountCode: String
          ${'$'}giftCardCode: String
          ${'$'}tipAmount: Int
          ${'$'}donationAmount: Int
          ${'$'}taxCalculationId: ID
        ) {
          previewCheckout(
            items: ${'$'}items
            buyer: ${'$'}buyer
            formData: ${'$'}formData
            discountCode: ${'$'}discountCode
            giftCardCode: ${'$'}giftCardCode
            tipAmount: ${'$'}tipAmount
            donationAmount: ${'$'}donationAmount
            taxCalculationId: ${'$'}taxCalculationId
          ) {
            subtotal discountTotal taxTotal taxBreakdown { jurisdiction amount } tipTotal donationTotal total taxCalculationId
            applied { kind amount }
            errors { field message }
          }
        }
    """

    const val CHECKOUT_NAME = "RegisterForActivity"
    val CHECKOUT = """
        mutation RegisterForActivity(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}buyer: BuyerInput
          ${'$'}formData: [RegistrationDataInput!]
          ${'$'}discountCode: String
          ${'$'}giftCardCode: String
          ${'$'}tipAmount: Int
          ${'$'}donationAmount: Int
          ${'$'}taxCalculationId: ID
          ${'$'}admissionTokens: [String!]
          ${'$'}ageRuleAccepted: Boolean
          ${'$'}attribution: AttributionInput
        ) {
          checkout(
            items: ${'$'}items
            buyer: ${'$'}buyer
            formData: ${'$'}formData
            discountCode: ${'$'}discountCode
            giftCardCode: ${'$'}giftCardCode
            tipAmount: ${'$'}tipAmount
            donationAmount: ${'$'}donationAmount
            taxCalculationId: ${'$'}taxCalculationId
            admissionTokens: ${'$'}admissionTokens
            ageRuleAccepted: ${'$'}ageRuleAccepted
            attribution: ${'$'}attribution
          ) {
            purchase { id status confirmationCode receipt { url } bookings { id status admissions spot { id label } } }
            checkoutSession { clientSecret paymentId stripeAccountId }
            refusal
            placesLeft
            errors { field message }
          }
        }
    """

    /**
     * The way into a high-demand session's waiting room: a socket URL, null when the session
     * sells without one. The web's `EnterWaitingRoom`; asked again for every connection, since the
     * URL's token is short-lived.
     */
    const val ENTER_WAITING_ROOM_NAME = "EnterWaitingRoom"
    val ENTER_WAITING_ROOM = """
        mutation EnterWaitingRoom(${'$'}session: EntityRef!) {
          enterWaitingRoom(session: ${'$'}session) {
            url
            errors { field message }
          }
        }
    """

    const val COMPLETE_NAME = "CompleteCheckout"
    val COMPLETE = """
        mutation CompleteCheckout(${'$'}purchase: ID!) {
          completePurchase(purchase: ${'$'}purchase) {
            purchase { id status confirmationCode receipt { url } cards { id brand last4 wallet amount } bookings { id status admissions spot { id label } } }
            errors { field message }
          }
        }
    """
}

/**
 * One ticket type the buyer picks a quantity of: a `chosen` price on sale — or, with [closed] set,
 * one that has closed but the business keeps listed in its place.
 */
data class TicketType(
    val id: Id,
    val name: String,
    val description: String?,
    /** `effectiveAmount ?: amount`: the tier price in force now. */
    val unitPrice: Int,
    val maxPerOrder: Int?,
    val available: Int?,
    /**
     * The per-ticket fee a seat still owes in money when a pass or membership pays for it:
     * `feeAmount` on a price that charges its fee on pass seats, else 0 — the web's
     * `ChosenPriceRow.feeOnEntitlement`.
     */
    val feeOnEntitlement: Int = 0,
    /** The per-ticket fee inside [unitPrice]: the picker shows each band all-in, the summary apart. */
    val feeAmount: Int = 0,
    /** What the business calls [feeAmount]: "Facility fee". */
    val feeName: String? = null,
    /**
     * How many the stepper moves by: 4 on a group rate sold in sets of four. Everything else is per
     * ticket — [unitPrice] is one person's, and [maxPerOrder] and [available] count tickets.
     */
    val quantityStep: Int = 1,
    /** Set on a listed tier that has closed: shown in its place with no stepper, never picked. */
    val closed: Closed? = null,
) {
    /** Why a listed tier can't be picked: sold out, or its sales are over. */
    enum class Closed { SoldOut, Ended }

    /** The stepper's step, never below one. */
    val step: Int get() = max(1, quantityStep)

    /** A group rate: picked a whole set at a time. */
    val soldInSets: Boolean get() = step > 1

    /** What one set costs. */
    val setPrice: Int get() = unitPrice * step

    /** [tickets] rounded down to whole sets of this type. */
    fun wholeSets(tickets: Int): Int = max(0, tickets).let { it - it % step }
}

/** "2× Member": the tickets of one type, without their fee. */
data class TicketLine(val name: String, val quantity: Int, val amount: Int, val soldInSets: Boolean = false)

/** "Facility fee ($6.00 × 2)": one fee across the tickets that carry it. */
data class TicketFeeLine(val name: String?, val unitAmount: Int, val count: Int) {
    val amount: Int get() = unitAmount * count
}

data class SeatSection(
    val id: Id,
    val name: String,
    val assigned: Boolean,
    val priceCents: Int?,
    val priceLabel: String?,
    val available: Int,
    val total: Int,
)

data class SeatMapStage(
    val isScreen: Boolean,
    val label: String?,
    val x: Double,
    val y: Double,
    val width: Double,
    val depth: Double,
    /** Clockwise degrees; at 0 the stage faces down the drawing. */
    val rotation: Double = 0.0,
    /** Where the audience sits round it. The app's query doesn't read it yet, so an end stage. */
    val form: Form = Form.End,
    /** Its mark (`SpotMapStageIcon`: "instructor", "screen", …), or null. */
    val icon: String? = null,
    /**
     * `text`, `icon`, `both` or `none`: the name, the mark, the mark over the name, or the bare
     * edge (a mirror wall), unlabelled and unkeyed.
     */
    val labelDisplay: String = "text",
) {
    enum class Form { End, InTheRound, Traverse }
}

/** Who a session lets a buyer book for (`registration.participants.mode`). */
enum class ParticipantsMode { SelfOnly, GuestOnly, Both }

/** A child the viewer manages, with whether the session's age rule admits them. */
data class FamilyMember(val id: Id, val name: String, val age: Int?, val eligible: Boolean) {
    companion object {
        /** An unknown age is let through, as on the web; the server still checks. */
        fun eligible(age: Int?, minimumAge: Int?, maximumAge: Int?): Boolean {
            age ?: return true
            if (minimumAge != null && age < minimumAge) return false
            if (maximumAge != null && age > maximumAge) return false
            return true
        }
    }
}

/** Who the booking is for. */
sealed interface Attendee {
    data object Myself : Attendee
    data class Family(val id: Id) : Attendee
    data object Guest : Attendee
}

/** Who runs a session, as its checkout summary shows them: their name, and a small photo beside it. */
data class BookingInstructor(val name: String, val imageUrl: String?)

/**
 * A membership the buyer holds here that would pay for a session but is on hold on its day: shown in
 * the payment list, never chosen. [name] is null when the membership has none ("Membership" then);
 * [hold] is null only for an answer that left it out, read as on hold with no dates.
 */
data class HeldBookingMembership(val id: Id, val name: String?, val hold: MembershipHold?)

data class BookableSession(
    val id: Id,
    val title: String,
    val description: String?,
    val posterUrl: String?,
    /** [posterUrl]'s ThumbHash: its colour holds the summary card's poster while the photo loads. */
    val posterThumbHash: String? = null,
    /** The `sessions.trailer` link, as a tile. */
    val trailer: VideoLink? = null,
    /** Who performs on this date; null when nothing is billed. */
    val lineup: Lineup? = null,
    val startAt: Instant,
    val endAt: Instant?,
    /** The activity's type and how many nights it has, which say when this is a one-off. */
    val activityType: String? = null,
    val showtimeCount: Int? = null,
    val locationName: String?,
    /** The street address and where it is, for the booked check-in step. */
    val locationAddress: String? = null,
    val locationLatitude: Double? = null,
    val locationLongitude: Double? = null,
    /** The platform Mapbox token (root `services.mapBox.token`), for the check-in place's map. */
    val mapboxToken: String? = null,
    /** Who runs it — the first named staff member — for the checkout summary. */
    val instructor: BookingInstructor? = null,
    /** Everyone who runs it, in order: the booking summary card's photos. */
    val staff: List<BookingInstructor> = emptyList(),
    val businessId: Id,
    val businessName: String,
    /** The business's own mark, on the corner of the summary card's photo. */
    val businessIconUrl: String? = null,
    /** The signed-in viewer's photo: their party row and the booked card. */
    val viewerAvatarUrl: String? = null,
    /** Their name, for the initials when they have no photo. */
    val viewerName: String? = null,
    val stripePublishableKey: String?,
    val price: Int,
    /**
     * The session costs nothing to book: its payment resolution is free, with no way to pay to
     * choose between (a paid one always offers the card). Read from the session, not the basket, so
     * it holds steady while tickets and seats are picked. The web's `isFreeSession`, iPhone's `isFree`.
     */
    val isFree: Boolean = false,
    /** `Session.availability`: open, fewLeft, lastSpot or soldOut. */
    val availability: String?,
    /** When cancelling stops being free: the booked view's "Free cancellation closes" step. */
    val freeCancellationUntil: Instant? = null,
    /**
     * What becomes of the booking at a business in test mode: the booked view's "Test booking" step,
     * since a free booking had no checkout to say so.
     */
    val testBooking: TestBookingFate? = null,
    val soldOut: Boolean,
    val registrationOpen: Boolean,
    val individualsAllowed: Boolean = true,
    val participantsMode: ParticipantsMode = ParticipantsMode.SelfOnly,
    /** What checkout asks for each guest the buyer brings (`registration.participants.guestDetails`). */
    val guestDetails: GuestDetailsRequirement = GuestDetailsRequirement.Name,
    val waitlistEnabled: Boolean = false,
    /** Promotion books a place outright rather than offering it. */
    val waitlistAutomatic: Boolean = false,
    val showsWaitlistPosition: Boolean = true,
    val familyMembers: List<FamilyMember> = emptyList(),
    val calendarUrl: String? = null,
    val googleCalendarUrl: String? = null,
    /** The viewer's own booking status: `confirmed`, `waitlisted` or `offered`. */
    val myBookingStatus: String? = null,
    val myWaitlistPosition: Int? = null,
    val acceptsTips: Boolean,
    /** Whether checkout asks for an optional donation to the business. */
    val acceptsDonations: Boolean = false,
    /**
     * What the business says about donations, as Markdown in the viewer's language; null when
     * it says nothing (checkout then names the business).
     */
    val donationMessage: String? = null,
    /**
     * The ticket types the buyer can pick now, in the business's order. A seated show leaves group
     * packages out: each seat is one ticket, so a unit of several people has no seat to land on.
     */
    val ticketTypes: List<TicketType>,
    val remainingCapacity: Int?,
    /**
     * The most tickets this order may take across every type, or null: the activity's per-order
     * limit, or — on a high-demand on-sale, where that limit counts every order the buyer has
     * placed — what they may still add (`viewerTicketsRemaining`), whichever is smaller.
     */
    val maxTicketsPerOrder: Int? = null,
    /** A sellout on-sale (`registration.highDemand`): buyers wait their turn in the session's waiting room. */
    val highDemand: Boolean = false,
    val creditOptions: List<BookingCreditOption>,
    /**
     * The buyer's memberships here that would pay for this session but are on hold on its day
     * (`PaymentResolution.heldMemberships`), which [creditOptions] leaves out: the payment list keeps
     * them in their place as rows that can't be chosen, saying why.
     */
    val heldMemberships: List<HeldBookingMembership> = emptyList(),
    /** The business's time zone (`localization.timezone`), which [heldMemberships]' days are told in; null when it has none. */
    val businessTimezone: String? = null,
    /**
     * The gift card the buyer holds here (`GiftCardPaymentOption`): the server offers its oldest
     * whose balance covers one place, ordered after passes and memberships. Spent by its code.
     */
    val giftCard: HeldGiftCard? = null,
    /**
     * The business collects payment after booking (`registration.paymentCollection: manual`) on a
     * priced session: no money moves at booking time, so neither the card nor a gift card pays now.
     */
    val defersPayment: Boolean = false,
    /** Passes the buyer can buy here and book with (`BuyPassPaymentOption`), intro offers first. */
    val buyablePasses: List<BuyablePass> = emptyList(),
    val stage: SeatMapStage?,
    /** The room around the spots the picker draws: the street outside, walls, the way in. */
    val markings: List<website.sessions.core.design.SpotMapMarking> = emptyList(),
    val sections: List<SeatSection>,
    val bookedAdmissions: Int?,
    val bookedSeat: String?,
    /** The viewer's own held spot (`gid://…` or bare), so a guest's booked map still shows theirs. */
    val bookedSeatId: Id? = null,
    val blocks: List<FormBlock>,
    val viewerHeldSpotIds: List<Id>,
    /** When the seats this buyer's key holds lapse. */
    val viewerHoldExpiresAt: Instant? = null,
    /** How long the map holds a picked seat. */
    val seatHoldSeconds: Int = 600,
    /**
     * Capped general admission: Continue holds the places before checkout, so the buyer who loses
     * the race for the last ones hears it first.
     */
    val holdsPlaces: Boolean = false,
    /** Whether a signed-out buyer can book as a guest. */
    val guestCheckout: GuestCheckoutPolicy = GuestCheckoutPolicy.Disabled,
    /** Whether the business has discount codes (`hasDiscounts`): checkout's Discount pill shows only then. */
    val offersDiscount: Boolean = true,
    /** Whether the business sells gift cards (`hasGiftCards`): checkout's Gift card pill shows only then. */
    val offersGiftCard: Boolean = true,
    /**
     * The picker's rows: [ticketTypes] plus each closed tier the business keeps listed
     * (`showWhenClosed`), all in the business's order.
     */
    val listedTicketTypes: List<TicketType> = ticketTypes,
    /** The door age rule: the minimum age, when checked at the door (`registration.restrictions.age`). */
    val admissionAge: AdmissionAge = AdmissionAge.None,
    /**
     * Whether its places are *called* tickets: only a performance's are. A spin class with Member
     * and Drop-in prices lists "Prices", counts "2 spots" and asks to "Choose spots". The web's
     * `saysTickets` (`activitySaysTickets`); copy only.
     */
    val saysTickets: Boolean = true,
) {
    /** The types a place can be added one at a time with: a group rate is added a whole set at a time, which "Add places" doesn't do. */
    val addableTicketTypes: List<TicketType> get() = ticketTypes.filter { !it.soldInSets }

    /** A seat must be held before paying when any section assigns seats. */
    val requiresSeat: Boolean get() = sections.any { it.assigned }

    /**
     * Every ticket needs a seat of its own when no general-admission pool sits beside the seats:
     * there is nowhere else for it to stand, and checkout refuses an order with fewer seats than tickets.
     */
    val seatsEveryTicket: Boolean get() = requiresSeat && sections.all { it.assigned }

    /** Sells ticket types or seats (a showtime), rather than one admission. */
    val isTicketed: Boolean get() = ticketTypes.isNotEmpty() || sections.isNotEmpty()

    /**
     * Whether its places are talked about as tickets and seats: sold that way *and* a performance.
     * A Wheels class with a session price is ticketed underneath, and still says "Book" and
     * "3 spots held". iPhone's `saysTicketsForPlaces`; the web's `placesAreSeats`.
     */
    val saysTicketsForPlaces: Boolean get() = isTicketed && saysTickets

    /**
     * A free booking made on "Your booking" says "Get tickets" only for a performance that sells
     * ticket types (the web sheet's `sellsChosenPrices && saysTickets`); a free class with Member and
     * Drop-in prices still says "Book". iPhone's `freeBookingSaysGetTickets`.
     */
    val freeBookingSaysGetTickets: Boolean get() = isFree && ticketTypes.isNotEmpty() && saysTickets

    /** The viewer already holds a place of their own on this session. */
    val hasOwnPlace: Boolean get() = myBookingStatus in setOf("confirmed", "waitlisted", "offered")

    /**
     * A guest can be booked while registration is open to individuals and the
     * session isn't self-only — on a full session, only onto its waitlist.
     */
    val canAddGuest: Boolean
        get() = registrationOpen && individualsAllowed && participantsMode != ParticipantsMode.SelfOnly && (!soldOut || waitlistEnabled)

    /**
     * The web's participant rules: a guest-only session books guests; once the
     * viewer has a place, a `both` session books a guest; family members can
     * always be picked (an ineligible one is shown but blocks booking).
     * A ticket order buys a party of admissions, not one attendee's place, so
     * it has no "myself or a guest" (the web's `participantMode` is `self` for
     * `sellsChosenPrices`), and holding tickets never turns the next order
     * into a guest's.
     */
    val attendeeOptions: List<Attendee>
        get() {
            val family = familyMembers.map { Attendee.Family(it.id) }
            val guest = if (canAddGuest) listOf(Attendee.Guest) else emptyList()
            return when (participantsMode) {
                ParticipantsMode.GuestOnly -> guest
                ParticipantsMode.SelfOnly -> (if (hasOwnPlace) emptyList() else listOf(Attendee.Myself)) + family
                ParticipantsMode.Both -> when {
                    ticketTypes.isNotEmpty() -> listOf(Attendee.Myself) + family
                    hasOwnPlace -> guest + family
                    else -> listOf(Attendee.Myself) + family + guest
                }
            }
        }

    /**
     * A full session with a waitlist takes waitlist joins instead of bookings,
     * except for an offer, which is accepted, and for the viewer's own second
     * place, which is a guest.
     */
    fun joinsWaitlist(attendee: Attendee, soldOutAtPay: Boolean = false): Boolean {
        if (!(soldOut || soldOutAtPay) || !waitlistEnabled) return false
        if (myBookingStatus == "offered") return false
        if (myBookingStatus == "waitlisted" && attendee != Attendee.Guest) return false
        return true
    }

    /**
     * The web opens a map section-first only when it has several sections and
     * either more than 200 seats or a general-admission pool; otherwise the
     * whole house is drawn at once.
     */
    val opensSectionFirst: Boolean get() = opensSectionFirst(sections)

    companion object {
        fun opensSectionFirst(sections: List<SeatSection>): Boolean =
            sections.size > 1 && (sections.sumOf { it.total } > 200 || sections.any { !it.assigned })
    }
}

data class Seat(
    val id: Id,
    val label: String,
    val rowLabel: String,
    val x: Double,
    val y: Double,
    val accessible: Boolean,
    val obstructedView: Boolean,
    val wheelchair: Boolean,
    /** The section the seat is in, for the selection readout. */
    val sectionName: String?,
    val state: State,
    /** For a companion seat the session sells only with its wheelchair space: the bare ids of those spaces. */
    val pairedSpaceIds: List<String> = emptyList(),
    /** Bought by the viewer. */
    val owned: Boolean = state == State.Owned,
    /**
     * None of sold, held by someone else, or withheld — before the pairing rule is applied (the
     * viewer's own hold counts as free). Read [state] for what the buyer can tap.
     */
    val free: Boolean = state != State.Unavailable && state != State.Withheld,
    /** Withheld by the house (the spot has a hold reason): a house seat or a kill, never on sale. */
    val withheld: Boolean = state == State.Withheld,
    /** The free wheelchair space a tap picks along with this companion seat (bare id and label), while it would. */
    val pairedSpaceId: String? = null,
    val pairedSpaceLabel: String? = null,
    /** `spot`, `wheelchair`, `companion` or `standing`: only a `spot` is handed out by [BestAvailable]. */
    val kind: String = if (wheelchair) "wheelchair" else KIND_SPOT,
    /** The seat's number in its row — "5" for B5 — drawn inside it. */
    val spotLabel: String = label.removePrefix(rowLabel),
    val rowIndex: Int = 0,
    /** The section the seat is in, by bare id: rows are runs within one section. */
    val sectionId: String = "",
    /** Degrees, as the web map turns a seat with its row. */
    val rotation: Double = 0.0,
    /** Its block's drawing ("seat", "bike", …); null draws a disc. */
    val icon: String? = null,
    /** The room its block gives each seat (spot spacing across, row spacing deep); null when the block isn't known. */
    val cellWidth: Double? = null,
    val cellDepth: Double? = null,
) {
    /**
     * [Unavailable] is sold or held by someone else. [Withheld] is not for sale — withheld by the
     * house, or a companion seat this buyer can't take with its wheelchair space — and is drawn apart
     * from a taken seat, as the web map does: nobody bought it.
     */
    enum class State { Available, Selected, Owned, Unavailable, Withheld }

    /** Free to this buyer: in their pick, or free to sell and not already theirs — the web's `#freeForBuyer`. */
    fun freeFor(pick: Collection<String>): Boolean = bareId in pick || (free && !owned)

    val bareId: String get() = SpotIds.bare(id.raw)
    val isPairedCompanion: Boolean get() = pairedSpaceIds.isNotEmpty()

    companion object {
        const val KIND_SPOT = "spot"
    }
}

/**
 * The seats to let go when an addition to a booking is left: only the picks
 * this sheet held itself ([heldHere], bare ids). A seat the key already held
 * when the map loaded — from the booking screen, say — shows as picked but
 * stays held.
 */
fun picksToRelease(picked: List<Seat>, heldHere: Set<String>): List<Id> =
    picked.filter { it.bareId in heldHere }.map { it.id }

data class SectionSeats(val seats: List<Seat>, val heldSpotIds: List<Id>)

data class SessionQuote(
    val subtotal: Int,
    val discountTotal: Int,
    val taxTotal: Int,
    val tipTotal: Int,
    val total: Int,
    val taxCalculationId: String?,
    /** The pass or membership the basket was priced with, so a card quote is never read as a pass's. */
    val creditId: Id? = null,
    val donationTotal: Int = 0,
    /** [taxTotal] by jurisdiction, as the receipt splits it; empty when there is none to show. */
    val taxLines: List<CheckoutTaxLine> = emptyList(),
    /** What the applied gift card code takes off, as the preview credits it. */
    val giftCardTotal: Int = 0,
    /** Whether the discount code took something off (its own credit, or the discount total). */
    val discountApplied: Boolean = discountTotal > 0,
)

/** One jurisdiction's part of a quote's tax: "QST", 1197. */
@Serializable
data class CheckoutTaxLine(val jurisdiction: String, val amount: Int)

/**
 * The tax rows of a checkout summary, label and cents: one per jurisdiction, named as the receipt
 * names them, or the one [fallbackLabel] row when the quote has no split to show. None without tax.
 */
fun checkoutTaxRows(lines: List<CheckoutTaxLine>, taxCents: Int, fallbackLabel: String): List<Pair<String, Int>> = when {
    taxCents <= 0 -> emptyList()
    lines.isEmpty() -> listOf(fallbackLabel to taxCents)
    else -> lines.map { it.jurisdiction to it.amount }
}

sealed interface QuoteResult {
    data class Priced(val quote: SessionQuote) : QuoteResult

    /**
     * Refused, with the input the server named ([field], `discountCode`, `giftCardCode`…) when it did.
     * The preview still says what each code took off ([credits] by kind, [discountTotal]) and every
     * input it refused ([errors]): one code's refusal (a discount past its cap) never makes another
     * code it credited (a gift card) look refused.
     */
    data class Rejected(
        val message: String,
        val field: String? = null,
        val errors: List<OperationError> = emptyList(),
        val credits: Map<String, Int> = emptyMap(),
        val discountTotal: Int = 0,
    ) : QuoteResult {
        /** The server's words for [field]'s input alone, when it refused that one. */
        fun message(field: String): String? = errors.firstOrNull { it.field?.lastOrNull() == field }?.message
    }
}

sealed interface WaitlistJoin {
    data class Joined(val position: Int?) : WaitlistJoin
    data class Failed(val message: String) : WaitlistJoin
}

/** What the buyer is checking out. */
data class SessionOrder(
    val sessionId: Id,
    val prices: List<Pair<Id, Int>>?,
    val attendee: Attendee = Attendee.Myself,
    val guestName: String? = null,
    val guestEmail: String? = null,
    /** The held seats, in the order they were held — with guests, the primary place's spot alone. */
    val spotIds: List<Id> = emptyList(),
    /** The guests the buyer brings: a session item each, paid the same way as the primary place. */
    val guests: List<PartyGuestOrder> = emptyList(),
    val spotHolderKey: String?,
    val creditId: Id?,
    val discountCode: String?,
    val giftCardCode: String?,
    val tipAmount: Int?,
    /** An optional gift to the business, in cents. */
    val donationAmount: Int? = null,
    val formData: List<Pair<String, String>>?,
    /** A guest buyer's details, on checkout — with the challenge token. */
    val buyer: BuyerInput? = null,
    /** A guest buyer's email alone, on the preview. */
    val previewBuyer: BuyerInput? = null,
    /** The waiting room's admission, on a high-demand session. */
    val admissionToken: String? = null,
    /** The buyer ticked the door age rule's checkbox; sent only when the session has a minimum age. */
    val ageRuleAccepted: Boolean? = null,
)

/**
 * The ticket picker's quantities and limits, as the web's
 * `ChosenPriceSelection` computes them.
 */
data class TicketSelection(
    val types: List<TicketType>,
    val remainingCapacity: Int?,
    /** The most tickets one order may take across every type together, or null for no order-wide limit. */
    val maxTicketsPerOrder: Int? = null,
    val quantities: Map<Id, Int> = emptyMap(),
    /** The rows the picker lists: [types] plus the closed tiers kept on show, in the business's order. */
    val listed: List<TicketType> = types,
) {
    val sellsTicketTypes: Boolean get() = types.isNotEmpty()

    /** The types a seat at a time is one ticket of: every type not sold in sets. */
    private val singleTypes: List<TicketType> get() = types.filter { !it.soldInSets }

    /** Tickets already claimed by every type but [type]. */
    private fun ticketsElsewhere(type: TicketType): Int =
        types.filter { it.id != type.id }.sumOf { quantity(it) }

    fun quantity(type: TicketType): Int = quantities[type.id] ?: 0

    /**
     * Its per-order cap, its own allocation, and the session's remaining places and the order-wide
     * ticket limit, each less the other types — in tickets, rounded down to whole sets of [type].
     */
    fun ceiling(type: TicketType): Int = ceiling(type, orderLimit = true)

    private fun ceiling(type: TicketType, orderLimit: Boolean): Int {
        if (type.closed != null) return 0
        var limit = Int.MAX_VALUE
        type.maxPerOrder?.let { limit = min(limit, type.wholeSets(it)) }
        type.available?.let { limit = min(limit, type.wholeSets(it)) }
        val others = ticketsElsewhere(type)
        remainingCapacity?.let { capacity -> limit = min(limit, type.wholeSets(capacity - others)) }
        if (orderLimit) maxTicketsPerOrder?.let { cap -> limit = min(limit, type.wholeSets(cap - others)) }
        return max(0, limit)
    }

    sealed interface Note {
        data object SoldOut : Note
        /** A listed tier whose sales are over. */
        data object SalesEnded : Note
        data class Left(val count: Int) : Note
        data class Max(val count: Int) : Note
    }

    /**
     * Sold out is judged without the order-wide limit: a type the buyer can't add to because the rest
     * of the order used the limit up still has seats, and calling it sold out would send them away.
     */
    fun note(type: TicketType): Note? {
        val ticketsLeft = type.available?.let { max(0, it) }
        return when {
            type.closed == TicketType.Closed.Ended -> Note.SalesEnded
            type.closed == TicketType.Closed.SoldOut -> Note.SoldOut
            ceiling(type, orderLimit = false) == 0 && quantity(type) == 0 -> Note.SoldOut
            RemainingCount.isShown(ticketsLeft) -> Note.Left(ticketsLeft!!)
            type.maxPerOrder != null -> Note.Max(type.maxPerOrder)
            else -> null
        }
    }

    /** [quantity] tickets of [type], clamped to what is left and rounded down to whole sets on a group rate. */
    fun withQuantity(type: TicketType, quantity: Int): TicketSelection {
        val clamped = type.wholeSets(quantity.coerceIn(0, ceiling(type)))
        return copy(quantities = if (clamped == 0) quantities - type.id else quantities + (type.id to clamped))
    }

    /** One more set — one more ticket, on a type not sold in sets. */
    fun increment(type: TicketType) = withQuantity(type, quantity(type) + type.step)

    /** One fewer set — one fewer ticket, on a type not sold in sets. */
    fun decrement(type: TicketType) = withQuantity(type, quantity(type) - type.step)

    /** The most admissions this order could take: every type's own limits together, within the session's places and the order-wide limit. */
    val largestParty: Int
        get() {
            if (!sellsTicketTypes) return 1
            var total = 0L
            types.forEach { type ->
                val byCap = type.maxPerOrder?.let { type.wholeSets(it).toLong() } ?: Int.MAX_VALUE.toLong()
                val byAllocation = type.available?.let { type.wholeSets(it).toLong() } ?: Int.MAX_VALUE.toLong()
                total += min(byCap, byAllocation)
            }
            remainingCapacity?.let { total = min(total, it.toLong()) }
            maxTicketsPerOrder?.let { total = min(total, it.toLong()) }
            return total.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        }

    /**
     * The party fitted to a pick of [seats]: grown to a ticket for each seat, with the tickets it added
     * recorded per type in [added], and shrunk again from those when the pick gets smaller. Tickets the
     * buyer chose themselves are never taken back. Returns the selection and what the pick has added.
     */
    fun fittingParty(seats: Int, added: Map<Id, Int>): Pair<TicketSelection, Map<Id, Int>> {
        if (!sellsTicketTypes) return this to added
        if (partySize < seats) {
            val raised = raisingParty(seats)
            val grown = added.toMutableMap()
            raised.quantities.forEach { (id, quantity) ->
                val before = quantities[id] ?: 0
                if (quantity > before) grown[id] = (grown[id] ?: 0) + quantity - before
            }
            return raised to grown
        }
        var next = this
        val left = added.toMutableMap()
        singleTypes.forEach { type ->
            val extra = left[type.id] ?: 0
            if (next.partySize <= seats || extra <= 0) return@forEach
            val drop = minOf(extra, next.partySize - seats, next.quantity(type))
            next = next.withQuantity(type, next.quantity(type) - drop)
            if (extra > drop) left[type.id] = extra - drop else left.remove(type.id)
        }
        return next to left
    }

    /**
     * The party made exactly [seats] tickets, where every seat is a ticket: a ticket added or taken
     * away for each seat picked or let go — [type]'s first, when a stepper asked for one — then the
     * types already picked, the last-listed first when shrinking.
     */
    fun seatedParty(seats: Int, type: TicketType? = null): TicketSelection {
        if (!sellsTicketTypes) return this
        var next = this
        // A seat is one ticket: a type sold in sets never takes one.
        if (type != null && !type.soldInSets && next.partySize != seats) next = next.withQuantity(type, next.quantity(type) + seats - next.partySize)
        if (next.partySize < seats) return next.raisingParty(seats)
        singleTypes.asReversed().forEach { other ->
            if (next.partySize > seats) next = next.withQuantity(other, next.quantity(other) - (next.partySize - seats))
        }
        return next
    }

    /** The party grown to [count] admissions when it is smaller, adding to the types already picked first — a seat brings its ticket. */
    fun raisingParty(count: Int): TicketSelection {
        if (!sellsTicketTypes) return this
        var next = this
        // Grown a person at a time, so on the one-person types only.
        (singleTypes.filter { quantity(it) > 0 } + singleTypes.filter { quantity(it) == 0 }).forEach { type ->
            if (next.partySize < count) next = next.withQuantity(type, next.quantity(type) + (count - next.partySize))
        }
        return next
    }

    /** Admissions in the order: one per ticket. */
    val partySize: Int get() = if (sellsTicketTypes) types.sumOf { quantity(it) } else 1

    fun subtotal(sessionPrice: Int): Int =
        if (!sellsTicketTypes) sessionPrice else types.sumOf { it.unitPrice * quantity(it) }

    /** Per-ticket fees a pass or membership leaves to money on this order. */
    val feeOnEntitlement: Int get() = types.sumOf { it.feeOnEntitlement * quantity(it) }

    /**
     * The order's money, as the summary lists it: the tickets alone, then each distinct per-ticket fee
     * once — an Adult and a Child carrying the same venue fee read as one charge. Together they add up
     * to [subtotal], which is what the server quotes. The web's `ticketLineItems`.
     */
    val pickedLines: List<TicketLine>
        get() = types.filter { quantity(it) > 0 }.map { type ->
            TicketLine(type.name, quantity(type), (type.unitPrice - type.feeAmount) * quantity(type), type.soldInSets)
        }

    val feeLines: List<TicketFeeLine>
        get() = types.filter { quantity(it) > 0 && it.feeAmount > 0 }
            .groupBy { it.feeAmount to it.feeName.orEmpty() }
            .map { (key, group) -> TicketFeeLine(key.second.ifEmpty { null }, key.first, group.sumOf { quantity(it) }) }

    val priceInputs: List<Pair<Id, Int>>?
        get() {
            if (!sellsTicketTypes) return null
            val picked = types.filter { quantity(it) > 0 }.map { it.id to quantity(it) }
            return picked.ifEmpty { null }
        }
}

/**
 * Spot ids come in two spellings: `gid://Sessions/Spot/<raw>` on `Spot.id`
 * and in `EntityRef` inputs, and the bare row id in `viewerHeldSpotIds`,
 * `viewerSpotIds` and the `unavailable` runs. Compare them bare.
 */
object SpotIds {
    fun bare(id: String): String = if (id.startsWith("gid://")) id.substringAfterLast('/') else id

    /** A spot expanded from a block is `<blockId>-<row>-<spot>`; null for any other id. */
    fun blockId(id: String): String? {
        val parts = bare(id).split('-')
        if (parts.size < 3 || parts[parts.size - 1].toIntOrNull() == null || parts[parts.size - 2].toIntOrNull() == null) return null
        return parts.dropLast(2).joinToString("-")
    }

    /** Expands `unavailable` rows (flat `[from, length, …]` pairs of spot indices) into bare spot ids. */
    internal fun unavailable(rows: List<SpotRowRunsDto>): Set<String> = buildSet {
        for (row in rows) {
            val blockId = bare(row.blockId)
            row.runs.chunked(2).filter { it.size == 2 }.forEach { (from, length) ->
                for (index in from until from + max(0, length)) add("$blockId-${row.rowIndex}-$index")
            }
        }
    }
}

/** A section's seats with their state for this session, in the web's `SpotMapModel` order. */
internal object SeatLayout {
    /**
     * [selected] is the pick, in the order it was held; null reads it from [viewerHeld]. [maxSeats] is
     * how many seats the order can take — 1 when the session sells one admission, so a pick is one seat.
     */
    fun seats(
        spots: List<SpotDto>,
        unavailable: List<SpotRowRunsDto>,
        viewerHeld: List<Id>,
        viewerOwned: List<Id>,
        selected: List<String>?,
        sectionName: String? = null,
        pairedCompanions: List<PairedCompanionSpotDto> = emptyList(),
        maxSeats: Int = 1,
        sectionId: String = "",
        blocks: List<SpotBlockDto> = emptyList(),
    ): List<Seat> {
        val blocked = SpotIds.unavailable(unavailable)
        val blockById = blocks.associateBy { SpotIds.bare(it.id.raw) }
        val held = viewerHeld.map { SpotIds.bare(it.raw) }
        val owned = viewerOwned.map { SpotIds.bare(it.raw) }.toSet()
        val pairs = pairedCompanions.associate { pair -> SpotIds.bare(pair.spotId.raw) to pair.wheelchairSpotIds.map { SpotIds.bare(it.raw) } }
        val base = spots.map { spot ->
            val bare = SpotIds.bare(spot.id.raw)
            val block = SpotIds.blockId(bare)?.let { blockById[it] }
            Seat(
                spot.id, spot.label, spot.rowLabel, spot.x, spot.y, spot.accessible, spot.obstructedView, spot.kind == "wheelchair", sectionName,
                state = Seat.State.Available,
                rotation = spot.rotation,
                icon = block?.icon,
                cellWidth = block?.spotSpacing,
                cellDepth = block?.rowSpacing,
                pairedSpaceIds = pairs[bare].orEmpty(),
                owned = bare in owned,
                // A viewer's own live hold is in the runs too; it's their pick, never a seat taken from them.
                free = bare in held || (spot.holdReason == null && bare !in blocked),
                kind = spot.kind,
                spotLabel = spot.spotLabel.ifEmpty { spot.label.removePrefix(spot.rowLabel) },
                rowIndex = spot.rowIndex,
                sectionId = sectionId,
                withheld = spot.holdReason != null,
            )
        }
        // Seats crowded closer than a seat's width drawn clear of each other, each at its own size.
        val placed = separatedPositions(base.map { RowSpacingPoint(it.x, it.y, it.rotation, it.cellWidth ?: 0.0, it.cellDepth ?: 0.0) })
        val fitted = base.mapIndexed { index, seat ->
            val (x, y) = placed[index]
            if (x == seat.x && y == seat.y) seat else seat.copy(x = x, y = y)
        }
        return resolving(fitted, selected ?: held, maxSeats)
    }

    /**
     * Each seat's state for the pick [held] — the web `SpotMapModel`'s `#stateFor`. A paired companion
     * seat is the buyer's only beside one of its wheelchair spaces: one they own, one in the pick (while
     * the order has room for one more seat), or a free one a tap picks with it (while it has room for
     * two). Otherwise it's not for sale to them — drawn like a withheld seat, never as one a tap would
     * hold and the checkout then refuse.
     */
    fun resolving(seats: List<Seat>, held: List<String>, maxSeats: Int): List<Seat> {
        val picked = held.toSet()
        val owned = seats.filter { it.owned }.map { it.bareId }.toSet()
        val byId = seats.associateBy { it.bareId }
        return seats.map { seat ->
            val cleared = seat.copy(pairedSpaceId = null, pairedSpaceLabel = null)
            val space = if (maxSeats >= 2) seat.pairedSpaceIds.firstNotNullOfOrNull { id -> byId[id]?.takeIf { it.free && !it.owned } } else null
            when {
                seat.bareId in picked -> cleared.copy(state = Seat.State.Selected)
                seat.owned -> cleared.copy(state = Seat.State.Owned)
                // Withheld before taken, as the web's `#stateFor` orders them.
                !seat.free -> cleared.copy(state = if (seat.withheld) Seat.State.Withheld else Seat.State.Unavailable)
                !seat.isPairedCompanion || seat.pairedSpaceIds.any { it in owned } -> cleared.copy(state = Seat.State.Available)
                seat.pairedSpaceIds.any { it in picked } ->
                    cleared.copy(state = if (picked.size + 1 <= maxSeats) Seat.State.Available else Seat.State.Withheld)
                space != null -> cleared.copy(state = Seat.State.Available, pairedSpaceId = space.bareId, pairedSpaceLabel = space.label)
                else -> cleared.copy(state = Seat.State.Withheld)
            }
        }
    }

    /** What a tap on a seat does to the pick. */
    sealed interface Tap {
        /** Let these seats go; the rest of the pick stays. */
        data class Release(val ids: List<String>) : Tap

        /** Hold these seats, then let [releasing] go. A seat already held is held again with them, so the pair's holds lapse together. */
        data class Hold(val ids: List<String>, val releasing: List<String>) : Tap
    }

    /**
     * A tap on the pick lets it go, with any companion seat that was only the buyer's beside it. A tap
     * on a companion picks its free space with it, or joins the space already picked. Any other seat
     * replaces the pick — tapping a different seat obviously means "that one instead" — unless
     * [adding]: where every seat is a ticket, a tap adds the seat to the party, as on the web.
     */
    fun tap(seat: Seat, seats: List<Seat>, held: List<String>, adding: Boolean = false): Tap? {
        if (seat.bareId in held) {
            val rest = held - seat.bareId
            val owned = seats.filter { it.owned }.map { it.bareId }.toSet()
            val byId = seats.associateBy { it.bareId }
            val kept = rest.filter { id ->
                val companion = byId[id]
                companion == null || !companion.isPairedCompanion || companion.pairedSpaceIds.any { it in rest || it in owned }
            }
            return Tap.Release(held.filterNot { it in kept })
        }
        if (seat.state != Seat.State.Available) return null
        val replaced = if (adding) emptyList() else held
        seat.pairedSpaceId?.let { return Tap.Hold(listOf(it, seat.bareId), releasing = replaced) }
        if (seat.isPairedCompanion && seat.pairedSpaceIds.any { it in held }) return Tap.Hold(held + seat.bareId, releasing = emptyList())
        return Tap.Hold(listOf(seat.bareId), releasing = replaced)
    }

    /**
     * The pick one seat smaller, as a ticket stepper's − leaves it — the web `SpotMapModel`'s
     * `removeEdge`: the party keeps the best of the seats it has rather than moving, so the seat at
     * its edge goes. Wheelchair spaces stay first — they are why the order was placed — and a
     * companion seat only beside a space it keeps; [BestAvailable] hands out neither.
     */
    fun withoutEdge(held: List<String>, seats: List<Seat>, stage: SeatMapStage?): List<String> {
        val target = held.size - 1
        if (target <= 0) return emptyList()
        val byId = seats.associateBy { it.bareId }
        val owned = seats.filter { it.owned }.map { it.bareId }.toSet()
        val party = held.mapNotNull { byId[it] }
        val kept = mutableListOf<String>()
        party.forEach { if (kept.size < target && it.kind == "wheelchair") kept += it.bareId }
        party.forEach { seat ->
            val locked = seat.isPairedCompanion && seat.pairedSpaceIds.none { it in kept || it in owned }
            if (kept.size < target && seat.kind == "companion" && !locked) kept += seat.bareId
        }
        val among = held.toSet()
        kept += BestAvailable.spots(seats, target - kept.size, stage) { it.bareId in among }
        return held.filter { it in kept }
    }

    /**
     * The pick cut to [count] seats when the party shrinks: every seat that isn't a paired companion
     * first — the wheelchair space is why the pair was picked — then companion seats still beside a
     * space it keeps. Never below one seat: a
     * held seat with no tickets yet is the buyer's to keep while they choose.
     */
    fun trimmed(held: List<String>, seats: List<Seat>, count: Int): List<String> {
        val limit = max(1, count)
        if (held.size <= limit) return held
        val byId = seats.associateBy { it.bareId }
        val owned = seats.filter { it.owned }.map { it.bareId }.toSet()
        val kept = mutableListOf<String>()
        held.filter { byId[it]?.isPairedCompanion != true }.forEach { if (kept.size < limit) kept += it }
        held.forEach { id ->
            val seat = byId[id] ?: return@forEach
            if (kept.size < limit && seat.isPairedCompanion && seat.pairedSpaceIds.any { it in kept || it in owned }) kept += id
        }
        return held.filter { it in kept }
    }

    /** A little over a third of the closest distance between two seats in a row, so neighbours keep a gap. */
    fun seatRadius(seats: List<Seat>): Double {
        var closest = Double.POSITIVE_INFINITY
        // A row is its block's: every block of a studio's map can call its row "1", and
        // two bikes in different blocks can sit a sliver apart without being neighbours.
        seats.groupBy { (SpotIds.blockId(SpotIds.bare(it.id.raw)) ?: "") to it.rowLabel }.values.forEach { row ->
            row.map { it.x }.sorted().zipWithNext().forEach { (a, b) -> if (b - a > 0) closest = min(closest, b - a) }
        }
        return if (closest.isFinite()) closest * 0.36 else 0.5
    }
}

@Serializable internal data class SessionActivityDto(
    val id: Id,
    val name: String,
    /** `ActivityType`: only a performance's places are called tickets. */
    val type: String? = null,
    val showtimeCount: Int? = null,
    val description: String? = null,
    val stripePublishableKey: String? = null,
    val posterImage: CoverDto? = null,
    val coverImage: CoverDto? = null,
    val business: SessionBusinessDto,
    val registrationBlocks: List<RegistrationBlockWireDto> = emptyList(),
)

@Serializable internal data class IndividualsDto(val allowed: Boolean = true, val limit: Int? = null)

@Serializable internal data class AgeDto(
    val minimumAge: Int? = null,
    val maximumAge: Int? = null,
    /** Staff check [minimumAge] against photo ID at the door: the door age rule. */
    val checkedAtDoor: Boolean = false,
)

@Serializable internal data class SessionRestrictionsDto(val individuals: IndividualsDto = IndividualsDto(), val age: AgeDto? = null)

@Serializable internal data class WaitlistDto(val enabled: Boolean = false, val automatic: Boolean = false, val countVisibility: String = "visible")

@Serializable internal data class ParticipantsDto(val mode: String = "selfOnly", val guestDetails: String? = null)

@Serializable internal data class SessionRegistrationDto(
    val status: String,
    val acceptsTips: Boolean = false,
    val acceptsDonations: Boolean = false,
    /** Markdown in the viewer's language; absent from an older server. */
    val donationMessage: String? = null,
    /** `automatic` charges at booking; `manual` books now and collects later. */
    val paymentCollection: String? = null,
    val maxTicketsPerOrder: Int? = null,
    /** A sellout on-sale: buyers go through the waiting room. */
    val highDemand: Boolean = false,
    val restrictions: SessionRestrictionsDto = SessionRestrictionsDto(),
    val waitlist: WaitlistDto = WaitlistDto(),
    val participants: ParticipantsDto = ParticipantsDto(),
)

@Serializable internal data class ChildNameDto(val full: String = "")

@Serializable internal data class ChildUserDto(val name: ChildNameDto = ChildNameDto())

@Serializable internal data class ManagedChildDto(val id: Id, val age: Int? = null, val user: ChildUserDto? = null)

@Serializable internal data class SessionMeDto(
    val managedChildren: List<ManagedChildDto> = emptyList(),
    val user: SessionViewerDto? = null,
)

@Serializable internal data class SessionViewerDto(val avatar: SessionImageRefDto? = null, val name: SessionViewerNameDto? = null)

@Serializable internal data class SessionViewerNameDto(val full: String? = null)

@Serializable internal data class SessionImageRefDto(val url: String? = null, val thumbhash: String? = null)

@Serializable internal data class SessionBusinessBrandDto(val icon: SessionImageRefDto? = null)

@Serializable internal data class PriceDto(
    val id: Id,
    val selection: String,
    val name: String,
    val description: String? = null,
    val amount: Int = 0,
    val effectiveAmount: Int? = null,
    val feeAmount: Int = 0,
    val feeName: String? = null,
    /** `covered` or `charged`: who pays `feeAmount` on a pass seat. */
    val feeEntitlementPolicy: String? = null,
    val maxPerOrder: Int? = null,
    val available: Int? = null,
    val onSale: Boolean = false,
    /** How many the buyer picks at a time — 4 on a group rate; absent on an older server, which sells one at a time. */
    val quantityStep: Int = 1,
    /** `onSale`, `notYetOnSale`, `soldOut`, `ended` or `paused`; a value this client doesn't know is not listed. */
    val saleStatus: String? = null,
    /** Keep a sold-out or ended tier on the picker. */
    val showWhenClosed: Boolean = false,
) {
    val pickable: Boolean get() = selection == "chosen" && onSale

    /** Why a listed-but-closed tier can't be picked; null for one on sale or not listed at all. */
    val closedListing: TicketType.Closed?
        get() = when {
            selection != "chosen" || onSale || !showWhenClosed -> null
            saleStatus == "soldOut" -> TicketType.Closed.SoldOut
            saleStatus == "ended" -> TicketType.Closed.Ended
            else -> null
        }
}

@Serializable internal data class SpotRefDto(val id: Id, val label: String)

@Serializable internal data class SessionBookingDto(
    val id: Id,
    val status: String,
    val admissions: Int? = null,
    val waitlistPosition: Int? = null,
    val spot: SpotRefDto? = null,
)

@Serializable internal data class StageDto(
    val kind: String,
    val label: String? = null,
    val x: Double,
    val y: Double,
    val width: Double,
    val depth: Double,
    val rotation: Double = 0.0,
    val icon: String? = null,
    val labelDisplay: String? = null,
)

@Serializable internal data class SpotMapElementDto(
    val kind: String,
    val label: String? = null,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val rotation: Double = 0.0,
)

@Serializable internal data class SpotSectionDto(
    val id: Id,
    val name: String,
    val assignment: String,
    val capacity: Int? = null,
    val priceCents: Int? = null,
    val priceLabel: String? = null,
    val sortOrder: Int = 0,
)

@Serializable internal data class SpotMapLayoutDto(
    val id: Id,
    val name: String,
    val holdSeconds: Int = 600,
    val stage: StageDto? = null,
    val elements: List<SpotMapElementDto> = emptyList(),
    val sections: List<SpotSectionDto> = emptyList(),
)

@Serializable internal data class IdRefDto(val id: Id)

@Serializable internal data class SectionAvailabilityDto(val section: IdRefDto, val available: Int = 0, val total: Int = 0, val priceCents: Int? = null)

@Serializable internal data class SessionSpotMapDto(
    val map: SpotMapLayoutDto,
    val sections: List<SectionAvailabilityDto> = emptyList(),
    val viewerHeldSpotIds: List<Id> = emptyList(),
    val viewerSpotIds: List<Id> = emptyList(),
    @Contextual val viewerHoldExpiresAt: Instant? = null,
)

@Serializable internal data class SessionStaffMemberDto(
    val id: Id,
    val name: ChildNameDto? = null,
    val profileImage: CoverDto? = null,
)
@Serializable internal data class SessionStaffAssignmentDto(val id: Id, val staffMember: SessionStaffMemberDto? = null)

@Serializable internal data class BookableSessionDto(
    val id: Id,
    val metadata: List<MetadataEntryDto> = emptyList(),
    val lineup: BillingLineupDto? = null,
    val name: String? = null,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val status: String = "",
    val price: Int = 0,
    val availability: String? = null,
    @Contextual val freeCancellationUntil: Instant? = null,
    val admissionCount: Int = 0,
    /** Capped general admission: Continue holds the places (`HoldSessionPlaces`). */
    val holdsPlaces: Boolean = false,
    /** What the viewer may still add on a high-demand on-sale; null when no per-buyer limit applies. */
    val viewerTicketsRemaining: Int? = null,
    val calendar: CalendarDto? = null,
    val location: NamedLocationDto? = null,
    val staff: List<SessionStaffAssignmentDto> = emptyList(),
    val activity: SessionActivityDto? = null,
    val registration: SessionRegistrationDto,
    val prices: List<PriceDto> = emptyList(),
    val myBooking: SessionBookingDto? = null,
    /** A queued or offered place, which `myBooking` leaves out. */
    val myWaitlistBooking: SessionBookingDto? = null,
    val spotMap: SessionSpotMapDto? = null,
    val paymentResolution: BookingResolutionDto? = null,
)

@Serializable internal data class NamedLocationDto(
    val name: String,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable internal data class SessionBookingData(
    val services: BotChallengeServicesDto? = null,
    val me: SessionMeDto? = null,
    val session: BookableSessionDto? = null,
)
@Serializable internal data class SessionBusinessDto(
    val id: Id,
    val name: String,
    val guestCheckoutEnabled: Boolean = false,
    /** Null on an answer kept from before it was asked: checkout then offers the code. */
    val hasDiscounts: Boolean? = null,
    /** Null on an answer kept from before it was asked: checkout then offers the code. */
    val hasGiftCards: Boolean? = null,
    val brand: SessionBusinessBrandDto? = null,
    val stripe: BusinessStripeClearingDto? = null,
    /** Its time zone, which a membership's hold days are told in. */
    val localization: LocalizationDto? = null,
)

@Serializable internal data class JoinWaitlistBookingDto(val id: Id, val status: String, val waitlistPosition: Int? = null)

@Serializable internal data class JoinWaitlistPayload(val booking: JoinWaitlistBookingDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class JoinWaitlistData(val joinBookingWaitlist: JoinWaitlistPayload)

@Serializable private data class JoinWaitlistVars(
    val session: EntityRef,
    val participant: SessionParticipant? = null,
    val admissions: Int? = null,
    val intendedPaymentMethod: String? = null,
    /** A signed-out guest joining the waitlist. */
    val buyer: BuyerInput? = null,
    /**
     * The registration form's answers. A waiver that needs a signature is
     * signed here: a promotion confirms the queued place without asking again.
     */
    val formData: List<SessionFormEntry>? = null,
)

@Serializable internal data class SpotDto(
    val id: Id,
    val label: String,
    val rowLabel: String = "",
    val spotLabel: String = "",
    val rowIndex: Int = 0,
    val x: Double,
    val y: Double,
    val rotation: Double = 0.0,
    val kind: String = "spot",
    val accessible: Boolean = false,
    val obstructedView: Boolean = false,
    val holdReason: String? = null,
)

@Serializable internal data class SpotRowRunsDto(val blockId: String, val rowIndex: Int, val runs: List<Int> = emptyList())

@Serializable internal data class SectionSpotMapDto(val id: Id, val spots: List<SpotDto> = emptyList(), val blocks: List<SpotBlockDto> = emptyList())

/** What a block's seats are drawn as ("seat", "bike", …), and the room each gets. */
@Serializable internal data class SpotBlockDto(val id: Id, val icon: String? = null, val spotSpacing: Double = 1.0, val rowSpacing: Double = 1.0)

/** A companion seat the session sells only beside one of its wheelchair spaces. */
@Serializable internal data class PairedCompanionSpotDto(val spotId: Id, val wheelchairSpotIds: List<Id> = emptyList())

@Serializable internal data class SectionSessionSpotMapDto(
    val map: SectionSpotMapDto,
    val unavailable: List<SpotRowRunsDto> = emptyList(),
    val viewerHeldSpotIds: List<Id> = emptyList(),
    val viewerSpotIds: List<Id> = emptyList(),
    val pairedCompanionSpots: List<PairedCompanionSpotDto> = emptyList(),
)

@Serializable internal data class SectionSessionDto(val id: Id, val spotMap: SectionSessionSpotMapDto? = null)

@Serializable internal data class SectionSpotsData(val session: SectionSessionDto? = null)

@Serializable internal data class HoldPayload(
    val heldSpots: List<SpotRefDto> = emptyList(),
    val unavailableSpots: List<SpotRefDto> = emptyList(),
    @Contextual val expiresAt: Instant? = null,
    val errors: List<OperationError> = emptyList(),
)

/** What `holdSessionPlaces` answered, in the model's terms. */
data class PlaceHoldAnswer(
    val hold: Hold?,
    /** `FULL`, `RENEWAL_SPENT` or `BUSY`. */
    val refusal: String?,
    val placesLeft: Int?,
    val serverTime: Instant,
    /** The server answered with errors and no hold: treated as no answer. */
    val failed: Boolean = false,
) {
    data class Hold(val places: Int, val expiresAt: Instant, val scarce: Boolean)
}

/** What a seat hold answered: the bare ids held, the first error, and when the held seats lapse. */
data class SpotHoldResult(val held: Set<String>, val error: String?, val expiresAt: Instant?)

@Serializable internal data class PlaceHoldDto(val places: Int, @Contextual val expiresAt: Instant, val scarce: Boolean)

@Serializable internal data class HoldPlacesPayload(
    val hold: PlaceHoldDto? = null,
    val refusal: String? = null,
    val placesLeft: Int? = null,
    @Contextual val serverTime: Instant,
    val errors: List<OperationError> = emptyList(),
)

@Serializable internal data class HoldPlacesData(val holdSessionPlaces: HoldPlacesPayload)

@Serializable internal data class ReleasePlacesPayload(val errors: List<OperationError> = emptyList())

@Serializable internal data class ReleasePlacesData(val releaseSessionPlaces: ReleasePlacesPayload)

@Serializable private data class HoldPlacesVars(
    val session: EntityRef,
    val places: Int,
    val holderKey: String,
    val admissionToken: String? = null,
)

@Serializable private data class ReleasePlacesVars(val session: EntityRef, val holderKey: String)

@Serializable internal data class HoldData(val holdSpots: HoldPayload)

@Serializable internal data class ReleasePayload(val releasedCount: Int = 0, val errors: List<OperationError> = emptyList())

@Serializable internal data class ReleaseData(val releaseSpots: ReleasePayload)

/** A fulfilled session order: its confirmation code and receipt, when the server read them back, and its bookings. */
data class CompletedSessionPurchase(
    val confirmationCode: String?,
    val receiptUrl: String?,
    val bookings: List<CheckoutBooking> = emptyList(),
    /** The cards that paid, for the booked payment card's "Visa •••• 4242". */
    val cards: List<PaidCard> = emptyList(),
)

@Serializable internal data class SessionCheckoutData(val checkout: EntryCheckoutPayload)

@Serializable internal data class CompleteSessionData(val completePurchase: CompleteEntryPayload)

@Serializable private data class SessionBookingVars(val id: Id, val spotHolderKey: String?, val forGuest: Boolean = false)

@Serializable private data class SectionSpotsVars(val id: Id, val section: EntityRef, val spotHolderKey: String?)

@Serializable private data class HoldVars(
    val session: EntityRef,
    val spots: List<EntityRef>,
    val holderKey: String,
    /** The waiting room's admission, on a high-demand session. */
    val admissionToken: String? = null,
)

@Serializable private data class EnterWaitingRoomVars(val session: EntityRef)

@Serializable internal data class EnterWaitingRoomPayload(
    val url: String? = null,
    val errors: List<OperationError> = emptyList(),
)

@Serializable internal data class EnterWaitingRoomData(val enterWaitingRoom: EnterWaitingRoomPayload)

@Serializable private data class ReleaseVars(val session: EntityRef, val holderKey: String, val spots: List<EntityRef>?)

/** The checkout's top-level arguments, sent as the operation's variables. */
@Serializable internal data class SessionCheckoutInput(
    val items: List<TicketedSessionItem>,
    val formData: List<SessionFormEntry>? = null,
    val discountCode: String? = null,
    val giftCardCode: String? = null,
    val tipAmount: Int? = null,
    val donationAmount: Int? = null,
    val taxCalculationId: String? = null,
    val buyer: BuyerInput? = null,
    /** Admissions from a high-demand session's waiting room; only the checkout declares it. */
    val admissionTokens: List<String>? = null,
    /** The buyer confirmed the session's door age rule; only the checkout declares it, and only a minimum age sends it. */
    val ageRuleAccepted: Boolean? = null,
    /** The buyer's marketing touches; only the checkout declares it. */
    val attribution: AttributionInput? = null,
)

@Serializable internal data class TicketedSessionItem(val session: TicketedSessionItemInput)

@Serializable internal data class TicketedSessionItemInput(
    val id: Id,
    val prices: List<PriceQuantity>? = null,
    // No default: the client doesn't encode defaults, and the line must name who attends.
    val participant: SessionParticipant,
    val spots: List<Id>? = null,
    val spotHolderKey: String? = null,
    val useEntitlement: Id? = null,
)

/**
 * `PriceQuantityInput`. [spots] names the seats a seated addition puts this
 * price's tickets in; null is left out (the client's `explicitNulls = false`).
 */
@Serializable internal data class PriceQuantity(val price: Id, val quantity: Int, val spots: List<Id>? = null)

/**
 * `ParticipantSelectionInput`, a `@oneOf`: exactly one branch is set, and the
 * client's `explicitNulls = false` leaves the others out.
 */
@Serializable internal data class SessionParticipant(
    val self: Boolean? = null,
    val familyMember: Id? = null,
    val guest: GuestParticipant? = null,
)

@Serializable internal data class GuestParticipant(val name: String? = null, val email: String? = null)

internal fun participantFor(attendee: Attendee, guestName: String?, guestEmail: String?) = when (attendee) {
    Attendee.Myself -> SessionParticipant(self = true)
    is Attendee.Family -> SessionParticipant(familyMember = attendee.id)
    Attendee.Guest -> SessionParticipant(guest = GuestParticipant(guestName?.takeIf { it.isNotBlank() }, guestEmail?.takeIf { it.isNotBlank() }))
}

@Serializable internal data class SessionFormEntry(val key: String, val value: String)

@Serializable private data class SessionPurchaseVars(val purchase: String)

internal fun SessionOrder.input(taxCalculationId: String?) = SessionCheckoutInput(
    items = listOf(
        TicketedSessionItem(
            TicketedSessionItemInput(
                id = sessionId,
                prices = prices?.map { PriceQuantity(it.first, it.second) },
                participant = participantFor(attendee, guestName, guestEmail),
                spots = spotIds.ifEmpty { null },
                spotHolderKey = spotHolderKey,
                useEntitlement = creditId,
            ),
        ),
    ) + guests.map { line ->
        // One item a guest: the server writes the lot as one booking with an admission each.
        TicketedSessionItem(
            TicketedSessionItemInput(
                id = sessionId,
                participant = SessionParticipant(guest = BookingParty.participant(line.guest)),
                spots = line.spotId?.let { listOf(it) },
                spotHolderKey = spotHolderKey,
                useEntitlement = creditId,
            ),
        )
    },
    formData = formData?.map { SessionFormEntry(it.first, it.second) },
    discountCode = discountCode?.takeIf { it.isNotBlank() },
    giftCardCode = giftCardCode?.takeIf { it.isNotBlank() },
    tipAmount = tipAmount,
    donationAmount = donationAmount,
    taxCalculationId = taxCalculationId,
    buyer = buyer,
)

/**
 * The ticket picker's order-wide stop: the activity's per-order limit, or what the viewer may
 * still add under a high-demand on-sale's per-buyer limit, whichever is smaller. Checkout refuses
 * past either, so the steppers stop where the refusal would start. Null when neither applies.
 */
fun ticketLimit(perOrder: Int?, viewerRemaining: Int?): Int? {
    val remaining = viewerRemaining?.let { max(0, it) }
    return when {
        perOrder != null && remaining != null -> min(perOrder, remaining)
        else -> perOrder ?: remaining
    }
}

internal fun BookableSessionDto.toDomain(me: SessionMeDto? = null, botChallengeSiteKey: String? = null): BookableSession? {
    val activity = activity ?: return null
    val age = registration.restrictions.age
    val counts = spotMap?.sections.orEmpty().associateBy { SpotIds.bare(it.section.id.raw) }
    // At a seated show + is one seat and its ticket, which a set can't be bought in, so a group
    // rate sits out the seated picker, as on the web.
    val seated = spotMap?.map?.sections.orEmpty().any { it.assignment == "assigned" }
    val listedTicketTypes = prices
        .filter { it.pickable || it.closedListing != null }
        .filter { !(seated && it.quantityStep > 1) }
        .map {
            val closed = it.closedListing
            TicketType(
                it.id,
                it.name,
                // A closed row keeps its price and drops its description.
                it.description?.takeIf { d -> d.isNotBlank() && closed == null },
                it.effectiveAmount ?: it.amount,
                it.maxPerOrder,
                it.available,
                // A policy this client doesn't know reads as `charged`, as on the web: the server
                // prices the seat either way, and quoting a fee that turns out covered is the safer mistake.
                feeOnEntitlement = if ((it.feeEntitlementPolicy ?: "covered") == "covered") 0 else maxOf(0, it.feeAmount),
                feeAmount = maxOf(0, it.feeAmount),
                feeName = it.feeName?.takeIf { _ -> it.feeAmount > 0 },
                quantityStep = max(1, it.quantityStep),
                closed = closed,
            )
        }
    return BookableSession(
        id = id,
        // The session's own name ("Weekend Reformer"), else its activity's.
        title = name?.takeIf { it.isNotBlank() } ?: activity.name,
        activityType = activity.type,
        showtimeCount = activity.showtimeCount,
        description = activity.description?.takeIf { it.isNotBlank() },
        posterUrl = (activity.posterImage ?: activity.coverImage)?.url,
        posterThumbHash = (activity.posterImage ?: activity.coverImage)?.thumbhash,
        trailer = VideoLink.trailer(metadata),
        lineup = lineup?.toBillingLineup()?.takeIf { it.sets.isNotEmpty() },
        startAt = startAt,
        endAt = endAt,
        locationName = location?.name,
        locationAddress = location?.address?.takeIf { it.isNotBlank() },
        locationLatitude = location?.latitude,
        locationLongitude = location?.longitude,
        instructor = staff.firstNotNullOfOrNull { assignment ->
            val member = assignment.staffMember ?: return@firstNotNullOfOrNull null
            member.name?.full?.takeIf { it.isNotBlank() }?.let { BookingInstructor(it, member.profileImage?.url) }
        },
        staff = staff.mapNotNull { assignment ->
            val member = assignment.staffMember ?: return@mapNotNull null
            member.name?.full?.takeIf { it.isNotBlank() }?.let { BookingInstructor(it, member.profileImage?.url) }
        },
        businessId = activity.business.id,
        businessName = activity.business.name,
        businessIconUrl = activity.business.brand?.icon?.url,
        viewerAvatarUrl = me?.user?.avatar?.url,
        viewerName = me?.user?.name?.full?.takeIf { it.isNotBlank() },
        stripePublishableKey = activity.stripePublishableKey,
        price = paymentResolution?.price ?: price,
        isFree = paymentResolution?.let { it.price <= 0 && it.options.isEmpty() } ?: false,
        availability = availability,
        freeCancellationUntil = freeCancellationUntil,
        testBooking = TestBookingFate.of(activity.business.stripe?.testRecordClearing),
        soldOut = availability == "soldOut",
        registrationOpen = registration.status == "open",
        individualsAllowed = registration.restrictions.individuals.allowed,
        participantsMode = when (registration.participants.mode) {
            "guestOnly" -> ParticipantsMode.GuestOnly
            "both" -> ParticipantsMode.Both
            else -> ParticipantsMode.SelfOnly
        },
        guestDetails = GuestDetailsRequirement.from(registration.participants.guestDetails),
        waitlistEnabled = registration.waitlist.enabled,
        // An age-ruled place is only ever offered, never booked unasked.
        waitlistAutomatic = registration.waitlist.automatic &&
            AdmissionAge.of(age?.minimumAge, age?.checkedAtDoor == true) !is AdmissionAge.Minimum,
        showsWaitlistPosition = registration.waitlist.countVisibility != "hidden",
        familyMembers = me?.managedChildren.orEmpty().map { child ->
            FamilyMember(child.id, child.user?.name?.full.orEmpty(), child.age, FamilyMember.eligible(child.age, age?.minimumAge, age?.maximumAge))
        },
        calendarUrl = calendar?.url,
        googleCalendarUrl = calendar?.googleUrl,
        // `myBooking` is a held place; a queued or offered one is `myWaitlistBooking`.
        myBookingStatus = (myBooking ?: myWaitlistBooking)?.status,
        myWaitlistPosition = (myBooking ?: myWaitlistBooking)?.waitlistPosition,
        acceptsTips = registration.acceptsTips,
        acceptsDonations = registration.acceptsDonations,
        donationMessage = registration.donationMessage?.takeIf { it.isNotBlank() },
        ticketTypes = listedTicketTypes.filter { it.closed == null },
        listedTicketTypes = listedTicketTypes,
        remainingCapacity = registration.restrictions.individuals.limit?.let { max(0, it - admissionCount) },
        maxTicketsPerOrder = ticketLimit(registration.maxTicketsPerOrder, viewerTicketsRemaining),
        highDemand = registration.highDemand,
        creditOptions = paymentResolution?.options.orEmpty().mapNotNull { option ->
            // A gift card is money, not a credit: it has a row of its own ([giftCard]).
            if (option.typename == GIFT_CARD_PAYMENT_OPTION) return@mapNotNull null
            val entitlement = option.entitlement ?: return@mapNotNull null
            BookingCreditOption(
                entitlement.id,
                option.pass?.name ?: option.membership?.name ?: "Pass",
                entitlement.creditsRemaining ?: entitlement.guestCreditsRemaining,
                if (option.typename == "PassPaymentOption") BookingCreditOption.Kind.Pass else BookingCreditOption.Kind.Membership,
                creditCost = option.creditCost ?: 1,
                productId = option.pass?.id ?: option.membership?.id,
                expiresAt = entitlement.expiresAt,
                artUrl = (option.pass?.featuredImage ?: option.membership?.featuredImage)?.url,
            )
        },
        businessTimezone = activity.business.localization?.timezone,
        heldMemberships = paymentResolution?.heldMemberships.orEmpty().mapNotNull { held ->
            if (held.product.typename != "Membership") return@mapNotNull null
            HeldBookingMembership(held.id, held.product.name?.takeIf { it.isNotBlank() }, held.hold?.toHold())
        },
        giftCard = heldGiftCardOption(paymentResolution?.options.orEmpty()),
        defersPayment = registration.paymentCollection == "manual" && (paymentResolution?.price ?: price) > 0,
        buyablePasses = BuyablePass.offered(paymentResolution?.options.orEmpty()),
        stage = spotMap?.map?.stage?.let { SeatMapStage(
                it.kind == "screen", it.label?.takeIf { l -> l.isNotBlank() }, it.x, it.y, it.width, it.depth, it.rotation,
                icon = it.icon, labelDisplay = it.labelDisplay ?: "text",
            )
        },
        markings = spotMap?.map?.elements.orEmpty().map {
            website.sessions.core.design.SpotMapMarking(
                kind = it.kind, label = it.label,
                x = it.x.toFloat(), y = it.y.toFloat(), width = it.width.toFloat(), height = it.height.toFloat(),
                rotation = it.rotation.toFloat(),
            )
        }.filter { it.isDrawn },
        sections = spotMap?.map?.sections.orEmpty().sortedBy { it.sortOrder }.map { section ->
            val count = counts[SpotIds.bare(section.id.raw)]
            SeatSection(
                id = section.id,
                name = section.name,
                assigned = section.assignment == "assigned",
                // A free session shows no section prices, as on the web.
                priceCents = if (price == 0) null else count?.priceCents ?: section.priceCents,
                priceLabel = section.priceLabel?.takeIf { it.isNotBlank() },
                available = count?.available ?: 0,
                total = count?.total ?: 0,
            )
        },
        bookedAdmissions = myBooking?.takeIf { it.status == "confirmed" }?.let { it.admissions ?: 1 },
        bookedSeat = myBooking?.takeIf { it.status == "confirmed" }?.spot?.label,
        bookedSeatId = myBooking?.takeIf { it.status == "confirmed" }?.spot?.id,
        blocks = activity.registrationBlocks.mapIndexedNotNull { index, block -> block.toFormBlock(index) },
        viewerHeldSpotIds = spotMap?.viewerHeldSpotIds.orEmpty(),
        viewerHoldExpiresAt = spotMap?.viewerHoldExpiresAt,
        seatHoldSeconds = spotMap?.map?.holdSeconds ?: 600,
        holdsPlaces = holdsPlaces,
        guestCheckout = GuestCheckoutPolicy(activity.business.guestCheckoutEnabled, botChallengeSiteKey),
        offersDiscount = activity.business.hasDiscounts ?: true,
        offersGiftCard = activity.business.hasGiftCards ?: true,
        admissionAge = AdmissionAge.of(age?.minimumAge, age?.checkedAtDoor == true),
        saysTickets = Vocabulary.activitySaysTickets(activity.type),
    )
}

/**
 * Keeps a buyer's seat holds together per session, and across launches, so a
 * seat they held is still theirs when they come back — the web's
 * `sessions:spot-holder:checkout:<sessionId>` key.
 */
class SpotHolderKeys(private val read: (String) -> String?, private val write: (String, String) -> Unit) {
    fun key(session: Id): String {
        val name = "spotHolder.${SpotIds.bare(session.raw)}"
        return read(name) ?: "checkout:${java.util.UUID.randomUUID()}".also { write(name, it) }
    }
}

/** Booking one session — tickets, seats and holds, the waitlist, checkout — beside [SessionsRepository]. */
/** Where the buyer stands in a session's waiting room. */
sealed interface WaitingRoomPlace {
    data object Joining : WaitingRoomPlace

    /** [position] 1 is next. */
    data class Waiting(
        val ticket: String?,
        val position: Int,
        val estimatedWaitSeconds: Int,
    ) : WaitingRoomPlace

    data class Admitted(val token: String?, val expiresAt: Instant?) : WaitingRoomPlace

    /** The session sells without a room. */
    data object NotRequired : WaitingRoomPlace
}

/** The most sections [SessionBookingRepository.prefetch] reads ahead: a class has one or two. */
private const val PREFETCH_SECTION_READS = 4

class SessionBookingRepository(
    private val client: GraphQlClient,
    /** Opens the waiting room's socket; a fake in tests. */
    val connectWaitingRoom: (url: String) -> WaitingRoomTransport = { OkHttpWaitingRoomTransport(OkHttpClient(), it) },
    /** The buyer's kept marketing touches, sent with each checkout ([AttributionStore.input]). */
    private val attribution: () -> AttributionInput? = { null },
) {
    suspend fun session(id: Id, holderKey: String, forGuest: Boolean = false): BookableSession? {
        val data: SessionBookingData = client.execute(
            SessionBookingDocuments.DETAILS_NAME, SessionBookingDocuments.DETAILS, SessionBookingVars(id, holderKey, forGuest),
        )
        return data.session?.toDomain(data.me, data.services?.botChallenge?.siteKey)
            ?.copy(mapboxToken = data.services?.mapBox?.token?.takeIf { it.isNotBlank() })
    }

    /**
     * Reads what the booking sheet opens on — the session as this device books it ([holderKey]),
     * and its room's seats — while the session page offers Book, so the sheet's first frame has the
     * map's size and the way to pay rather than a skeleton that grows and a total that flips. Both
     * answers are kept ([cachingResponses]) for [keptSession] and [keptSeats]; nothing is held.
     * Only a room of a few sections: an arena opens section by section anyway. iPhone's
     * `SessionBookingModel.prefetch`.
     */
    suspend fun prefetch(id: Id, holderKey: String) {
        cachingResponses {
            val detail = suspendRunCatching { session(id, holderKey) }.getOrNull() ?: return@cachingResponses
            val sections = keptSections(detail) ?: return@cachingResponses
            coroutineScope {
                sections.map { section ->
                    async { suspendRunCatching { sectionSeats(id, section.id, holderKey, selected = null) } }
                }.awaitAll()
            }
        }
    }

    /**
     * The session as last kept for this holder key, booking for themselves, from the kept answers
     * alone — no network, safe on the main thread; null when never kept.
     */
    fun keptSession(id: Id, holderKey: String): BookableSession? = fromResponseCache { session(id, holderKey) }

    /**
     * Every assigned section's seats as last kept for [holderKey] (the session page's [prefetch],
     * or the sheet's own last read), nothing picked; null unless every section was kept, or for a
     * map that opens section by section.
     */
    fun keptSeats(detail: BookableSession, holderKey: String): List<Seat>? {
        val sections = keptSections(detail) ?: return null
        // This key's own reads first, else the booked room's (the session page's booked map, read
        // under a key that holds nothing): the room as last drawn, for Update booking's map.
        return listOf(holderKey, bookedRoomHolderKey(detail.id)).firstNotNullOfOrNull { key ->
            fromResponseCache {
                sections.flatMap { section ->
                    sectionSeats(detail.id, section.id, key, selected = null, sectionName = section.name.takeIf { sections.size > 1 })
                        ?.seats ?: error("section not kept")
                }
            }?.ifEmpty { null }
        }
    }

    /** The sections whose seats are read ahead: every assigned one, in a room of a few. */
    private fun keptSections(detail: BookableSession): List<SeatSection>? {
        if (detail.opensSectionFirst) return null
        return detail.sections.filter { it.assigned }.takeIf { it.isNotEmpty() && it.size <= PREFETCH_SECTION_READS }
    }

    /**
     * Joins the waitlist. Nothing is charged now: a pass or membership is
     * recorded as how the buyer means to pay, and a card place is offered and
     * paid for when it opens.
     */
    suspend fun joinWaitlist(order: SessionOrder, admissions: Int, credit: BookingCreditOption?): WaitlistJoin {
        val data: JoinWaitlistData = client.execute(
            SessionBookingDocuments.JOIN_WAITLIST_NAME,
            SessionBookingDocuments.JOIN_WAITLIST,
            JoinWaitlistVars(
                session = EntityRef(order.sessionId),
                participant = participantFor(order.attendee, order.guestName, order.guestEmail),
                admissions = admissions,
                intendedPaymentMethod = credit?.let { if (it.kind == BookingCreditOption.Kind.Pass) "pass" else "membership" },
                buyer = order.buyer,
                formData = order.formData?.map { SessionFormEntry(it.first, it.second) },
            ),
        )
        val payload = data.joinBookingWaitlist
        payload.errors.firstOrNull()?.let { return WaitlistJoin.Failed(it.message) }
        return WaitlistJoin.Joined(payload.booking?.waitlistPosition)
    }

    /** The room [session]'s booked party sits in, for the booked view's picture of it; null with no map. */
    suspend fun bookedPartyMap(session: Id): BookedPartyMap? = fetchBookedPartyMap(this, client, session)

    /** The booked room as last read, from the kept answers alone; null when never read. */
    fun keptBookedPartyMap(session: Id): BookedPartyMap? = website.sessions.buyer.data.keptBookedPartyMap(this, client, session)

    /** The room's outline — its spots placed from the map's rules, the viewer's among them — for the booked card while the room is read; null with no map. */
    suspend fun bookedRoomOutline(session: Id): BookedPartyMap? = fetchBookedRoomOutline(client, session)

    /** The outline as last read, from the kept answers alone; null when never read. */
    fun keptBookedRoomOutline(session: Id): BookedPartyMap? = website.sessions.buyer.data.keptBookedRoomOutline(client, session)

    suspend fun sectionSeats(
        session: Id,
        section: Id,
        holderKey: String,
        selected: List<String>?,
        sectionName: String? = null,
        maxSeats: Int = 1,
    ): SectionSeats? {
        val data: SectionSpotsData = client.execute(
            SessionBookingDocuments.SECTION_SPOTS_NAME,
            SessionBookingDocuments.SECTION_SPOTS,
            SectionSpotsVars(session, EntityRef(section), holderKey),
        )
        val spotMap = data.session?.spotMap ?: return null
        return SectionSeats(
            seats = SeatLayout.seats(
                spotMap.map.spots,
                spotMap.unavailable,
                spotMap.viewerHeldSpotIds,
                spotMap.viewerSpotIds,
                selected,
                sectionName,
                spotMap.pairedCompanionSpots,
                maxSeats,
                SpotIds.bare(section.raw),
                spotMap.map.blocks,
            ),
            heldSpotIds = spotMap.viewerHeldSpotIds,
        )
    }

    /** Holds [spots] together; the bare ids of those held, the first error, if any, and when they lapse. */
    suspend fun holdAll(session: Id, spots: List<Id>, holderKey: String, admissionToken: String? = null): SpotHoldResult {
        val data: HoldData = client.execute(
            SessionBookingDocuments.HOLD_NAME,
            SessionBookingDocuments.HOLD,
            HoldVars(EntityRef(session), spots.map { EntityRef(it) }, holderKey, admissionToken),
        )
        val payload = data.holdSpots
        return SpotHoldResult(payload.heldSpots.map { SpotIds.bare(it.id.raw) }.toSet(), payload.errors.firstOrNull()?.message, payload.expiresAt)
    }

    /**
     * Holds [places] of a capped session's general admission as the buyer continues to pay, so the
     * one who loses the race for the last ones learns it before any card. Under the same key, it
     * replaces or renews the hold.
     */
    suspend fun holdPlaces(session: Id, places: Int, holderKey: String, admissionToken: String?): PlaceHoldAnswer {
        val payload = client.execute<HoldPlacesVars, HoldPlacesData>(
            SessionBookingDocuments.HOLD_PLACES_NAME,
            SessionBookingDocuments.HOLD_PLACES,
            HoldPlacesVars(EntityRef(session), places, holderKey, admissionToken),
        ).holdSessionPlaces
        return PlaceHoldAnswer(
            hold = payload.hold?.let { PlaceHoldAnswer.Hold(it.places, it.expiresAt, it.scarce) },
            refusal = payload.refusal,
            placesLeft = payload.placesLeft,
            serverTime = payload.serverTime,
            failed = payload.hold == null && payload.refusal == null && payload.errors.isNotEmpty(),
        )
    }

    /** Lets the places [holdPlaces] took go, so an abandoned checkout puts them back on sale at once. */
    suspend fun releasePlaces(session: Id, holderKey: String) {
        client.execute<ReleasePlacesVars, ReleasePlacesData>(
            SessionBookingDocuments.RELEASE_PLACES_NAME,
            SessionBookingDocuments.RELEASE_PLACES,
            ReleasePlacesVars(EntityRef(session), holderKey),
        )
    }

    /**
     * Lets exactly [spots] go together — never another seat the key holds, and an empty list sends
     * nothing — or every seat the key holds when it's null.
     */
    suspend fun release(session: Id, holderKey: String, spots: List<Id>?) {
        if (spots != null && spots.isEmpty()) return
        client.execute<ReleaseVars, ReleaseData>(
            SessionBookingDocuments.RELEASE_NAME,
            SessionBookingDocuments.RELEASE,
            ReleaseVars(EntityRef(session), holderKey, spots?.map { EntityRef(it) }),
        )
    }

    suspend fun quote(order: SessionOrder): QuoteResult {
        val data: PreviewData = client.execute(
            SessionBookingDocuments.PREVIEW_NAME,
            SessionBookingDocuments.PREVIEW,
            order.input(null).copy(buyer = order.previewBuyer),
        )
        val p = data.previewCheckout
        fun credit(kind: String) = p.applied.firstOrNull { it.kind == kind }?.amount ?: 0
        p.errors.firstOrNull()?.let {
            return QuoteResult.Rejected(
                it.message,
                it.field?.lastOrNull(),
                errors = p.errors,
                credits = p.applied.associate { credit -> credit.kind to credit.amount },
                discountTotal = p.discountTotal,
            )
        }
        return QuoteResult.Priced(
            SessionQuote(
                p.subtotal, p.discountTotal, p.taxTotal, p.tipTotal, p.total, p.taxCalculationId, order.creditId, p.donationTotal, p.taxBreakdown,
                giftCardTotal = credit("giftCard"),
                discountApplied = credit("discountCode") > 0 || p.discountTotal > 0,
            ),
        )
    }

    /**
     * The socket URL into [session]'s waiting room; null when the session sells without one.
     * Throws when the server could not say.
     */
    suspend fun enterWaitingRoom(session: Id): String? {
        val data: EnterWaitingRoomData = client.execute(
            SessionBookingDocuments.ENTER_WAITING_ROOM_NAME,
            SessionBookingDocuments.ENTER_WAITING_ROOM,
            EnterWaitingRoomVars(EntityRef(session)),
        )
        val entered = data.enterWaitingRoom
        if (entered.errors.isNotEmpty()) throw OperationException(entered.errors)
        return entered.url
    }

    suspend fun checkout(order: SessionOrder, taxCalculationId: String?): AppointmentCheckoutResult {
        val data: SessionCheckoutData = client.execute(
            SessionBookingDocuments.CHECKOUT_NAME,
            SessionBookingDocuments.CHECKOUT,
            order.input(taxCalculationId).copy(
                admissionTokens = order.admissionToken?.let { listOf(it) },
                ageRuleAccepted = order.ageRuleAccepted,
                attribution = attribution(),
            ),
        )
        val payload = data.checkout
        // The places went before any charge: typed, so the checkout ends the hold rather than
        // showing the sentence as an error.
        val placesLeft = if (payload.refusal == "notEnoughPlaces") payload.placesLeft ?: 0 else null
        // The typed refusal decides, with or without a sentence beside it.
        if (placesLeft != null) return AppointmentCheckoutResult.Failed(payload.errors.firstOrNull()?.message.orEmpty(), placesLeft)
        // The door age rule's refusal names its field, so the screen shows it on the checkbox's row.
        payload.errors.firstOrNull { it.field?.firstOrNull() == AGE_RULE_FIELD }?.let { return AppointmentCheckoutResult.Failed(it.message, field = AGE_RULE_FIELD) }
        payload.errors.firstOrNull()?.let { return AppointmentCheckoutResult.Failed(it.message) }
        // Blank: the screen shows its own localized fallback.
        val purchaseId = payload.purchase?.id ?: return AppointmentCheckoutResult.Failed("")
        val code = payload.purchase?.confirmationCode
        val session = payload.checkoutSession ?: return AppointmentCheckoutResult.Completed(code, payload.purchase?.receiptUrl, payload.purchase?.checkoutBookings.orEmpty())
        return AppointmentCheckoutResult.NeedsPayment(session.clientSecret, session.stripeAccountId, purchaseId, code)
    }

    /** Fulfils the paid order; returns its confirmation code and receipt when the server read them back. */
    suspend fun complete(purchaseId: Id): CompletedSessionPurchase {
        val data: CompleteSessionData = client.execute(
            SessionBookingDocuments.COMPLETE_NAME, SessionBookingDocuments.COMPLETE, SessionPurchaseVars(purchaseId.raw),
        )
        if (data.completePurchase.errors.isNotEmpty()) throw OperationException(data.completePurchase.errors)
        val purchase = data.completePurchase.purchase
        return CompletedSessionPurchase(
            purchase?.confirmationCode,
            purchase?.receiptUrl,
            purchase?.checkoutBookings.orEmpty(),
            purchase?.cards.orEmpty().map { PaidCard(it.brand, it.last4, it.wallet, it.amount) },
        )
    }

    // The pass a buyer buys to book with ("Buy a pass"): its own product order,
    // through the product sheet's operations (`PurchaseProduct`,
    // `CompleteCheckout`, `PreviewProductCheckout`), so the checkout's time
    // budget and the server's handling are the product sheet's.
    private val products by lazy { SessionsRepository(client) }

    /** Mints the pass's order; [taxCalculationId] is the quote the buyer read. */
    suspend fun buyPass(passId: Id, taxCalculationId: String?): CheckoutResult =
        products.purchaseProduct(ProductPurchaseRequest(passId, taxCalculationId = taxCalculationId))

    /** Fulfils the pass's order once Stripe confirmed it. Throws when the server refuses. */
    suspend fun completePass(purchaseId: Id): CheckoutResult = products.completeCheckout(purchaseId)

    /** The pass's own quote, tax in, as its checkout will charge it. */
    suspend fun previewPass(passId: Id): ProductPreviewResult = products.previewProduct(ProductPurchaseRequest(passId))
}
