package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.add
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.time.Instant
import website.sessions.buyer.data.BookingManagementDocuments as BM

/**
 * The buyer's own booking after it is made — Update (add or give back places),
 * Reschedule, Change spot, the check-in code and tickets, whether they're
 * coming — plus availability alerts and favourites. The same documents as the
 * iOS `SessionsVerticals/Bookings` and the web (`PublicAddBookingSeats` and
 * `PublicCompleteSeatAddition` keep the web's names, so the checkout budget
 * keyed on them covers the paid addition here too).
 */
internal object BookingManagementDocuments {
    const val BOOKING_NAME = "BookingManagement"
    val BOOKING = """
        query BookingManagement(${'$'}booking: ID!) {
          me {
            user { id }
            booking(id: ${'$'}booking) {
              id
              status
              admissions
              checkedInAt
              attendanceResponse
              buyerCancellation
              reschedulableUntil
              receivedShare { sharedAt }
              spot { id label }
              participant { id name avatar { url thumbhash } }
              walletPass { apple google }
              ticketsWalletPass { apple google }
              ticketsPdf
              tickets {
                id
                participant { id name avatar { url thumbhash } }
                price { id name quantityStep }
                spot { id label rowLabel spotLabel }
                checkedInAt
                share { id url expiresAt }
                walletPass { apple google }
              }
              session {
                id
                name
                startAt
                endAt
                spotChangesUntil
                staff {
                  staffMember {
                    id
                    name { full }
                    profileImage { url thumbhash }
                    viewerCanReview
                    viewerReview { id rating body language }
                  }
                }
                activity {
                  id
                  name
                  # A performance's places are tickets; a class's are checked in.
                  type
                  reminders { askToConfirm }
                  business {
                    id
                    handle
                    name
                    localization { timezone currency }
                    brand { icon { url thumbhash } }
                    viewerCanReview
                    viewerReview { id rating body language }
                  }
                }
              }
            }
          }
        }
    """

    const val ADDITION_PREVIEW_NAME = "PublicSeatAdditionPreview"
    val ADDITION_PREVIEW = """
        query PublicSeatAdditionPreview(${'$'}booking: ID!, ${'$'}seats: Int!, ${'$'}prices: [PriceQuantityInput!], ${'$'}releasing: [ID!]) {
          me {
            booking(id: ${'$'}booking) {
              id
              seatAdditionPreview(seats: ${'$'}seats, prices: ${'$'}prices, releasing: ${'$'}releasing) {
                charged
                chargeable
                amount
                currency
                placesLeft
                lines { name quantity amount unitAmount feeAmount feeName }
                tax
                taxBreakdown { jurisdiction amount ratePartsPerMillion }
                creditsFromReleasing
              }
            }
          }
        }
    """

    const val RELEASE_PREVIEW_NAME = "PublicSeatReleasePreview"
    val RELEASE_PREVIEW = """
        query PublicSeatReleasePreview(${'$'}booking: ID!, ${'$'}seats: [ID!]!) {
          me {
            booking(id: ${'$'}booking) {
              id
              seatReleasePreview(seats: ${'$'}seats) {
                refundAmount
                balanceReleased
                collectedAmount
                restoredCredits
                refundBreakdown { amount source card { brand last4 } giftCardCode }
              }
            }
          }
        }
    """

    const val ADD_SEATS_NAME = "PublicAddBookingSeats"
    val ADD_SEATS = """
        mutation PublicAddBookingSeats(${'$'}booking: ID!, ${'$'}seats: Int!, ${'$'}prices: [PriceQuantityInput!], ${'$'}spotHolderKey: String, ${'$'}ageRuleAccepted: Boolean, ${'$'}releasing: [ID!]) {
          addBookingSeats(booking: ${'$'}booking, seats: ${'$'}seats, prices: ${'$'}prices, spotHolderKey: ${'$'}spotHolderKey, ageRuleAccepted: ${'$'}ageRuleAccepted, releasing: ${'$'}releasing) {
            added
            released
            purchase { id }
            checkoutSession { clientSecret stripeAccountId }
            errors { field message }
          }
        }
    """

    const val COMPLETE_ADDITION_NAME = "PublicCompleteSeatAddition"
    val COMPLETE_ADDITION = """
        mutation PublicCompleteSeatAddition(${'$'}purchase: ID!) {
          completePurchase(purchase: ${'$'}purchase) {
            purchase { id status }
            refusal
            refundedAmount
            errors { field message }
          }
        }
    """

    const val CANCEL_SEATS_NAME = "PublicCancelBookingSeats"
    val CANCEL_SEATS = """
        mutation PublicCancelBookingSeats(${'$'}booking: ID!, ${'$'}seats: [ID!]!) {
          cancelBookingSeats(booking: ${'$'}booking, seats: ${'$'}seats) {
            booking { id admissions }
            released
            refunds { id amount }
            errors { field message }
          }
        }
    """

    const val CHANGE_SPOT_NAME = "PublicChangeBookingSpot"
    val CHANGE_SPOT = """
        mutation PublicChangeBookingSpot(${'$'}booking: ID!, ${'$'}spot: EntityRef!, ${'$'}holderKey: String!) {
          changeBookingSpot(booking: ${'$'}booking, spot: ${'$'}spot, holderKey: ${'$'}holderKey) {
            booking { id spot { id label } }
            errors { field message }
          }
        }
    """

    const val RESCHEDULE_SLOTS_NAME = "PublicBookingRescheduleSlots"
    val RESCHEDULE_SLOTS = """
        query PublicBookingRescheduleSlots(${'$'}booking: ID!, ${'$'}from: DateTime!, ${'$'}to: DateTime!) {
          me {
            booking(id: ${'$'}booking) {
              id
              reschedulableUntil
              rescheduleSlots(from: ${'$'}from, to: ${'$'}to) { startAt endAt }
            }
          }
        }
    """

    const val RESCHEDULE_NAME = "RescheduleBooking"
    val RESCHEDULE = """
        mutation RescheduleBooking(${'$'}booking: ID!, ${'$'}startAt: DateTime!) {
          rescheduleBooking(booking: ${'$'}booking, startAt: ${'$'}startAt) {
            booking {
              id
              status
              reschedulableUntil
              session { id startAt endAt }
            }
            errors { field message }
          }
        }
    """

    const val ATTENDANCE_NAME = "RespondToBookingAttendance"
    val ATTENDANCE = """
        mutation RespondToBookingAttendance(${'$'}booking: ID!, ${'$'}response: AttendanceResponse!, ${'$'}sessionStartAt: DateTime) {
          respondToBookingAttendance(booking: ${'$'}booking, response: ${'$'}response, sessionStartAt: ${'$'}sessionStartAt) {
            booking { id attendanceResponse attendanceRespondedAt }
            errors { field message }
          }
        }
    """

    const val SHARE_TICKET_NAME = "ShareTicket"
    val SHARE_TICKET = """
        mutation ShareTicket(${'$'}ticket: ID!) {
          shareTicket(ticket: ${'$'}ticket) {
            share { id url expiresAt }
            created
            errors { field message }
          }
        }
    """

    const val SEND_TICKET_NAME = "SendTicket"
    val SEND_TICKET = """
        mutation SendTicket(${'$'}ticket: ID!, ${'$'}email: String!) {
          sendTicket(ticket: ${'$'}ticket, email: ${'$'}email) {
            share { id url }
            errors { field message }
          }
        }
    """

    const val STOP_SHARING_NAME = "StopSharingTicket"
    val STOP_SHARING = """
        mutation StopSharingTicket(${'$'}ticket: ID!) {
          stopSharingTicket(ticket: ${'$'}ticket) {
            ticket { id share { id } }
            errors { field message }
          }
        }
    """

    const val FAVORITES_NAME = "NativeFavorites"
    val FAVORITES = """
        query NativeFavorites {
          me {
            user {
              id
              favoriteBusinesses { id }
              favoriteInstructors { id }
            }
          }
        }
    """

    const val ADD_FAVORITE_INSTRUCTOR_NAME = "AddFavoriteInstructor"
    val ADD_FAVORITE_INSTRUCTOR = """
        mutation AddFavoriteInstructor(${'$'}staffId: ID!) {
          addFavorite(favorite: {staff: {id: ${'$'}staffId}}) {
            user { id favoriteInstructors { id } }
            errors { field message }
          }
        }
    """

    const val REMOVE_FAVORITE_INSTRUCTOR_NAME = "RemoveFavoriteInstructor"
    val REMOVE_FAVORITE_INSTRUCTOR = """
        mutation RemoveFavoriteInstructor(${'$'}staffId: ID!) {
          removeFavorite(favorite: {staff: {id: ${'$'}staffId}}) {
            user { id favoriteInstructors { id } }
            errors { field message }
          }
        }
    """

    const val ADD_FAVORITE_BUSINESS_NAME = "AddFavoriteBusiness"
    val ADD_FAVORITE_BUSINESS = """
        mutation AddFavoriteBusiness(${'$'}businessId: ID!) {
          addFavorite(favorite: {business: {id: ${'$'}businessId}}) {
            user { id favoriteBusinesses { id } }
            errors { field message }
          }
        }
    """

    const val REMOVE_FAVORITE_BUSINESS_NAME = "RemoveFavoriteBusiness"
    val REMOVE_FAVORITE_BUSINESS = """
        mutation RemoveFavoriteBusiness(${'$'}businessId: ID!) {
          removeFavorite(favorite: {business: {id: ${'$'}businessId}}) {
            user { id favoriteBusinesses { id } }
            errors { field message }
          }
        }
    """

    const val ALERT_SESSION_NAME = "SessionAvailabilityAlert"
    val ALERT_SESSION = """
        query SessionAvailabilityAlert(${'$'}session: ID!) {
          session(id: ${'$'}session) {
            id
            startAt
            availability
            registration { status }
            myBooking { id }
            myWaitlistBooking { id }
            staff { staffMember { id name { full } profileImage { url thumbhash } } }
            activity {
              id
              name
              business { id name }
              registration { status scope }
              staff { staffMember { id name { full } profileImage { url thumbhash } } }
            }
          }
        }
    """

    private const val ALERT_FIELDS = """
        fragment AvailabilityAlertFields on AvailabilityAlert {
          id
          kind
          status
          channels
          smsPhone
          business { id name }
          daysOfWeek
          timeOfDay { from until }
          activity { id name }
          staffMember { id name { full } profileImage { url thumbhash } }
          lastNotifiedAt
          createdAt
        }
    """

    const val ALERT_SHEET_NAME = "NativeAvailabilityAlertSheet"
    val ALERT_SHEET = """
        query NativeAvailabilityAlertSheet(${'$'}activity: EntityRef) {
          me {
            user { id email phone }
            availabilityAlerts(activity: ${'$'}activity) { ...AvailabilityAlertFields }
            availabilityAlertChannels(activity: ${'$'}activity)
          }
        }
        $ALERT_FIELDS
    """

    /**
     * The Alerts list's Update: the alert's activity and who leads it (the
     * "With" picker), or — for one that follows a staff member everywhere —
     * the business alone. The web's `AvailabilityAlertSheet` query.
     */
    const val ALERT_EDITOR_NAME = "NativeAvailabilityAlertEditor"
    val ALERT_EDITOR = """
        query NativeAvailabilityAlertEditor(${'$'}activity: EntityRef, ${'$'}activityId: ID!, ${'$'}hasActivity: Boolean!, ${'$'}business: EntityRef) {
          activity(id: ${'$'}activityId) @include(if: ${'$'}hasActivity) {
            id
            name
            business { id name }
            staff { staffMember { id name { full } profileImage { url thumbhash } } }
          }
          me {
            user { id email phone }
            availabilityAlerts(activity: ${'$'}activity) { ...AvailabilityAlertFields }
            availabilityAlertChannels(activity: ${'$'}activity, business: ${'$'}business)
          }
        }
        $ALERT_FIELDS
    """

    const val CREATE_ALERT_NAME = "CreateAvailabilityAlert"
    val CREATE_ALERT = """
        mutation CreateAvailabilityAlert(${'$'}activity: EntityRef, ${'$'}kind: AvailabilityAlertKind!, ${'$'}staffMember: EntityRef, ${'$'}daysOfWeek: [DayOfWeek!], ${'$'}timeOfDay: TimeOfDayRangeInput, ${'$'}channels: [AvailabilityAlertChannel!]!, ${'$'}smsPhone: String) {
          createAvailabilityAlert(activity: ${'$'}activity, kind: ${'$'}kind, staffMember: ${'$'}staffMember, daysOfWeek: ${'$'}daysOfWeek, timeOfDay: ${'$'}timeOfDay, channels: ${'$'}channels, smsPhone: ${'$'}smsPhone) {
            availabilityAlert { ...AvailabilityAlertFields }
            errors { field message }
          }
        }
        $ALERT_FIELDS
    """

    const val UPDATE_ALERT_NAME = "UpdateAvailabilityAlert"
    val UPDATE_ALERT = """
        mutation UpdateAvailabilityAlert(${'$'}id: ID!, ${'$'}channels: [AvailabilityAlertChannel!], ${'$'}paused: Boolean, ${'$'}staffMember: EntityRef, ${'$'}daysOfWeek: [DayOfWeek!], ${'$'}timeOfDay: TimeOfDayRangeInput, ${'$'}smsPhone: String) {
          updateAvailabilityAlert(id: ${'$'}id, channels: ${'$'}channels, paused: ${'$'}paused, staffMember: ${'$'}staffMember, daysOfWeek: ${'$'}daysOfWeek, timeOfDay: ${'$'}timeOfDay, smsPhone: ${'$'}smsPhone) {
            availabilityAlert { ...AvailabilityAlertFields }
            errors { field message }
          }
        }
        $ALERT_FIELDS
    """

    const val MY_ALERTS_NAME = "NativeMyAvailabilityAlerts"
    val MY_ALERTS = """
        query NativeMyAvailabilityAlerts {
          me {
            user { id }
            availabilityAlerts {
              id
              kind
              status
              channels
              smsPhone
              daysOfWeek
              timeOfDay { from until }
              business { id handle name }
              staffMember { id name { full } profileImage { url thumbhash } }
              activity { id name structure business { id name } }
            }
          }
        }
    """

    const val DELETE_ALERT_NAME = "DeleteAvailabilityAlert"
    val DELETE_ALERT = """
        mutation DeleteAvailabilityAlert(${'$'}id: ID!) {
          deleteAvailabilityAlert(id: ${'$'}id) {
            deletedId
            errors { field message }
          }
        }
    """
}

// region Domain

data class ManagedTicket(
    val id: Id,
    /** 1-based, for a seat that names nobody. */
    val number: Int,
    val participantId: Id?,
    val participantName: String?,
    val avatarUrl: String?,
    val typeName: String?,
    val rowLabel: String?,
    val seatLabel: String?,
    val checkedIn: Boolean,
    val shareUrl: String?,
    val googleWalletUrl: String?,
    /** The price it was sold at, and how many of it go together: a group rate's go back a whole set at a time. */
    val priceId: Id? = null,
    val quantityStep: Int = 1,
    /** The spot it holds on the session's map, for the booked view's picture of the party. */
    val spotId: Id? = null,
    /** That spot's whole label ("A4"). */
    val spotLabel: String? = null,
    val avatarThumbhash: String? = null,
)

/**
 * `Booking.buyerCancellation`, the business's rule for what a buyer cancels themselves:
 * `anyTickets`, `wholeBooking` (no giving back single tickets) or `none` (they contact the
 * business). The one reading of it, for the booking screens and the AppFunctions alike.
 */
object BuyerCancellation {
    /** What a booking without a policy reads as; a queued booking reads it too. */
    const val DEFAULT = "anyTickets"

    /** Whether the policy keeps cancelling this booking with the business's staff: only a confirmed one under `none`. */
    fun cancelsThroughBusiness(status: String, policy: String?): Boolean =
        status == "confirmed" && (policy ?: DEFAULT) == "none"
}

data class ManagedBooking(
    val id: Id,
    val status: String,
    val admissions: Int,
    val checkedIn: Boolean,
    val attendanceResponse: String?,
    val reschedulableUntil: Instant?,
    /** Somebody shared this place with the viewer: theirs to use, not to change. */
    val isSharedWithViewer: Boolean,
    val spotId: Id?,
    val spotLabel: String?,
    val bookerParticipantId: Id?,
    /** Who booked, for the booked view's face on a place of one with no tickets. */
    val bookerName: String? = null,
    val bookerAvatarUrl: String? = null,
    val bookerAvatarThumbhash: String? = null,
    val googleWalletUrl: String?,
    val ticketsGoogleWalletUrl: String?,
    val tickets: List<ManagedTicket>,
    val sessionId: Id?,
    val sessionName: String,
    val startAt: Instant?,
    val endAt: Instant?,
    val spotChangesUntil: Instant?,
    val asksToConfirm: Boolean,
    /** A performance: its places are tickets; a class's seated spot is still checked in with one code. */
    val isPerformance: Boolean = false,
    val businessHandle: String?,
    val businessName: String?,
    /// The business's currency, which every amount on the booking is in.
    val currency: String,
    /// The business's zone. Nothing shown reads it: the session's times and the change-spot deadline read in the device's (#4086).
    val zone: java.time.ZoneId,
    /**
     * Who the viewer can review for this booking — the business, then each of
     * the session's staff — those still unreviewed first. The web's targets.
     */
    val reviewTargets: List<ReviewTarget> = emptyList(),
    /**
     * What the viewer may cancel themselves, under the business's policy: `anyTickets`,
     * `wholeBooking` (no giving back single tickets), or `none` (they contact the business). A
     * queued booking reads `anyTickets`.
     */
    val buyerCancellation: String = BuyerCancellation.DEFAULT,
    /**
     * The tickets as one printable PDF — `Booking.ticketsPdf`, served to the viewer's
     * session, so the app downloads it with [GraphQlClient.download].
     */
    val ticketsPdfUrl: String? = null,
    /**
     * The business's brand icon — the mark its header and app icon show — at
     * the centre of every check-in code. Null draws its initials there.
     */
    val businessIconUrl: String? = null,
) {
    /** Whether the policy keeps cancelling this confirmed booking with the business's staff. */
    val cancelsThroughBusiness: Boolean get() = BuyerCancellation.cancelsThroughBusiness(status, buyerCancellation)

    private val isActive get() = status in setOf("confirmed", "waitlisted") && !isSharedWithViewer
    private val isUpcoming get() = (startAt ?: Instant.MAX) > Instant.now()
    val isOver get() = (endAt ?: startAt)?.let { it <= Instant.now() } ?: false

    /** Every target already holds the viewer's review: the menu says "Update review". */
    val reviewIsUpdate get() = reviewTargets.isNotEmpty() && reviewTargets.all { it.existingReview != null }

    /**
     * The booking card's "Rate …" prompt: once the session is over, on the
     * viewer's own confirmed booking, while something is left to review.
     */
    val promptsReview get() =
        isOver && status == "confirmed" && !isSharedWithViewer && reviewTargets.any { it.existingReview == null } &&
            (endAt ?: startAt)?.let { it.plus(REVIEW_PROMPT_DAYS, java.time.temporal.ChronoUnit.DAYS) > Instant.now() } == true

    /** Who the prompt asks the viewer to tell: the first target still unreviewed. */
    val firstUnreviewed: ReviewTarget? get() = reviewTargets.firstOrNull { it.existingReview == null }

    companion object {
        /** The prompt is offered for two weeks after the session ends; the menu item stays. */
        const val REVIEW_PROMPT_DAYS = 14L
    }

    /** A booked or queued party that hasn't started; an appointment reschedules instead. */
    val canUpdate get() = isActive && isUpcoming && reschedulableUntil == null

    val canReschedule get() = isActive && status == "confirmed" && (reschedulableUntil?.isAfter(Instant.now()) ?: false)

    /** One spot, on a map the session still lets people move around on. */
    val canChangeSpot get() = isActive && status == "confirmed" && spotId != null && admissions == 1 &&
        (spotChangesUntil?.isAfter(Instant.now()) ?: false)

    /**
     * Write a review (or Update review) in the card's menu: once there is someone to review and the
     * session is over (its end, else its start, has passed), as the web's. The server lets a buyer
     * with any booking at the business review it, but nobody reviews a night three days away.
     */
    val canReview get() = reviewTargets.isNotEmpty() && !isSharedWithViewer && isOver

    /** Whether the booking holds places on the session's spot map; a general-admission night's tickets name no seat. */
    val onSpotMap get() = spotId != null || tickets.any { it.rowLabel != null || it.seatLabel != null }

    /** A seated show sells seats; everything else spots. */
    val spotIsSeat get() = isPerformance && tickets.any { it.rowLabel != null }

    /**
     * A ticket order scans each ticket on its own, so shows its tickets instead of one code. A seat's
     * row makes a performance's place a ticket; a class's spot in a row is still one place checked in
     * with its code, as the web's.
     */
    val showsTickets get() = tickets.size > 1 || tickets.any { it.typeName != null || (isPerformance && it.rowLabel != null) }

    /**
     * Whether the door step lists the tickets as stubs (`TicketStubList`): a show's, or a class's sold
     * at ticket types, as the web draws them. A party at a plain class shows its tickets from the
     * step's button, with no stubs.
     */
    val showsTicketStubs get() = showsTickets && tickets.isNotEmpty() && (isPerformance || tickets.any { it.typeName != null })

    val showsDoorCode get() = status == "confirmed" && !isOver && businessHandle != null

    val showsAttendance get() = status == "confirmed" && !checkedIn && !isSharedWithViewer && isUpcoming && asksToConfirm

    /**
     * `https://business.<root>/@<handle>/check-in/<booking>[/<ticket>]` — what the door scanner reads.
     * [bookingId] reads another booking at the same business the same way: a guest's, booked by the
     * viewer on a booking of its own.
     */
    fun checkInUrl(webHost: String, ticket: ManagedTicket? = null, bookingId: Id = id): String? {
        val handle = businessHandle ?: return null
        val labels = webHost.split('.').let { if (it.size > 2) it.drop(1) else it }
        val host = (listOf("business") + labels).joinToString(".")
        val path = if (isSharedWithViewer && ticket != null) {
            "ticket/${rawId(ticket.id)}"
        } else {
            rawId(bookingId) + (ticket?.let { "/${rawId(it.id)}" } ?: "")
        }
        return "https://$host/@$handle/check-in/$path"
    }

    private fun rawId(id: Id): String = id.raw.substringAfterLast('/')
}

/** One price line of an addition: [quantity] tickets of [price], in [spots] on a seated show. */
data class PriceCount(val price: Id, val quantity: Int, val spots: List<Id>? = null)

/** A seat picked on the map for a new ticket. */
data class PickedSeat(val id: Id, val label: String, val sectionName: String?)

/**
 * A seated addition's price lines: the picked seats grouped by the ticket type
 * each one goes on ([chosen], else the first type the business lists), in the
 * business's order, each naming its seats.
 */
fun seatPriceCounts(types: List<TicketType>, seats: List<PickedSeat>, chosen: Map<Id, Id>): List<PriceCount> {
    val fallback = types.firstOrNull()?.id ?: return emptyList()
    val byType = seats.groupBy { seat -> chosen[seat.id]?.takeIf { pick -> types.any { it.id == pick } } ?: fallback }
    return types.mapNotNull { type -> byType[type.id]?.let { picked -> PriceCount(type.id, picked.size, picked.map { it.id }) } }
}

data class SeatAdditionQuote(
    val currency: String,
    val charged: Boolean,
    val amount: Int,
    val placesLeft: Int?,
    val lines: List<Line>,
    val tax: Int,
    /** [tax] by jurisdiction with its rate: GST (5%), QST (9.975%). */
    val taxBreakdown: List<TaxLine> = emptyList(),
    /**
     * How many of the credits the places given back in the same change return are spent on
     * these: they never reach the pass, so the sheet doesn't call them "back".
     */
    val creditsFromReleasing: Int = 0,
) {
    data class Line(
        val name: String,
        val quantity: Int,
        /** After any automatic price and before tax. */
        val amount: Int,
        /** One place before a discount and tax, its fee included; null from a server without it. */
        val unitAmount: Int? = null,
        /** The per-ticket fee in [unitAmount] ("Booking fee"). */
        val feeAmount: Int = 0,
        val feeName: String? = null,
    )

    data class TaxLine(val jurisdiction: String, val amount: Int, val ratePartsPerMillion: Int)
}

/**
 * What the marked places return, split into the credits the places added in the same change
 * spend ([SeatAdditionQuote.creditsFromReleasing]) and what goes back on the pass. Only a change
 * that adds and gives back at once spends any of it.
 */
data class ReleaseCredits(val back: Int, val covering: Int) {
    companion object {
        fun split(restored: Int, fromReleasing: Int, combined: Boolean): ReleaseCredits {
            val covering = if (combined) fromReleasing.coerceAtLeast(0).coerceAtMost(restored.coerceAtLeast(0)) else 0
            return ReleaseCredits((restored - covering).coerceAtLeast(0), covering)
        }
    }
}

data class SeatReleaseQuote(
    val refundAmount: Int,
    val balanceReleased: Int,
    val collectedAmount: Int,
    val restoredCredits: Int,
    /** One share per place the money goes back to. */
    val refunds: List<RefundShare>,
)

/** A share of a refund: to a card (by its last four), a gift card, or elsewhere. */
/** [giftCardCode] is the gift card the money goes back to, shown by its last four. */
data class RefundShare(val amount: Int, val source: String, val cardBrand: String?, val cardLast4: String?, val giftCardCode: String? = null)

sealed interface SeatAddition {
    /**
     * Added now. [released] is how many of the marked places went first, because their credit
     * paid for these; 0 when the caller still gives them back.
     */
    data class Added(val released: Int = 0) : SeatAddition
    data class NeedsPayment(val clientSecret: String, val stripeAccountId: String?, val purchaseId: Id) : SeatAddition
    /** Refused. [released] as on [Added]: given back first, and the places then refused. */
    data class Failed(val message: String, val released: Int = 0) : SeatAddition
}

data class AlertStaff(val id: Id, val name: String, val imageUrl: String?)

data class AvailabilityAlert(
    val id: Id,
    val kind: String,
    val status: String,
    val channels: List<String>,
    val smsPhone: String?,
    val daysOfWeek: List<String>,
    val from: Int?,
    val until: Int?,
    val activityId: Id?,
    val activityName: String?,
    val staff: AlertStaff?,
)

/** Whether a session can take an alert, and what the sheet needs to set one. */
data class AlertContext(
    val eligible: Boolean,
    /** Null for an alert that follows a staff member across every activity. */
    val activityId: Id?,
    val activityName: String,
    val businessName: String,
    val staff: List<AlertStaff>,
    val seedStaff: Id?,
)

data class AlertViewer(
    val email: String?,
    val phone: String?,
    val alerts: List<AvailabilityAlert>,
    val channels: List<String>,
)

data class AlertDraft(
    val staffId: Id?,
    val anywhere: Boolean,
    /** Empty means every day. */
    val daysOfWeek: List<String>,
    val from: Int?,
    val until: Int?,
    val channels: List<String>,
    val smsPhone: String?,
    /** [AlertKinds.SESSIONS] or [AlertKinds.SIGN_UPS]. */
    val kind: String = AlertKinds.SESSIONS,
)

sealed interface AlertSave {
    data class Saved(val alert: AvailabilityAlert) : AlertSave
    data class PhoneProblem(val message: String) : AlertSave
    data class Failed(val message: String) : AlertSave
}

// endregion

// region Wire

@Serializable private class BmNoVars
@Serializable internal data class BmBookingIdVars(val booking: Id)
@Serializable internal data class BmAdditionPreviewVars(
    val booking: Id,
    val seats: Int,
    val prices: List<PriceQuantity>? = null,
    /** The places the same change gives back, whose credit can pay for these. */
    val releasing: List<Id>? = null,
)
@Serializable internal data class BmReleasePreviewVars(val booking: Id, val seats: List<Id>)
@Serializable internal data class BmAddSeatsVars(
    val booking: Id,
    val seats: Int,
    val prices: List<PriceQuantity>? = null,
    /** The key the picked seats are held under, for a seated addition. */
    val spotHolderKey: String? = null,
    /** The buyer's confirmation of the door age rule, when the session has one. */
    val ageRuleAccepted: Boolean? = null,
    /** The marked places this change gives back. See `SeatAddition.Added.released`. */
    val releasing: List<Id>? = null,
)
@Serializable internal data class BmPurchaseVars(val purchase: Id)
@Serializable internal data class BmCancelSeatsVars(val booking: Id, val seats: List<Id>)
@Serializable internal data class BmChangeSpotVars(val booking: Id, val spot: EntityRef, val holderKey: String)
@Serializable internal data class BmSlotsVars(val booking: Id, @Contextual val from: Instant, @Contextual val to: Instant)
@Serializable internal data class BmRescheduleVars(val booking: Id, @Contextual val startAt: Instant)
@Serializable internal data class BmAttendanceVars(val booking: Id, val response: String, @Contextual val sessionStartAt: Instant? = null)
@Serializable internal data class BmTicketVars(val ticket: Id)
@Serializable internal data class BmSendTicketVars(val ticket: Id, val email: String)
@Serializable internal data class BmStaffIdVars(val staffId: Id)
@Serializable internal data class BmBusinessIdVars(val businessId: Id)
@Serializable internal data class BmSessionVars(val session: Id)
@Serializable internal data class BmActivityRefVars(val activity: EntityRef? = null)
@Serializable internal data class BmAlertIdVars(val id: Id)
/** `activityId` and `hasActivity` have no defaults: the client never sends defaulted fields. */
@Serializable internal data class BmAlertEditorVars(
    val activity: EntityRef? = null,
    val activityId: String,
    val hasActivity: Boolean,
    val business: EntityRef? = null,
)
@Serializable internal data class BmCreateAlertVars(
    val activity: EntityRef? = null,
    val kind: String,
    val staffMember: EntityRef? = null,
    /** Null (left out) for a sign-ups alert, which has no days. */
    val daysOfWeek: List<String>? = null,
    val timeOfDay: BmTimeWindow? = null,
    val channels: List<String>,
    val smsPhone: String? = null,
)
@Serializable internal data class BmTimeWindow(val from: Int? = null, val until: Int? = null)

@Serializable internal data class BmWireWallet(val apple: String? = null, val google: String? = null)
@Serializable internal data class BmWireRef(val id: Id)
@Serializable internal data class BmWireImage(val url: String? = null, val thumbhash: String? = null)
@Serializable internal data class BmWireName(val full: String)

@Serializable internal data class BmBookingManagementData(val me: Me? = null) {
    @Serializable data class Me(val booking: Booking? = null)
    @Serializable data class Booking(
        val id: Id,
        val status: String,
        val admissions: Int,
        @Contextual val checkedInAt: Instant? = null,
        val attendanceResponse: String? = null,
        /** What the viewer may cancel themselves; absent on an older server, which let them cancel anything. */
        val buyerCancellation: String? = null,
        @Contextual val reschedulableUntil: Instant? = null,
        val receivedShare: ReceivedShare? = null,
        val spot: Spot? = null,
        val participant: Participant? = null,
        val walletPass: BmWireWallet? = null,
        val ticketsWalletPass: BmWireWallet? = null,
        /** The tickets as a PDF; absent on an older server. */
        val ticketsPdf: String? = null,
        val tickets: List<Ticket> = emptyList(),
        val session: Session? = null,
    )
    @Serializable data class ReceivedShare(@Contextual val sharedAt: Instant)
    @Serializable data class Spot(val id: Id, val label: String)
    @Serializable data class Participant(val id: Id, val name: String, val avatar: BmWireImage? = null)
    @Serializable data class Ticket(
        val id: Id,
        val participant: Participant? = null,
        val price: Price? = null,
        val spot: TicketSpot? = null,
        @Contextual val checkedInAt: Instant? = null,
        val share: Share? = null,
        val walletPass: BmWireWallet? = null,
    )
    @Serializable data class Price(val id: Id, val name: String, val quantityStep: Int = 1)
    @Serializable data class TicketSpot(val id: Id, val label: String, val rowLabel: String? = null, val spotLabel: String? = null)
    @Serializable data class Share(val id: Id, val url: String)
    @Serializable data class Session(
        val id: Id,
        val name: String? = null,
        @Contextual val startAt: Instant? = null,
        @Contextual val endAt: Instant? = null,
        @Contextual val spotChangesUntil: Instant? = null,
        val staff: List<StaffAssignment> = emptyList(),
        val activity: Activity? = null,
    )
    @Serializable data class StaffAssignment(val staffMember: Staff)
    @Serializable data class Staff(
        val id: Id,
        val name: BmWireName,
        val profileImage: BmWireImage? = null,
        val viewerCanReview: Boolean = false,
        val viewerReview: Review? = null,
    )
    @Serializable data class Review(val id: Id, val rating: Int, val body: String? = null, val language: String? = null)
    @Serializable data class Activity(val id: Id, val name: String, val type: String? = null, val reminders: List<Reminder> = emptyList(), val business: Business)
    @Serializable data class Reminder(val askToConfirm: Boolean)
    @Serializable data class Business(
        val id: Id,
        val handle: String,
        val name: String,
        val localization: Localization? = null,
        val brand: Brand? = null,
        val viewerCanReview: Boolean = false,
        val viewerReview: Review? = null,
    )
    @Serializable data class Brand(val icon: BmWireImage? = null)
    @Serializable data class Localization(val timezone: String, val currency: String)
}

@Serializable internal data class BmAdditionPreviewData(val me: Me? = null) {
    @Serializable data class Me(val booking: Booking? = null)
    @Serializable data class Booking(val seatAdditionPreview: Preview? = null)
    @Serializable data class Preview(
        val charged: Boolean,
        val amount: Int,
        val currency: String,
        val placesLeft: Int? = null,
        val lines: List<Line> = emptyList(),
        val tax: Int = 0,
        val taxBreakdown: List<TaxLine> = emptyList(),
        val creditsFromReleasing: Int = 0,
    )
    @Serializable data class Line(
        val name: String,
        val quantity: Int,
        val amount: Int,
        val unitAmount: Int? = null,
        val feeAmount: Int = 0,
        val feeName: String? = null,
    )
    @Serializable data class TaxLine(val jurisdiction: String, val amount: Int, val ratePartsPerMillion: Int = 0)
}

@Serializable internal data class BmReleasePreviewData(val me: Me? = null) {
    @Serializable data class Me(val booking: Booking? = null)
    @Serializable data class Booking(val seatReleasePreview: Preview? = null)
    @Serializable data class Preview(
        val refundAmount: Int,
        val balanceReleased: Int,
        val collectedAmount: Int,
        val restoredCredits: Int,
        val refundBreakdown: List<Refund> = emptyList(),
    )
    @Serializable data class Refund(val amount: Int, val source: String, val card: Card? = null, val giftCardCode: String? = null)
    @Serializable data class Card(val brand: String? = null, val last4: String? = null)
}

@Serializable internal data class BmAddSeatsData(val addBookingSeats: Payload) {
    @Serializable data class Payload(
        val released: Int = 0,
        val purchase: BmWireRef? = null,
        val checkoutSession: Session? = null,
        val errors: List<OperationError> = emptyList(),
    )
    @Serializable data class Session(val clientSecret: String, val stripeAccountId: String? = null)
}

@Serializable internal data class BmCompleteAdditionData(val completePurchase: BmErrorsPayload)
@Serializable internal data class BmErrorsPayload(val errors: List<OperationError> = emptyList())
@Serializable internal data class BmCancelSeatsData(val cancelBookingSeats: BmErrorsPayload)
@Serializable internal data class BmChangeSpotData(val changeBookingSpot: Payload) {
    @Serializable data class Payload(val booking: Booking? = null, val errors: List<OperationError> = emptyList())
    @Serializable data class Booking(val spot: Spot? = null)
    @Serializable data class Spot(val label: String)
}
@Serializable internal data class BmSlotsData(val me: Me? = null) {
    @Serializable data class Me(val booking: Booking? = null)
    @Serializable data class Booking(val rescheduleSlots: List<Slot> = emptyList())
    @Serializable data class Slot(@Contextual val startAt: Instant, @Contextual val endAt: Instant)
}
@Serializable internal data class BmRescheduleData(val rescheduleBooking: BmErrorsPayload)
@Serializable internal data class BmAttendanceData(val respondToBookingAttendance: BmErrorsPayload)
@Serializable internal data class BmShareTicketData(val shareTicket: Payload) {
    @Serializable data class Payload(val share: Share? = null, val errors: List<OperationError> = emptyList())
    @Serializable data class Share(val url: String)
}
@Serializable internal data class BmSendTicketData(val sendTicket: BmErrorsPayload)
@Serializable internal data class BmStopSharingData(val stopSharingTicket: BmErrorsPayload)
@Serializable internal data class BmFavoritesData(val me: Me? = null) {
    @Serializable data class Me(val user: User)
    @Serializable data class User(val favoriteBusinesses: List<BmWireRef> = emptyList(), val favoriteInstructors: List<BmWireRef> = emptyList())
}
@Serializable internal data class BmAddFavoriteData(val addFavorite: BmErrorsPayload)
@Serializable internal data class BmRemoveFavoriteData(val removeFavorite: BmErrorsPayload)

@Serializable internal data class BmWireStaff(val id: Id, val name: BmWireName, val profileImage: BmWireImage? = null)
@Serializable internal data class BmWireAssignment(val staffMember: BmWireStaff)
@Serializable internal data class BmAlertSessionData(val session: Session? = null) {
    @Serializable data class Session(
        val id: Id,
        @Contextual val startAt: Instant? = null,
        val availability: String? = null,
        val registration: Registration,
        val myBooking: BmWireRef? = null,
        val myWaitlistBooking: BmWireRef? = null,
        val staff: List<BmWireAssignment> = emptyList(),
        val activity: Activity? = null,
    )
    @Serializable data class Registration(val status: String? = null, val scope: String? = null)
    @Serializable data class Activity(
        val id: Id,
        val name: String,
        val business: Business? = null,
        val registration: Registration,
        val staff: List<BmWireAssignment> = emptyList(),
    )
    @Serializable data class Business(val id: Id, val name: String)
}
@Serializable internal data class BmWireAlert(
    val id: Id,
    val kind: String,
    val status: String,
    val channels: List<String> = emptyList(),
    val smsPhone: String? = null,
    val daysOfWeek: List<String> = emptyList(),
    val timeOfDay: BmTimeWindow? = null,
    val activity: Activity? = null,
    val staffMember: BmWireStaff? = null,
) {
    @Serializable data class Activity(val id: Id, val name: String)
}
@Serializable internal data class BmAlertSheetData(val me: Me? = null) {
    @Serializable data class Me(
        val user: User,
        val availabilityAlerts: List<BmWireAlert> = emptyList(),
        val availabilityAlertChannels: List<String> = emptyList(),
    )
    @Serializable data class User(val email: String? = null, val phone: String? = null)
}
@Serializable internal data class BmMyAlertsData(val me: Me? = null) {
    @Serializable data class Me(val availabilityAlerts: List<Alert> = emptyList())
    @Serializable data class Alert(
        val id: Id,
        val kind: String,
        val status: String,
        val channels: List<String> = emptyList(),
        val smsPhone: String? = null,
        val daysOfWeek: List<String> = emptyList(),
        val timeOfDay: BmTimeWindow? = null,
        val business: Business? = null,
        val activity: Activity? = null,
        val staffMember: BmWireStaff? = null,
    )
    @Serializable data class Business(val id: Id, val handle: String? = null, val name: String? = null)
    @Serializable data class Activity(val id: Id, val name: String, val structure: String? = null)
}
@Serializable internal data class BmAlertEditorData(val activity: Activity? = null, val me: BmAlertSheetData.Me? = null) {
    @Serializable data class Activity(val id: Id, val name: String, val staff: List<BmWireAssignment> = emptyList())
}
@Serializable internal data class BmAlertPayload(val availabilityAlert: BmWireAlert? = null, val errors: List<OperationError> = emptyList())
@Serializable internal data class BmCreateAlertData(val createAvailabilityAlert: BmAlertPayload)
@Serializable internal data class BmUpdateAlertData(val updateAvailabilityAlert: BmAlertPayload)
@Serializable internal data class BmDeleteAlertData(val deleteAvailabilityAlert: BmErrorsPayload)

private fun BmWireStaff.toDomain() = AlertStaff(id, name.full, profileImage?.url)

private fun BmWireAlert.toDomain() = AvailabilityAlert(
    id = id,
    kind = kind,
    status = status,
    channels = channels,
    smsPhone = smsPhone,
    daysOfWeek = daysOfWeek,
    from = timeOfDay?.from,
    until = timeOfDay?.until,
    activityId = activity?.id,
    activityName = activity?.name,
    staff = staffMember?.toDomain(),
)

private fun List<OperationError>.message(): String? = if (isEmpty()) null else joinToString("\n") { it.message }

// endregion

class BookingManagementRepository(private val client: GraphQlClient) {
    suspend fun booking(id: Id): ManagedBooking? {
        val data: BmBookingManagementData = client.execute(BM.BOOKING_NAME, BM.BOOKING, BmBookingIdVars(id))
        val b = data.me?.booking ?: return null
        return ManagedBooking(
            id = b.id,
            status = b.status,
            admissions = b.admissions,
            checkedIn = b.checkedInAt != null,
            attendanceResponse = b.attendanceResponse,
            buyerCancellation = b.buyerCancellation ?: BuyerCancellation.DEFAULT,
            reschedulableUntil = b.reschedulableUntil,
            isSharedWithViewer = b.receivedShare != null,
            spotId = b.spot?.id,
            spotLabel = b.spot?.label,
            bookerParticipantId = b.participant?.id,
            bookerName = b.participant?.name,
            bookerAvatarUrl = b.participant?.avatar?.url,
            bookerAvatarThumbhash = b.participant?.avatar?.thumbhash,
            googleWalletUrl = b.walletPass?.google,
            ticketsGoogleWalletUrl = b.ticketsWalletPass?.google,
            ticketsPdfUrl = b.ticketsPdf,
            tickets = b.tickets.mapIndexed { index, t ->
                ManagedTicket(
                    id = t.id,
                    number = index + 1,
                    participantId = t.participant?.id,
                    participantName = t.participant?.name,
                    avatarUrl = t.participant?.avatar?.url,
                    typeName = t.price?.name,
                    rowLabel = t.spot?.rowLabel,
                    seatLabel = t.spot?.spotLabel,
                    checkedIn = t.checkedInAt != null,
                    shareUrl = t.share?.url,
                    googleWalletUrl = t.walletPass?.google,
                    priceId = t.price?.id,
                    quantityStep = maxOf(1, t.price?.quantityStep ?: 1),
                    spotId = t.spot?.id,
                    spotLabel = t.spot?.label,
                    avatarThumbhash = t.participant?.avatar?.thumbhash,
                )
            },
            sessionId = b.session?.id,
            sessionName = b.session?.name ?: b.session?.activity?.name ?: "",
            startAt = b.session?.startAt,
            endAt = b.session?.endAt,
            spotChangesUntil = b.session?.spotChangesUntil,
            asksToConfirm = b.session?.activity?.reminders?.any { it.askToConfirm } ?: false,
            isPerformance = website.sessions.core.vocabulary.Vocabulary.activityIsPerformance(b.session?.activity?.type),
            businessHandle = b.session?.activity?.business?.handle,
            businessName = b.session?.activity?.business?.name,
            businessIconUrl = b.session?.activity?.business?.brand?.icon?.url,
            currency = b.session?.activity?.business?.localization?.currency ?: "CAD",
            zone = b.session?.activity?.business?.localization?.timezone
                ?.let { runCatching { java.time.ZoneId.of(it) }.getOrNull() } ?: java.time.ZoneId.systemDefault(),
            reviewTargets = b.session?.let { reviewTargets(it) }.orEmpty(),
        )
    }

    /** The business when it can be (or was) reviewed, then each distinct staff member; unreviewed first. */
    private fun reviewTargets(session: BmBookingManagementData.Session): List<ReviewTarget> {
        fun BmBookingManagementData.Review.existing() = ExistingReview(id, rating, body, language)
        val business = session.activity?.business
        val targets = buildList {
            if (business != null && (business.viewerCanReview || business.viewerReview != null)) {
                add(ReviewTarget(ReviewTarget.Kind.Business, business.id, business.name, business.brand?.icon?.url, null, business.viewerReview?.existing()))
            }
            session.staff.map { it.staffMember }.distinctBy { it.id }
                .filter { it.viewerCanReview || it.viewerReview != null }
                .forEach { add(ReviewTarget(ReviewTarget.Kind.Staff, it.id, it.name.full, it.profileImage?.url, business?.name, it.viewerReview?.existing())) }
        }
        return targets.sortedBy { if (it.existingReview == null) 0 else 1 }
    }

    suspend fun additionQuote(booking: Id, seats: Int, prices: List<PriceCount>?, releasing: List<Id>? = null): SeatAdditionQuote? {
        val data: BmAdditionPreviewData = client.execute(
            BM.ADDITION_PREVIEW_NAME,
            BM.ADDITION_PREVIEW,
            BmAdditionPreviewVars(booking, seats, prices?.map { PriceQuantity(it.price, it.quantity, it.spots) }, releasing),
        )
        val p = data.me?.booking?.seatAdditionPreview ?: return null
        return SeatAdditionQuote(
            p.currency,
            p.charged,
            p.amount,
            p.placesLeft,
            p.lines.map { SeatAdditionQuote.Line(it.name, it.quantity, it.amount, it.unitAmount, it.feeAmount, it.feeName) },
            p.tax,
            p.taxBreakdown.map { SeatAdditionQuote.TaxLine(it.jurisdiction, it.amount, it.ratePartsPerMillion) },
            p.creditsFromReleasing,
        )
    }

    suspend fun releaseQuote(booking: Id, seats: List<Id>): SeatReleaseQuote? {
        val data: BmReleasePreviewData = client.execute(BM.RELEASE_PREVIEW_NAME, BM.RELEASE_PREVIEW, BmReleasePreviewVars(booking, seats))
        val p = data.me?.booking?.seatReleasePreview ?: return null
        return SeatReleaseQuote(
            p.refundAmount,
            p.balanceReleased,
            p.collectedAmount,
            p.restoredCredits,
            p.refundBreakdown.map { RefundShare(it.amount, it.source, it.card?.brand, it.card?.last4, it.giftCardCode) },
        )
    }

    suspend fun addSeats(
        booking: Id,
        seats: Int,
        prices: List<PriceCount>?,
        spotHolderKey: String? = null,
        ageRuleAccepted: Boolean? = null,
        releasing: List<Id>? = null,
    ): SeatAddition {
        val data: BmAddSeatsData = client.execute(
            BM.ADD_SEATS_NAME,
            BM.ADD_SEATS,
            BmAddSeatsVars(booking, seats, prices?.map { PriceQuantity(it.price, it.quantity, it.spots) }, spotHolderKey, ageRuleAccepted, releasing),
        )
        val payload = data.addBookingSeats
        payload.errors.message()?.let { return SeatAddition.Failed(it, payload.released) }
        val session = payload.checkoutSession ?: return SeatAddition.Added(payload.released)
        val purchase = payload.purchase?.id ?: return SeatAddition.Failed("")
        return SeatAddition.NeedsPayment(session.clientSecret, session.stripeAccountId, purchase)
    }

    /** Fulfils a paid addition. Returns why it failed, or null. */
    suspend fun completeAddition(purchase: Id): String? {
        val data: BmCompleteAdditionData = client.execute(BM.COMPLETE_ADDITION_NAME, BM.COMPLETE_ADDITION, BmPurchaseVars(purchase))
        return data.completePurchase.errors.message()
    }

    suspend fun cancelSeats(booking: Id, seats: List<Id>): String? {
        val data: BmCancelSeatsData = client.execute(BM.CANCEL_SEATS_NAME, BM.CANCEL_SEATS, BmCancelSeatsVars(booking, seats))
        return data.cancelBookingSeats.errors.message()
    }

    /** Moves the booking; the new spot's label, or the refusal. */
    suspend fun changeSpot(booking: Id, spot: Id, holderKey: String): Result<String?> {
        val data: BmChangeSpotData = client.execute(BM.CHANGE_SPOT_NAME, BM.CHANGE_SPOT, BmChangeSpotVars(booking, EntityRef(spot), holderKey))
        data.changeBookingSpot.errors.message()?.let { return Result.failure(IllegalStateException(it)) }
        return Result.success(data.changeBookingSpot.booking?.spot?.label)
    }

    suspend fun rescheduleSlots(booking: Id, from: Instant, to: Instant): List<Pair<Instant, Instant>> {
        val data: BmSlotsData = client.execute(BM.RESCHEDULE_SLOTS_NAME, BM.RESCHEDULE_SLOTS, BmSlotsVars(booking, from, to))
        return data.me?.booking?.rescheduleSlots.orEmpty().map { it.startAt to it.endAt }
    }

    suspend fun reschedule(booking: Id, startAt: Instant): String? {
        val data: BmRescheduleData = client.execute(BM.RESCHEDULE_NAME, BM.RESCHEDULE, BmRescheduleVars(booking, startAt))
        return data.rescheduleBooking.errors.message()
    }

    suspend fun respondToAttendance(booking: Id, coming: Boolean, sessionStartAt: Instant?): String? {
        val data: BmAttendanceData = client.execute(
            BM.ATTENDANCE_NAME,
            BM.ATTENDANCE,
            BmAttendanceVars(booking, if (coming) "confirmed" else "declined", sessionStartAt),
        )
        return data.respondToBookingAttendance.errors.message()
    }

    /** The tickets' PDF ([ManagedBooking.ticketsPdfUrl]), fetched with the viewer's session. */
    suspend fun ticketsPdf(url: String): GraphQlClient.Download = client.download(url)

    suspend fun shareTicket(ticket: Id): Result<String> {
        val data: BmShareTicketData = client.execute(BM.SHARE_TICKET_NAME, BM.SHARE_TICKET, BmTicketVars(ticket))
        val url = data.shareTicket.share?.url ?: return Result.failure(IllegalStateException(data.shareTicket.errors.message().orEmpty()))
        return Result.success(url)
    }

    suspend fun sendTicket(ticket: Id, email: String): String? {
        val data: BmSendTicketData = client.execute(BM.SEND_TICKET_NAME, BM.SEND_TICKET, BmSendTicketVars(ticket, email))
        return data.sendTicket.errors.message()
    }

    suspend fun stopSharing(ticket: Id): String? {
        val data: BmStopSharingData = client.execute(BM.STOP_SHARING_NAME, BM.STOP_SHARING, BmTicketVars(ticket))
        return data.stopSharingTicket.errors.message()
    }

    suspend fun favoriteInstructors(): Set<Id> {
        val data: BmFavoritesData = client.execute(BM.FAVORITES_NAME, BM.FAVORITES, BmNoVars())
        return data.me?.user?.favoriteInstructors.orEmpty().map { it.id }.toSet()
    }

    /** The businesses the viewer follows (Sessions Go's favourites row and heart). */
    suspend fun favoriteBusinesses(): Set<Id> {
        val data: BmFavoritesData = client.execute(BM.FAVORITES_NAME, BM.FAVORITES, BmNoVars())
        return data.me?.user?.favoriteBusinesses.orEmpty().map { it.id }.toSet()
    }

    suspend fun setFavoriteBusiness(business: Id, favorite: Boolean): String? = if (favorite) {
        client.execute<BmBusinessIdVars, BmAddFavoriteData>(BM.ADD_FAVORITE_BUSINESS_NAME, BM.ADD_FAVORITE_BUSINESS, BmBusinessIdVars(business))
            .addFavorite.errors.message()
    } else {
        client.execute<BmBusinessIdVars, BmRemoveFavoriteData>(BM.REMOVE_FAVORITE_BUSINESS_NAME, BM.REMOVE_FAVORITE_BUSINESS, BmBusinessIdVars(business))
            .removeFavorite.errors.message()
    }

    suspend fun setFavoriteInstructor(staff: Id, favorite: Boolean): String? = if (favorite) {
        client.execute<BmStaffIdVars, BmAddFavoriteData>(BM.ADD_FAVORITE_INSTRUCTOR_NAME, BM.ADD_FAVORITE_INSTRUCTOR, BmStaffIdVars(staff))
            .addFavorite.errors.message()
    } else {
        client.execute<BmStaffIdVars, BmRemoveFavoriteData>(BM.REMOVE_FAVORITE_INSTRUCTOR_NAME, BM.REMOVE_FAVORITE_INSTRUCTOR, BmStaffIdVars(staff))
            .removeFavorite.errors.message()
    }

    suspend fun alertContext(session: Id): AlertContext? {
        val data: BmAlertSessionData = client.execute(BM.ALERT_SESSION_NAME, BM.ALERT_SESSION, BmSessionVars(session))
        val s = data.session ?: return null
        val activity = s.activity ?: return null
        val past = (s.startAt ?: Instant.MAX) <= Instant.now()
        val unbookable = s.availability == "soldOut" || past || s.registration.status != "open"
        val staff = (s.staff + activity.staff).map { it.staffMember.toDomain() }.distinctBy { it.id }
        return AlertContext(
            eligible = s.myBooking == null && s.myWaitlistBooking == null && unbookable && activity.registration.scope == "session",
            activityId = activity.id,
            activityName = activity.name,
            businessName = activity.business?.name.orEmpty(),
            staff = staff,
            seedStaff = s.staff.firstOrNull()?.staffMember?.id,
        )
    }

    suspend fun alertViewer(activity: Id?): AlertViewer? {
        val data: BmAlertSheetData = client.execute(BM.ALERT_SHEET_NAME, BM.ALERT_SHEET, BmActivityRefVars(activity?.let { EntityRef(it) }))
        val me = data.me ?: return null
        return AlertViewer(
            email = me.user.email,
            phone = me.user.phone,
            alerts = me.availabilityAlerts.map { it.toDomain() },
            channels = me.availabilityAlertChannels,
        )
    }

    /** What Update on the Alerts list needs: the viewer's channels, and who leads the activity. */
    suspend fun alertEditor(activity: Id?, business: Id?): Pair<AlertViewer, List<AlertStaff>>? {
        val data: BmAlertEditorData = client.execute(
            BM.ALERT_EDITOR_NAME,
            BM.ALERT_EDITOR,
            BmAlertEditorVars(
                activity = activity?.let { EntityRef(it) },
                activityId = activity?.raw.orEmpty(),
                hasActivity = activity != null,
                business = business?.let { EntityRef(it) },
            ),
        )
        val me = data.me ?: return null
        val viewer = AlertViewer(me.user.email, me.user.phone, me.availabilityAlerts.map { it.toDomain() }, me.availabilityAlertChannels)
        return viewer to data.activity?.staff.orEmpty().map { it.staffMember.toDomain() }.distinctBy { it.id }
    }

    suspend fun saveAlert(existing: Id?, activity: Id?, draft: AlertDraft): AlertSave {
        val window = if (draft.from == null && draft.until == null) null else BmTimeWindow(draft.from, draft.until)
        val signUps = draft.kind == AlertKinds.SIGN_UPS
        val payload = if (existing == null) {
            client.execute<BmCreateAlertVars, BmCreateAlertData>(
                BM.CREATE_ALERT_NAME,
                BM.CREATE_ALERT,
                BmCreateAlertVars(
                    activity = if (draft.anywhere && draft.staffId != null && !signUps) null else activity?.let { EntityRef(it) },
                    kind = draft.kind,
                    staffMember = if (signUps) null else draft.staffId?.let { EntityRef(it) },
                    daysOfWeek = if (signUps) null else draft.daysOfWeek,
                    timeOfDay = if (signUps) null else window,
                    channels = draft.channels,
                    smsPhone = draft.smsPhone,
                ),
            ).createAvailabilityAlert
        } else if (signUps) {
            // A sign-ups alert has only its channels to change.
            val variables: JsonObject = buildJsonObject {
                put("id", existing.raw)
                putJsonArray("channels") { draft.channels.forEach { add(it) } }
                put("paused", false)
                draft.smsPhone?.let { put("smsPhone", it) }
            }
            client.execute<JsonObject, BmUpdateAlertData>(BM.UPDATE_ALERT_NAME, BM.UPDATE_ALERT, variables).updateAvailabilityAlert
        } else {
            // An absent `staffMember` or `timeOfDay` keeps the alert's own, and the
            // client leaves nulls out, so a cleared one is sent as an explicit null.
            val variables: JsonObject = buildJsonObject {
                put("id", existing.raw)
                putJsonArray("channels") { draft.channels.forEach { add(it) } }
                put("paused", false)
                if (draft.staffId != null) putJsonObject("staffMember") { put("id", draft.staffId.raw) } else put("staffMember", JsonNull)
                putJsonArray("daysOfWeek") { draft.daysOfWeek.forEach { add(it) } }
                if (window != null) {
                    putJsonObject("timeOfDay") {
                        window.from?.let { put("from", it) }
                        window.until?.let { put("until", it) }
                    }
                } else {
                    put("timeOfDay", JsonNull)
                }
                draft.smsPhone?.let { put("smsPhone", it) }
            }
            client.execute<JsonObject, BmUpdateAlertData>(BM.UPDATE_ALERT_NAME, BM.UPDATE_ALERT, variables).updateAvailabilityAlert
        }
        payload.errors.firstOrNull { it.field?.lastOrNull() == "smsPhone" }?.let { return AlertSave.PhoneProblem(it.message) }
        val alert = payload.availabilityAlert ?: return AlertSave.Failed(payload.errors.message().orEmpty())
        return AlertSave.Saved(alert.toDomain())
    }

    /** Pauses or resumes an alert, sending only those two; returns the refusal, or null. */
    suspend fun setAlertPaused(id: Id, paused: Boolean): String? {
        val variables: JsonObject = buildJsonObject {
            put("id", id.raw)
            put("paused", paused)
        }
        val payload = client.execute<JsonObject, BmUpdateAlertData>(BM.UPDATE_ALERT_NAME, BM.UPDATE_ALERT, variables).updateAvailabilityAlert
        return payload.errors.message() ?: if (payload.availabilityAlert == null) "" else null
    }

    /**
     * The viewer's alerts at the business [handle] or [businessId], or every
     * alert when both are null (Sessions Go). The account-wide list has no
     * business filter, so the white label keeps its own.
     */
    suspend fun myAlerts(handle: String?, businessId: Id?): List<MyAlert> {
        val data: BmMyAlertsData = client.execute(BM.MY_ALERTS_NAME, BM.MY_ALERTS, BmNoVars())
        return data.me?.availabilityAlerts.orEmpty()
            .filter { a ->
                if (handle == null && businessId == null) return@filter true
                val business = a.business ?: return@filter false
                (businessId != null && business.id == businessId) ||
                    (handle != null && business.handle.equals(handle, ignoreCase = true))
            }
            .map { a ->
                MyAlert(
                    alert = AvailabilityAlert(
                        id = a.id,
                        kind = a.kind,
                        status = a.status,
                        channels = a.channels,
                        smsPhone = a.smsPhone,
                        daysOfWeek = a.daysOfWeek,
                        from = a.timeOfDay?.from,
                        until = a.timeOfDay?.until,
                        activityId = a.activity?.id,
                        activityName = a.activity?.name,
                        staff = a.staffMember?.toDomain(),
                    ),
                    businessId = a.business?.id,
                    businessName = a.business?.name,
                    isLeague = a.activity?.structure == "league",
                )
            }
    }

    suspend fun deleteAlert(id: Id): String? {
        val data: BmDeleteAlertData = client.execute(BM.DELETE_ALERT_NAME, BM.DELETE_ALERT, BmAlertIdVars(id))
        return data.deleteAvailabilityAlert.errors.message()
    }
}

/** How adding places to a booking ended. */
sealed interface PlacesAdded {
    /** Added. [released] as on [SeatAddition.Added]. */
    data class Added(val released: Int = 0) : PlacesAdded
    data object Canceled : PlacesAdded

    /** The order owes money, and the business takes no card payment in the app. */
    data object PaymentsUnavailable : PlacesAdded

    /** Refused or failed; [message] is the server's own words, or null. [released] as on [Added]. */
    data class Failed(val message: String?, val released: Int = 0) : PlacesAdded
}

/**
 * Adds places to a booking, paying first when they cost something.
 *
 * The purchase is handed to [remember] the moment its payment succeeds —
 * before fulfilment runs — and cleared only once fulfilment has added the
 * places. A fulfilment that is refused *or throws* therefore leaves it
 * remembered, and the retry passes it back as [paidPurchase]: it completes that
 * order and never mints (or charges) a second one.
 */
suspend fun addPlaces(
    paidPurchase: Id?,
    publishableKey: String?,
    add: suspend () -> SeatAddition,
    pay: suspend (clientSecret: String, publishableKey: String, stripeAccountId: String?) -> Boolean?,
    complete: suspend (Id) -> String?,
    remember: (Id?) -> Unit,
): PlacesAdded {
    val purchase = paidPurchase ?: when (val result = add()) {
        is SeatAddition.Failed -> return PlacesAdded.Failed(result.message.ifBlank { null }, result.released)
        is SeatAddition.Added -> return PlacesAdded.Added(result.released)
        is SeatAddition.NeedsPayment -> {
            val key = publishableKey ?: return PlacesAdded.PaymentsUnavailable
            when (pay(result.clientSecret, key, result.stripeAccountId)) {
                true -> result.purchaseId.also(remember)
                false -> return PlacesAdded.Canceled
                null -> return PlacesAdded.Failed(null)
            }
        }
    }
    complete(purchase)?.let { return PlacesAdded.Failed(it) }
    remember(null)
    return PlacesAdded.Added()
}
